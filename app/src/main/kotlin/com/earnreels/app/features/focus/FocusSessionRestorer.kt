package com.earnreels.app.features.focus

import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.SessionMode

data class ActiveFocusSessionState(
    val sessionId: Long,
    val mode: SessionMode,
    val startDate: String,
    val startElapsedRealtime: Long,
    val startWallClockMillis: Long,
    val durationMinutes: Int,
    val linkedGoalId: Long? = null,
    val linkedGoalTitle: String? = null
)

sealed interface FocusRestoreDecision {
    data object None : FocusRestoreDecision
    data class InterruptedByReboot(val session: ActiveFocusSessionState) : FocusRestoreDecision
    data class ResumeStopwatch(val session: ActiveFocusSessionState) : FocusRestoreDecision
    data class AutoCompleteStopwatch(
        val session: ActiveFocusSessionState,
        val elapsedMinutes: Int
    ) : FocusRestoreDecision
    data class ResumeCountdown(
        val session: ActiveFocusSessionState,
        val remainingSeconds: Int
    ) : FocusRestoreDecision
    data class AutoCompleteCountdown(val session: ActiveFocusSessionState) : FocusRestoreDecision
}

object FocusSessionRestorer {

    fun decide(
        activeSession: ActiveFocusSessionState?,
        currentElapsedRealtime: Long
    ): FocusRestoreDecision {
        if (activeSession == null) return FocusRestoreDecision.None

        // If monotonic elapsedRealtime is less than startElapsedRealtime, device rebooted.
        if (currentElapsedRealtime < activeSession.startElapsedRealtime) {
            return FocusRestoreDecision.InterruptedByReboot(activeSession)
        }

        return when (activeSession.mode) {
            SessionMode.COUNT_UP -> {
                val elapsedSec = ((currentElapsedRealtime - activeSession.startElapsedRealtime) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                if (elapsedSec >= FocusTimerController.MAX_STOPWATCH_SECONDS) {
                    FocusRestoreDecision.AutoCompleteStopwatch(
                        session = activeSession,
                        elapsedMinutes = FocusSession.MAX_DURATION_MINUTES
                    )
                } else {
                    FocusRestoreDecision.ResumeStopwatch(activeSession)
                }
            }
            SessionMode.COUNTDOWN -> {
                val targetEndRealtime = activeSession.startElapsedRealtime +
                    activeSession.durationMinutes.coerceAtLeast(1) * 60_000L
                val remainingMs = targetEndRealtime - currentElapsedRealtime
                if (remainingMs <= 0L) {
                    FocusRestoreDecision.AutoCompleteCountdown(activeSession)
                } else {
                    FocusRestoreDecision.ResumeCountdown(
                        session = activeSession,
                        remainingSeconds = ((remainingMs + 999L) / 1000L).toInt()
                    )
                }
            }
        }
    }
}
