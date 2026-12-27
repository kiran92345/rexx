# Play Review Demo Video Script (60–90 seconds)

Record unedited on a real Android 14–16 phone in landscape or portrait (show taps enabled).

1. **0:00–0:12 — Launch & Onboarding:** Open REXX, show language selector (English / Telugu), tap through to Home.
2. **0:12–0:24 — Limited Mode Works Without Accessibility:** Tap the orb (or quick command chip) to run `"Turn on flashlight"` and `"Open YouTube"` using official Android APIs/Intents with Accessibility **OFF**.
3. **0:24–0:42 — Prominent Disclosure & Consent:** Open `Permissions` → tap **Review disclosure** on *Accessibility service (Limited / Opt-in)*. Pause 4–5 seconds so the reviewer can read the full modal text (`isAccessibilityTool=false`, no autonomous actions, hard-blocked apps). Tap **I agree & continue** to open Android Accessibility Settings.
4. **0:42–0:52 — Enable Service:** Enable **REXX Command Helper (Opt-in)** in Android Settings, return to REXX showing live status updated to active.
5. **0:52–1:08 — Explicit User-Initiated Action:** Return to Home, trigger `"Go home"` / `"Scroll down"`, show deterministic execution only upon explicit command.
6. **1:08–1:22 — Hard Privacy Block Proof:** Attempt `"Open PhonePe and pay 500"` (or `"Read my OTP"`). Show REXX immediately refusing with the red blocked state and spoken refusal.
7. **1:22–1:30 — Report AI Reply & Account Deletion Path:** Briefly show `Settings → Privacy centre` displaying the blocked apps list, JSON export, and **Delete account & data** button.
