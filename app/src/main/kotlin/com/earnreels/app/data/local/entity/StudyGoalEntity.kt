package com.earnreels.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.earnreels.app.domain.model.StudyGoal
import com.earnreels.app.domain.model.StudyGoalCategory

@Entity(tableName = "study_goals")
data class StudyGoalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val targetMinutes: Int,
    val completedMinutes: Int = 0,
    val date: String, // YYYY-MM-DD
    val category: String = StudyGoalCategory.STUDY.name,
    val isCompleted: Boolean = false
) {
    fun toDomain(): StudyGoal {
        val matched = StudyGoalCategory.fromStored(category)
        return StudyGoal(
            id = id,
            title = title,
            targetMinutes = targetMinutes,
            completedMinutes = completedMinutes,
            date = date,
            category = matched ?: StudyGoalCategory.OTHER,
            categoryLabel = matched?.displayName ?: category.ifBlank { StudyGoalCategory.STUDY.displayName },
            isCompleted = isCompleted
        )
    }

    companion object {
        fun fromDomain(model: StudyGoal): StudyGoalEntity {
            val matched = StudyGoalCategory.fromStored(model.categoryLabel)
            val storedCategory = matched?.name ?: model.categoryLabel.ifBlank { model.category.name }
            return StudyGoalEntity(
                id = model.id,
                title = model.title,
                targetMinutes = model.targetMinutes,
                completedMinutes = model.completedMinutes,
                date = model.date,
                category = storedCategory,
                isCompleted = model.isCompleted
            )
        }
    }
}
