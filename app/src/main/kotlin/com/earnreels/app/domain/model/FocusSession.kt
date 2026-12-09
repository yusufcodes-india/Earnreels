package com.earnreels.app.domain.model

enum class FocusMode {
    TIMER,
    STOPWATCH
}

enum class SessionMode {
    COUNTDOWN,
    COUNT_UP
}

data class FocusSession(
    val id: Long = 0,
    val durationMinutes: Int,
    val startedAt: Long,
    val completedAt: Long? = null,
    val isCompleted: Boolean = false,
    val earnedReelsMinutes: Int = 0
) {
    companion object {
        val PRESET_DURATIONS = listOf(15, 25, 45, 60)
        const val MIN_DURATION_MINUTES = 1
        const val MAX_DURATION_MINUTES = 419 // 6h 59m
        const val DEFAULT_DURATION = 25

        fun isValidDuration(minutes: Int): Boolean {
            return minutes in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES
        }
    }
}
