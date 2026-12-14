package com.earnreels.app.blocking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4QuickToggleTest {

    @Test
    fun `updateEnabledServicesList preserves other services and is idempotent`() {
        val other1 = "com.talkback/com.google.android.marvin.talkback.TalkBackService"
        val other2 = "com.example.password/.AutofillHelper"
        val earnReels = "com.earnreels.app/com.earnreels.app.blocking.ReelsBlockerService"

        // Enable when empty
        assertEquals(earnReels, AccessibilitySecureToggle.updateEnabledServicesList("", earnReels, true))

        // Enable alongside other services -> preserves order, appends EarnReels
        val withOthers = "$other1:$other2"
        val enabled = AccessibilitySecureToggle.updateEnabledServicesList(withOthers, earnReels, true)
        assertEquals("$other1:$other2:$earnReels", enabled)

        // Idempotent second enable
        assertEquals(enabled, AccessibilitySecureToggle.updateEnabledServicesList(enabled, earnReels, true))

        // Disable removes only EarnReels (and short form) while keeping other1 and other2
        val disabled = AccessibilitySecureToggle.updateEnabledServicesList(enabled, earnReels, false)
        assertEquals("$other1:$other2", disabled)

        // Short-form component name is also removed cleanly
        val shortForm = "com.earnreels.app/.blocking.ReelsBlockerService"
        val disabledFromShort = AccessibilitySecureToggle.updateEnabledServicesList(
            "$other1:$shortForm:$other2",
            earnReels,
            false
        )
        assertEquals("$other1:$other2", disabledFromShort)
    }

    @Test
    fun `adbGrantCommand formats package name accurately`() {
        assertEquals(
            "adb shell pm grant com.earnreels.app android.permission.WRITE_SECURE_SETTINGS",
            AccessibilitySecureToggle.adbGrantCommand("com.earnreels.app")
        )
    }

    @Test
    fun `payment pause scheduler computes resume timestamp and expiry accurately`() {
        val now = 1_000_000L
        val resumeAt = PaymentPauseScheduler.computeResumeTimestamp(now, 15)
        assertEquals(1_000_000L + 15 * 60_000L, resumeAt)

        assertFalse(PaymentPauseScheduler.isPauseExpired(null, now))
        assertFalse(PaymentPauseScheduler.isPauseExpired(resumeAt, now + 10 * 60_000L))
        assertTrue(PaymentPauseScheduler.isPauseExpired(resumeAt, resumeAt))
        assertTrue(PaymentPauseScheduler.isPauseExpired(resumeAt, resumeAt + 1_000L))
    }
}
