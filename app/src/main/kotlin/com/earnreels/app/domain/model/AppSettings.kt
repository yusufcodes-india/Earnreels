package com.earnreels.app.domain.model

import java.util.Locale

enum class BlockingMode {
    PRECISE,
    LITE
}

data class PendingChange<T>(
    val value: T,
    val effectiveDate: String
)

data class PendingBedtime(
    val hour: Int,
    val minute: Int,
    val effectiveDate: String
)

data class AppSettings(
    val dailyStepGoal: Int = 8000,
    val targetBedtimeHour: Int = 23,
    val targetBedtimeMinute: Int = 0,
    val bedtimeToleranceMinutes: Int = DEFAULT_BEDTIME_TOLERANCE_MINUTES,
    val minSleepDurationMinutes: Int = 420, // 7 hours
    val dailyReelsCap: Int = DEFAULT_DAILY_CAP,
    val blockingEnabled: Boolean = true,
    val strictModeAppBlocking: Boolean = false,
    val blockingMode: BlockingMode = BlockingMode.PRECISE,
    val liteMeterInstagram: Boolean = true,
    val liteMeterYouTube: Boolean = true,
    val pendingDailyStepGoal: PendingChange<Int>? = null,
    val pendingTargetBedtime: PendingBedtime? = null,
    val pendingBedtimeToleranceMinutes: PendingChange<Int>? = null,
    val pendingMinSleepDurationMinutes: PendingChange<Int>? = null,
    val pendingDailyReelsCap: PendingChange<Int>? = null,
    val isFirstTimeGoalsSetup: Boolean = true
) {
    companion object {
        const val DEFAULT_DAILY_CAP = 30
        const val DEFAULT_BEDTIME_TOLERANCE_MINUTES = 30

        fun formatTime(hour: Int, minute: Int): String {
            val period = if (hour >= 12) "PM" else "AM"
            val displayHour = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            val displayMinute = String.format(Locale.getDefault(), "%02d", minute)
            return "$displayHour:$displayMinute $period"
        }

        fun formatDuration(totalMinutes: Int): String {
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            return if (minutes == 0) "${hours}h" else "${hours}h ${minutes}m"
        }
    }

    val formattedBedtime: String
        get() = formatTime(targetBedtimeHour, targetBedtimeMinute)

    val formattedMinSleep: String
        get() = formatDuration(minSleepDurationMinutes)
}
