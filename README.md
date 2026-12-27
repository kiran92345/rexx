# REXX (`rex.agent` / `com.rexx.agent`)

Production-oriented, Play-compliant, voice-controlled Android assistant built with **Kotlin, Jetpack Compose, Material 3, MVVM Clean Architecture, Hilt, Coroutines, Room `2.8.5`, DataStore `1.3.0`, CameraX `1.7.0`, Firebase Spark, and Cloudflare Workers Free Tier**.

## Supported Languages (All 6)
English (`en-IN`), Telugu (`te-IN`), Hindi (`hi-IN`), Kannada (`kn-IN`), Malayalam (`ml-IN`), Tamil (`ta-IN`) — including code-mixed speech (e.g., `"YouTube తెరువు"`) and cross-script contact matching.

## Module Architecture
- `:app` — Navigation Compose, Hilt wiring, all 11 screens, manifest, release `.aab` packaging
- `:core:model` — Typed models, `FeatureFlags` (risky flags default `false`), sample data
- `:core:designsystem` — All-green Material 3 palette (light/dark), Indic-safe typography, neumorphic modifiers, procedural fur texture + static fallback, 6-state 3D parallax `RexxOrb`, adaptive `FrameDropMonitor`
- `:core:i18n` — Localized UI strings across all 6 locales
- `:core:privacy` — Hard-coded `PrivacyBlocklist` (banking, UPI, payment, password managers, authenticators, OTPs) & `PiiRedactor`
- `:core:rules` — Pure-Kotlin deterministic rule engines for all 6 languages & `ContactMatcher`
- `:core:data` — Room `2.8.5`, DataStore `1.3.0`, Firebase Auth (Credential Manager + email/password), Firestore sync, Zero-PII Crashlytics, ordered `AccountDeletionCoordinator`
- `:feature:voice` — On-device-first `SpeechRecognizer`, `TextToSpeech`, missing language pack checker
- `:feature:commands` — Play-safe Intent/API executors, explicit app allowlist (no `QUERY_ALL_PACKAGES`), MET Norway weather (CC BY 4.0), visible CameraX preview
- `:feature:automation` — `PrivacyNodeGuard`, feature-flagged `DeterministicMessagingScript`, `NotificationFilter`, `RexxAccessibilityService` (`isAccessibilityTool="false"`), opt-in `RexxNotificationListenerService`
- `:feature:activation` — `WakeWordEngine` interface (default gated `PendingLicenseSherpaOnnxEngine`), microphone FGS with pause guard & Stop button, Android 15+ boot-resume receiver, draggable floating button, safe battery guide
- `:feature:ai` — Strict closed-schema parser (`AiCommandSchemaParser`), `GeminiProxyClient`, `RoutineMatcher`
- `worker/` — Cloudflare Workers Free Tier proxy (`jose` JWT verification + SQLite Durable Object rate limiter + Gemini REST proxy)
- `firebase/` — Strict per-user `firestore.rules` + emulator test suite
- `compliance/` — Privacy policy HTML, web account deletion HTML, Data Safety answers, Accessibility declaration, demo video script, real-phone manual test checklist

## Local Build Prerequisites
- JDK 17
- Android SDK `37.2` (`compileSdk`), `36` (`targetSdk`), `build-tools;37.0.0`, `platform-tools`
- Configure `local.properties` with `sdk.dir=...`

```powershell
.\gradlew.bat :core:model:test :core:privacy:test :core:rules:test :core:data:testDebugUnitTest :feature:automation:testDebugUnitTest :feature:activation:testDebugUnitTest :feature:ai:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug :app:bundleRelease --no-daemon
```

## Setup Guides (Free Plans Only)

### 1. Firebase (Auth, Firestore, Crashlytics — Spark Free Plan)
1. Create a Firebase project (stay on Spark — no credit card required).
2. Add Android app with package name **`com.rexx.agent`**, add your debug + release SHA-1/SHA-256 fingerprints.
3. Enable **Authentication → Google** and **Email/Password**. Copy the **Web client ID**.
4. Enable **Cloud Firestore** and **Crashlytics**.
5. Place `google-services.json` into `app/google-services.json` (Gradle automatically activates the Google Services & Crashlytics plugins).
6. Add `REXX_GOOGLE_WEB_CLIENT_ID=your-web-client-id.apps.googleusercontent.com` to `gradle.properties` (or `~/.gradle/gradle.properties`).
7. Deploy security rules:
   ```powershell
   firebase deploy --only firestore:rules --config firebase/firebase.json
   ```
8. Test rules locally with the Firebase Emulator:
   ```powershell
   firebase emulators:exec --only firestore "node firebase/tests/firestore.rules.test.mjs"
   ```

### 2. Cloudflare Workers Free Tier + Gemini API Key
1. Create a free API key in **Google AI Studio** (no card required; note free-tier data policy disclosed inside REXX).
2. Configure `worker/wrangler.toml`: set `FIREBASE_PROJECT_ID` to your Firebase project ID (`GEMINI_MODEL` defaults to `"gemini-3.5-flash-lite"`).
3. Install, secret-bind, and deploy:
   ```powershell
   cd worker
   npm install
   npm run typecheck
   npx wrangler secret put GEMINI_API_KEY
   npx wrangler deploy
   ```
4. Add `REXX_WORKER_BASE_URL=https://rexx-gemini-proxy.<your-subdomain>.workers.dev` to `gradle.properties` and rebuild.

### 3. Release Signing Keystore (`.aab` for Google Play)
1. Generate an upload keystore (keep it private — **never commit it**):
   ```powershell
   keytool -genkey -v -keystore release-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias rexx-upload
   ```
2. Create `keystore.properties` in the project root (already gitignored):
   ```properties
   storeFile=release-keystore.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=rexx-upload
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. Build signed release App Bundle:
   ```powershell
   .\gradlew.bat :app:bundleRelease --no-daemon
   ```

### 4. Host Compliance Pages
Host `compliance/privacy-policy.html` and `compliance/delete-account.html` on **Cloudflare Pages** or **GitHub Pages** (free), replace `[replace with support email]`, and paste both URLs into Play Console.

## Honest Remaining Limitations
- **Wake word model weights:** `PendingLicenseSherpaOnnxEngine` ships with `isModelAvailable = false` until commercially cleared `"Hey Rex"` ONNX weights are provided, checked for **16 KB page alignment** (`readelf -l`), and wired in `ActivationModule`.
- **Cloud accounts / keys not provisioned in this workspace:** `app/google-services.json`, `REXX_GOOGLE_WEB_CLIENT_ID`, `REXX_WORKER_BASE_URL`, `keystore.properties`, and hosted compliance URLs must be supplied with your own accounts.
- **Device & emulator execution pending:** Instrumented Compose tests (`app-debug-androidTest.apk`), Firestore rules emulator test (`firebase/tests/firestore.rules.test.mjs`), Worker `tsc` typecheck, live mic/TTS/CameraX/Accessibility/NotificationListener, battery drain measurement, and Android 8–16 matrix checks require connected devices/emulators and Node/Firebase CLI.
- **Feature flags kept `false` by default for Play compliance:** `wakeWordEnabled`, `directCallEnabled` (defaults to safe `ACTION_DIAL`), `accessibilityScriptsEnabled` (defaults to safe `ACTION_SENDTO`/WhatsApp link), and `broadLauncherQueryEnabled`.
- **Weather coordinates:** Uses a built-in table of major Indian cities + manual city setting; live GPS reverse-geocoding can be added if desired.
- **Minor UI deprecation warnings:** Two Material 3 `Slider` overload deprecation warnings remain in `SettingsScreen.kt` (non-blocking).
