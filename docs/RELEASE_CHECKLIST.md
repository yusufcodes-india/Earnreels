# EarnReels Google Play Release Checklist

## 1. Signed Release Bundle (`.aab`) & Keystore Handling
- Build signed Android App Bundle:
  ```bash
  ./gradlew bundleRelease
  ```
- **Versioning:** Update `versionCode` (increment by 1 per upload) and `versionName` in `app/build.gradle.kts` (`currently 1 / "1.0"`).
- **Target SDK:** `targetSdk = 36` (meets Google Play's API 36+ requirement). `minSdk = 29`.
- **R8 & Shrinking:** `isMinifyEnabled = true` and `isShrinkResources = true` are enabled for `release` with `app/proguard-rules.pro`.
- **Keystore Security:**
  - Generate an upload keystore outside the repository (e.g. `~/keystores/earnreels-upload.jks`).
  - **NEVER** commit `.jks`, `.keystore`, `keystore.properties`, or signing passwords to Git.
  - Enable **Play App Signing** in Google Play Console.

---

## 2. Play Console Declarations

### Accessibility API (`BIND_ACCESSIBILITY_SERVICE`)
- **Justification:** Used solely to detect when Instagram Reels or YouTube Shorts are actively on screen (and optionally the full app in Strict Mode) to decrement the user's earned allowance and launch `BlockerActivity` when the balance is `0`.
- **Package Scope:** Restricted in `accessibility_service_config.xml` to `com.instagram.android` and `com.google.android.youtube`.
- **Privacy:** Does not read keystrokes, messages, passwords, or personal data; does not block Android Settings, dialer, or uninstall screens.
- **Demo Video Script (required for Play review):**
  1. Show EarnReels Home screen with `0 min` Reels time left.
  2. Open Settings → Accessibility Permission → show the prominent in-app disclosure dialog.
  3. Enable EarnReels Accessibility Service in Android Settings.
  4. Open Instagram Reels → show `BlockerActivity` appearing calmly.
  5. Return to EarnReels, complete/demonstrate earning minutes, and show Reels works until allowance runs out.

### Health Connect (`READ_STEPS`, `READ_SLEEP`)
- **Permissions Requested:** `android.permission.health.READ_STEPS` and `android.permission.health.READ_SLEEP` only (no write permissions).
- **Justification:** Reads daily aggregate steps and last night's sleep duration/bedtime to reward Reels minutes. No sleep stages, heart rate, or calories are read.
- **Rationale UI:** `ACTION_SHOW_PERMISSIONS_RATIONALE` and `VIEW_PERMISSION_USAGE` are declared in `AndroidManifest.xml`.

### Foreground Service (`FOREGROUND_SERVICE_SPECIAL_USE`)
- **Type & Subtype:** `specialUse` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` (`"Tracks uninterrupted Pomodoro focus sessions in the background"`).
- **Why `specialUse` (type evaluation):** `shortService` is capped at 3 minutes (unsuitable for 15–60 minute focus sessions); `health` is restricted to active fitness/workout sensor tracking; `dataSync` is for network transfers. `specialUse` is the appropriate Android 14+ type for a user-initiated Pomodoro timer.
- **Justification:** Keeps the monotonic `SystemClock.elapsedRealtime()` focus countdown accurate while the screen is off or the app is backgrounded, displaying an ongoing notification.

### Data Safety Form Answers (Verified Against Code)
- **Does your app collect or share any of the required user data types?** **No.**
- **Is all data processed on-device?** **Yes** (`android.permission.INTERNET` is absent; `android:allowBackup="false"` with DB/DataStore excluded).
- **Encryption / Deletion:** Data stays in local Room/DataStore and can be wiped anytime via **Settings → Data Management → Reset All Data** or uninstalling the app.

### Content Rating & Target Audience
- **Target Audience:** General / Adults & Teens (not directed at children under 13).
- **Content Rating:** IARC questionnaire — no violence, UGC, ads, or in-app purchases (expect Everyone / PEGI 3).

---

## 3. Privacy Policy Text & Hosting Plan
- Host a static `PRIVACY_POLICY.md` / HTML page (e.g., via GitHub Pages on `https://github.com/yusufcodes-india/Earnreels`) linked in Play Console and matching the in-app **Settings → About → Privacy information** dialog:
  > *EarnReels operates 100% on-device and offline. It declares no internet permission, includes no analytics, ads, or tracking SDKs, and never transmits your focus sessions, Health Connect steps/sleep data, or Commitment Mode pledges off your device.*

---

## 4. Store Listing Assets
- **App Icon:** 512 × 512 px PNG (exported from the Calm Graphite time-mark icon).
- **Feature Graphic:** 1024 × 500 px PNG (Calm Graphite background `#101113` with minimal mark and tagline).
- **Phone Screenshots (minimum 2, recommended 4–6):** Today (Wallet Ring), Focus Timer, Rewards, History, Goals, Settings/About.
- **Honest Store Wording:**
  - State clearly that Reels/Shorts blocking is **best-effort** and depends on third-party app layouts.
  - Make **no medical or health claims** (steps and sleep are used solely for habit rewards).
  - State clearly that **Commitment Mode** is a voluntary in-app reflection step and **does not prevent uninstallation** via Android Settings.

---

## 5. Testing, Rollout & Operations Plan
- **Closed Testing (if using a new personal Play Developer account):** Recruit **12+ testers** opted in continuously for **14 days** before applying for production access.
- **Pre-Launch Report:** Upload `.aab` to Internal/Closed testing first; review Play Console Pre-launch report crashes, ANRs, and accessibility warnings across test devices.
- **Staged Rollout:** Start production rollout at **10% → 25% → 50% → 100%** over 5–7 days.
- **Quality Targets:** User-perceived crash rate **< 1.09%**, ANR rate **< 0.47%**, single-device crash rate **< 8%**.
- **Rollback Plan:** Halt staged rollout immediately in Play Console if crash/ANR thresholds spike, fix on a hotfix branch, increment `versionCode`, and re-upload.
