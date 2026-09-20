# Porting notes: Noble Ledger iOS → Android

The Android app is a full port of `noble-mobile-ios/nbledger` (~15,700 lines of
Swift/SwiftUI, 33 files) against the same REST backend. Every iOS view has a
counterpart; the API contract, the accounting, and the sign conventions are the
same on both sides.

## Platform mapping

| iOS / SwiftUI                                | Android equivalent                                |
|----------------------------------------------|---------------------------------------------------|
| SwiftUI                                      | Jetpack Compose + Material 3                      |
| `@Observable` class / `@State`               | `ViewModel` + `StateFlow` + `collectAsStateWithLifecycle` |
| `@Environment(APIService.self)`              | Hilt `@Inject` + `@HiltViewModel`                 |
| `@AppStorage` / `UserDefaults`               | DataStore Preferences (`AuthStore`)               |
| `URLSession` + `async/await`                 | Retrofit + OkHttp + coroutines                    |
| HttpOnly refresh cookie in `HTTPCookieStorage` | `SessionCookieJar` (SharedPreferences-backed)   |
| `Codable` + `CodingKeys`                     | kotlinx.serialization + `@SerialName`             |
| `decodeFlexibleDouble` (`pgtype.Numeric`)    | `FlexibleDoubleSerializer` / `StrictFlexibleDoubleSerializer` |
| `AsyncStream<String>` for SSE                | `Flow<String>` in `AgentStreamClient`             |
| `LocalAuthentication` / `LAContext`          | AndroidX `BiometricPrompt`                        |
| `BiometricGate.confirm`                      | `BiometricGate.confirm` (device credential allowed) |
| `NavigationStack` / `TabView`                | `NavHost` + `NavigationBar`                       |
| `sheet(...)` / `fullScreenCover(...)`        | `ModalBottomSheet` / full-screen `Surface`        |
| `VNDocumentCameraViewController` (VisionKit) | ML Kit Document Scanner                           |
| QuickLook preview                            | `FileProvider` + `ACTION_VIEW`                    |
| `LinkKit` (Plaid iOS)                        | `com.plaid.link:sdk-core` + `OpenPlaidLink` contract |
| Swift Charts                                 | Compose `Canvas` (`ui/budget/BudgetCharts.kt`)    |
| `onUnauthorized` / `onSessionExpired`        | `AuthEventBus` (SharedFlow)                       |
| `.currency(code:)`                           | `currencyFormat` in `util/Formatters.kt`          |

## Where Android differs on purpose

### Typed errors come from an interceptor, not each call site
Swift's `request(...)` maps every non-2xx body to an `APIError`. Here that is
`ErrorInterceptor`, registered as the **outermost** application interceptor so
it observes the response *after* OkHttp's authenticator has had its chance to
rotate and retry. A 401 that reaches it is therefore terminal. The one
exception is the `/v1/auth` routes themselves: a 401 there is a failed login or
a refused rotation, and emitting a session event would lock the app to a
biometric screen whose only action is the rotation that just failed.

### Single-flight refresh lives in the authenticator
Swift collapses parallel rotations with a shared `refreshTask`. `TokenAuthenticator`
does it with `@Synchronized` plus a "did someone else already rotate?" check on
the token that was actually presented. The server treats a second presentation
of the same refresh token as theft, so this is load-bearing on any screen that
fires several reads at once — the dashboard fires six.

### The refresh credential is a cookie jar
`refresh_token` never appears in a response body; the server sets it as an
HttpOnly cookie. `SessionCookieJar` persists it so it survives a process
restart, and `AuthRepository.logout()` clears it — that clear is the only way
to discard the credential locally.

### `MainActivity` extends `FragmentActivity`
`BiometricPrompt` requires one. With a plain `ComponentActivity` the unlock
screen can never find a host and biometrics silently never fire.

### A missing `target_balance` fails the read
iOS throws rather than decoding a fund target's balance as zero, because a
target of zero and no target are different values. Android matches that with
`StrictFlexibleDoubleSerializer`: a null or unparseable `target_balance` fails
the whole `fund_targets_list` decode instead of quietly presenting the fund as
untargeted.

### The scanner returns a PDF when it can
VisionKit hands back page images and the iOS app uploads page one, telling the
user the rest were dropped. ML Kit can return a multi-page PDF, so the capture
flow prefers it and nothing is lost. PDFs skip AI analysis on both platforms
(the analyse endpoint rejects them) and go straight to manual entry with the
document still attached on save.

### Charts are hand-drawn
There is no Compose equivalent of Swift Charts in this dependency set, and the
three marks the budget screen needs — grouped bars, an actual/budget line pair,
and a donut — are less code on a `Canvas` than a charting library would be
configuration.

### No Material You dynamic colour
The Noble palette is the brand. An emerald ledger recoloured by the user's
wallpaper stops reading as the same product as the iOS app and the web, so
`NBLedgerTheme` pins the palette and only honours light/dark.

## Contract notes carried over

These are server-side facts the port has to respect; they are commented at each
site but collected here because getting one wrong is silent:

- **No `public` tenant fallback.** `public` is the template schema every tenant
  is cloned from and the server rejects it everywhere. An absent tenant means
  no session, so `TenantUrlInterceptor` throws instead of addressing it.
- **Numerics may arrive as strings.** Every `pgtype.Numeric` field goes through
  a flexible serializer.
- **`gl_child` is nullable.** A freshly linked bank account has no GL mapping;
  that is a normal state, not an error.
- **An aging bill has two lifecycles.** `status` is settlement (OPEN = unpaid),
  `journal_status` is the GL lifecycle (OPEN = draft, CLOSED = posted). The
  retired `booked` flag is no longer sent.
- **Cash movements are signed the opposite way to Plaid.** Positive is an
  inflow.
- **`opening` repeats on all twelve period rows.** Summing the grid naively
  gives twelve times the opening balance.
- **`post_payment` is the only route that approves a payment.** Confirming and
  posting are the same act; mobile never composes a payment line.
- **Separation of duties is server-enforced.** The creator of a journal cannot
  book, close, delete or clone it, and nobody can sign off their own bill. The
  UI surfaces the server's own message rather than pre-empting the rule.
- **OCC tokens are never synthesised.** A guarded write with no
  `expected_updated_at` in hand re-reads the row (`resolveOccToken`); it never
  sends `now()` or an empty string.

## What is not implemented

- **MFA.** `POST /v1/auth/login` can answer with a challenge instead of a
  session. Completing it needs `/v1/auth/mfa/select` and `/mfa/verify`, which
  neither app implements — the login screen says so plainly rather than leaving
  the user on a screen that cannot proceed.
- **Offline caching.** Everything is live-fetched, matching iOS. Room plus
  repository-level caching would be the way in.
- **`@Preview` composables.** None are written; worth adding per screen to
  iterate design-first.

## Tests

`app/src/test/` mirrors `nbledgerTests/` for the parts where a mistake is
invisible: the operating statement's sign convention, favourability arithmetic
and balance-sheet exclusion; the fund position report's continuity check and
its treatment of missing targets; the budget generator and spread math; and the
wire shapes that have broken this app before. 53 tests, `./gradlew
testDebugUnitTest`.

The iOS suite also has URLProtocol-stubbed contract tests over `APIService`.
The Android equivalent would be a MockWebServer suite against
`NobleLedgerApi` — worth adding, and the natural next step for this port.
