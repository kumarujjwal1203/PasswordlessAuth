# Passwordless Auth

**Email + OTP** sign-in for Android — no passwords, no backend. Enter your email, get a 6-digit code, sign in. Session screen shows how long you’ve been logged in. All logic runs on device.

[![Kotlin](https://img.shields.io/badge/Kotlin-1.9-7F52FF?logo=kotlin)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-2024.06-4285F4?logo=android)](https://developer.android.com/jetpack/compose)
[![minSdk 24](https://img.shields.io/badge/minSdk-24-green)](https://developer.android.com/about/versions/android-7.0)

---

## Features

- **Passwordless flow** — Email → OTP → Session. No account creation or password storage.
- **OTP rules** — 6-digit code, 60s expiry, 3 attempts per code. Live countdown and attempt counter in the UI.
- **Resend** — New OTP invalidates the previous one and resets attempts.
- **Session screen** — Shows session start time and a live duration timer (survives rotation via `SavedStateHandle`).
- **Material 3 UI** — Cards, outlined fields, icons. Light/dark theme from system.
- **Analytics-ready** — `AnalyticsLogger` interface; Timber implementation logs OTP generated/success/failure and logout (easy to swap for Firebase/Sentry later).
- **Local only** — No server, no API keys. Suited for demos, prototypes, or as a template to plug in your own backend.

---

## Quick start

### Requirements

- **Android Studio** (Ladybug or newer recommended)
- **JDK 11+**
- **Device/emulator** — minSdk **24**, targetSdk **35**

### Run the app

```bash
# Clone (if not already)
git clone <your-repo-url>
cd PasswordlessAuth

# Open in Android Studio: File → Open → select this folder
# Sync Gradle, then Run (▶) on an emulator or device
```

Or from the command line:

```bash
./gradlew installDebug
```

---

## User flow

1. **Login** — User enters email; app validates format (trimmed, lowercased). Tapping **Send OTP** generates a 6-digit code and navigates to the OTP screen.
2. **OTP** — User sees masked email (e.g. `j***n@example.com`), enters the 6-digit code. UI shows **expiry countdown** (MM:SS) and **attempts left**. **Verify OTP** checks the code; **Resend OTP** issues a new code and invalidates the old one.
3. **Session** — On success, app navigates to the session screen: session start time and a **live duration** timer. **Logout** clears session and returns to login.

Back stack: Login → OTP → Session. Deep link / process death: if `sessionStartMillis` is in `SavedStateHandle`, app can start on the session screen.

---

## Architecture

### Tech stack

| Layer        | Choice |
|-------------|--------|
| Language    | Kotlin |
| UI          | Jetpack Compose, Material 3 |
| State       | ViewModel + `StateFlow` (state) + `SharedFlow` (one-off events) |
| Concurrency | Coroutines |
| Navigation  | Navigation Compose |
| Persistence | `SavedStateHandle` (email, session start); `AuthPrefs` (SharedPreferences) for optional email-for-link |
| Logging     | Timber behind `AnalyticsLogger` interface |

### Project structure

```
app/src/main/kotlin/com/example/passwordlessauth/
├── ui/
│   ├── AppNavGraph.kt      # NavHost, routes, event → navigation
│   ├── LoginScreen.kt      # Email input, Send OTP
│   ├── OtpScreen.kt        # 6-digit code, countdown, Verify / Resend
│   ├── SessionScreen.kt    # Duration timer, Logout
│   └── CheckEmailScreen.kt  # (Optional “check email” variant)
├── viewmodel/
│   ├── AuthViewModel.kt    # One-way data flow, OTP/session logic
│   ├── AuthState.kt        # AuthState, AuthEvent, AuthUserAction
│   └── AuthViewModelFactory.kt
├── data/
│   ├── OtpManager.kt       # OTP generation, validation, expiry, attempts
│   └── AuthPrefs.kt        # SharedPreferences for email (e.g. link flow)
└── analytics/
    ├── AnalyticsLogger.kt  # Interface
    └── TimberAnalyticsLogger.kt
```

### OTP and validation (design summary)

- **Storage:** One active OTP per email in a `Map<String, OtpInfo>`; key = normalized email. Resend = overwrite key → previous OTP invalidated, attempts reset.
- **OtpInfo:** `code` (0–999999, shown as 6 digits), `generatedAtMillis`, `expiresAtMillis`, `attemptsUsed`, `isValid`. After success or expiry, `isValid = false` so the code can’t be reused.
- **ValidationResult (sealed):** `Success` | `InvalidOtp(attemptsLeft)` | `Expired` | `Locked` | `NoOtp`. Locked when `attemptsUsed >= 3` until user requests a new OTP.
- **Thread safety:** All map access in `OtpManager` is inside `mutex.withLock { }`.
- **Countdown:** ViewModel runs a coroutine that ticks every second and sets `otpRemainingSeconds` from `OtpManager.getRemainingSeconds(email)` so the UI can show a live timer.

---

## Analytics and logging

The app uses an **`AnalyticsLogger`** interface so the ViewModel stays testable and the implementation can be swapped:

- `logOtpGenerated(email)`
- `logOtpSuccess(email)`
- `logOtpFailure(email, reason)`
- `logLogout(email)`

**Timber** is wired in `MyAppApplication` with `Timber.plant(Timber.DebugTree())` when debuggable. `TimberAnalyticsLogger` implements `AnalyticsLogger` and logs these events. You can replace it with Firebase Analytics, Sentry, or a custom backend without changing the ViewModel.

---

## License

This project is provided as-is. Use and modify as needed for your own apps or learning.
