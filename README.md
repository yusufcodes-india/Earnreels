# EarnReels

> **Turn healthy real-world habits into intentional Reels & Shorts time.**

EarnReels is a local-first, privacy-focused native Android app that cultivates an intentional, healthy relationship with short-form video. Instead of relying on brute willpower or punitive blockers, EarnReels provides a limited, capped daily allowance of Instagram Reels and YouTube Shorts time that you earn through positive everyday routines: uninterrupted focus blocks, step goals, workouts, custom study sessions, and a consistent sleep routine.

---

## How It Works

1. **Build Positive Habits**: Complete an uninterrupted focus session, hit your daily step goal, log your daily workout, or maintain your target sleep routine.
2. **Earn Reels Minutes**: Every completed habit rewards you with actual minutes deposited into your **Reels Wallet**.
3. **Enjoy Guilt-Free Video Time**: Open Instagram Reels or YouTube Shorts; your allowance ticks down in real time while you watch.
4. **Calm Restraint**: When your wallet hits zero, a calm, respectful reminder guides you back to EarnReels to recharge your balance.

---

## Design Principles

EarnReels is built on a minimal, calm, premium dark **"Calm Graphite"** design language using Material 3 and Jetpack Compose. It intentionally avoids loud neons, excessive gamification, bright cards, badges, levels, and fake urgency.

- **Background (`#101113`)**: Deep graphite matte black that feels calm on OLED screens without harsh contrast.
- **Card Surface (`#17191C`)**: Subtle charcoal surface to organize habit cards and wallet components.
- **Elevated Surface (`#1E2124`)**: Elevated containers for interactive selectors and input panels.
- **Primary Text (`#EDEDED`)**: Soft off-white typography for crisp, glare-free readability at night.
- **Secondary Text (`#A1A6AB`)**: Muted slate gray for secondary metrics, timestamps, and subtitles.
- **Borders & Dividers (`#26292D`)**: Ultra-subtle flat dividers defining clean card edges.
- **Progress Accent (`#8AB4F8`)**: Calm periwinkle blue for the Reels Wallet ring and active progress bars.
- **Success & Completed (`#7FB89A`)**: Soft sage green indicating achieved goals and earned rewards.
- **Sleep Accent (`#9A8FBF`)**: Soft muted violet dedicated strictly to sleep routine metrics.
- **Blocked State (`#D98B80`)**: Gentle terracotta rose for exhausted allowance and blocked reminders.
- **Typography & Touch**: Strict 8dp grid spacing system, 20–24dp screen margins, 16–20dp card padding, 52–56dp primary buttons, and minimum 48×48dp touch targets following WCAG 2.1 AA accessibility guidelines.

---

## Features

### Reels Wallet (Home Centerpiece)
- The home screen focuses entirely on one question: *"How much Reels time do I have, and how do I earn more?"*
- Features a large, thin circular progress ring displaying remaining Reels/Shorts minutes (e.g. `12 min` and `Reels time left`).
- One primary button: **"Start Focus"**.
- Three compact habit cards: **Focus**, **Steps**, and **Sleep**.
- One **"Today's reward"** card indicating the next achievable action.
- Bottom navigation: **Today**, **Rewards**, and **History**.

### Focus Timer, Stopwatch & Custom Goals
- **Timer & Stopwatch Mode Switch**: Segmented control at the top of the Focus screen (`Timer` | `Stopwatch`), remembering your last-used mode in DataStore. Only one session can run at a time.
  - **Timer**: **Hours (0–6)** and **Minutes (0–59)** sliders (`1–419` minutes), +/- 1-minute stepper buttons, and quick preset chips (**15, 25, 45, or 60 minutes**; default: 25 minutes).
  - **Stopwatch**: Counts up (`00:00:00`) with a live `"Earns +N min so far"` preview, chronometer-style notification with **Stop & finish** and **Discard** actions, and automatic completion at **6h 59m (419 min)**. Stopping under 10 minutes asks whether to finish with `0` reward or discard; discarding always requires confirmation and awards `0` minutes.
