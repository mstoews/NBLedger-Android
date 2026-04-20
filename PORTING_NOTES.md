# Porting Notes: iOS Noble Ledger → Android

Generated starting from `NBLendger/nbledger/` (~8,900 LOC of Swift/SwiftUI, 16 files) against the same REST backend.

## Platform mapping

| iOS / SwiftUI                                          | Android equivalent used here                          |
|--------------------------------------------------------|--------------------------------------------------------|
| SwiftUI                                                | Jetpack Compose + Material 3                           |
| `@Observable` class / `@State`                         | `ViewModel` + `StateFlow` + `collectAsState`           |
| `@Environment(APIService.self)`                        | Hilt `@Inject` + `@HiltViewModel`                      |
| `@AppStorage` / `UserDefaults`                         | DataStore Preferences (`AuthStore`)                    |
| `URLSession` + `async/await`                           | Retrofit + OkHttp + coroutines                         |
| `JSONEncoder`/`Codable` + `CodingKeys`                 | kotlinx.serialization + `@SerialName`                  |
| `decodeFlexibleDouble` helper (`pgtype.Numeric`)       | `FlexibleDoubleSerializer`                             |
| `AsyncStream<String>` for SSE                          | `Flow<String>` in `AgentStreamClient`                  |
| `LocalAuthentication` / `LAContext` / Face ID          | AndroidX `BiometricPrompt`                             |
| `NavigationStack` / `TabView`                          | `NavHost` + `NavigationBar`                            |
| `sheet(...)`                                           | `ModalBottomSheet`                                     |
| `VNDocumentCameraViewController` (VisionKit)           | ML Kit Document Scanner (TODO — in Invoices stub)      |
| `LinkKit` (Plaid iOS)                                  | `com.plaid.link:sdk-core` (dependency wired; launcher stubbed) |
| `onUnauthorized` / `onSessionExpired` closures         | `AuthEventBus` (SharedFlow)                            |
| `.currency(code:)` number format                       | `NumberFormat.getCurrencyInstance` in `util/Formatters.kt` |
| `#Preview`                                             | `@Preview` (not yet added per-screen)                  |

## What's done

### Foundation
- Gradle 8.10 + AGP 8.7 + Kotlin 2.1 + Compose compiler plugin
- Version catalog (`gradle/libs.versions.toml`) — no loose version strings
- Hilt + KSP, DataStore, Biometric, Plaid, Retrofit + kotlinx.serialization
- ProGuard rules for serializable classes, Retrofit, Hilt, Plaid
- Backup exclusion rules for the auth DataStore
- Material 3 theme with dynamic colour + brand fallback matching the Swift gradient

### Data layer (all 50+ models)
- `Account` (with all 36 period/previous/budget flexible-numeric fields)
- Journals: `JournalHeader`, `JournalDetail`, `JournalEntry`, `GlEvidence`, `JournalTemplate`, `JournalTemplateDetail`, all create/book/close/clone/delete request DTOs, envelope `JournalIdResponse`
- AP: `Vendor`, `ApVendor`, `CreateApVendorRequest`, `UpdateApVendorRequest`
- AR: `ArCustomer`, `ArTransaction`, `ArTransactionDetail`, all related request DTOs
- Payments: `Payment`, `PaymentEvent`, `PaymentDetail`, `PaymentTxnDetail`, all request DTOs
- Banking: `BankAccount`, `BankTransaction`, Plaid `LinkTokenResponse`, `ExchangeTokenRequest`
- AI: `ChatMessage`, `AgentRequest`, `AgentStreamEvent`, `InvoiceExtraction`
- Helper: `FlexibleDoubleSerializer` handles Go `pgtype.Numeric` arriving as either JSON number or string

### Network layer
- `NobleLedgerApi` Retrofit interface — **all 61 endpoints** from `APIService.swift`
- `AuthApi` for `/api/login` and `/api/token/refresh` (separate client, no auth interceptor)
- `AuthInterceptor` — attaches `Authorization: Bearer <token>` to every request
- `TokenAuthenticator` — OkHttp `Authenticator` that catches 401s, refreshes, and retries atomically; emits `AuthEvent.SessionExpired` on refresh failure (refresh token present) or `Unauthorized` (no refresh token)
- `TenantUrlInterceptor` — rewrites plain paths like `read_journal_header` into `/{tenant}/v1/read_journal_header`; leaves `api/*` paths alone
- `AgentStreamClient` — hand-rolled SSE parser for `/agent/chat`; reads `data: {...}` lines, decodes the event envelope, emits `type: "text"` chunks as a cold `Flow<String>`
- `LoginResponseParser` — tolerates both flat (`name`, `email`, `company_name`) and nested (`user.name`, `company.name`) login response shapes, matching Swift's behaviour

### Auth
- `AuthStore` (DataStore-backed) — session state exposed as `Flow<Session>`, synchronous blocking getters for interceptor use
- `AuthEventBus` — replaces Swift's `onUnauthorized` / `onSessionExpired` closures on the root view
- `AuthRepository` — wraps login + normalised persistence

