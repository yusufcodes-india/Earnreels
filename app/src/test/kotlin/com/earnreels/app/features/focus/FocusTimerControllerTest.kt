package com.earnreels.app.features.focus

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerControllerTest {

    @Test
    fun `finishAndStop awaits completion persistence before stopping service`() = runTest {
        var nowMs = 1_000L
        val controller = FocusTimerController { nowMs }
        controller.start(durationMinutes = 15)

        val events = mutableListOf<String>()
        controller.finishAndStop(
            persistCompletion = {
                delay(25)
                events.add("persisted")
            },
            onStopService = {
                events.add("stopped")
            }
        )

        assertEquals(listOf("persisted", "stopped"), events)
        assertEquals(TimerStatus.COMPLETED, controller.status)
    }

    @Test
    fun `pause and resume guards reject invalid state transitions`() {
        var nowMs = 10_000L
        val controller = FocusTimerController { nowMs }

        // Cannot pause or resume from IDLE
        assertFalse(controller.pause())
        assertFalse(controller.resume())

        controller.start(durationMinutes = 25)
        assertEquals(TimerStatus.RUNNING, controller.status)
        // Cannot resume while already running
        assertFalse(controller.resume())

        // Advance 60 seconds, pause succeeds and cannot pause twice
        nowMs += 60_000L
        assertTrue(controller.pause())
        assertEquals(TimerStatus.PAUSED, controller.status)
        assertEquals(24 * 60, controller.remainingSeconds)
        assertFalse(controller.pause())

        // Resume succeeds from PAUSED and preserves remaining seconds
        assertTrue(controller.resume())
        assertEquals(TimerStatus.RUNNING, controller.status)
        assertEquals(24 * 60, controller.remainingSeconds)
    }

    @Test
    fun `onServiceDestroyed resets running or paused state to IDLE`() {
        val controller = FocusTimerController { 0L }
        controller.start(15)
        assertEquals(TimerStatus.RUNNING, controller.status)

        controller.onServiceDestroyed()
        assertEquals(TimerStatus.IDLE, controller.status)
    }
}
