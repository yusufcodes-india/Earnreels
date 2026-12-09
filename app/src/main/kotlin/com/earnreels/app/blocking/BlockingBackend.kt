package com.earnreels.app.blocking

import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.domain.model.BlockingMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

interface BlockingBackend {
    val mode: BlockingMode
    fun start()
    fun stop()
    fun isActive(): Boolean
}

/**
 * Shared allowance-checking, 60-second consumption ticker, and 2-second cooldown blocker trigger
 * used by both Precise (Accessibility) and Lite (UsageStats) backends.
 */
class BlockingSessionCoordinator(
    private val rewardsRepo: RewardsRepository,
    private val blockerGuard: BlockerGuard,
    private val scope: CoroutineScope,
    private val elapsedRealtimeMs: () -> Long,
    private val todayProvider: TodayProvider = TodayProvider.shared,
    private val onTriggerBlocker: () -> Unit
) {
    private var tickerJob: Job? = null

    @Volatile
    var isWatchingMeteredTarget: Boolean = false
        private set

    suspend fun evaluateTarget(isTarget: Boolean, dailyCap: Int) {
        if (!isTarget) {
            stopTicker()
            return
        }

        val today = todayProvider.currentDateString()
        val currentAllowance = rewardsRepo.getAllowanceForDateSync(today, dailyCap)
        if (currentAllowance.currentAllowanceMinutes <= 0) {
            triggerWithCooldown()
        } else if (!isWatchingMeteredTarget) {
            startTicker(today)
        }
    }

    fun triggerWithCooldown(): Boolean {
        if (!blockerGuard.tryAcquireTrigger(elapsedRealtimeMs())) {
            return false
        }
        stopTicker()
        scope.launch(Dispatchers.Main) {
            onTriggerBlocker()
        }
        return true
    }

    private fun startTicker(date: String) {
        isWatchingMeteredTarget = true
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.IO) {
            while (isWatchingMeteredTarget) {
                delay(60_000L)
                if (!isWatchingMeteredTarget) break
                val hasRemaining = rewardsRepo.deductMinutes(date, 1)
                if (!hasRemaining) {
                    triggerWithCooldown()
                    break
                }
            }
        }
    }

    fun stopTicker() {
        isWatchingMeteredTarget = false
        tickerJob?.cancel()
        tickerJob = null
    }
}
