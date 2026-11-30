# EarnReels QA & Release-Readiness Report

**Branch:** `chore/qa-hardening`  
**Audit Date:** 2026-11-30  
**Scope:** Full quality-hardening, reliability, security, privacy, and Play Store release-readiness audit.

---

## 1. Summary Table

| Phase / Area | Result | Evidence |
|---|---|---|
| Phase 0: Baseline (`./gradlew clean test lintDebug assembleDebug`) | PASS | Baseline recorded: 10 suites / 42 unit tests, 0 lint errors / 38 warnings, debug APK built. |
| Phase 1: Static Analysis & Release Build (R8) | PASS | `compileSdk = 36`, `targetSdk = 36` (meets Play API 36+ requirement), `minSdk = 29`. `lintDebug` 0 errors, 21 warnings; `assembleRelease` with R8 + resource shrinking succeeded; 0 secrets found in source or Git history. |
| Phase 2: Core Logic Unit Tests | PASS | 15 suites / 61 unit tests passed (0 failed, 0 skipped). Added `CoreLogicAuditTest`, `FocusTimerControllerTest`, `BlockerGuardTest`, and `HealthConnectAuditTest` (including fragmented sleep merging). |
| Phase 3: Database & Data Integrity | PASS (JVM) / NOT RUN (AndroidTest) | Enabled Room `exportSchema = true` (`2.json`), added `MIGRATION_1_2` (`study_goals`), added DataStore `ReplaceFileCorruptionHandler`, moved `db.clearAllTables()` to `Dispatchers.IO`, added `DataIntegrityTest`, and added `EarnReelsDatabaseMigrationTest` (`androidTest` compiled; execution **NOT RUN** — no device/emulator; run `./gradlew connectedDebugAndroidTest`). |
| Phase 4: Instrumented & UI Tests | NOT RUN | No physical device or emulator attached (`adb devices` empty). Manual checklist provided below and in `docs/TESTING.md`. |
| Phase 5: Focus Timer & Foreground Service | PASS (Unit + Audit) / NOT RUN (Device) | Verified `specialUse` FGS + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` (`"Tracks uninterrupted Pomodoro focus sessions in the background"`); evaluated `shortService` (3m cap), `health`, `dataSync` — `specialUse` is required. Fixed completion-before-stop race & pause/resume guards in `FocusTimerService` via `FocusTimerController`, proved by `FocusTimerControllerTest`. |
| Phase 6: Health Connect | PASS (Unit + Audit) / NOT RUN (Device) | Confirmed only `READ_STEPS` and `READ_SLEEP` requested; `aggregate()` prevents double-counting. Fixed crash risk in `hasAllPermissions()`, added 60-min gap merging for fragmented sleep before selecting longest overnight session via `SleepSessionSelector`, proved by `HealthConnectAuditTest`. |
| Phase 7: Accessibility Blocker | PASS (Unit + Audit) / NOT RUN (Device) | Confirmed `accessibility_service_config.xml` restricts events to Instagram/YouTube only; no screen text/keystrokes stored or logged. Removed unused `SYSTEM_ALERT_WINDOW` permission; added `BlockerGuard` (thread-safe monotonic cooldown & `MAX_NODE_DEPTH = 25`), `recycleNodeCompat`, and scrollable `BlockerActivity`, proved by `BlockerGuardTest`. |
| Phase 8: Performance, Battery & Stability | PASS (Static) / NOT RUN (Device) | Added debug-only `StrictMode` in `EarnReelsApplication`, debug-only `LeakCanary` (`2.14`), and `CoroutineExceptionHandler` on services. Runtime profiling/LeakCanary NOT RUN (no device). |
| Phase 9: Security & Privacy | PASS | Confirmed no `INTERNET` permission, no analytics/tracking SDKs, no secrets; set `android:allowBackup="false"` with explicit `backup_rules.xml` & `data_extraction_rules.xml` excluding Room DB and DataStore; enforced HTTPS-only in `ExternalIntentHelper`; verified exported components & immutable `PendingIntent`s. |
| Phase 10: Accessibility & UX Quality | PASS (Audit) / NOT RUN (TalkBack) | Fixed missing `contentDescription` on `GoalListScreen` back button, added `verticalScroll` to `BlockerActivity`, verified 48dp touch targets & prominent disclosures. TalkBack & 200% font-scaling device pass NOT RUN (no device). |
| Phase 11: Compatibility Matrix | NOT RUN (Documented) | Matrix documented in `docs/TESTING.md` (Android 10–16, Pixel/Samsung/Xiaomi/OnePlus OEM behaviors, tablets/foldables, RTL, 12h/24h, timezone travel). |
| Phase 12: Play Release Readiness | PASS | Created `docs/RELEASE_CHECKLIST.md` with Play Console declarations, Accessibility demo script, Data Safety answers, Privacy Policy plan, staged rollout, and honest store wording. |
| Phase 13: Regression Safety & CI | PASS | Added `.github/workflows/ci.yml`, `.github/pull_request_template.md`, and `docs/TESTING.md`. |

---

## 2. Bugs Found & Fixes

| Severity | Area & Bug | Fix | Proof / Test |
|---|---|---|---|
| **Critical** | `FocusTimerService` called `stopSelf()` immediately after launching `onSessionFinished()` on `serviceScope`, causing `onDestroy()` to cancel `serviceScope` before the Room reward write completed. | Extracted `FocusTimerController` and made `completeSessionSafely()` await `withContext(Dispatchers.IO)` before `stopForeground` / `stopSelf()`. | `FocusTimerControllerTest` |
| **High** | `FocusTimerService.resumeCountdown()` duplicated the timer loop and lacked state guards (`IDLE`/`COMPLETED`), risking duplicate concurrent loops. | Extracted `runCountdownLoop()`, added state guards in `FocusTimerController` (`pause`/`resume`), and reset stale `_statusFlow` in `onDestroy()`. | `FocusTimerControllerTest` |
| **High** | `ReelsBlockerService` accessed `lastBlockTriggerTime` (wall-clock `currentTimeMillis`) and `isCurrentlyOnReelsOrShorts` across threads without synchronization, and `findTextOrDescription` had unbounded recursion. | Extracted `BlockerGuard` with monotonic `SystemClock.elapsedRealtime()` cooldown, `MAX_NODE_DEPTH = 25`, `recycleNodeCompat` in `finally`, and `CoroutineExceptionHandler`. | `BlockerGuardTest` |
| **High** | `AndroidManifest.xml` declared unused `SYSTEM_ALERT_WINDOW` permission (Play Console rejection risk) and `android:allowBackup="true"` without excluding DB/DataStore. | Removed `SYSTEM_ALERT_WINDOW` from manifest and `README.md`; set `android:allowBackup="false"` and excluded `database` and `datastore/` in `backup_rules.xml` and `data_extraction_rules.xml`. | `AndroidManifest.xml` + `lintDebug` |
| **High** | `HealthConnectManager.hasAllPermissions()` could throw uncaught exceptions during provider updates/restrictions, and `readLastNightSleepSession()` picked latest `endTime` (allowing a daytime nap to override main overnight sleep). | Extracted `SleepSessionSelector`: wrapped `checkPermissionsSafely` in `try/catch` returning `false`; merged fragmented sessions separated by `<= 60` min before selecting the longest overnight session. | `HealthConnectAuditTest` |
| **High** | `EarnReelsDatabase` had `exportSchema = false` and used deprecated `fallbackToDestructiveMigration()` with no `Migration(1, 2)` for `study_goals`. | Enabled `exportSchema = true` (exported `2.json`), added explicit `MIGRATION_1_2`, and added `EarnReelsDatabaseMigrationTest`. | `kaptDebugKotlin` (`2.json`) + `EarnReelsDatabaseMigrationTest` (`androidTest` compiled; execution NOT RUN) |
| **Medium** | `RewardsRepository.deductMinutes` increased allowance if given negative input; `CalculateRewardUseCase.applyCap` could return negative values; `StepsRepository` rewarded `goal <= 0`; `CalculateStreakUseCase` broke streaks on backward clock/westward timezone travel; `SleepRepository` checked bedtime on reversed timestamps. | Added `.coerceAtLeast(0)` guards, `safeGoal > 0` check, `today.isBefore(lastDate)` preservation, and `end <= start` early return. | `CoreLogicAuditTest` (4 tests failed before fix, all pass after) |
| **Medium** | `SettingsViewModel.resetAllData()` called `db.clearAllTables()` on `Dispatchers.Main`. | Wrapped `db.clearAllTables()` in `withContext(Dispatchers.IO)`. | `SettingsViewModel.kt` |
| **Medium** | `ExternalIntentHelper.openExternalUrl` did not enforce `https://` scheme; `BlockerActivity` lacked `verticalScroll` for small screens/200% font scale; `GoalListScreen` back icon lacked `contentDescription`. | Enforced `isSafeExternalUrl` (`https://`), added `verticalScroll` + `safeDrawingPadding()` to `BlockerActivity`, added `contentDescription = "Back"` to `GoalListScreen`. | `CommitmentModeTest` + `lintDebug` |

