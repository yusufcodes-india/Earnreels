package com.earnreels.app.features.today

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.GoalReminderConfig
import com.earnreels.app.data.preferences.GoogleTasksSyncState
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.SleepSyncState
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.remote.GoogleTasksSyncManager
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.SleepRepository
import com.earnreels.app.data.repository.StepsRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.data.repository.WorkoutRepository
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.DailyHabitSummary
import com.earnreels.app.domain.model.ReelsAllowance
import com.earnreels.app.domain.model.StudyGoal
import com.earnreels.app.domain.model.StudyGoalCategory
import com.earnreels.app.domain.model.WorkoutType
import com.earnreels.app.health.HealthConnectManager
import com.earnreels.app.health.HealthReadResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class TodayUiState(
    val date: String = LocalDate.now().toString(),
    val allowance: ReelsAllowance = ReelsAllowance(date = LocalDate.now().toString()),
    val summary: DailyHabitSummary = DailyHabitSummary(date = LocalDate.now().toString()),
    val settings: AppSettings = AppSettings(),
    val combinedStreakDays: Int = 0,
    val focusStreakDays: Int = 0,
    val workoutCompletedToday: Boolean = false,
    val healthConnectAvailable: Boolean = false,
    val isWorkoutDialogOpen: Boolean = false
)