- Grounded in `SystemClock.elapsedRealtime()` within an Android Foreground Service and persisted in DataStore so sessions survive process death without drift; if the device reboots mid-session, the session is marked interrupted with `0` reward. Sessions crossing midnight are attributed to the date they started.
- Tracks daily completed focus minutes (including finished stopwatch sessions) and daily focus streaks (only rewarded sessions count toward the focus streak).
- Canceled/discarded sessions earn 0 minutes to prevent reward farming.
- Rewards follow a piecewise-linear scale: `0m` under 10 min, `+2m` (10m), `+3m` (15m), `+5m` (25m), `+8m` (45m), `+10m` (60m), and `+1m` per 6 minutes above 60m, capped at **+20m per session** (and subject to your daily cap).
- **Custom Study & Health Goals**:
  - Add daily goals with custom titles and three category options: **Study**, **Health** (with quick suggestion chips: `Meditate`, `Stretch`, `Walk`, `Workout`), or **Custom…** (1–24 chars, up to 10 saved custom categories persisted in DataStore as suggestion chips). Legacy category values (`LECTURE`, `LESSON`, `ASSIGNMENT`, `REVISION`, `READING`, `PROJECT`, `PRACTICE`) are mapped to **Study** on read without rewriting existing rows.
  - Set target durations using the shared hours/minutes sliders or presets (**25m, 45m, 60m, 90m, 120m**).
  - Launch a focused Timer or Stopwatch session directly attached to any goal via `Focus on this`; elapsed minutes are added to goal progress only when finished (not when discarded).

### Daily Steps (Health Connect)
- Reads daily steps using Health Connect aggregate queries to avoid duplicate counting across multiple fitness trackers.
- Customizable daily step goal (default: 8,000 steps).
- Awards `+10m` Reels allowance once per day when the goal is reached.
- Graceful empty states when Health Connect data is pending or permission is revoked.

### Workout Logging
- Simple one-tap workout logging: Gym, Running, Home workout, Yoga, or Other.
- Can be logged once per day to earn `+15m` Reels allowance.
- Maintains a continuous daily workout streak.

### Sleep Routine (Health Connect) & Manual Fallback
- Queries Health Connect from **18:00 the previous local day to 18:00 today**, merges fragmented segments separated by gaps of 60 minutes or less, excludes `AWAKE` stages when stage data is present, and selects the longest sleep block (ties broken by earliest start time) attributed to the wake-up date.
- Uses each record's `startZoneOffset` / `endZoneOffset` (falling back to system timezone) and circular 24-hour clock arithmetic for bedtime adherence against your configurable tolerance window (10–90 minutes, default 30m).
- Awards `+5m` for falling asleep on time and `+5m` for meeting minimum duration (5h–12h, default 7h), once per wake-up date.
- Displays a compact status line directly inside the **Sleep** card (and when needed on **Steps** and in **Settings**) with at most one primary action (`Allow access`, `Install`, `Update`, or `Log manually`) and a 3-dot overflow menu for secondary options (`Open Health Connect settings`, `Log manually`). Once sleep is synced or rewarded for the day, it collapses to the one-line status and hides `Log manually`.
- Includes a **Manual sleep entry** fallback (bedtime and wake-time pickers for last night), available once per wake-up date when Health Connect has not already logged sleep, labeled `Manual` in reward history.

### Goals & Limits (`Settings → Goals & Limits`)
- Dedicated sub-screen with preset chips plus **Custom** inputs, inline validation, and live reward previews:
  - **Daily Step Goal**: `3,000–30,000` steps (500-step increments; default `8,000`). Raising takes effect immediately; lowering takes effect tomorrow.
  - **Target Bedtime**: any time of day via Material 3 `TimePicker` (default `11:00 PM`). Any change takes effect tomorrow.
  - **Bedtime Tolerance**: `10–90` minutes (5-minute increments; default `30m`). Lowering takes effect immediately; raising takes effect tomorrow.
  - **Minimum Sleep Duration**: `5h–12h` (15-minute increments; default `7h`). Raising takes effect immediately; lowering takes effect tomorrow.
  - **Daily Allowance Cap**: `10–120` minutes (5-minute increments; default `30m`). Lowering takes effect immediately (without removing minutes already earned today); raising takes effect tomorrow.
- **Easier goals start tomorrow**: Making any goal stricter applies immediately, while making a goal easier (or changing target bedtime) is saved as a pending change that promotes automatically at midnight (except during first-time setup on a fresh install, which applies immediately). Pending changes display `Today: X / From tomorrow: Y` with a **Cancel** option.

