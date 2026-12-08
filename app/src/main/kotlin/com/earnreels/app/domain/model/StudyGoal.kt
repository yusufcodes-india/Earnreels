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

enum class StudyGoalCategory(val displayName: String, val iconEmoji: String) {
    STUDY("Study", "📚"),
    LECTURE("Lecture", "🎓"),
    LESSON("Lesson", "📖"),
    ASSIGNMENT("Assignment", "✍️"),
    REVISION("Revision", "🔄"),
    READING("Reading", "📕"),
    PROJECT("Project", "🛠️"),
    PRACTICE("Practice", "🧩"),
    OTHER("Other", "🎯");

    companion object {
        val DEFAULT_OPTIONS: List<StudyGoalCategory> = listOf(
            STUDY,
            LECTURE,
            LESSON,
            ASSIGNMENT,
            REVISION,
            READING,
            PROJECT,
            PRACTICE
        )

        fun fromStored(raw: String): StudyGoalCategory? {
            val trimmed = raw.trim()
            return entries.firstOrNull {
                it.name.equals(trimmed, ignoreCase = true) ||
                    it.displayName.equals(trimmed, ignoreCase = true)
            }
        }
    }
}
