package com.earnreels.app.blocking

import android.app.usage.UsageEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingDetectionTest {

    @Test
    fun `instagram clips viewer viewId matches reels even when unselected`() {
        assertTrue(
            ReelsScreenDetector.matchesInstagramNode(
                text = null,
                contentDescription = null,
                viewIdResourceName = "com.instagram.android:id/clips_viewer_view_pager",
                isSelected = false
            )
        )
    }

    @Test
    fun `instagram unselected bottom nav reels tab does not false-positive on home feed`() {
        assertFalse(
            ReelsScreenDetector.matchesInstagramNode(
                text = null,
                contentDescription = "Reels",
                viewIdResourceName = "com.instagram.android:id/tab_bar_reels",
                isSelected = false
            )
        )
    }

    @Test
    fun `instagram selected reels tab matches`() {
        assertTrue(
            ReelsScreenDetector.matchesInstagramNode(
                text = null,
                contentDescription = "Reels",
                viewIdResourceName = "com.instagram.android:id/tab_bar_reels",
                isSelected = true
            )
        )
    }

    @Test
    fun `youtube shorts player viewId matches`() {
        assertTrue(
            ReelsScreenDetector.matchesYouTubeNode(
                text = null,
                contentDescription = null,
                viewIdResourceName = "com.google.android.youtube:id/reel_recycler",
                isSelected = false
            )
        )
    }

    @Test
    fun `youtube unselected shorts bottom nav does not false-positive`() {
        assertFalse(
            ReelsScreenDetector.matchesYouTubeNode(
                text = "Shorts",
                contentDescription = "Shorts",
                viewIdResourceName = "com.google.android.youtube:id/pivot_bar_shorts",
                isSelected = false
            )
        )
    }

    @Test
    fun `lite usage detector retains previous foreground package when no new resume event occurs`() {
        val resolved = LiteUsageDetector.resolveForegroundPackageFromEvents(
            events = emptyList(),
            previousPackage = LiteUsageDetector.INSTAGRAM_PACKAGE
        )
        assertEquals(LiteUsageDetector.INSTAGRAM_PACKAGE, resolved)
    }

    @Test
    fun `lite usage detector updates when another app resumes`() {
        val resolved = LiteUsageDetector.resolveForegroundPackageFromEvents(
            events = listOf(
                LiteUsageDetector.INSTAGRAM_PACKAGE to UsageEvents.Event.ACTIVITY_RESUMED,
                "com.google.android.apps.nexuslauncher" to UsageEvents.Event.ACTIVITY_RESUMED
            ),
            previousPackage = LiteUsageDetector.INSTAGRAM_PACKAGE
        )
        assertEquals("com.google.android.apps.nexuslauncher", resolved)
    }

    @Test
    fun `lite usage detector returns null when both events and previous are empty`() {
        assertNull(
            LiteUsageDetector.resolveForegroundPackageFromEvents(
                events = emptyList(),
                previousPackage = null
            )
        )
    }
}
