package com.earnreels.app.features.goals

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.preferences.GoalReminderConfig
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.remote.GoogleTasksSyncManager
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.StudyGoalCategory
import com.earnreels.app.notifications.GoalReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AddGoalViewModel(
    private val repository: StudyGoalRepository,
    private val preferences: UserPreferences? = null,
    private val todayProvider: TodayProvider = TodayProvider.shared,
    private val appContext: Context? = null
) : ViewModel() {

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _targetMinutes = MutableStateFlow(25)
    val targetMinutes: StateFlow<Int> = _targetMinutes.asStateFlow()

    private val _selectedCategoryLabel = MutableStateFlow(StudyGoalCategory.STUDY.displayName)
    val selectedCategoryLabel: StateFlow<String> = _selectedCategoryLabel.asStateFlow()

    private val _isCustomSelected = MutableStateFlow(false)
    val isCustomSelected: StateFlow<Boolean> = _isCustomSelected.asStateFlow()

    private val _customCategoryInput = MutableStateFlow("")
    val customCategoryInput: StateFlow<String> = _customCategoryInput.asStateFlow()

    val customCategories: StateFlow<List<String>> = (preferences?.customGoalCategoriesFlow
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()))
        ?: MutableStateFlow(emptyList())

    private val _titleError = MutableStateFlow<String?>(null)
    val titleError: StateFlow<String?> = _titleError.asStateFlow()

    private val _durationError = MutableStateFlow<String?>(null)
    val durationError: StateFlow<String?> = _durationError.asStateFlow()

    private val _customCategoryError = MutableStateFlow<String?>(null)
    val customCategoryError: StateFlow<String?> = _customCategoryError.asStateFlow()

    private val _reminderEnabled = MutableStateFlow(false)
    val reminderEnabled: StateFlow<Boolean> = _reminderEnabled.asStateFlow()

    private val _reminderHour = MutableStateFlow(19)
    val reminderHour: StateFlow<Int> = _reminderHour.asStateFlow()

    private val _reminderMinute = MutableStateFlow(0)
    val reminderMinute: StateFlow<Int> = _reminderMinute.asStateFlow()

    fun setReminderEnabled(enabled: Boolean) {
        _reminderEnabled.value = enabled
    }

    fun setReminderTime(hour: Int, minute: Int) {
        _reminderHour.value = hour.coerceIn(0, 23)
        _reminderMinute.value = minute.coerceIn(0, 59)
    }

    fun updateTitle(value: String) {
        _title.value = value
        if (_titleError.value != null && value.trim().isNotEmpty()) {
            _titleError.value = null
        }
    }

    fun updateTargetMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, FocusSession.MAX_DURATION_MINUTES)
        _targetMinutes.value = clamped
        if (_durationError.value != null && FocusSession.isValidDuration(clamped)) {
            _durationError.value = null
        }
    }

    fun selectCategory(label: String) {
        _isCustomSelected.value = false
        _selectedCategoryLabel.value = label
        _customCategoryError.value = null
    }

    fun selectCustomCategoryOption() {
        _isCustomSelected.value = true
        _selectedCategoryLabel.value = CUSTOM_OPTION_LABEL
        _customCategoryError.value = null
    }

    fun updateCustomCategoryInput(value: String) {
        _customCategoryInput.value = value
        if (_customCategoryError.value != null) {
            _customCategoryError.value = GoalCategoryValidator.validateCustomCategoryInput(value)
        }
    }

    fun selectSavedCustomSuggestion(label: String) {
        _customCategoryInput.value = label
        _customCategoryError.value = null
    }

    fun deleteCustomCategory(label: String) {
        viewModelScope.launch {
            preferences?.removeCustomGoalCategory(label)
            if (_customCategoryInput.value.equals(label, ignoreCase = true)) {
                _customCategoryInput.value = ""
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        val trimmedTitle = _title.value.trim()
        val mins = _targetMinutes.value
        val customActive = _isCustomSelected.value
        val customInput = _customCategoryInput.value.trim()

        val titleErr = if (trimmedTitle.isEmpty()) "Enter a goal title" else null
        val durationErr = if (!FocusSession.isValidDuration(mins)) {
            "Select at least 1 minute"
        } else null
        val customErr = if (customActive) {
            GoalCategoryValidator.validateCustomCategoryInput(customInput)
        } else null

        _titleError.value = titleErr
        _durationError.value = durationErr
        _customCategoryError.value = customErr

        if (titleErr != null || durationErr != null || customErr != null) {
            return
        }

        val resolvedLabel = if (customActive) customInput else _selectedCategoryLabel.value
        val matchedDefault = StudyGoalCategory.fromStored(resolvedLabel)
        val remEnabled = _reminderEnabled.value
        val remHour = _reminderHour.value
        val remMinute = _reminderMinute.value

        viewModelScope.launch {
            if (customActive) {
                preferences?.addCustomGoalCategory(customInput)
            }
            val goalId = repository.addGoal(
                title = trimmedTitle,
                targetMinutes = mins,
                category = matchedDefault ?: StudyGoalCategory.OTHER,
                date = todayProvider.currentDateString(),
                categoryLabel = resolvedLabel
            )
            if (remEnabled) {
                preferences?.setGoalReminder(
                    goalId,
                    GoalReminderConfig(hour = remHour, minute = remMinute, enabled = true)
                )
                appContext?.let { ctx ->
                    GoalReminderScheduler.schedule(ctx, goalId, trimmedTitle, remHour, remMinute)
                }
            }
            if (preferences != null) {
                launch {
                    GoogleTasksSyncManager(preferences, repository).pushGoalCreated(
                        goalId = goalId,
                        title = trimmedTitle,
                        targetMinutes = mins
                    )
                }
            }
            resetForm()
            onSaved()
        }
    }

    fun resetForm() {
        _title.value = ""
        _targetMinutes.value = 25
        _selectedCategoryLabel.value = StudyGoalCategory.STUDY.displayName
        _isCustomSelected.value = false
        _customCategoryInput.value = ""
        _titleError.value = null
        _durationError.value = null
        _customCategoryError.value = null
        _reminderEnabled.value = false
        _reminderHour.value = 19
        _reminderMinute.value = 0
    }

    companion object {
        const val CUSTOM_OPTION_LABEL = "Custom..."
        val GOAL_DURATION_PRESETS = listOf(25, 45, 60, 90, 120)
        val HEALTH_EXAMPLE_TITLES = listOf("Meditate", "Stretch", "Walk", "Workout")
    }
}
