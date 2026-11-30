# EarnReels Testing & Compatibility Guide

## Automated Checks

```bash
# Run all JVM unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Build R8-minified release APK
./gradlew assembleRelease

# Full verification pipeline
./gradlew clean test lintDebug assembleDebug
```

> **Note on Instrumented Tests (`connectedDebugAndroidTest`):** Requires a connected Android device or running emulator (`adb devices`).

---

## Manual Real-Device Test Script

### 1. Focus Timer & Foreground Service (Phase 5)
- Start a 15m/25m focus session, lock screen for 2+ minutes, verify countdown matches elapsed monotonic time.
- Pause, resume, and cancel: canceled sessions must award `0` minutes.
- Deny `POST_NOTIFICATIONS`, start a session, and verify the app does not crash.
- Swipe app from Recents mid-session, change device clock forward/backward, and verify no duplicate rewards or drift.

### 2. Health Connect (Phase 6)
- Test with Health Connect **not installed**, **installed with permissions denied**, and **permissions granted**.
- Revoke Health Connect permissions in Android Settings while EarnReels is open; return to app and confirm calm fallback (no crash, no prompt spam).
- Verify steps from multiple fitness apps are deduplicated via `AggregateRequest` and short daytime naps do not override main overnight sleep.

### 3. Accessibility Blocker (Phase 7)
- Enable Accessibility Service after viewing the prominent disclosure; verify `BlockerActivity` launches when allowance is `0` on Instagram Reels / YouTube Shorts.
- Verify Android Settings, Phone Dialer, Emergency, and EarnReels itself are **never** blocked.
- Test Strict Mode ON/OFF, split-screen, rotation, and disabling blocking in-app.

### 4. Accessibility, UX & Compatibility Matrix (Phases 10 & 11)
Test across:
- **Android versions:** Android 10 (API 29), 12 (API 31), 13 (API 33), 14 (API 34), 15 (API 35), 16 (API 36).
- **OEM behaviors:** Pixel, Samsung One UI, Xiaomi MIUI/HyperOS, OnePlus OxygenOS (battery optimization, auto-revoke permissions, Android 13+ Restricted Settings for sideloaded APKs).
- **Screen sizes & display:** 360dp compact phone, large phone, foldable, tablet; rotation; 200% font scale; TalkBack navigation; RTL layout; 12h vs 24h clock; timezone travel.