### Commitment Mode & About Screen
- **About Screen (`Settings → About`)**: Displays the EarnReels icon, runtime version name/code, developer attribution (Yusuf Tarwala), public links to the GitHub profile and source repository (`https://github.com/yusufcodes-india/Earnreels`) opened in your external browser, privacy information, and an optional secondary **Uninstall EarnReels** action.
- **Pledge-Based Commitment Mode (`Settings → Commitment mode`)**:
  - **What it does**: Adds a voluntary in-app reflection step when disabling Commitment Mode inside EarnReels (or when using the optional in-app uninstall entry). You write a short personal pledge when enabling it and re-type that pledge (case-insensitive, whitespace-normalized) to turn it off.
  - **What it does NOT enforce**: Commitment Mode is **not** system uninstall protection or a security lock. EarnReels does not intercept Android Settings, block system uninstall dialogs, use Accessibility to prevent uninstallation, or require device administrator privileges. You can always uninstall EarnReels normally through **Android Settings → Apps → EarnReels**.
  - **Accessible Recovery**: If you cannot complete the pledge entry, an accessible recovery option lets you turn Commitment Mode off directly without getting trapped.
  - **Privacy**: Your pledge is treated as personal text, stored strictly on-device in Jetpack DataStore, and is never logged or transmitted anywhere.

---

## Best-Effort Reels and Shorts Blocking

### Blocking Modes: Precise vs. Lite
EarnReels supports two mutually exclusive blocking backends sharing the same wallet, cooldown (`2,000 ms`), and midnight reset rules:

1. **Precise Mode (Accessibility — `ReelsBlockerService`)**:
   - Restricted to `com.instagram.android` and `com.google.android.youtube` (`typeWindowStateChanged | typeWindowContentChanged`, `flagDefault`, no `flagRetrieveInteractiveWindows`, no `isAccessibilityTool`).
   - Inspects view hierarchies for Reels/Shorts identifiers (or blocks the whole app when **Strict Mode** is enabled), decrements allowance minute-by-minute, and launches `BlockerActivity` at `0` minutes.
2. **Lite Mode (No Accessibility — `LiteBlockerService`)**:
   - Uses `UsageStatsManager.queryEvents` (`PACKAGE_USAGE_STATS`) and `SYSTEM_ALERT_WINDOW` to monitor only user-selected metered apps (**Instagram** and/or **YouTube**) every 3 seconds while the screen is on (stops immediately when the screen turns off).
   - **Counts the whole app** (not just Reels or Shorts) and never blocks or overlays payment/banking apps or any non-selected app.
   - Only inspects the foreground package name; nothing is stored beyond minutes consumed.

### Google Pay & Banking App Note
Banking and UPI apps (such as Google Pay) check whether any non-system `AccessibilityService` is enabled on Android and may display security warnings or refuse to run while Precise mode's Accessibility service is active. To avoid warnings:
- Switch **Settings → Blocking mode** to **Lite** (no Accessibility service required), **or**
- Use **Pause for payments** on the Today screen (5, 15, or 30 minutes, or until resumed) or the **EarnReels blocking** Quick Settings tile.

### Payment-Safe Quick Toggle (Personal / Sideload Builds)
For debug/sideloaded builds (`app/src/debug/AndroidManifest.xml` declares `WRITE_SECURE_SETTINGS`; release builds omit it), you can grant permission once via ADB so EarnReels and its **EarnReels blocking** Quick Settings tile can toggle `ReelsBlockerService` directly (preserving all other enabled accessibility services):
```bash
adb shell pm grant com.earnreels.app android.permission.WRITE_SECURE_SETTINGS
```

### Strict Mode
In Precise mode, enabling **Strict Mode** blocks the entire Instagram or YouTube app whenever your allowance is 0 minutes. Lite mode always enforces whole-app metering for the selected apps.

### Known Limitations
- **Best-Effort Detection**: Instagram and YouTube frequently update their layouts, obfuscated class names, and view hierarchies without notice. Screen-level detection is inherently best-effort.
- **Accessibility Reliance**: Android power management or task killers may occasionally pause background accessibility event delivery.
- **Browser Playback**: EarnReels monitors the official native Instagram and YouTube applications; web browser playback (e.g. via Chrome) is not intercepted.

---

## Reward System

The reward system operates on a single currency: **Reels minutes**. Unused minutes reset every night at midnight to promote daily consistency.

