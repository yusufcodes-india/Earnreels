package com.earnreels.app.domain.usecase

import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.HabitRewardType
import java.time.Clock
import java.time.LocalDate

class CompleteFocusSessionUseCase(
    private val focusRepository: FocusRepository,
    private val rewardsRepository: RewardsRepository,
    private val streakRepository: StreakRepository,
    private val studyGoalRepository: StudyGoalRepository? = null,
    private val calculateRewardUseCase: CalculateRewardUseCase = CalculateRewardUseCase(),
    private val clock: Clock = Clock.systemDefaultZone()
) {

    suspend operator fun invoke(
        sessionId: Long,
        durationMinutes: Int,
        linkedGoalId: Long? = null,
        isStopwatch: Boolean = false,
        sessionDate: String? = null
    ): Int {
        if (focusRepository.isSessionCompleted(sessionId)) {
            return 0
        }

        val targetDate = sessionDate ?: LocalDate.now(clock).toString()
        val safeMinutes = durationMinutes.coerceAtLeast(0)
        val rewardAmount = calculateRewardUseCase.forFocusSession(safeMinutes)

        val awardedMinutes = if (rewardAmount > 0) {
            rewardsRepository.awardReward(
                date = targetDate,
                habitType = if (isStopwatch) {
                    HabitRewardType.FOCUS_STOPWATCH
                } else {
                    HabitRewardType.fromFocusDuration(safeMinutes)
                },
                rewardMinutes = rewardAmount,
                description = if (isStopwatch) {
                    "Stopwatch • $safeMinutes min"
                } else {
                    "Timer • $safeMinutes min"
                },
                allowMultipleSameDay = true
            )
        } else {
            0
        }

        focusRepository.completeSession(
            sessionId = sessionId,
            earnedMinutes = awardedMinutes,
            actualDurationMinutes = safeMinutes
        )

        if (awardedMinutes > 0) {
            streakRepository.recordHabitCompletion(StreakRepository.FOCUS, targetDate)
        }

        if (linkedGoalId != null && linkedGoalId > 0 && safeMinutes > 0) {
            studyGoalRepository?.logProgress(linkedGoalId, safeMinutes)
        }

        return awardedMinutes
    }
}
