package com.earnreels.app.features.settings

object GoalsLimitsValidator {

    const val MIN_STEPS = 3_000
    const val MAX_STEPS = 30_000
    const val STEPS_STEP = 500

    const val MIN_SLEEP_MINUTES = 300 // 5h
    const val MAX_SLEEP_MINUTES = 720 // 12h
    const val SLEEP_STEP_MINUTES = 15

    const val MIN_TOLERANCE_MINUTES = 10
    const val MAX_TOLERANCE_MINUTES = 90
    const val TOLERANCE_STEP_MINUTES = 5

    const val MIN_DAILY_CAP_MINUTES = 10
    const val MAX_DAILY_CAP_MINUTES = 120
    const val DAILY_CAP_STEP_MINUTES = 5

    val STEP_PRESETS = listOf(6_000, 8_000, 10_000, 12_000)
    val BEDTIME_PRESETS = listOf(22 to 0, 22 to 30, 23 to 0, 0 to 0)
    val SLEEP_PRESETS = listOf(360, 420, 480, 540)
    val TOLERANCE_PRESETS = listOf(15, 30, 45, 60)
    val DAILY_CAP_PRESETS = listOf(15, 30, 45, 60)

    fun validateSteps(steps: Int?): String? {
        if (steps == null) return "Enter a valid step goal"
        if (steps !in MIN_STEPS..MAX_STEPS) {
            return "Steps must be between %,d and %,d".format(MIN_STEPS, MAX_STEPS)
        }
        return null
    }

    fun validateBedtime(hour: Int, minute: Int): String? {
        if (hour !in 0..23 || minute !in 0..59) {
            return "Enter a valid time of day"
        }
        return null
    }

    fun validateMinSleepMinutes(minutes: Int): String? {
        if (minutes !in MIN_SLEEP_MINUTES..MAX_SLEEP_MINUTES) {
            return "Minimum sleep must be between 5h and 12h"
        }
        if (minutes % SLEEP_STEP_MINUTES != 0) {
            return "Sleep duration must be in 15-minute increments"
        }
        return null
    }

    fun validateToleranceMinutes(minutes: Int): String? {
        if (minutes !in MIN_TOLERANCE_MINUTES..MAX_TOLERANCE_MINUTES) {
            return "Tolerance must be between $MIN_TOLERANCE_MINUTES and $MAX_TOLERANCE_MINUTES min"
        }
        if (minutes % TOLERANCE_STEP_MINUTES != 0) {
            return "Tolerance must be in $TOLERANCE_STEP_MINUTES-minute steps"
        }
        return null
    }

    fun validateDailyCapMinutes(minutes: Int): String? {
        if (minutes !in MIN_DAILY_CAP_MINUTES..MAX_DAILY_CAP_MINUTES) {
            return "Daily cap must be between $MIN_DAILY_CAP_MINUTES and $MAX_DAILY_CAP_MINUTES min"
        }
        if (minutes % DAILY_CAP_STEP_MINUTES != 0) {
            return "Daily cap must be in $DAILY_CAP_STEP_MINUTES-minute steps"
        }
        return null
    }
}