| Habit | Requirement | Reward |
|---|---|---|
| **Focus (< 10m)** | Under 10 minutes | `+0 min` |
| **Focus (10–14m)** | 10 minutes uninterrupted | `+2 min` |
| **Focus (15m)** | 15 minutes uninterrupted | `+3 min` |
| **Focus (25m)** | 25 minutes uninterrupted | `+5 min` |
| **Focus (45m)** | 45 minutes uninterrupted | `+8 min` |
| **Focus (60m)** | 60 minutes uninterrupted | `+10 min` |
| **Focus (> 60m)** | +1 min per 6m above 60m | Up to `+20 min` max/session |
| **Daily Steps** | Reach custom step goal (default: 8,000) | `+10 min` |
| **Workout** | Complete and log 1 workout per day | `+15 min` |
| **Sleep Bedtime** | Sleep within tolerance of target bedtime (default: 30m) | `+5 min` |
| **Sleep Duration** | Meet minimum duration (default: 7h) | `+5 min` |
| **3-Day Streak** | Combined habit streak for 3 consecutive days | `+10 min bonus` |
| **7-Day Streak** | Combined habit streak for 7 consecutive days | `+20 min bonus` |

### Reliability & Integrity Guardrails
- **Duplicate Prevention**: Steps, workouts, and sleep checks record calendar date timestamps and cannot be claimed multiple times in the same day.
- **Anti-Farming**: Canceled focus sessions yield 0 minutes. Rewards are granted exclusively upon legitimate timer completion.
- **Midnight Reset**: Unused minutes expire at 00:00 local time via an idempotent WorkManager periodic job.
- **Daily Cap**: Enforces a customizable upper cap (default: 30 minutes) to eliminate binge hoarding.
- **Streak Normalization**: Streaks verify calendar day continuity; missed days dynamically reset active streak counters to 0.

---

## Privacy

EarnReels is built strictly on local-first and privacy-respecting foundations:

- **Zero Network Traffic**: The app declares **no internet permission** (`android.permission.INTERNET` is omitted from `AndroidManifest.xml`).
- **No Cloud, No Accounts**: No account creation, login, cloud sync, or external databases.
- **Zero Telemetry**: No third-party SDKs, tracking IDs, advertising trackers, or analytics libraries.
- **Privacy Disclosures**: Prominent in-app disclosures precede all system permission requests for Accessibility and Health Connect.
- **No Screen Recording or Keystroke Logging**: The Accessibility Service never inspects text input, passwords, messages, contacts, photos, or general app navigation.

---

## Permissions Explained

| Permission | Type | Reason |
|---|---|---|
| `health.READ_STEPS` | Health Connect | Reads daily aggregate step count. |
| `health.READ_SLEEP` | Health Connect | Reads previous night's sleep duration and bedtime. |
| `FOREGROUND_SERVICE` | Normal | Maintains focus timer execution while the device screen is off. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Special Use | Declares dedicated foreground timer functionality per Android 14+ requirements. |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Displays live focus timer countdown in the notification shade. |
| `BIND_ACCESSIBILITY_SERVICE` | System | Detects Instagram Reels and YouTube Shorts surfaces on screen (Precise mode). |
| `PACKAGE_USAGE_STATS` | Special Access | Reads foreground package name in Lite mode while screen is on (no content inspection). |
| `SYSTEM_ALERT_WINDOW` | Special Access | Displays `BlockerActivity` from background in Lite mode when allowance is 0. |
| `WRITE_SECURE_SETTINGS` | Debug/Sideload only | Optional ADB-granted permission (`src/debug/AndroidManifest.xml`) for Quick Settings tile & payment pause toggle. |
| `RECEIVE_BOOT_COMPLETED` | Normal | Re-schedules midnight reset worker and Lite mode after device reboot. |

---

## Testing

The codebase includes an extensive suite of unit tests validating core business rules:

- **Duplicate Reward Prevention**: Verifies single daily award constraints for steps, workouts, and sleep.
- **Streak Calculation & Missed Days**: Verifies consecutive increments, same-day no-ops, 1-day gaps, and dynamic active streak normalization.
- **Daily Allowance Reset**: Verifies midnight allowance expiration, 0-minute resets, and fresh daily transactions.
- **Focus Timer Integrity**: Verifies canceled focus sessions award zero minutes and prevent reward farming.
- **Commitment Mode**: Verifies pledge persistence across process recreation, whitespace/case normalization, empty-pledge rejection, cancellation, accessible recovery, and isolation from blocking settings.

