# NBLedger (Android)

An Android port of the [Noble Ledger Mobile](https://github.com/mstoews/NBLendger) iOS app, built with Kotlin and Jetpack Compose against the same REST API backend.

Status: **scaffold** — foundation (Gradle, models, full API client, auth, theme, navigation) is complete; three screens are fully built (Login, AI Chat, Banking); five tabs (Dashboard, Accounts, Journals, Invoices, Payables, Receivables) are stubs that point at their source Swift file. See [`PORTING_NOTES.md`](./PORTING_NOTES.md) for the iOS→Android mapping and what's left.

## Requirements

- **Android Studio** Ladybug (2024.2) or newer
- **JDK 17**
- **Android SDK 35** (Android 15) for compile; **minSdk 24** (Android 7)
- An emulator or physical device running API 24+

## Getting started

This project was generated without the Gradle wrapper binary. Regenerate it once before your first build:

```bash
cd NBLedger-Android

# Option A — let Android Studio do it: open the project folder in Studio
# and sync; it will offer to create the wrapper for you.

# Option B — CLI, if you already have a gradle installed system-wide:
gradle wrapper --gradle-version 8.10.2

# Then:
./gradlew assembleDebug
```

Open the project in Android Studio, pick a device or emulator, and run.

## Project structure

```
app/src/main/java/com/nobleledger/mobile/
├── NBLedgerApp.kt               # @HiltAndroidApp Application
├── MainActivity.kt              # Compose host
├── data/
│   ├── auth/                    # AuthStore (DataStore), AuthEventBus
│   ├── model/                   # ~50 @Serializable data classes ported from Swift
│   ├── remote/                  # Retrofit interfaces, interceptors, SSE client
│   └── repository/              # Thin wrappers for VMs
├── di/                          # Hilt modules (Network, App)
├── ui/
│   ├── theme/                   # Material 3 theme + brand colours
│   ├── navigation/              # Auth-gated NavHost
│   ├── auth/                    # LoginScreen, BiometricLockScreen  ← full build
│   ├── main/                    # MainScaffold with 8-tab bottom nav
│   ├── chat/                    # AgentChatScreen (SSE streaming)   ← full build
│   ├── banking/                 # BankingScreen + Plaid stub        ← full build
│   ├── dashboard/               # Stub
│   ├── accounts/                # Stub
│   ├── journals/                # Stub
│   ├── invoices/                # Stub
│   ├── payables/                # Stub
│   ├── receivables/             # Stub
│   └── settings/                # Logout wired; rest stubbed
└── util/                        # Formatters
```

## Tech stack

| Layer            | Choice                                                     |
|------------------|------------------------------------------------------------|
| UI               | Jetpack Compose + Material 3                               |
| DI               | Hilt (KSP)                                                 |
| Network          | Retrofit + OkHttp + kotlinx.serialization                  |
| Streaming        | Hand-rolled OkHttp SSE → `Flow<String>`                    |
| Persistence      | DataStore Preferences (auth only — no local DB needed)     |
| Biometrics       | AndroidX `BiometricPrompt`                                 |
| Bank linking     | Plaid Link Android SDK 6.x (stubbed — see PORTING_NOTES)   |
| Build            | Gradle 8.10 + AGP 8.7 + Kotlin 2.1                         |

## Configuration

The server host is set via `buildConfigField` in `app/build.gradle.kts`:

```kotlin
buildConfigField("String", "NBLEDGER_HOST", "\"https://api.nobleledger.com\"")
```

For local dev against `localhost:8080`, override it in a `debug` build type or product flavor.

## License

This project follows the original NBLendger iOS project's license. See the source repo.
