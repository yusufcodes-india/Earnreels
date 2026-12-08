package com.earnreels.app.features.focus

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoal
import com.earnreels.app.domain.model.StudyGoalCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FocusViewModel(
    private val focusRepository: FocusRepository,
    private val streakRepository: StreakRepository,
    private val studyGoalRepository: StudyGoalRepository? = null,
    private val todayProvider: TodayProvider = TodayProvider.shared
) : ViewModel() {

    private val _selectedDuration = MutableStateFlow(25)
    val selectedDuration: StateFlow<Int> = _selectedDuration.asStateFlow()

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
    val activeGoalTitle: StateFlow<String?> = FocusTimerService.activeGoalTitleFlow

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

    fun selectDuration(minutes: Int) {
        if (timerStatus.value == TimerStatus.IDLE || timerStatus.value == TimerStatus.COMPLETED) {
            _selectedDuration.value = minutes.coerceIn(0, com.earnreels.app.domain.model.FocusSession.MAX_DURATION_MINUTES)
        }
    }

    fun startSession(context: Context) {
        val duration = _selectedDuration.value
        if (!com.earnreels.app.domain.model.FocusSession.isValidDuration(duration)) return
        viewModelScope.launch {
            val sessionId = focusRepository.startSession(duration)
            FocusTimerService.start(
                context = context,
                durationMinutes = duration,
                sessionId = sessionId,
                linkedGoalId = _linkedGoalId.value,
                linkedGoalTitle = _linkedGoalTitle.value
            )
        }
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
