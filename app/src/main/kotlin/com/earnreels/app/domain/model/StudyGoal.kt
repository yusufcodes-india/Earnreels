package com.earnreels.app.domain.model

data class StudyGoal(
    val id: Long = 0,
    val title: String,
    val targetMinutes: Int,
    val completedMinutes: Int = 0,
    val date: String, // YYYY-MM-DD
    val category: StudyGoalCategory = StudyGoalCategory.STUDY,
    val categoryLabel: String = category.displayName,
    val isCompleted: Boolean = false
) {
    val remainingMinutes: Int
        get() = (targetMinutes - completedMinutes).coerceAtLeast(0)

    val progress: Float
        get() = if (targetMinutes > 0) (completedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class StudyGoalCategory(val displayName: String) {
    STUDY("Study"),
    HEALTH("Health"),
    OTHER("Other");

    companion object {
        val DEFAULT_OPTIONS: List<StudyGoalCategory> = listOf(
            STUDY,
            HEALTH
        )

        private val LEGACY_STUDY_NAMES = setOf(
            "STUDY",
            "LECTURE",
            "LESSON",
            "ASSIGNMENT",
            "REVISION",
            "READING",
            "PROJECT",
            "PRACTICE"
        )

        fun fromStored(raw: String): StudyGoalCategory? {
            val trimmed = raw.trim()
            val upper = trimmed.uppercase()
            return when {
                upper in LEGACY_STUDY_NAMES -> STUDY
                upper == "HEALTH" -> HEALTH
                upper == "OTHER" -> OTHER
                else -> null
            }
        }
    }
}
