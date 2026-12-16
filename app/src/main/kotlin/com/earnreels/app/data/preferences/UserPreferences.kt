package com.earnreels.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.BlockingMode
import com.earnreels.app.domain.model.FocusMode
import com.earnreels.app.domain.model.PendingBedtime
import com.earnreels.app.domain.model.PendingChange
import com.earnreels.app.domain.model.SessionMode
import com.earnreels.app.features.commitment.PledgeValidator
import com.earnreels.app.features.focus.ActiveFocusSessionState
import com.earnreels.app.features.goals.GoalCategoryValidator
import com.earnreels.app.features.settings.GoalLooseningGuard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.LocalDate

data class GoalReminderConfig(
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true
)

data class GoogleTasksSyncState(
    val clientId: String = "",
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val tokenExpiryMs: Long = 0L,
    val accountEmail: String? = null,
    val lastSyncMs: Long? = null,
    val lastError: String? = null,
    val pendingCodeVerifier: String? = null
) {
    val isConnected: Boolean
        get() = !refreshToken.isNullOrBlank() || !accessToken.isNullOrBlank()
}

data class CommitmentState(
    val enabled: Boolean = false,
    val pledge: String = ""
)

enum class SleepSyncState {
    NEVER_SYNCED,
    SYNCED,
    NO_DATA,
    PERMISSION_MISSING,
    NOT_INSTALLED,
    NEEDS_UPDATE,
    NOT_SUPPORTED,
    ERROR
}