---

## 3. Remaining Known Limitations

1. **No physical device or emulator attached during this audit:** All instrumented tests (`androidTest`), TalkBack checks, OEM battery-optimization behavior, Health Connect live sync, and Accessibility blocking on real Instagram/YouTube builds are **NOT RUN** here and must be verified on a physical Android phone before Play release.
2. **Best-effort Reels/Shorts detection:** Instagram and YouTube can change view IDs and content descriptions in app updates without notice. Strict Mode remains the reliable fallback.
3. **Commitment Mode scope:** Voluntary in-app reflection only; does not prevent uninstallation via Android Settings.
4. **Release signing:** Release APK/AAB builds with R8 enabled, but you must configure your own upload keystore outside Git for Play Console upload.

---

## 4. Manual Test Checklist (Real Phone)

See [TESTING.md](TESTING.md) for the full step-by-step device script covering Focus Timer, Health Connect, Accessibility Blocker, TalkBack, 200% font scale, rotation, and OEM compatibility.

---

## 5. Go / No-Go Release Recommendation

**CONDITIONAL GO (Pending Real-Device Verification & Play Assets):**
- **Code, architecture, privacy, R8 release build, lint, and JVM unit tests:** **GO** — 0 lint errors, R8 release build succeeds, all JVM unit tests pass, zero network/tracking permissions, and all critical/high static & concurrency defects found in the audit are fixed.
- **Before Play Store submission:** Complete the manual real-device checklist in [TESTING.md](TESTING.md) on at least one physical Android device (Android 13–16), run `./gradlew connectedDebugAndroidTest`, generate your upload keystore outside the repo, and complete the Play Console declarations in [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).

---

## 6. Final Verification Results

- **Command:** `./gradlew clean test lintDebug assembleDebug assembleRelease` → **BUILD SUCCESSFUL** (exit code `0`)
- **Unit Tests:** **15 suites, 61 tests**, 0 skipped, 0 failures, 0 errors.
- **Android Lint (`lintDebug`):** **0 errors, 21 warnings** (down from 38 at baseline; remaining warnings are dependency/AGP version and targetSdk preview notices).
- **Debug Build (`assembleDebug`):** **PASS**.
- **Release Build (`assembleRelease` with R8 & resource shrinking):** **PASS**.
- **Instrumented / Device Tests (`connectedDebugAndroidTest`):** **NOT RUN** (no device or emulator attached via `adb devices`; `EarnReelsDatabaseMigrationTest` compiled via `compileDebugAndroidTestKotlin`).

