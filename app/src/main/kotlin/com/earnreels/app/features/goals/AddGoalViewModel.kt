package com.earnreels.app.features.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoalCategory
import kotlinx.coroutines.launch

class AddGoalViewModel(
    private val repository: StudyGoalRepository
) : ViewModel() {

    var title: String = ""
    var minutes: String = ""
    var category: StudyGoalCategory = StudyGoalCategory.STUDY

    fun save(onSaved: () -> Unit) {
        val mins = minutes.toIntOrNull() ?: return
        viewModelScope.launch {
            repository.addGoal(
                title = title,
                targetMinutes = mins,
                category = category
            )
            onSaved()
        }
    }
}