data class SleepSyncMetadata(
    val state: SleepSyncState = SleepSyncState.NEVER_SYNCED,
    val lastSyncedAtMillis: Long? = null
)

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "earnreels_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class UserPreferences private constructor(
    private val dataStore: DataStore<Preferences>,
    private val todayProvider: TodayProvider = TodayProvider.shared
) {
    constructor(context: Context) : this(context.dataStore, TodayProvider.shared)

    companion object {
        fun forTest(
            dataStore: DataStore<Preferences>,
            todayProvider: TodayProvider = TodayProvider.shared
        ): UserPreferences = UserPreferences(dataStore, todayProvider)
    }

    private object Keys {
        val DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        val TARGET_BEDTIME_HOUR = intPreferencesKey("target_bedtime_hour")
        val TARGET_BEDTIME_MINUTE = intPreferencesKey("target_bedtime_minute")
        val BEDTIME_TOLERANCE_MINUTES = intPreferencesKey("bedtime_tolerance_minutes")
        val MIN_SLEEP_MINUTES = intPreferencesKey("min_sleep_minutes")
        val DAILY_REELS_CAP = intPreferencesKey("daily_reels_cap")
        val BLOCKING_ENABLED = booleanPreferencesKey("blocking_enabled")
        val STRICT_MODE_APP_BLOCKING = booleanPreferencesKey("strict_mode_app_blocking")
        val BLOCKING_MODE = stringPreferencesKey("blocking_mode")
        val LITE_METER_INSTAGRAM = booleanPreferencesKey("lite_meter_instagram")
        val LITE_METER_YOUTUBE = booleanPreferencesKey("lite_meter_youtube")

        // Customizable rewards
        val REWARD_FOCUS_15 = intPreferencesKey("reward_focus_15")
        val REWARD_FOCUS_25 = intPreferencesKey("reward_focus_25")
        val REWARD_FOCUS_45 = intPreferencesKey("reward_focus_45")
        val REWARD_FOCUS_60 = intPreferencesKey("reward_focus_60")
        val REWARD_STEPS = intPreferencesKey("reward_steps")
        val REWARD_WORKOUT = intPreferencesKey("reward_workout")
        val REWARD_BEDTIME = intPreferencesKey("reward_bedtime")
        val REWARD_SLEEP_DURATION = intPreferencesKey("reward_sleep_duration")

        // Commitment Mode
        val COMMITMENT_MODE_ENABLED = booleanPreferencesKey("commitment_mode_enabled")
        val COMMITMENT_PLEDGE = stringPreferencesKey("commitment_pledge")

        // Sleep sync metadata
        val SLEEP_SYNC_STATE = stringPreferencesKey("sleep_sync_state")
        val SLEEP_LAST_SYNC_TIMESTAMP = longPreferencesKey("sleep_last_sync_timestamp")

        // Custom study goal categories
        val CUSTOM_GOAL_CATEGORIES = stringPreferencesKey("custom_goal_categories")

        // Focus mode preference
        val LAST_FOCUS_MODE = stringPreferencesKey("last_focus_mode")

        // Payment pause
        val PAYMENT_PAUSE_UNTIL_MILLIS = longPreferencesKey("payment_pause_until_millis")

        // Active focus session persistence (survives process death, detects reboot)
        val ACTIVE_SESSION_ID = longPreferencesKey("active_focus_session_id")
        val ACTIVE_SESSION_MODE = stringPreferencesKey("active_focus_session_mode")
        val ACTIVE_SESSION_START_DATE = stringPreferencesKey("active_focus_start_date")
        val ACTIVE_SESSION_START_ELAPSED = longPreferencesKey("active_focus_start_elapsed")
        val ACTIVE_SESSION_START_WALL = longPreferencesKey("active_focus_start_wall")
        val ACTIVE_SESSION_DURATION_MIN = intPreferencesKey("active_focus_duration_min")
        val ACTIVE_SESSION_GOAL_ID = longPreferencesKey("active_focus_goal_id")
        val ACTIVE_SESSION_GOAL_TITLE = stringPreferencesKey("active_focus_goal_title")

        // Pending goal-loosening guard keys
        val GOALS_INITIALIZED = booleanPreferencesKey("goals_initialized")
        val PENDING_DAILY_STEP_GOAL = intPreferencesKey("pending_daily_step_goal")
        val PENDING_DAILY_STEP_GOAL_DATE = stringPreferencesKey("pending_daily_step_goal_date")
        val PENDING_TARGET_BEDTIME_HOUR = intPreferencesKey("pending_target_bedtime_hour")
        val PENDING_TARGET_BEDTIME_MINUTE = intPreferencesKey("pending_target_bedtime_minute")
        val PENDING_TARGET_BEDTIME_DATE = stringPreferencesKey("pending_target_bedtime_date")
        val PENDING_BEDTIME_TOLERANCE_MINUTES = intPreferencesKey("pending_bedtime_tolerance_minutes")
        val PENDING_BEDTIME_TOLERANCE_DATE = stringPreferencesKey("pending_bedtime_tolerance_date")
        val PENDING_MIN_SLEEP_MINUTES = intPreferencesKey("pending_min_sleep_minutes")
        val PENDING_MIN_SLEEP_DATE = stringPreferencesKey("pending_min_sleep_date")
        val PENDING_DAILY_REELS_CAP = intPreferencesKey("pending_daily_reels_cap")
        val PENDING_DAILY_REELS_CAP_DATE = stringPreferencesKey("pending_daily_reels_cap_date")

        // Goal reminders & Google Tasks two-way sync
        val GOAL_REMINDERS_JSON = stringPreferencesKey("goal_reminders_json")
        val GOAL_TO_GOOGLE_TASK_JSON = stringPreferencesKey("goal_to_google_task_json")
        val GOOGLE_TASKS_CLIENT_ID = stringPreferencesKey("google_tasks_client_id")
        val GOOGLE_TASKS_ACCESS_TOKEN = stringPreferencesKey("google_tasks_access_token")
        val GOOGLE_TASKS_REFRESH_TOKEN = stringPreferencesKey("google_tasks_refresh_token")
        val GOOGLE_TASKS_TOKEN_EXPIRY_MS = longPreferencesKey("google_tasks_token_expiry_ms")
        val GOOGLE_TASKS_ACCOUNT_EMAIL = stringPreferencesKey("google_tasks_account_email")
        val GOOGLE_TASKS_LAST_SYNC_MS = longPreferencesKey("google_tasks_last_sync_ms")
        val GOOGLE_TASKS_LAST_ERROR = stringPreferencesKey("google_tasks_last_error")
        val GOOGLE_TASKS_CODE_VERIFIER = stringPreferencesKey("google_tasks_code_verifier")
    }

    val appSettingsFlow: Flow<AppSettings> = combine(
        dataStore.data,
        todayProvider.todayDate
    ) { prefs, today ->
        mapPrefsToSettings(prefs, today)
    }

    private fun mapPrefsToSettings(prefs: Preferences, today: LocalDate): AppSettings {
        val rawStepGoal = prefs[Keys.DAILY_STEP_GOAL] ?: 8000
        val rawBedHour = prefs[Keys.TARGET_BEDTIME_HOUR] ?: 23
        val rawBedMinute = prefs[Keys.TARGET_BEDTIME_MINUTE] ?: 0
        val rawTolerance = prefs[Keys.BEDTIME_TOLERANCE_MINUTES] ?: AppSettings.DEFAULT_BEDTIME_TOLERANCE_MINUTES
        val rawSleep = prefs[Keys.MIN_SLEEP_MINUTES] ?: 420
        val rawCap = prefs[Keys.DAILY_REELS_CAP] ?: AppSettings.DEFAULT_DAILY_CAP

        val rawPendingSteps = readPendingInt(prefs, Keys.PENDING_DAILY_STEP_GOAL, Keys.PENDING_DAILY_STEP_GOAL_DATE)
        val rawPendingBedtime = readPendingBedtime(prefs)
        val rawPendingTolerance = readPendingInt(prefs, Keys.PENDING_BEDTIME_TOLERANCE_MINUTES, Keys.PENDING_BEDTIME_TOLERANCE_DATE)
        val rawPendingSleep = readPendingInt(prefs, Keys.PENDING_MIN_SLEEP_MINUTES, Keys.PENDING_MIN_SLEEP_DATE)
        val rawPendingCap = readPendingInt(prefs, Keys.PENDING_DAILY_REELS_CAP, Keys.PENDING_DAILY_REELS_CAP_DATE)

        val effectiveSteps = GoalLooseningGuard.resolveEffectiveValue(rawStepGoal, rawPendingSteps, today)
        val (effectiveBedHour, effectiveBedMinute) = GoalLooseningGuard.resolveEffectiveBedtime(
            rawBedHour,
            rawBedMinute,
            rawPendingBedtime,
            today
        )
        val effectiveTolerance = GoalLooseningGuard.resolveEffectiveValue(rawTolerance, rawPendingTolerance, today)
        val effectiveSleep = GoalLooseningGuard.resolveEffectiveValue(rawSleep, rawPendingSleep, today)
        val effectiveCap = GoalLooseningGuard.resolveEffectiveValue(rawCap, rawPendingCap, today)

        val hasAnyGoalKey = prefs.contains(Keys.GOALS_INITIALIZED) ||
            prefs.contains(Keys.DAILY_STEP_GOAL) ||
            prefs.contains(Keys.TARGET_BEDTIME_HOUR) ||
            prefs.contains(Keys.BEDTIME_TOLERANCE_MINUTES) ||
            prefs.contains(Keys.MIN_SLEEP_MINUTES) ||
            prefs.contains(Keys.DAILY_REELS_CAP)

        return AppSettings(
            dailyStepGoal = effectiveSteps,
            targetBedtimeHour = effectiveBedHour,
            targetBedtimeMinute = effectiveBedMinute,
            bedtimeToleranceMinutes = effectiveTolerance,
            minSleepDurationMinutes = effectiveSleep,
            dailyReelsCap = effectiveCap,
            blockingEnabled = prefs[Keys.BLOCKING_ENABLED] ?: true,
            strictModeAppBlocking = prefs[Keys.STRICT_MODE_APP_BLOCKING] ?: false,
            blockingMode = prefs[Keys.BLOCKING_MODE]
                ?.let { runCatching { BlockingMode.valueOf(it) }.getOrNull() }
                ?: BlockingMode.PRECISE,
            liteMeterInstagram = prefs[Keys.LITE_METER_INSTAGRAM] ?: true,
            liteMeterYouTube = prefs[Keys.LITE_METER_YOUTUBE] ?: true,
            pendingDailyStepGoal = rawPendingSteps?.takeUnless { GoalLooseningGuard.isPendingDue(it, today) },
            pendingTargetBedtime = rawPendingBedtime?.takeUnless { GoalLooseningGuard.isPendingBedtimeDue(it, today) },
            pendingBedtimeToleranceMinutes = rawPendingTolerance?.takeUnless { GoalLooseningGuard.isPendingDue(it, today) },
            pendingMinSleepDurationMinutes = rawPendingSleep?.takeUnless { GoalLooseningGuard.isPendingDue(it, today) },
            pendingDailyReelsCap = rawPendingCap?.takeUnless { GoalLooseningGuard.isPendingDue(it, today) },
            isFirstTimeGoalsSetup = !hasAnyGoalKey
        )
    }

    private fun readPendingInt(
        prefs: Preferences,
        valueKey: Preferences.Key<Int>,
        dateKey: Preferences.Key<String>
    ): PendingChange<Int>? {
        val value = prefs[valueKey] ?: return null
        val date = prefs[dateKey] ?: return null
        return PendingChange(value, date)
    }

    private fun readPendingBedtime(prefs: Preferences): PendingBedtime? {
        val hour = prefs[Keys.PENDING_TARGET_BEDTIME_HOUR] ?: return null
        val minute = prefs[Keys.PENDING_TARGET_BEDTIME_MINUTE] ?: return null
        val date = prefs[Keys.PENDING_TARGET_BEDTIME_DATE] ?: return null
        return PendingBedtime(hour, minute, date)
    }

    suspend fun promoteDuePendingGoals(today: LocalDate = todayProvider.currentDate()): AppSettings {
        dataStore.edit { prefs ->
            promoteIntIfDue(prefs, Keys.DAILY_STEP_GOAL, Keys.PENDING_DAILY_STEP_GOAL, Keys.PENDING_DAILY_STEP_GOAL_DATE, today)
            promoteBedtimeIfDue(prefs, today)
            promoteIntIfDue(prefs, Keys.BEDTIME_TOLERANCE_MINUTES, Keys.PENDING_BEDTIME_TOLERANCE_MINUTES, Keys.PENDING_BEDTIME_TOLERANCE_DATE, today)
            promoteIntIfDue(prefs, Keys.MIN_SLEEP_MINUTES, Keys.PENDING_MIN_SLEEP_MINUTES, Keys.PENDING_MIN_SLEEP_DATE, today)
            promoteIntIfDue(prefs, Keys.DAILY_REELS_CAP, Keys.PENDING_DAILY_REELS_CAP, Keys.PENDING_DAILY_REELS_CAP_DATE, today)
        }
        return appSettingsFlow.first()
    }

    private fun promoteIntIfDue(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        activeKey: Preferences.Key<Int>,
        pendingValueKey: Preferences.Key<Int>,
        pendingDateKey: Preferences.Key<String>,
        today: LocalDate
    ) {
        val pending = readPendingInt(prefs, pendingValueKey, pendingDateKey) ?: return
        if (GoalLooseningGuard.isPendingDue(pending, today)) {
            prefs[activeKey] = pending.value
            prefs.remove(pendingValueKey)
            prefs.remove(pendingDateKey)
        }
    }

    private fun promoteBedtimeIfDue(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        today: LocalDate
    ) {
        val pending = readPendingBedtime(prefs) ?: return
        if (GoalLooseningGuard.isPendingBedtimeDue(pending, today)) {
            prefs[Keys.TARGET_BEDTIME_HOUR] = pending.hour
            prefs[Keys.TARGET_BEDTIME_MINUTE] = pending.minute
            prefs.remove(Keys.PENDING_TARGET_BEDTIME_HOUR)
            prefs.remove(Keys.PENDING_TARGET_BEDTIME_MINUTE)
            prefs.remove(Keys.PENDING_TARGET_BEDTIME_DATE)
        }
    }

    suspend fun saveGoalsAndLimits(
        dailyStepGoal: Int,
        targetBedtimeHour: Int,
        targetBedtimeMinute: Int,
        bedtimeToleranceMinutes: Int,
        minSleepDurationMinutes: Int,
        dailyReelsCap: Int,
        today: LocalDate = todayProvider.currentDate()
    ) {
        val tomorrowStr = today.plusDays(1).toString()
        dataStore.edit { prefs ->
            val current = mapPrefsToSettings(prefs, today)
            // Promote any due pending values into active keys before applying new edits
            promoteIntIfDue(prefs, Keys.DAILY_STEP_GOAL, Keys.PENDING_DAILY_STEP_GOAL, Keys.PENDING_DAILY_STEP_GOAL_DATE, today)
            promoteBedtimeIfDue(prefs, today)
            promoteIntIfDue(prefs, Keys.BEDTIME_TOLERANCE_MINUTES, Keys.PENDING_BEDTIME_TOLERANCE_MINUTES, Keys.PENDING_BEDTIME_TOLERANCE_DATE, today)
            promoteIntIfDue(prefs, Keys.MIN_SLEEP_MINUTES, Keys.PENDING_MIN_SLEEP_MINUTES, Keys.PENDING_MIN_SLEEP_DATE, today)
            promoteIntIfDue(prefs, Keys.DAILY_REELS_CAP, Keys.PENDING_DAILY_REELS_CAP, Keys.PENDING_DAILY_REELS_CAP_DATE, today)

            if (current.isFirstTimeGoalsSetup) {
                prefs[Keys.DAILY_STEP_GOAL] = dailyStepGoal
                prefs[Keys.TARGET_BEDTIME_HOUR] = targetBedtimeHour
                prefs[Keys.TARGET_BEDTIME_MINUTE] = targetBedtimeMinute
                prefs[Keys.BEDTIME_TOLERANCE_MINUTES] = bedtimeToleranceMinutes
                prefs[Keys.MIN_SLEEP_MINUTES] = minSleepDurationMinutes
                prefs[Keys.DAILY_REELS_CAP] = dailyReelsCap
                prefs[Keys.GOALS_INITIALIZED] = true
                return@edit
            }

            prefs[Keys.GOALS_INITIALIZED] = true

            // 1. Steps: raising = immediate, lowering = tomorrow, same = cancel pending
            applyIntGoalEdit(
                prefs = prefs,
                currentEffective = current.dailyStepGoal,
                proposed = dailyStepGoal,
                isDelayed = GoalLooseningGuard.isStepGoalDelayed(current.dailyStepGoal, dailyStepGoal),
                tomorrowStr = tomorrowStr,
                activeKey = Keys.DAILY_STEP_GOAL,
                pendingValueKey = Keys.PENDING_DAILY_STEP_GOAL,
                pendingDateKey = Keys.PENDING_DAILY_STEP_GOAL_DATE
            )

            // 2. Min sleep: raising = immediate, lowering = tomorrow, same = cancel pending
            applyIntGoalEdit(
                prefs = prefs,
                currentEffective = current.minSleepDurationMinutes,
                proposed = minSleepDurationMinutes,
                isDelayed = GoalLooseningGuard.isMinSleepDelayed(current.minSleepDurationMinutes, minSleepDurationMinutes),
                tomorrowStr = tomorrowStr,
                activeKey = Keys.MIN_SLEEP_MINUTES,
                pendingValueKey = Keys.PENDING_MIN_SLEEP_MINUTES,
                pendingDateKey = Keys.PENDING_MIN_SLEEP_DATE
            )

            // 3. Bedtime tolerance: lowering = immediate, raising = tomorrow, same = cancel pending
            applyIntGoalEdit(
                prefs = prefs,
                currentEffective = current.bedtimeToleranceMinutes,
                proposed = bedtimeToleranceMinutes,
                isDelayed = GoalLooseningGuard.isToleranceDelayed(current.bedtimeToleranceMinutes, bedtimeToleranceMinutes),
                tomorrowStr = tomorrowStr,
                activeKey = Keys.BEDTIME_TOLERANCE_MINUTES,
                pendingValueKey = Keys.PENDING_BEDTIME_TOLERANCE_MINUTES,
                pendingDateKey = Keys.PENDING_BEDTIME_TOLERANCE_DATE
            )

            // 4. Daily Reels cap: lowering = immediate, raising = tomorrow, same = cancel pending
            applyIntGoalEdit(
                prefs = prefs,
                currentEffective = current.dailyReelsCap,
                proposed = dailyReelsCap,
                isDelayed = GoalLooseningGuard.isDailyCapDelayed(current.dailyReelsCap, dailyReelsCap),
                tomorrowStr = tomorrowStr,
                activeKey = Keys.DAILY_REELS_CAP,
                pendingValueKey = Keys.PENDING_DAILY_REELS_CAP,
                pendingDateKey = Keys.PENDING_DAILY_REELS_CAP_DATE
            )

            // 5. Target bedtime: any change = tomorrow, same = cancel pending
            if (GoalLooseningGuard.isBedtimeDelayed(
                    current.targetBedtimeHour,
                    current.targetBedtimeMinute,
                    targetBedtimeHour,
                    targetBedtimeMinute
                )
            ) {
                prefs[Keys.TARGET_BEDTIME_HOUR] = current.targetBedtimeHour
                prefs[Keys.TARGET_BEDTIME_MINUTE] = current.targetBedtimeMinute
                prefs[Keys.PENDING_TARGET_BEDTIME_HOUR] = targetBedtimeHour
                prefs[Keys.PENDING_TARGET_BEDTIME_MINUTE] = targetBedtimeMinute
                prefs[Keys.PENDING_TARGET_BEDTIME_DATE] = tomorrowStr
            } else {
                prefs[Keys.TARGET_BEDTIME_HOUR] = targetBedtimeHour
                prefs[Keys.TARGET_BEDTIME_MINUTE] = targetBedtimeMinute
                prefs.remove(Keys.PENDING_TARGET_BEDTIME_HOUR)
                prefs.remove(Keys.PENDING_TARGET_BEDTIME_MINUTE)
                prefs.remove(Keys.PENDING_TARGET_BEDTIME_DATE)
            }
        }
    }

    private fun applyIntGoalEdit(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        currentEffective: Int,
        proposed: Int,
        isDelayed: Boolean,
        tomorrowStr: String,
        activeKey: Preferences.Key<Int>,
        pendingValueKey: Preferences.Key<Int>,
        pendingDateKey: Preferences.Key<String>
    ) {
        if (isDelayed) {
            prefs[activeKey] = currentEffective
            prefs[pendingValueKey] = proposed
            prefs[pendingDateKey] = tomorrowStr
        } else {
            prefs[activeKey] = proposed
            prefs.remove(pendingValueKey)
            prefs.remove(pendingDateKey)
        }
    }

    suspend fun cancelPendingStepGoal() {
        dataStore.edit {
            it.remove(Keys.PENDING_DAILY_STEP_GOAL)
            it.remove(Keys.PENDING_DAILY_STEP_GOAL_DATE)
        }
    }

    suspend fun cancelPendingTargetBedtime() {
        dataStore.edit {
            it.remove(Keys.PENDING_TARGET_BEDTIME_HOUR)
            it.remove(Keys.PENDING_TARGET_BEDTIME_MINUTE)
            it.remove(Keys.PENDING_TARGET_BEDTIME_DATE)
        }
    }

    suspend fun cancelPendingBedtimeTolerance() {
        dataStore.edit {
            it.remove(Keys.PENDING_BEDTIME_TOLERANCE_MINUTES)
            it.remove(Keys.PENDING_BEDTIME_TOLERANCE_DATE)
        }
    }

    suspend fun cancelPendingMinSleep() {
        dataStore.edit {
            it.remove(Keys.PENDING_MIN_SLEEP_MINUTES)
            it.remove(Keys.PENDING_MIN_SLEEP_DATE)
        }
    }

    suspend fun cancelPendingDailyCap() {
        dataStore.edit {
            it.remove(Keys.PENDING_DAILY_REELS_CAP)
            it.remove(Keys.PENDING_DAILY_REELS_CAP_DATE)
        }
    }

    suspend fun updateDailyStepGoal(goal: Int) {
        dataStore.edit { it[Keys.DAILY_STEP_GOAL] = goal }
    }

    suspend fun updateTargetBedtime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.TARGET_BEDTIME_HOUR] = hour
            it[Keys.TARGET_BEDTIME_MINUTE] = minute
        }
    }

    suspend fun updateBedtimeToleranceMinutes(minutes: Int) {
        dataStore.edit { it[Keys.BEDTIME_TOLERANCE_MINUTES] = minutes }
    }

    suspend fun updateMinSleepDuration(minutes: Int) {
        dataStore.edit { it[Keys.MIN_SLEEP_MINUTES] = minutes }
    }

    suspend fun updateDailyReelsCap(cap: Int) {
        dataStore.edit { it[Keys.DAILY_REELS_CAP] = cap }
    }

    suspend fun setBlockingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BLOCKING_ENABLED] = enabled }
    }

    suspend fun setStrictMode(enabled: Boolean) {
        dataStore.edit { it[Keys.STRICT_MODE_APP_BLOCKING] = enabled }
    }

    suspend fun setBlockingMode(mode: BlockingMode) {
        dataStore.edit { it[Keys.BLOCKING_MODE] = mode.name }
    }

    suspend fun setLiteMeterInstagram(enabled: Boolean) {
        dataStore.edit { it[Keys.LITE_METER_INSTAGRAM] = enabled }
    }

    suspend fun setLiteMeterYouTube(enabled: Boolean) {
        dataStore.edit { it[Keys.LITE_METER_YOUTUBE] = enabled }
    }

    val commitmentStateFlow: Flow<CommitmentState> = dataStore.data.map { prefs ->
        val pledge = prefs[Keys.COMMITMENT_PLEDGE] ?: ""
        val enabled = (prefs[Keys.COMMITMENT_MODE_ENABLED] ?: false) && PledgeValidator.isValidPledge(pledge)
        CommitmentState(
            enabled = enabled,
            pledge = pledge
        )
    }

    suspend fun enableCommitmentMode(pledge: String): Boolean {
        if (!PledgeValidator.isValidPledge(pledge)) return false
        val sanitized = PledgeValidator.sanitizeForStorage(pledge)
        dataStore.edit {
            it[Keys.COMMITMENT_MODE_ENABLED] = true
            it[Keys.COMMITMENT_PLEDGE] = sanitized
        }
        return true
    }

    suspend fun disableCommitmentMode() {
        dataStore.edit {
            it[Keys.COMMITMENT_MODE_ENABLED] = false
            it.remove(Keys.COMMITMENT_PLEDGE)
        }
    }

    val sleepSyncMetadataFlow: Flow<SleepSyncMetadata> = dataStore.data.map { prefs ->
        val stateName = prefs[Keys.SLEEP_SYNC_STATE]
        val parsedState = stateName?.let {
            runCatching { SleepSyncState.valueOf(it) }.getOrNull()
        } ?: SleepSyncState.NEVER_SYNCED
        SleepSyncMetadata(
            state = parsedState,
            lastSyncedAtMillis = prefs[Keys.SLEEP_LAST_SYNC_TIMESTAMP]
        )
    }

    suspend fun updateSleepSyncMetadata(state: SleepSyncState, lastSyncedAtMillis: Long? = null) {
        dataStore.edit { prefs ->
            prefs[Keys.SLEEP_SYNC_STATE] = state.name
            if (lastSyncedAtMillis != null) {
                prefs[Keys.SLEEP_LAST_SYNC_TIMESTAMP] = lastSyncedAtMillis
            }
        }
    }

    val customGoalCategoriesFlow: Flow<List<String>> = dataStore.data.map { prefs ->
        decodeCategories(prefs[Keys.CUSTOM_GOAL_CATEGORIES])
    }

    suspend fun addCustomGoalCategory(rawLabel: String): Boolean {
        val trimmed = rawLabel.trim()
        var added = false
        dataStore.edit { prefs ->
            val current = decodeCategories(prefs[Keys.CUSTOM_GOAL_CATEGORIES]).toMutableList()
            if (GoalCategoryValidator.validateCustomCategory(trimmed, current) == null) {
                current.add(trimmed)
                prefs[Keys.CUSTOM_GOAL_CATEGORIES] = encodeCategories(current)
                added = true
            }
        }
        return added
    }

    suspend fun removeCustomGoalCategory(label: String) {
        dataStore.edit { prefs ->
            val current = decodeCategories(prefs[Keys.CUSTOM_GOAL_CATEGORIES])
                .filterNot { it.equals(label.trim(), ignoreCase = true) }
            prefs[Keys.CUSTOM_GOAL_CATEGORIES] = encodeCategories(current)
        }
    }

    private fun decodeCategories(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split('\u001F')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun encodeCategories(list: List<String>): String {
        return list.joinToString(separator = "\u001F") { it.replace('\u001F', ' ').trim() }
    }

    val lastFocusModeFlow: Flow<FocusMode> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.LAST_FOCUS_MODE]
        raw?.let { runCatching { FocusMode.valueOf(it) }.getOrNull() } ?: FocusMode.TIMER
    }

    suspend fun setLastFocusMode(mode: FocusMode) {
        dataStore.edit { it[Keys.LAST_FOCUS_MODE] = mode.name }
    }

    val paymentPauseUntilMillisFlow: Flow<Long?> = dataStore.data.map { prefs ->
        prefs[Keys.PAYMENT_PAUSE_UNTIL_MILLIS]?.takeIf { it > 0L }
    }

    suspend fun setPaymentPauseUntilMillis(untilMillis: Long?) {
        dataStore.edit { prefs ->
            if (untilMillis != null && untilMillis > 0L) {
                prefs[Keys.PAYMENT_PAUSE_UNTIL_MILLIS] = untilMillis
            } else {
                prefs.remove(Keys.PAYMENT_PAUSE_UNTIL_MILLIS)
            }
        }
    }

    val activeFocusSessionFlow: Flow<ActiveFocusSessionState?> = dataStore.data.map { prefs ->
        val sessionId = prefs[Keys.ACTIVE_SESSION_ID] ?: return@map null
        val modeName = prefs[Keys.ACTIVE_SESSION_MODE] ?: return@map null
        val mode = runCatching { SessionMode.valueOf(modeName) }.getOrNull() ?: return@map null
        val startDate = prefs[Keys.ACTIVE_SESSION_START_DATE] ?: return@map null
        val startElapsed = prefs[Keys.ACTIVE_SESSION_START_ELAPSED] ?: return@map null
        val startWall = prefs[Keys.ACTIVE_SESSION_START_WALL] ?: return@map null
        val durationMin = prefs[Keys.ACTIVE_SESSION_DURATION_MIN] ?: 0
        val goalId = prefs[Keys.ACTIVE_SESSION_GOAL_ID]?.takeIf { it > 0L }
        val goalTitle = prefs[Keys.ACTIVE_SESSION_GOAL_TITLE]
        ActiveFocusSessionState(
            sessionId = sessionId,
            mode = mode,
            startDate = startDate,
            startElapsedRealtime = startElapsed,
            startWallClockMillis = startWall,
            durationMinutes = durationMin,
            linkedGoalId = goalId,
            linkedGoalTitle = goalTitle
        )
    }

    suspend fun saveActiveFocusSession(state: ActiveFocusSessionState) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SESSION_ID] = state.sessionId
            prefs[Keys.ACTIVE_SESSION_MODE] = state.mode.name
            prefs[Keys.ACTIVE_SESSION_START_DATE] = state.startDate
            prefs[Keys.ACTIVE_SESSION_START_ELAPSED] = state.startElapsedRealtime
            prefs[Keys.ACTIVE_SESSION_START_WALL] = state.startWallClockMillis
            prefs[Keys.ACTIVE_SESSION_DURATION_MIN] = state.durationMinutes
            if (state.linkedGoalId != null && state.linkedGoalId > 0L) {
                prefs[Keys.ACTIVE_SESSION_GOAL_ID] = state.linkedGoalId
            } else {
                prefs.remove(Keys.ACTIVE_SESSION_GOAL_ID)
            }
            if (!state.linkedGoalTitle.isNullOrBlank()) {
                prefs[Keys.ACTIVE_SESSION_GOAL_TITLE] = state.linkedGoalTitle
            } else {
                prefs.remove(Keys.ACTIVE_SESSION_GOAL_TITLE)
            }
        }
    }

    suspend fun clearActiveFocusSession() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_SESSION_ID)
            prefs.remove(Keys.ACTIVE_SESSION_MODE)
            prefs.remove(Keys.ACTIVE_SESSION_START_DATE)
            prefs.remove(Keys.ACTIVE_SESSION_START_ELAPSED)
            prefs.remove(Keys.ACTIVE_SESSION_START_WALL)
            prefs.remove(Keys.ACTIVE_SESSION_DURATION_MIN)
            prefs.remove(Keys.ACTIVE_SESSION_GOAL_ID)
            prefs.remove(Keys.ACTIVE_SESSION_GOAL_TITLE)
        }
    }

    val goalRemindersFlow: Flow<Map<Long, GoalReminderConfig>> = dataStore.data.map { prefs ->
        decodeReminders(prefs[Keys.GOAL_REMINDERS_JSON])
    }

    suspend fun setGoalReminder(goalId: Long, config: GoalReminderConfig) {
        dataStore.edit { prefs ->
            val current = decodeReminders(prefs[Keys.GOAL_REMINDERS_JSON]).toMutableMap()
            current[goalId] = config
            prefs[Keys.GOAL_REMINDERS_JSON] = encodeReminders(current)
        }
    }

    suspend fun removeGoalReminder(goalId: Long) {
        dataStore.edit { prefs ->
            val current = decodeReminders(prefs[Keys.GOAL_REMINDERS_JSON]).toMutableMap()
            if (current.remove(goalId) != null) {
                prefs[Keys.GOAL_REMINDERS_JSON] = encodeReminders(current)
            }
        }
    }

    val goalToGoogleTaskMapFlow: Flow<Map<Long, String>> = dataStore.data.map { prefs ->
        decodeTaskMap(prefs[Keys.GOAL_TO_GOOGLE_TASK_JSON])
    }

    suspend fun setGoalGoogleTaskMapping(goalId: Long, googleTaskId: String) {
        dataStore.edit { prefs ->
            val current = decodeTaskMap(prefs[Keys.GOAL_TO_GOOGLE_TASK_JSON]).toMutableMap()
            current[goalId] = googleTaskId
            prefs[Keys.GOAL_TO_GOOGLE_TASK_JSON] = encodeTaskMap(current)
        }
    }

    suspend fun removeGoalGoogleTaskMapping(goalId: Long) {
        dataStore.edit { prefs ->
            val current = decodeTaskMap(prefs[Keys.GOAL_TO_GOOGLE_TASK_JSON]).toMutableMap()
            if (current.remove(goalId) != null) {
                prefs[Keys.GOAL_TO_GOOGLE_TASK_JSON] = encodeTaskMap(current)
            }
        }
    }

    private fun decodeReminders(raw: String?): Map<Long, GoalReminderConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Long, GoalReminderConfig>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val goalId = k.toLongOrNull() ?: continue
                val item = obj.optJSONObject(k) ?: continue
                result[goalId] = GoalReminderConfig(
                    hour = item.optInt("hour", 19),
                    minute = item.optInt("minute", 0),
                    enabled = item.optBoolean("enabled", true)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeReminders(map: Map<Long, GoalReminderConfig>): String {
        val obj = JSONObject()
        for ((goalId, cfg) in map) {
            obj.put(
                goalId.toString(),
                JSONObject().apply {
                    put("hour", cfg.hour)
                    put("minute", cfg.minute)
                    put("enabled", cfg.enabled)
                }
            )
        }
        return obj.toString()
    }

    private fun decodeTaskMap(raw: String?): Map<Long, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<Long, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val goalId = k.toLongOrNull() ?: continue
                val taskId = obj.optString(k)
                if (taskId.isNotBlank()) result[goalId] = taskId
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeTaskMap(map: Map<Long, String>): String {
        val obj = JSONObject()
        for ((goalId, taskId) in map) {
            obj.put(goalId.toString(), taskId)
        }
        return obj.toString()
    }

    val googleTasksStateFlow: Flow<GoogleTasksSyncState> = dataStore.data.map { prefs ->
        GoogleTasksSyncState(
            clientId = prefs[Keys.GOOGLE_TASKS_CLIENT_ID] ?: "",
            accessToken = prefs[Keys.GOOGLE_TASKS_ACCESS_TOKEN],
            refreshToken = prefs[Keys.GOOGLE_TASKS_REFRESH_TOKEN],
            tokenExpiryMs = prefs[Keys.GOOGLE_TASKS_TOKEN_EXPIRY_MS] ?: 0L,
            accountEmail = prefs[Keys.GOOGLE_TASKS_ACCOUNT_EMAIL],
            lastSyncMs = prefs[Keys.GOOGLE_TASKS_LAST_SYNC_MS],
            lastError = prefs[Keys.GOOGLE_TASKS_LAST_ERROR],
            pendingCodeVerifier = prefs[Keys.GOOGLE_TASKS_CODE_VERIFIER]
        )
    }

    suspend fun setGoogleTasksClientId(clientId: String) {
        dataStore.edit { it[Keys.GOOGLE_TASKS_CLIENT_ID] = clientId.trim() }
    }

    suspend fun saveGoogleTasksCodeVerifier(verifier: String) {
        dataStore.edit { it[Keys.GOOGLE_TASKS_CODE_VERIFIER] = verifier }
    }

    suspend fun saveGoogleTasksTokens(
        accessToken: String,
        refreshToken: String?,
        expiresAtMs: Long,
        accountEmail: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.GOOGLE_TASKS_ACCESS_TOKEN] = accessToken
            if (!refreshToken.isNullOrBlank()) {
                prefs[Keys.GOOGLE_TASKS_REFRESH_TOKEN] = refreshToken
            }
            prefs[Keys.GOOGLE_TASKS_TOKEN_EXPIRY_MS] = expiresAtMs
            if (!accountEmail.isNullOrBlank()) {
                prefs[Keys.GOOGLE_TASKS_ACCOUNT_EMAIL] = accountEmail
            }
            prefs.remove(Keys.GOOGLE_TASKS_CODE_VERIFIER)
            prefs.remove(Keys.GOOGLE_TASKS_LAST_ERROR)
        }
    }

    suspend fun updateGoogleTasksSyncResult(lastSyncMs: Long?, error: String?) {
        dataStore.edit { prefs ->
            if (lastSyncMs != null) {
                prefs[Keys.GOOGLE_TASKS_LAST_SYNC_MS] = lastSyncMs
            }
            if (error.isNullOrBlank()) {
                prefs.remove(Keys.GOOGLE_TASKS_LAST_ERROR)
            } else {
                prefs[Keys.GOOGLE_TASKS_LAST_ERROR] = error
            }
        }
    }

    suspend fun clearGoogleTasksAuth() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.GOOGLE_TASKS_ACCESS_TOKEN)
            prefs.remove(Keys.GOOGLE_TASKS_REFRESH_TOKEN)
            prefs.remove(Keys.GOOGLE_TASKS_TOKEN_EXPIRY_MS)
            prefs.remove(Keys.GOOGLE_TASKS_ACCOUNT_EMAIL)
            prefs.remove(Keys.GOOGLE_TASKS_LAST_SYNC_MS)
            prefs.remove(Keys.GOOGLE_TASKS_LAST_ERROR)
            prefs.remove(Keys.GOOGLE_TASKS_CODE_VERIFIER)
        }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
