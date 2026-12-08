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
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.features.commitment.PledgeValidator
import com.earnreels.app.features.goals.GoalCategoryValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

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
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.dataStore)

    companion object {
        fun forTest(dataStore: DataStore<Preferences>): UserPreferences = UserPreferences(dataStore)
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
    }

    val appSettingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            dailyStepGoal = prefs[Keys.DAILY_STEP_GOAL] ?: 8000,
            targetBedtimeHour = prefs[Keys.TARGET_BEDTIME_HOUR] ?: 23,
            targetBedtimeMinute = prefs[Keys.TARGET_BEDTIME_MINUTE] ?: 0,
            bedtimeToleranceMinutes = prefs[Keys.BEDTIME_TOLERANCE_MINUTES] ?: AppSettings.DEFAULT_BEDTIME_TOLERANCE_MINUTES,
            minSleepDurationMinutes = prefs[Keys.MIN_SLEEP_MINUTES] ?: 420,
            dailyReelsCap = prefs[Keys.DAILY_REELS_CAP] ?: AppSettings.DEFAULT_DAILY_CAP,
            blockingEnabled = prefs[Keys.BLOCKING_ENABLED] ?: true,
            strictModeAppBlocking = prefs[Keys.STRICT_MODE_APP_BLOCKING] ?: false
        )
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
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCategories(list: List<String>): String {
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