### UI (fully built)
- **`LoginScreen`** — direct port of `LoginView.swift`: gradient background, three fields, loading state, error display, IME actions
- **`BiometricLockScreen`** — autofires `BiometricPrompt` on entry (matches Swift's `.task { await authenticate() }`); on success unlocks; on failure shows Try Again + fallback to password login
- **`AgentChatScreen` + `AgentChatViewModel`** — scrolling message list with auto-scroll, empty state with two quick-action buttons, input bar; SSE streaming via `AgentStreamClient.streamAgentMessage(...)`; both `closeAllOpenJournals` and `bookAllOpenJournals` quick actions ported 1:1
- **`BankingScreen` + `BankingViewModel`** — accounts + transactions sections, pull-to-refresh, selected-account filter, currency formatting; Plaid connect button creates a link token but doesn't yet launch Plaid Link (see below)
- **`SettingsScreen`** — session info display + logout with confirmation dialog
- **`MainScaffold`** — Material 3 bottom nav with 8 tabs + FAB that opens AI chat as a modal sheet, matching Swift's floating button behaviour

### UI (stubbed)
Five tabs show a placeholder that names the source Swift file to port from:
- `DashboardScreen` ← `MainView.swift → DashboardView` (6 widgets: Financial Summary, AR Aging, AP Aging, Cash Flow, Budget vs Actual, Open Journals, Recent Entries)
- `AccountsScreen` ← `LedgerView.swift` (hierarchical chart of accounts)
- `JournalsScreen` ← `GLJournalView.swift` (list + detail + create + book/close/clone)
- `InvoicesScreen` ← `InvoicesView.swift` (ML Kit Document Scanner swap required)
- `PayablesScreen` ← `APPayablesView.swift`
- `ReceivablesScreen` ← `ARReceivablesView.swift`

## Known tripwires

### Plaid Link launcher is stubbed
`BankingScreen` creates the link token via `/api/create_link_token` and stores it in the VM, but doesn't actually launch the Plaid flow. To finish: collect `state.linkToken` in the composable, and when non-null call:

```kotlin
val plaidLauncher = rememberLauncherForActivityResult(
    contract = OpenPlaidLink(),
    onResult = { result -> /* exchange publicToken → vm.exchangePublicToken(...) */ },
)
LaunchedEffect(state.linkToken) {
    state.linkToken?.let {
        plaidLauncher.launch(LinkTokenConfiguration.Builder().token(it).build())
    }
}
```

See the Plaid Android quickstart for the exact result contract shape in the current SDK version.

### VisionKit document scanner
Swift uses `VNDocumentCameraViewController` via `UIViewControllerRepresentable`. Recommended replacement: **ML Kit Document Scanner** (`com.google.mlkit:document-scanner`) which gives the same crop/enhance UX. The resulting JPEG bytes go directly into `NobleLedgerApi.analyzeInvoice(AnalyzeInvoiceRequest(image = base64, mediaType = "image/jpeg"))`.

### No local caching / offline mode yet
Mirrors the Swift app — everything is live-fetched. If you want offline, add Room and have repositories cache responses.

### Preview functions are not included
I didn't generate `@Preview` composables for the built screens. Worth adding after the first successful build so you can iterate design-first.

### `ChatMessage.clientId`
The Swift model includes a `UUID` `id` that's serialised. I marked the Kotlin equivalent `@Transient` so it stays client-side only, because the Go `AgentRequest` handler accepts `{role, content}` and we shouldn't send an extra field. If the server turns out to need it, drop the `@Transient` annotation.

### SSE and token refresh
`AgentStreamClient` is a separate OkHttp path outside Retrofit, so it does NOT participate in the `TokenAuthenticator` 401 refresh loop. This matches the Swift behaviour (the Swift streaming path silently finishes on non-2xx). If the stream returns 401, the client falls silent — the user can retry, by which point the next ordinary API call (via Retrofit) would trigger refresh, or you can pre-check the token's validity before streaming.

## Suggested next-step order

1. **Build once** — regenerate the Gradle wrapper and get a clean debug APK installed. Fix any plugin/version drift here.
2. **Smoke-test login + biometric + logout** against your actual API. This validates the `TenantUrlInterceptor`, `AuthInterceptor`, `TokenAuthenticator`, and DataStore pipeline end-to-end.
3. **Port `LedgerView.swift`** into `AccountsScreen`. It's mostly read-only and exercises `GET /account_list`, giving you confidence in deserialization of `Account` including all the flexible-numeric period fields.
4. **Wire the real Plaid Link launcher** in `BankingScreen` using `rememberLauncherForActivityResult` + the Plaid `PlaidActivity` result contract (see Plaid Android docs).
5. **Port `MainView.swift → DashboardView`** — it's the most Swift-specific view (6 widgets from API data). Expect to spend proportionally more time here because it's new Compose layout design, not mechanical translation.
6. **Port `GLJournalView.swift`** — by far the largest view. Attack piecewise: list view → detail view → create sheet → book/close actions.
7. **Last: `InvoicesView.swift`** — this is the one with the ML Kit/VisionKit swap and the Claude Vision API call. Bigger change surface than the others because the scanner UX is natively different.

## Field notes

- **Swift 6 strict concurrency vs Kotlin coroutines.** The Swift code uses `@Observable` heavily and carries subtle single-threaded assumptions. The Kotlin port runs on `Dispatchers.IO` via Retrofit and exposes state via `StateFlow`, which is naturally thread-safe. You should not port the Swift `@MainActor` requirements — Compose + `StateFlow` handle it automatically.
- **`async let` warning in Swift's CLAUDE.md.** The Swift code explicitly avoids `async let` due to pthread/concurrency crashes with mixed error handling. Kotlin has no equivalent footgun; `supervisorScope { async { ... }; async { ... } }` is safe with `try`/`catch`.
- **Tenants.** The app's base URL includes a tenant slug (`{slug}/v1`) where `slug` defaults to `"public"`. `TenantUrlInterceptor` replicates that exactly, reading the current tenant from `AuthStore` on each request. If the user hasn't logged in yet, tenant is empty and the interceptor falls back to `"public"`.
