package com.earnreels.app.domain.usecase

import com.earnreels.app.domain.model.HabitRewardType

/**
 * Pure business logic use case for computing EarnReels reward currency.
 * Focus reward rules (piecewise linear with integer arithmetic, capped at 20 min/session):
 * - < 10 min: 0 min
 * - 10..15 min: 2..3 min (10->2, 15->3)
 * - 15..25 min: 3..5 min (15->3, 25->5)
 * - 25..45 min: 5..8 min (25->5, 45->8)
 * - 45..60 min: 8..10 min (45->8, 60->10)
 * - > 60 min: 10 + (minutes - 60) / 6, capped at 20 min
 */
class CalculateRewardUseCase {

    fun forFocusSession(durationMinutes: Int): Int {
        return when {
            durationMinutes < 10 -> 0
            durationMinutes < 15 -> 2 + (durationMinutes - 10) / 5
            durationMinutes < 25 -> 3 + ((durationMinutes - 15) * 2) / 10
            durationMinutes < 45 -> 5 + ((durationMinutes - 25) * 3) / 20
            durationMinutes < 60 -> 8 + ((durationMinutes - 45) * 2) / 15
            else -> minOf(MAX_FOCUS_SESSION_REWARD, 10 + (durationMinutes - 60) / 6)
        }
    }

    fun forHabitType(type: HabitRewardType): Int {
        return type.defaultMinutes
    }

    fun forStreakMilestone(days: Int): Int {
        return when (days) {
            3 -> 10
            7 -> 20
            else -> 0
        }
    }

    /**
     * Calculates the actual awarded minutes respecting the remaining cap.
     */
    fun applyCap(requestedMinutes: Int, currentEarnedToday: Int, maxDailyCap: Int = 30): Int {
        val safeRequested = requestedMinutes.coerceAtLeast(0)
        val remainingCap = (maxDailyCap - currentEarnedToday).coerceAtLeast(0)
        return minOf(safeRequested, remainingCap)
    }

    companion object {
        const val MAX_FOCUS_SESSION_REWARD = 20
    }
}
