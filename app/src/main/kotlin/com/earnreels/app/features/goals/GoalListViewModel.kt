package com.earnreels.app.features.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import java.time.LocalDate

class GoalListViewModel(
    private val repository: StudyGoalRepository
) : ViewModel() {

    private val _date = MutableStateFlow(LocalDate.now().toString())
    val date: StateFlow<String> = _date

    // Expose a flow of goals for the chosen date
    val goals: StateFlow<List<StudyGoal>> = _date
        .flatMapLatest { repository.getGoalsForDate(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun deleteGoal(id: Long) {
        viewModelScope.launch { repository.deleteGoal(id) }
    }
}
