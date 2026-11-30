package com.earnreels.app.features.focus

/**
 * Pure monotonic state machine for FocusTimerService so state transitions,
 * pause/resume guards, and completion-before-stop ordering are directly unit-testable.
 */
class FocusTimerController(
    private val elapsedRealtimeMs: () -> Long
) {
    var status: TimerStatus = TimerStatus.IDLE
        private set
    var totalSeconds: Int = 25 * 60
        private set
    var remainingSeconds: Int = 25 * 60
        private set
    var targetEndTimeRealtime: Long = 0L
        private set

    fun start(durationMinutes: Int) {
        totalSeconds = durationMinutes.coerceAtLeast(1) * 60
        remainingSeconds = totalSeconds
        targetEndTimeRealtime = elapsedRealtimeMs() + remainingSeconds * 1000L
        status = TimerStatus.RUNNING
    }

    fun tick(): Int {
        if (status != TimerStatus.RUNNING) return remainingSeconds
        val now = elapsedRealtimeMs()
        remainingSeconds = ((targetEndTimeRealtime - now + 999) / 1000).toInt().coerceAtLeast(0)
        return remainingSeconds
    }

    fun pause(): Boolean {
        if (status != TimerStatus.RUNNING) return false
        tick()
        status = TimerStatus.PAUSED
        return true
    }

    fun resume(): Boolean {
        if (status != TimerStatus.PAUSED || remainingSeconds <= 0) return false
        targetEndTimeRealtime = elapsedRealtimeMs() + remainingSeconds * 1000L
        status = TimerStatus.RUNNING
        return true
    }

    fun cancel() {
        status = TimerStatus.IDLE
        remainingSeconds = totalSeconds
    }

    fun onServiceDestroyed() {
        if (status == TimerStatus.RUNNING || status == TimerStatus.PAUSED) {
            status = TimerStatus.IDLE
        }
    }

    /**
     * Persists completion BEFORE transitioning to COMPLETED and invoking [onStopService],
     * preventing service destruction from canceling the reward write.
     */
    suspend fun finishAndStop(
        persistCompletion: suspend () -> Unit,
        onStopService: () -> Unit
    ) {
        try {
            persistCompletion()
        } finally {
            status = TimerStatus.COMPLETED
            onStopService()
        }
    }
}