class TodayViewModel(
    private val rewardsRepository: RewardsRepository,
    private val stepsRepository: StepsRepository,
    private val sleepRepository: SleepRepository,
    private val workoutRepository: WorkoutRepository,
    private val streakRepository: StreakRepository,
    private val focusRepository: FocusRepository,
    private val studyGoalRepository: StudyGoalRepository,
    private val preferences: UserPreferences,
    private val healthConnectManager: HealthConnectManager,
    private val todayProvider: TodayProvider = TodayProvider.shared
) : ViewModel() {

    val today: StateFlow<String> = todayProvider.today

    @OptIn(ExperimentalCoroutinesApi::class)
    val allowance: StateFlow<ReelsAllowance> = today
        .flatMapLatest { date -> rewardsRepository.getAllowanceForDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReelsAllowance(date = today.value))

    @OptIn(ExperimentalCoroutinesApi::class)
    val summary: StateFlow<DailyHabitSummary?> = today
        .flatMapLatest { date -> stepsRepository.getSummaryForDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<AppSettings> = preferences.appSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    @OptIn(ExperimentalCoroutinesApi::class)
    val studyGoals: StateFlow<List<StudyGoal>> = today
        .flatMapLatest { date -> studyGoalRepository.getGoalsForDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val combinedStreak: StateFlow<Int> = streakRepository.getStreak(StreakRepository.COMBINED_HABIT)
        .map { it.currentStreak }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val completedFocusMinutes: StateFlow<Int> = today
        .flatMapLatest { date -> focusRepository.getTotalCompletedFocusMinutes(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val sleepSyncMetadata: StateFlow<SleepSyncMetadata> = preferences.sleepSyncMetadataFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SleepSyncMetadata())

    val paymentPauseUntilMillis: StateFlow<Long?> = preferences.paymentPauseUntilMillisFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val goalReminders: StateFlow<Map<Long, GoalReminderConfig>> = preferences.goalRemindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val googleTasksState: StateFlow<GoogleTasksSyncState> = preferences.googleTasksStateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoogleTasksSyncState())

    private val _isSyncingGoogleTasks = MutableStateFlow(false)
    val isSyncingGoogleTasks: StateFlow<Boolean> = _isSyncingGoogleTasks.asStateFlow()

    fun syncGoogleTasks() {
        if (_isSyncingGoogleTasks.value) return
        viewModelScope.launch {
            _isSyncingGoogleTasks.value = true
            try {
                GoogleTasksSyncManager(preferences, studyGoalRepository, todayProvider = todayProvider)
                    .syncNow()
            } finally {
                _isSyncingGoogleTasks.value = false
            }
        }
    }

    private val _stepsHealthState = MutableStateFlow<SleepSyncState?>(null)
    val stepsHealthState: StateFlow<SleepSyncState?> = _stepsHealthState.asStateFlow()

    private val _manualSleepError = MutableStateFlow<String?>(null)
    val manualSleepError: StateFlow<String?> = _manualSleepError.asStateFlow()

    private val _isWorkoutDialogOpen = MutableStateFlow(false)
    val isWorkoutDialogOpen: StateFlow<Boolean> = _isWorkoutDialogOpen.asStateFlow()

    private val _isAddGoalDialogOpen = MutableStateFlow(false)
    val isAddGoalDialogOpen: StateFlow<Boolean> = _isAddGoalDialogOpen.asStateFlow()

    fun openAddGoalDialog() {
        _isAddGoalDialogOpen.value = true
    }

    fun closeAddGoalDialog() {
        _isAddGoalDialogOpen.value = false
    }

    fun addStudyGoal(title: String, targetMinutes: Int, category: StudyGoalCategory) {
        if (title.isBlank() || targetMinutes <= 0) return
        val currentDate = todayProvider.currentDateString()
        viewModelScope.launch {
            studyGoalRepository.addGoal(
                title = title.trim(),
                targetMinutes = targetMinutes,
                category = category,
                date = currentDate
            )
            closeAddGoalDialog()
        }
    }

    fun deleteStudyGoal(goalId: Long) {
        viewModelScope.launch {
            studyGoalRepository.deleteGoal(goalId)
        }
    }

    fun refreshHealthData() {
        todayProvider.refresh()
        val currentDate = todayProvider.currentDateString()
        viewModelScope.launch {
            val currentSettings = preferences.promoteDuePendingGoals(todayProvider.currentDate())

            // Steps (checked independently of sleep)
            when (val stepsResult = healthConnectManager.readTodayStepsResult()) {
                is HealthReadResult.Success -> {
                    _stepsHealthState.value = SleepSyncState.SYNCED
                    val currentSteps = stepsResult.data.toInt()
                    val stepsAwarded = stepsRepository.updateSteps(
                        currentDate,
                        currentSteps,
                        currentSettings.dailyStepGoal
                    )
                    if (stepsAwarded > 0 || (currentSettings.dailyStepGoal > 0 && currentSteps >= currentSettings.dailyStepGoal)) {
                        streakRepository.recordHabitCompletion(StreakRepository.STEPS, currentDate)
                    }
                }
                HealthReadResult.PermissionMissing -> _stepsHealthState.value = SleepSyncState.PERMISSION_MISSING
                HealthReadResult.NotInstalled -> _stepsHealthState.value = SleepSyncState.NOT_INSTALLED
                HealthReadResult.NeedsUpdate -> _stepsHealthState.value = SleepSyncState.NEEDS_UPDATE
                HealthReadResult.NotSupported -> _stepsHealthState.value = SleepSyncState.NOT_SUPPORTED
                HealthReadResult.NoData -> _stepsHealthState.value = SleepSyncState.NO_DATA
                is HealthReadResult.Error -> _stepsHealthState.value = SleepSyncState.ERROR
            }

            // Sleep (checked independently of steps)
            when (val sleepRead = healthConnectManager.readLastNightSleepResult()) {
                is HealthReadResult.Success -> {
                    val sleep = sleepRead.data
                    val bedZone: ZoneId = sleep.startZoneOffset ?: ZoneId.systemDefault()
                    val wakeZone: ZoneId = sleep.endZoneOffset ?: ZoneId.systemDefault()
                    val wakeDate = sleep.endTime.atZone(wakeZone).toLocalDate().toString()
                    val sleepResult = sleepRepository.evaluateSleepSession(
                        date = wakeDate,
                        startTimeEpochMillis = sleep.startTime.toEpochMilli(),
                        endTimeEpochMillis = sleep.endTime.toEpochMilli(),
                        targetBedtimeHour = currentSettings.targetBedtimeHour,
                        targetBedtimeMinute = currentSettings.targetBedtimeMinute,
                        bedtimeToleranceMinutes = currentSettings.bedtimeToleranceMinutes,
                        minDurationMinutes = currentSettings.minSleepDurationMinutes,
                        zone = bedZone,
                        computedDurationMinutes = sleep.durationMinutes.toInt()
                    )
                    if (sleepResult.totalMinutesAwarded > 0 || sleepResult.bedtimeOnTime || sleepResult.durationMet) {
                        streakRepository.recordHabitCompletion(StreakRepository.SLEEP, wakeDate)
                    }
                    preferences.updateSleepSyncMetadata(SleepSyncState.SYNCED, System.currentTimeMillis())
                }
                HealthReadResult.NoData ->
                    preferences.updateSleepSyncMetadata(SleepSyncState.NO_DATA)
                HealthReadResult.PermissionMissing ->
                    preferences.updateSleepSyncMetadata(SleepSyncState.PERMISSION_MISSING)
                HealthReadResult.NotInstalled ->
                    preferences.updateSleepSyncMetadata(SleepSyncState.NOT_INSTALLED)
                HealthReadResult.NeedsUpdate ->
                    preferences.updateSleepSyncMetadata(SleepSyncState.NEEDS_UPDATE)
                HealthReadResult.NotSupported ->
                    preferences.updateSleepSyncMetadata(SleepSyncState.NOT_SUPPORTED)
                is HealthReadResult.Error ->
                    preferences.updateSleepSyncMetadata(SleepSyncState.ERROR)
            }
        }
    }

    fun clearManualSleepError() {
        _manualSleepError.value = null
    }

    fun logManualSleep(
        bedHour: Int,
        bedMinute: Int,
        wakeHour: Int,
        wakeMinute: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val wakeDate = todayProvider.currentDate()
            val wakeDateStr = wakeDate.toString()
            if (sleepRepository.hasSleepLoggedOrRewarded(wakeDateStr)) {
                _manualSleepError.value = "Sleep already logged for today"
                return@launch
            }

            val zone = ZoneId.systemDefault()
            val wakeDateTime = wakeDate.atTime(wakeHour, wakeMinute).atZone(zone)
            val bedDate = if (bedHour > wakeHour || (bedHour == wakeHour && bedMinute >= wakeMinute)) {
                wakeDate.minusDays(1)
            } else {
                wakeDate
            }
            val bedDateTime = bedDate.atTime(bedHour, bedMinute).atZone(zone)
            val startMillis = bedDateTime.toInstant().toEpochMilli()
            val endMillis = wakeDateTime.toInstant().toEpochMilli()
            if (endMillis <= startMillis) {
                _manualSleepError.value = "Wake time must be after bedtime"
                return@launch
            }

            val currentSettings = settings.value
            val result = sleepRepository.evaluateSleepSession(
                date = wakeDateStr,
                startTimeEpochMillis = startMillis,
                endTimeEpochMillis = endMillis,
                targetBedtimeHour = currentSettings.targetBedtimeHour,
                targetBedtimeMinute = currentSettings.targetBedtimeMinute,
                bedtimeToleranceMinutes = currentSettings.bedtimeToleranceMinutes,
                minDurationMinutes = currentSettings.minSleepDurationMinutes,
                zone = zone,
                sourceLabel = "Manual"
            )
            if (result.totalMinutesAwarded > 0 || result.bedtimeOnTime || result.durationMet) {
                streakRepository.recordHabitCompletion(StreakRepository.SLEEP, wakeDateStr)
            }
            _manualSleepError.value = null
            onSuccess()
        }
    }

    fun openWorkoutDialog() {
        _isWorkoutDialogOpen.value = true
    }

    fun closeWorkoutDialog() {
        _isWorkoutDialogOpen.value = false
    }

    fun logWorkout(type: WorkoutType) {
        val currentDate = todayProvider.currentDateString()
        viewModelScope.launch {
            val awarded = workoutRepository.logWorkout(currentDate, type)
            if (awarded > 0) {
                streakRepository.recordHabitCompletion(StreakRepository.WORKOUT, currentDate)
            }
            closeWorkoutDialog()
        }
    }

    companion object {
        fun create(context: Context): TodayViewModel {
            val db = EarnReelsDatabase.getInstance(context)
            val prefs = UserPreferences(context)
            val rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), prefs)
            val stepsRepo = StepsRepository(db.dailyHabitSummaryDao(), rewardsRepo)
            val sleepRepo = SleepRepository(db.dailyHabitSummaryDao(), rewardsRepo)
            val workoutRepo = WorkoutRepository(db.workoutLogDao(), db.dailyHabitSummaryDao(), rewardsRepo)
            val streakRepo = StreakRepository(db.streakDao(), rewardsRepo)
            val focusRepo = FocusRepository(db.focusSessionDao())
            val studyGoalRepo = StudyGoalRepository(db.studyGoalDao())
            val healthManager = HealthConnectManager(context)

            return TodayViewModel(
                rewardsRepo, stepsRepo, sleepRepo, workoutRepo, streakRepo, focusRepo, studyGoalRepo, prefs, healthManager, TodayProvider.shared
            )
        }
    }
}
