package com.earnreels.app.blocking

/**
 * Pure thread-safe cooldown and recursion-depth guards for ReelsBlockerService.
 */
class BlockerGuard(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val maxDepth: Int = DEFAULT_MAX_NODE_DEPTH
) {
    @Volatile
    private var lastTriggerElapsedMs: Long = Long.MIN_VALUE
    private val lock = Any()

    fun tryAcquireTrigger(nowElapsedMs: Long): Boolean {
        synchronized(lock) {
            if (lastTriggerElapsedMs != Long.MIN_VALUE && (nowElapsedMs - lastTriggerElapsedMs) < cooldownMs) {
                return false
            }
            lastTriggerElapsedMs = nowElapsedMs
            return true
        }
    }

    fun isDepthAllowed(depth: Int): Boolean = depth in 0..maxDepth

    fun reset() {
        synchronized(lock) {
            lastTriggerElapsedMs = Long.MIN_VALUE
        }
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 2000L
        const val DEFAULT_MAX_NODE_DEPTH = 25
    }
}
