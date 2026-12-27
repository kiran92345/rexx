# Google Play Data Safety Form Answers — REXX (`com.rexx.agent`)

> Update URLs before submission (`privacy-policy.html` and `delete-account.html` hosted on Cloudflare Pages or GitHub Pages).

| Question | Answer | Notes |
| :--- | :--- | :--- |
| Does your app collect or share required user data types? | **Yes** | Email/name/UID (if signed in), app diagnostics (Crashlytics), redacted command text (only when rules miss & AI fallback runs). |
| Is all user data encrypted in transit? | **Yes** | HTTPS/TLS for Firebase, Cloudflare Workers, Gemini API, and MET Norway. |
| Do you provide a way for users to request data deletion? | **Yes** | Both in-app (`Settings → Privacy centre → Delete account & data`) AND hosted web link (`delete-account.html`). |
| Does your app allow users to create accounts? | **Yes** | Firebase Auth (Google Credential Manager + Email/Password). |

## Data Types Table

| Data Type | Collected? | Shared? | Ephemeral? | Purpose | Required or Optional? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Name** | Yes (if email sign-up) | No | No | Account management | Optional (can continue offline) |
| **Email address** | Yes (if signed in) | No | No | Account management | Optional |
| **User IDs (Firebase UID)** | Yes (if signed in) | No | No | Account management, per-user Firestore sync & rate limiting | Optional |
| **Other user-generated content (redacted command text)** | Yes (only on rule miss) | Yes (Google Gemini API free tier via Worker) | Yes (not stored by REXX) | App functionality (intent classification) | Optional |
| **Audio / voice** | **No** (never stored or uploaded by REXX) | No *(note: Android's SpeechRecognizer provider may process audio on non-offline devices)* | Yes | App functionality | Optional |
| **Contacts** | **No** (queried locally only) | No | Yes | App functionality | Optional |
| **Location (Approximate)** | **No** (used locally only for weather coords) | No | Yes | App functionality | Optional |
| **Crash logs & diagnostics** | Yes (Firebase Crashlytics, PII-stripped) | No | No | App analytics / stability | Automatic (zero command text) |
| **Device notifications (opt-in)** | **No** (read aloud locally only, OTPs/banking filtered) | No | Yes | App functionality | Optional |
