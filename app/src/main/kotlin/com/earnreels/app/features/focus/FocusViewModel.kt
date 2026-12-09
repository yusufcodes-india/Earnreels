package com.earnreels.app.features.focus

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.FocusMode
import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.SessionMode
import com.earnreels.app.domain.model.StudyGoal
import com.earnreels.app.domain.model.StudyGoalCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FocusViewModel(
    private val focusRepository: FocusRepository,
    private val streakRepository: StreakRepository,
    private val studyGoalRepository: StudyGoalRepository? = null,
    private val todayProvider: TodayProvider = TodayProvider.shared,
    private val preferences: UserPreferences? = null
) : ViewModel() {

    private val _selectedDuration = MutableStateFlow(25)
    val selectedDuration: StateFlow<Int> = _selectedDuration.asStateFlow()

    private val _focusMode = MutableStateFlow(FocusMode.TIMER)
    val focusMode: StateFlow<FocusMode> = _focusMode.asStateFlow()

    init {
        preferences?.let { prefs ->
            viewModelScope.launch {
                prefs.lastFocusModeFlow.collect { savedMode ->
                    if (timerStatus.value == TimerStatus.IDLE || timerStatus.value == TimerStatus.COMPLETED) {
                        _focusMode.value = savedMode
                    }
                }
            }
        }
    }

    private val _linkedGoalId = MutableStateFlow<Long?>(null)
    val linkedGoalId: StateFlow<Long?> = _linkedGoalId.asStateFlow()

    private val _linkedGoalTitle = MutableStateFlow<String?>(null)
    val linkedGoalTitle: StateFlow<String?> = _linkedGoalTitle.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val studyGoals: StateFlow<List<StudyGoal>> = if (studyGoalRepository != null) {
        todayProvider.today
            .flatMapLatest { date -> studyGoalRepository.getGoalsForDate(date) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val todayCompletedMinutes: StateFlow<Int> = todayProvider.today
        .flatMapLatest { date -> focusRepository.getTotalCompletedFocusMinutes(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val focusStreak = streakRepository.getStreak(StreakRepository.FOCUS)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val timerStatus: StateFlow<TimerStatus> = FocusTimerService.statusFlow
    val remainingSeconds: StateFlow<Int> = FocusTimerService.remainingSecondsFlow
    val totalSeconds: StateFlow<Int> = FocusTimerService.totalSecondsFlow
    val elapsedSeconds: StateFlow<Int> = FocusTimerService.elapsedSecondsFlow
    val activeMode: StateFlow<SessionMode> = FocusTimerService.activeModeFlow
    val activeGoalTitle: StateFlow<String?> = FocusTimerService.activeGoalTitleFlow
    val lastCompletionSummary: StateFlow<FocusCompletionSummary?> = FocusTimerService.lastCompletionSummaryFlow

    private val _isAddGoalDialogOpen = MutableStateFlow(false)
    val isAddGoalDialogOpen: StateFlow<Boolean> = _isAddGoalDialogOpen.asStateFlow()

    private val _interruptedMessage = MutableStateFlow<String?>(null)
    val interruptedMessage: StateFlow<String?> = _interruptedMessage.asStateFlow()

    fun dismissInterruptedMessage() {
        _interruptedMessage.value = null
    }

    fun restoreRunningSessionIfNeeded(context: Context) {
        val prefs = preferences ?: return
        if (timerStatus.value != TimerStatus.IDLE) return
        viewModelScope.launch {
            val saved = prefs.activeFocusSessionFlow.first()
            when (val decision = FocusSessionRestorer.decide(saved, SystemClock.elapsedRealtime())) {
                FocusRestoreDecision.None -> Unit
                is FocusRestoreDecision.InterruptedByReboot -> {
                    prefs.clearActiveFocusSession()
                    _interruptedMessage.value =
                        "Your device rebooted during your focus session, so no minutes were earned."
                }
                is FocusRestoreDecision.ResumeStopwatch -> {
                    _focusMode.value = FocusMode.STOPWATCH
                    FocusTimerService.startStopwatch(
                        context = context,
                        sessionId = decision.session.sessionId,
                        startDate = decision.session.startDate,
                        startElapsedRealtime = decision.session.startElapsedRealtime,
                        startWallClockMillis = decision.session.startWallClockMillis,
                        linkedGoalId = decision.session.linkedGoalId,
                        linkedGoalTitle = decision.session.linkedGoalTitle
                    )
                }
                is FocusRestoreDecision.AutoCompleteStopwatch -> {
                    prefs.clearActiveFocusSession()
                }
                is FocusRestoreDecision.ResumeCountdown -> {
                    _focusMode.value = FocusMode.TIMER
                    val remainingMins = (decision.remainingSeconds / 60).coerceAtLeast(1)
                    FocusTimerService.start(
                        context = context,
                        durationMinutes = remainingMins,
                        sessionId = decision.session.sessionId,
                        linkedGoalId = decision.session.linkedGoalId,
                        linkedGoalTitle = decision.session.linkedGoalTitle
                    )
                }
                is FocusRestoreDecision.AutoCompleteCountdown -> {
                    prefs.clearActiveFocusSession()
                }
            }
        }
    }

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
            val id = studyGoalRepository?.addGoal(
                title = title.trim(),
                targetMinutes = targetMinutes,
                category = category,
                date = currentDate
            )
            if (id != null && id > 0) {
                setLinkedGoal(id, title.trim())
            }
            closeAddGoalDialog()
        }
    }

    fun deleteStudyGoal(goalId: Long) {
        viewModelScope.launch {
            studyGoalRepository?.deleteGoal(goalId)
            if (_linkedGoalId.value == goalId) {
                setLinkedGoal(null, null)
            }
        }
    }

    fun setLinkedGoal(goalId: Long?, title: String?) {
        _linkedGoalId.value = goalId
        _linkedGoalTitle.value = title
    }

    fun selectMode(mode: FocusMode) {
        if (timerStatus.value == TimerStatus.IDLE || timerStatus.value == TimerStatus.COMPLETED) {
            _focusMode.value = mode
            preferences?.let { prefs ->
                viewModelScope.launch { prefs.setLastFocusMode(mode) }
            }
        }
    }

    fun selectDuration(minutes: Int) {
        if (timerStatus.value == TimerStatus.IDLE || timerStatus.value == TimerStatus.COMPLETED) {
            _selectedDuration.value = minutes.coerceIn(0, FocusSession.MAX_DURATION_MINUTES)
        }
    }

    fun startSession(context: Context) {
        if (timerStatus.value == TimerStatus.RUNNING || timerStatus.value == TimerStatus.PAUSED) return
        if (_focusMode.value == FocusMode.STOPWATCH) {
            startStopwatchSession(context)
            return
        }
        val duration = _selectedDuration.value
        if (!FocusSession.isValidDuration(duration)) return
        viewModelScope.launch {
            val sessionId = focusRepository.startSession(duration, todayProvider.currentDateString())
            FocusTimerService.start(
                context = context,
                durationMinutes = duration,
                sessionId = sessionId,
                linkedGoalId = _linkedGoalId.value,
                linkedGoalTitle = _linkedGoalTitle.value
            )
        }
    }

    private fun startStopwatchSession(context: Context) {
        viewModelScope.launch {
            val startDate = todayProvider.currentDateString()
            val sessionId = focusRepository.startSession(0, startDate)
            FocusTimerService.startStopwatch(
                context = context,
                sessionId = sessionId,
                startDate = startDate,
                linkedGoalId = _linkedGoalId.value,
                linkedGoalTitle = _linkedGoalTitle.value
            )
        }
    }

    fun stopAndFinishStopwatch(context: Context) {
        FocusTimerService.stopAndFinish(context)
    }

    fun acknowledgeCompletion() {
        FocusTimerService.acknowledgeCompletion()
    }

    fun pauseSession(context: Context) {
        FocusTimerService.pause(context)
    }

    fun resumeSession(context: Context) {
        FocusTimerService.resume(context)
    }

    fun cancelSession(context: Context) {
        FocusTimerService.cancel(context)
    }
}
