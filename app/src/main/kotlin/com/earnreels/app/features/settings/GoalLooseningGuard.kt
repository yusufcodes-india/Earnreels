package com.earnreels.app.features.settings

import com.earnreels.app.domain.model.PendingBedtime
import com.earnreels.app.domain.model.PendingChange
import java.time.LocalDate

object GoalLooseningGuard {

    fun isStepGoalDelayed(currentEffective: Int, proposed: Int): Boolean =
        proposed < currentEffective

    fun isMinSleepDelayed(currentEffectiveMinutes: Int, proposedMinutes: Int): Boolean =
        proposedMinutes < currentEffectiveMinutes

    fun isToleranceDelayed(currentEffectiveMinutes: Int, proposedMinutes: Int): Boolean =
        proposedMinutes > currentEffectiveMinutes

    fun isDailyCapDelayed(currentEffectiveMinutes: Int, proposedMinutes: Int): Boolean =
        proposedMinutes > currentEffectiveMinutes

    fun isBedtimeDelayed(
        currentHour: Int,
        currentMinute: Int,
        proposedHour: Int,
        proposedMinute: Int
    ): Boolean = proposedHour != currentHour || proposedMinute != currentMinute

    fun <T> isPendingDue(pending: PendingChange<T>?, today: LocalDate): Boolean {
        if (pending == null) return false
        return runCatching { !LocalDate.parse(pending.effectiveDate).isAfter(today) }
            .getOrDefault(false)
    }

    fun isPendingBedtimeDue(pending: PendingBedtime?, today: LocalDate): Boolean {
        if (pending == null) return false
        return runCatching { !LocalDate.parse(pending.effectiveDate).isAfter(today) }
            .getOrDefault(false)
    }

    fun <T> resolveEffectiveValue(
        current: T,
        pending: PendingChange<T>?,
        today: LocalDate
    ): T {
        return if (pending != null && isPendingDue(pending, today)) {
            pending.value
        } else {
            current
        }
    }

    fun resolveEffectiveBedtime(
        currentHour: Int,
        currentMinute: Int,
        pending: PendingBedtime?,
        today: LocalDate
    ): Pair<Int, Int> {
        return if (pending != null && isPendingBedtimeDue(pending, today)) {
            pending.hour to pending.minute
        } else {
            currentHour to currentMinute
        }
    }
}