To execute the test suite:
```bash
./gradlew test
```

---

## Build & Installation

### Prerequisites
- macOS, Linux, or Windows
- JDK 21 (configured as `JAVA_HOME`)
- Android SDK 36 (Minimum SDK: 29)

### Build Commands
```bash
# Run unit tests
./gradlew test

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug
```

The output APK is generated at:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Installation via ADB
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Direct APK Distribution Website (Vercel)

The static APK download and installation guide lives in `web/` (`index.html`, `privacy.html`, `styles.css`, `app.js`, `site.config.json`, `vercel.json`, and locally bundled Inter fonts under `web/fonts/`). No analytics, cookies, trackers, or external CDNs are used, and no `.apk` binary is committed to Git or bundled into the Vercel deployment.

### Deploying to Vercel

1. Import `yusufcodes-india/Earnreels` in the Vercel dashboard.
2. Under **Project Settings → General → Root Directory**, set the Root Directory to **`web`**.
3. Set **Framework Preset** to **Other** (no build command or extra output directory is needed; `web/` serves directly with security headers from `web/vercel.json`).
4. Deploy. Once your production URL is live, confirm `AppMetadata.PRIVACY_POLICY_URL` in [AppMetadata.kt](app/src/main/kotlin/com/earnreels/app/config/AppMetadata.kt) matches your `https://<your-vercel-domain>/privacy.html` URL.

### Verify Web Assets & Security Locally

```bash
node scripts/verify-web.mjs
```

---

## Release Workflow & Keystore Handling

### Keystore Setup & Backup

Generate a release keystore **outside the repository** (for example `~/keystores/earnreels-release.jks`):

```bash
keytool -genkeypair -v \
  -keystore ~/keystores/earnreels-release.jks \
  -alias earnreels-release \
  -keyalg RSA -keysize 2048 -validity 10000
```

> **Important — Back Up Your Keystore Safely:** Android requires every future APK update to be signed with the **exact same release certificate**. Back up your `.jks`/`.keystore` file and passwords in an encrypted password manager or offline backup. If you lose your release keystore, existing users will not be able to install updates over their current app without uninstalling first.

`.gitignore` blocks `*.jks`, `*.keystore`, `keystore.properties`, and `release-out/` so signing keys are never committed. Provide signing credentials via either:
- Environment variables: `EARNREELS_KEYSTORE_PATH`, `EARNREELS_KEYSTORE_PASSWORD`, `EARNREELS_KEY_ALIAS`, `EARNREELS_KEY_PASSWORD`
- Or a local gitignored `keystore.properties` file at the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).

### Publishing a Signed APK Release

Run the release script (requires `apksigner`, `keytool`, and either authenticated `gh` CLI or `GH_TOKEN`/`GITHUB_TOKEN`):

```bash
./scripts/release-apk.sh
```

The script executes strictly in order and aborts without touching `web/site.config.json` if any check fails:
1. Validates signing secrets (without printing them) and verifies `.gitignore`.
2. Rejects any `CN=Android Debug` certificate.
3. Runs unit tests, lint, and builds the signed release APK (`assembleRelease`).
4. Verifies the APK signature and certificate digest with `apksigner`.
5. Computes the APK SHA-256 checksum and file size.
6. Creates the GitHub Release and uploads `EarnReels-v<version>.apk`.
7. Downloads the uploaded asset URL, checks HTTP `200`, and verifies the downloaded SHA-256 matches.
8. Updates `web/site.config.json` (preserving the prior release in `previousRelease` for rollback).

### How to Update the App Version

1. Increment `versionCode` (by 1) and update `versionName` in `app/build.gradle.kts`.
2. Update `"version"` and `"versionCode"` in `web/site.config.json` to match `app/build.gradle.kts` (enforced by `scripts/verify-web.mjs` and CI).
3. Run `./scripts/release-apk.sh` to build, verify, upload the GitHub Release asset, and populate `web/site.config.json`.
4. Run `node scripts/verify-web.mjs`, commit `app/build.gradle.kts` and `web/site.config.json`, and push to trigger Vercel deployment.
