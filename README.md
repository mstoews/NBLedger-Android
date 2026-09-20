# NBLedger (Android)

The Android build of Noble Ledger Mobile — a Kotlin/Compose port of the SwiftUI
app in `noble-mobile-ios`, speaking the same REST API.

Feature parity with the iOS app: every screen in `nbledger/*.swift` has a
counterpart here, over the same endpoints and the same session contract.

## Requirements

- **Android Studio** Ladybug (2024.2) or newer
- **JDK 17+**
- **Android SDK 35** to compile; **minSdk 24**

## Getting started

```bash
# Point the build at your SDK (gitignored).
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

./gradlew assembleDebug        # build
./gradlew testDebugUnitTest    # the accounting/report tests
./gradlew installDebug         # install on a running device or emulator
```

The Gradle wrapper jar is not committed. If `./gradlew` is missing, regenerate
it once with `gradle wrapper --gradle-version 8.10.2`.

## The shape of the app

Four tabs, matching `MainView.swift`:

| Tab          | Screen                        | iOS source                  |
|--------------|-------------------------------|-----------------------------|
| **Home**     | Cash hero, open AP/AR tiles, fund balances, sign-off queue | `MainView.swift → DashboardView` |
| **Activity** | Unified AP/AR feed, "needs sign-off" segment | `ActivityView.swift`        |
| **Capture**  | Scan → upload → AI read → confirm bill | `InvoicesView.swift`, `BillFormView.swift` |
| **More**     | Hub with live counts, pushing everything below | `MoreView.swift`            |

Behind **More**:

| Destination          | iOS source                     |
|----------------------|--------------------------------|
| Payment Sign-Off     | `PaymentSignOffView.swift`     |
| Confirm Payments     | `PaymentConfirmationView.swift`|
| Journal Booking      | `JournalBookingView.swift`     |
| Payables (+ vendors) | `APPayablesView.swift`, `VendorMaintenanceView.swift` |
| Operating Statement  | `OperatingStatementView.swift` |
| Fund Position        | `FundPositionView.swift`       |
| Receivables (+ customers) | `ARReceivablesView.swift`, `CustomerMaintenanceView.swift` |
| Banking              | `BankingView.swift`            |
| Budget (+ editor)    | `BudgetView.swift`, `BudgetEditorView.swift` |
| Journals             | `GLJournalView.swift`, `JournalEvidenceView.swift` |
| Chart of Accounts    | `LedgerView.swift`             |
| Settings             | `MainView.swift → SettingsView`|

The AI assistant opens as a sheet from Home and from More
(`AgentChatView.swift`).

## Project structure

```
app/src/main/java/com/nobleledger/mobile/
├── data/
│   ├── auth/         AuthStore (DataStore), AuthEventBus
│   ├── model/        @Serializable wire models
│   ├── remote/       Retrofit interfaces, interceptors, cookie jar, SSE client
│   └── repository/   One repository per feature area
├── domain/           BudgetReport, BudgetMath, OperatingStatement, FundPosition
├── di/               Hilt modules
├── ui/
│   ├── theme/        NobleTokens + Material 3 theme
│   ├── common/       NobleKit primitives, form fields, document capture
│   └── <feature>/    Screen + ViewModel per feature
└── util/             Formatters, capture payload, document viewer
```

## Tech stack

| Layer          | Choice                                              |
|----------------|-----------------------------------------------------|
| UI             | Jetpack Compose + Material 3                        |
| DI             | Hilt (KSP)                                          |
| Network        | Retrofit + OkHttp + kotlinx.serialization           |
| Streaming      | Hand-rolled OkHttp SSE → `Flow<String>`             |
| Persistence    | DataStore (session) + SharedPreferences (cookie jar)|
| Biometrics     | AndroidX `BiometricPrompt`                          |
| Bank linking   | Plaid Link Android SDK 5.x                          |
| Document scan  | ML Kit Document Scanner                             |
| Charts         | Compose `Canvas`                                    |
| Build          | Gradle 8.10 + AGP 8.7 + Kotlin 2.1                  |

## Configuration

The server host is a `buildConfigField` in `app/build.gradle.kts`:

```kotlin
buildConfigField("String", "NBLEDGER_HOST", "\"https://api.nobleledger.com\"")
```

For local dev against `localhost:8080`, override it in the `debug` build type —
and note `usesCleartextTraffic` is `false`, so plain HTTP needs a network
security config as well.

## Tests

`./gradlew testDebugUnitTest` runs the ported accounting logic: the operating
statement's sign convention and exclusions, the fund position report's
treatment of missing targets, the budget generator/spread math, and the wire
shapes that have broken this app before (string-encoded numerics, nullable
`gl_child`, the retired `booked` flag). These mirror `nbledgerTests/` on iOS.

See [`PORTING_NOTES.md`](./PORTING_NOTES.md) for the iOS→Android mapping and
the decisions that differ.
