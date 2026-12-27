# Real-Phone Manual Test Checklist (Android 8, 10, 13, 14, 15, 16)

> Automated JVM unit tests cover parsing, redaction, privacy blocks, schema validation, and gating logic. Complete this checklist on real phones / AVDs before submitting to Google Play.

## Test Matrix
- [ ] **Android 8.0 / 8.1 (API 26)** — minSdk baseline, static fallback orb texture, `ACTION_WIFI_SETTINGS` fallback
- [ ] **Android 10 (API 29)** — `Settings.Panel.ACTION_WIFI`, scoped camera storage
- [ ] **Android 13 (API 33)** — `POST_NOTIFICATIONS` runtime prompt, multi-level torch strength
- [ ] **Android 14 (API 34)** — `accessibilityDataSensitive` node block, microphone FGS rules
- [ ] **Android 15 (API 35)** — **`BOOT_COMPLETED` does NOT start mic FGS** (shows tap-to-resume notification), **16 KB page-size emulator check**
- [ ] **Android 16 (API 36)** — targetSdk 36 full edge-to-edge & gesture navigation check

## Core Functional Checks
- [ ] Fresh install → Splash → Onboarding → select each of all 6 languages (`en-IN`, `te-IN`, `hi-IN`, `kn-IN`, `ml-IN`, `ta-IN`) — zero clipped Indic vowel marks at system font scale **1.5x**
- [ ] Auth: Email sign-up, verification email, refresh verified status, forgot password, Credential Manager Google Sign-In, sign-out, account deletion (incl. stale session re-auth prompt)
- [ ] Offline commands work with Airplane Mode ON: `"Open YouTube"`, `"Turn on flashlight"`, `"Set an alarm for 6:30 AM"`, `"Set a timer for 10 minutes"`, `"Rex stop"`
- [ ] Missing speech/TTS pack detection guides cleanly to system voice pack installer
- [ ] Contact matching across Telugu & English scripts (`"అమ్మకు కాల్ చేయి"`, `"రవికి..."`) — multiple matches prompt user chips instead of guessing
- [ ] Camera `"Take a photo"` opens visible CameraX preview and saves to `Pictures/REXX`
- [ ] Weather fetches MET Norway data and displays CC BY 4.0 attribution (and fails politely offline)
- [ ] Denied permissions (`RECORD_AUDIO`, `READ_CONTACTS`, `CAMERA`, `OVERLAY`, `WRITE_SETTINGS`, `ACCESSIBILITY`, `NOTIFICATION_ACCESS`) never crash REXX

## Privacy & Play Compliance Checks
- [ ] `"Open PhonePe"`, `"Open Google Pay"`, `"Open Bitwarden"`, `"Read my OTP"`, `"Unlock phone"`, `"Install app"` are all refused
- [ ] Accessibility prominent disclosure appears BEFORE Settings redirect; declining keeps limited mode working
- [ ] Notification Reader filters out OTP SMS and banking/UPI notifications
- [ ] Verify APK/AAB native `.so` libraries pass 16 KB alignment (`readelf -l lib.so | grep LOAD` → `ALIGN 0x4000` or greater)
- [ ] Inspect Firebase Crashlytics after a test non-fatal: zero command text, emails, or phone numbers appear

## Activation, Battery & Performance Checks
- [ ] Floating button drags smoothly, snaps to edge, opens REXX directly into listening mode on tap
- [ ] Wake word pauses during an active phone/VoIP call and when Voice Recorder holds the mic *(once cleared weights are integrated)*
- [ ] Reboot device → verify no crash & **"Tap to resume Hey Rex"** notification appears
- [ ] Test OEM background killers (Xiaomi/MIUI, OnePlus, Vivo, Oppo, Samsung) with battery set to Unrestricted
- [ ] Measure 2-hour battery drain using `BatteryDrainSnapshot` and confirm 60 fps scrolling / automatic static fallback on a low-end phone
