package com.earnreels.app.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class GoalReminderSchedulerTest {

    @Test
    fun `schedules today when target time is still ahead`() {
        val now = ZonedDateTime.of(2026, 12, 15, 10, 0, 0, 0, ZoneId.of("UTC"))
        val trigger = GoalReminderScheduler.computeNextTriggerMillis(19, 30, now)
        val expected = ZonedDateTime.of(2026, 12, 15, 19, 30, 0, 0, ZoneId.of("UTC"))
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, trigger)
    }

    @Test
    fun `schedules tomorrow when target time already passed`() {
        val now = ZonedDateTime.of(2026, 12, 15, 21, 0, 0, 0, ZoneId.of("UTC"))
        val trigger = GoalReminderScheduler.computeNextTriggerMillis(19, 30, now)
        val expected = ZonedDateTime.of(2026, 12, 16, 19, 30, 0, 0, ZoneId.of("UTC"))
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, trigger)
    }
}
