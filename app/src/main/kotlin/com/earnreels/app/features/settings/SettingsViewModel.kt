package com.earnreels.app.features.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.blocking.AccessibilitySecureToggle
import com.earnreels.app.blocking.LitePermissionHelper
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.CommitmentState
import com.earnreels.app.data.preferences.GoogleTasksSyncState
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.remote.GoogleTasksSyncManager
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.BlockingMode
import com.earnreels.app.health.HealthConnectManager
import com.earnreels.app.health.HealthConnectStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val preferences: UserPreferences,
    private val healthConnectManager: HealthConnectManager,
    private val db: EarnReelsDatabase
) : ViewModel() {

    val settings: StateFlow<AppSettings> = preferences.appSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val commitmentState: StateFlow<CommitmentState> = preferences.commitmentStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommitmentState())

    val sleepSyncMetadata: StateFlow<SleepSyncMetadata> = preferences.sleepSyncMetadataFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SleepSyncMetadata())

    val googleTasksState: StateFlow<GoogleTasksSyncState> = preferences.googleTasksStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoogleTasksSyncState())

    private val _isSyncingGoogleTasks = MutableStateFlow(false)
    val isSyncingGoogleTasks: StateFlow<Boolean> = _isSyncingGoogleTasks.asStateFlow()

    fun startGoogleTasksAuth(context: Context, clientId: String) {
        viewModelScope.launch {
            runCatching {
                val manager = GoogleTasksSyncManager(preferences, StudyGoalRepository(db.studyGoalDao()))
                val intent = manager.buildAuthIntent(clientId)
                context.startActivity(intent)
            }.onFailure { err ->
                preferences.updateGoogleTasksSyncResult(null, err.message ?: "Unable to open Google sign-in")
            }
        }
    }

    fun syncGoogleTasksNow() {
        if (_isSyncingGoogleTasks.value) return
        viewModelScope.launch {
            _isSyncingGoogleTasks.value = true
            try {
                GoogleTasksSyncManager(preferences, StudyGoalRepository(db.studyGoalDao())).syncNow()
            } finally {
                _isSyncingGoogleTasks.value = false
            }
        }
    }

    fun disconnectGoogleTasks() {
        viewModelScope.launch {
            preferences.clearGoogleTasksAuth()
        }
    }

    private val _healthConnectStatus = MutableStateFlow(healthConnectManager.checkAvailability())
    val healthConnectStatus: StateFlow<HealthConnectStatus> = _healthConnectStatus.asStateFlow()

    private val _hasHealthPermissions = MutableStateFlow(false)
    val hasHealthPermissions: StateFlow<Boolean> = _hasHealthPermissions.asStateFlow()

    private val _hasStepsPermission = MutableStateFlow(false)
    val hasStepsPermission: StateFlow<Boolean> = _hasStepsPermission.asStateFlow()

    private val _hasSleepPermission = MutableStateFlow(false)
    val hasSleepPermission: StateFlow<Boolean> = _hasSleepPermission.asStateFlow()

    private val _hasUsageAccessPermission = MutableStateFlow(false)
    val hasUsageAccessPermission: StateFlow<Boolean> = _hasUsageAccessPermission.asStateFlow()

    private val _hasOverlayPermission = MutableStateFlow(false)
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _hasWriteSecureSettings = MutableStateFlow(false)
    val hasWriteSecureSettings: StateFlow<Boolean> = _hasWriteSecureSettings.asStateFlow()

    private val _isAccessibilityServiceEnabled = MutableStateFlow(false)
    val isAccessibilityServiceEnabled: StateFlow<Boolean> = _isAccessibilityServiceEnabled.asStateFlow()

    init {
        checkHealthPermissions()
        promoteDuePendingGoals()
    }

    fun refreshLitePermissions(context: Context) {
        _hasUsageAccessPermission.value = LitePermissionHelper.hasUsageStatsPermission(context)
        _hasOverlayPermission.value = LitePermissionHelper.hasOverlayPermission(context)
        _hasWriteSecureSettings.value = AccessibilitySecureToggle.hasWriteSecureSettings(context)
        _isAccessibilityServiceEnabled.value = AccessibilitySecureToggle.isServiceEnabled(context)
    }

    fun toggleAccessibilityViaSecureSettings(context: Context, enable: Boolean) {
        if (AccessibilitySecureToggle.setServiceEnabled(context, enable)) {
            _isAccessibilityServiceEnabled.value = AccessibilitySecureToggle.isServiceEnabled(context)
        }
    }

    fun promoteDuePendingGoals() {
        viewModelScope.launch {
            preferences.promoteDuePendingGoals()
        }
    }

    fun checkHealthPermissions() {
        _healthConnectStatus.value = healthConnectManager.checkAvailability()
        viewModelScope.launch {
            val steps = healthConnectManager.hasStepsPermission()
            val sleep = healthConnectManager.hasSleepPermission()
            _hasStepsPermission.value = steps
            _hasSleepPermission.value = sleep
            _hasHealthPermissions.value = steps && sleep
        }
    }

    fun updateDailyStepGoal(goal: Int) {
        viewModelScope.launch {
            preferences.updateDailyStepGoal(goal)
        }
    }

    fun updateTargetBedtime(hour: Int, minute: Int) {
        viewModelScope.launch {
            preferences.updateTargetBedtime(hour, minute)
        }
    }

    fun updateMinSleepDuration(minutes: Int) {
        viewModelScope.launch {
            preferences.updateMinSleepDuration(minutes)
        }
    }

    fun updateDailyReelsCap(cap: Int) {
        viewModelScope.launch {
            preferences.updateDailyReelsCap(cap)
        }
    }

    fun updateBedtimeToleranceMinutes(minutes: Int) {
        viewModelScope.launch {
            preferences.updateBedtimeToleranceMinutes(minutes)
        }
    }

    fun saveGoalsAndLimits(
        dailyStepGoal: Int,
        targetBedtimeHour: Int,
        targetBedtimeMinute: Int,
        bedtimeToleranceMinutes: Int,
        minSleepDurationMinutes: Int,
        dailyReelsCap: Int
    ) {
        viewModelScope.launch {
            preferences.saveGoalsAndLimits(
                dailyStepGoal = dailyStepGoal,
                targetBedtimeHour = targetBedtimeHour,
                targetBedtimeMinute = targetBedtimeMinute,
                bedtimeToleranceMinutes = bedtimeToleranceMinutes,
                minSleepDurationMinutes = minSleepDurationMinutes,
                dailyReelsCap = dailyReelsCap
            )
        }
    }

    fun cancelPendingStepGoal() {
        viewModelScope.launch { preferences.cancelPendingStepGoal() }
    }

    fun cancelPendingTargetBedtime() {
        viewModelScope.launch { preferences.cancelPendingTargetBedtime() }
    }

    fun cancelPendingBedtimeTolerance() {
        viewModelScope.launch { preferences.cancelPendingBedtimeTolerance() }
    }

    fun cancelPendingMinSleep() {
        viewModelScope.launch { preferences.cancelPendingMinSleep() }
    }

    fun cancelPendingDailyCap() {
        viewModelScope.launch { preferences.cancelPendingDailyCap() }
    }

    fun setBlockingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBlockingEnabled(enabled)
        }
    }

    fun setStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setStrictMode(enabled)
        }
    }

    fun setBlockingMode(mode: BlockingMode) {
        viewModelScope.launch {
            preferences.setBlockingMode(mode)
        }
    }

    fun setLiteMeterInstagram(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLiteMeterInstagram(enabled)
        }
    }

    fun setLiteMeterYouTube(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLiteMeterYouTube(enabled)
        }
    }

    fun enableCommitmentMode(pledge: String) {
        viewModelScope.launch {
            preferences.enableCommitmentMode(pledge)
        }
    }

    fun disableCommitmentMode() {
        viewModelScope.launch {
            preferences.disableCommitmentMode()
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                db.clearAllTables()
            }
            preferences.clearAll()
        }
    }

    companion object {
        fun create(context: Context): SettingsViewModel {
            val prefs = UserPreferences(context)
            val healthManager = HealthConnectManager(context)
            val db = EarnReelsDatabase.getInstance(context)
            return SettingsViewModel(prefs, healthManager, db)
        }
    }
}
