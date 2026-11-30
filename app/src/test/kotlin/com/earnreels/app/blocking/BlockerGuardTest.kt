package com.earnreels.app.blocking

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockerGuardTest {

    @Test
    fun `cooldown suppresses rapid triggers within 2000ms and allows after cooldown`() {
        val guard = BlockerGuard(cooldownMs = 2000L)

        assertTrue(guard.tryAcquireTrigger(nowElapsedMs = 1_000L))
        assertFalse(guard.tryAcquireTrigger(nowElapsedMs = 1_500L))
        assertFalse(guard.tryAcquireTrigger(nowElapsedMs = 2_999L))
        assertTrue(guard.tryAcquireTrigger(nowElapsedMs = 3_000L))
    }

    @Test
    fun `depth guard bounds recursion at MAX_NODE_DEPTH`() {
        val guard = BlockerGuard(maxDepth = 25)

        assertTrue(guard.isDepthAllowed(0))
        assertTrue(guard.isDepthAllowed(25))
        assertFalse(guard.isDepthAllowed(26))
        assertFalse(guard.isDepthAllowed(-1))
    }
}
