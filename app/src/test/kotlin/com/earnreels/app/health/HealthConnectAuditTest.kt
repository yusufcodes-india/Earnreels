package com.earnreels.app.health

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class HealthConnectAuditTest {

    @Test
    fun `permission check returns false instead of crashing when Health Connect throws`() = runTest {
        val required = setOf("READ_STEPS", "READ_SLEEP")

        val failed = SleepSessionSelector.checkPermissionsSafely(required) {
            throw SecurityException("Health Connect updating")
        }
        assertFalse(failed)

        val partial = SleepSessionSelector.checkPermissionsSafely(required) {
            setOf("READ_STEPS")
        }
        assertFalse(partial)

        val granted = SleepSessionSelector.checkPermissionsSafely(required) {
            setOf("READ_STEPS", "READ_SLEEP")
        }
        assertTrue(granted)
    }

    @Test
    fun `fragmented sleep segments within 60 minutes are merged`() {
        val part1Start = Instant.parse("2026-11-29T23:00:00Z")
        val part1End = Instant.parse("2026-11-30T02:30:00Z") // 210m
        val part2Start = Instant.parse("2026-11-30T03:00:00Z") // 30m awake gap
        val part2End = Instant.parse("2026-11-30T07:00:00Z") // 240m

        val selected = SleepSessionSelector.selectMainSleep(
            listOf(
                SleepSessionResult(part2Start, part2End, 240),
                SleepSessionResult(part1Start, part1End, 210)
            )
        )

        assertNotNull(selected)
        assertEquals(part1Start, selected!!.startTime)
        assertEquals(part2End, selected.endTime)
        assertEquals(450L, selected.durationMinutes)
    }

    @Test
    fun `nap plus overnight sleep selects main overnight sleep instead of afternoon nap`() {
        val nightStart = Instant.parse("2026-11-29T23:10:00Z")
        val nightEnd = Instant.parse("2026-11-30T06:40:00Z") // 450m
        val napStart = Instant.parse("2026-11-30T13:00:00Z") // > 6h gap
        val napEnd = Instant.parse("2026-11-30T13:25:00Z") // 25m

        val selected = SleepSessionSelector.selectMainSleep(
            listOf(
                SleepSessionResult(nightStart, nightEnd, 450),
                SleepSessionResult(napStart, napEnd, 25)
            )
        )

        assertNotNull(selected)
        assertEquals(nightStart, selected!!.startTime)
        assertEquals(nightEnd, selected.endTime)
        assertEquals(450L, selected.durationMinutes)
    }

    @Test
    fun `midnight-crossing session is preserved and invalid zero-duration sessions ignored`() {
        val start = Instant.parse("2026-11-29T23:45:00Z")
        val end = Instant.parse("2026-11-30T07:15:00Z")

        val selected = SleepSessionSelector.selectMainSleep(
            listOf(
                SleepSessionResult(end, start, 0),
                SleepSessionResult(start, end, 450)
            )
        )
        assertNotNull(selected)
        assertEquals(450L, selected!!.durationMinutes)
        assertNull(SleepSessionSelector.selectMainSleep(emptyList()))
    }
}
