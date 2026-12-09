package com.earnreels.app.features.focus

import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.SessionMode

/**
 * Pure monotonic state machine for FocusTimerService so state transitions,
 * pause/resume guards, count-up elapsed calculation, and completion-before-stop ordering
 * are directly unit-testable.
 */
class FocusTimerController(
    private val elapsedRealtimeMs: () -> Long
) {
    var status: TimerStatus = TimerStatus.IDLE
        private set
    var mode: SessionMode = SessionMode.COUNTDOWN
        private set
    var totalSeconds: Int = 25 * 60
        private set
    var remainingSeconds: Int = 25 * 60
        private set
    var targetEndTimeRealtime: Long = 0L
        private set
    var startElapsedRealtime: Long = 0L
        private set
    var startWallClockMillis: Long = 0L
        private set
    var elapsedSeconds: Int = 0
        private set

    fun start(durationMinutes: Int) {
        mode = SessionMode.COUNTDOWN
        totalSeconds = durationMinutes.coerceAtLeast(1) * 60
        remainingSeconds = totalSeconds
        startElapsedRealtime = elapsedRealtimeMs()
        targetEndTimeRealtime = startElapsedRealtime + remainingSeconds * 1000L
        elapsedSeconds = 0
        status = TimerStatus.RUNNING
    }

    fun startCountUp(
        initialStartElapsedRealtime: Long = elapsedRealtimeMs(),
        initialStartWallClockMillis: Long = System.currentTimeMillis()
    ) {
        mode = SessionMode.COUNT_UP
        startElapsedRealtime = initialStartElapsedRealtime
        startWallClockMillis = initialStartWallClockMillis
        totalSeconds = MAX_STOPWATCH_SECONDS
        remainingSeconds = MAX_STOPWATCH_SECONDS
        elapsedSeconds = ((elapsedRealtimeMs() - startElapsedRealtime) / 1000L)
            .toInt()
            .coerceIn(0, MAX_STOPWATCH_SECONDS)
        status = TimerStatus.RUNNING
    }

    fun tick(): Int {
        if (status != TimerStatus.RUNNING) {
            return if (mode == SessionMode.COUNT_UP) elapsedSeconds else remainingSeconds
        }
        val now = elapsedRealtimeMs()
        return if (mode == SessionMode.COUNT_UP) {
            elapsedSeconds = ((now - startElapsedRealtime) / 1000L)
                .toInt()
                .coerceIn(0, MAX_STOPWATCH_SECONDS)
            elapsedSeconds
        } else {
            remainingSeconds = ((targetEndTimeRealtime - now + 999) / 1000).toInt().coerceAtLeast(0)
            remainingSeconds
        }
    }

    fun hasReachedStopwatchCap(): Boolean {
        return mode == SessionMode.COUNT_UP && tick() >= MAX_STOPWATCH_SECONDS
    }

    fun pause(): Boolean {
        if (mode == SessionMode.COUNT_UP || status != TimerStatus.RUNNING) return false
        tick()
        status = TimerStatus.PAUSED
        return true
    }

    fun resume(): Boolean {
        if (mode == SessionMode.COUNT_UP || status != TimerStatus.PAUSED || remainingSeconds <= 0) return false
        targetEndTimeRealtime = elapsedRealtimeMs() + remainingSeconds * 1000L
        status = TimerStatus.RUNNING
        return true
    }

    fun cancel() {
        status = TimerStatus.IDLE
        remainingSeconds = totalSeconds
        elapsedSeconds = 0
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

    companion object {
        const val MAX_STOPWATCH_SECONDS = FocusSession.MAX_DURATION_MINUTES * 60
    }
}
