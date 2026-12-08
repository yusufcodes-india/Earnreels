package com.earnreels.app.health

import com.earnreels.app.data.local.dao.DailyHabitSummaryDao
import com.earnreels.app.data.local.entity.DailyHabitSummaryEntity
import com.earnreels.app.data.repository.FakeReelsAllowanceDao
import com.earnreels.app.data.repository.FakeRewardTransactionDao
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.SleepRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

class Step2HealthConnectTest {

    private class FakeSummaryDao : DailyHabitSummaryDao {
        private val store = MutableStateFlow<Map<String, DailyHabitSummaryEntity>>(emptyMap())
        override fun getSummaryForDate(date: String): Flow<DailyHabitSummaryEntity?> = store.map { it[date] }
        override suspend fun getSummaryForDateSync(date: String): DailyHabitSummaryEntity? = store.value[date]
        override fun getRecentSummaries(limit: Int): Flow<List<DailyHabitSummaryEntity>> = flowOf(emptyList())
        override suspend fun upsertSummary(summary: DailyHabitSummaryEntity) {
            store.value = store.value + (summary.date to summary)
        }
        override suspend fun clearAll() {
            store.value = emptyMap()
        }
    }

    @Test
    fun `computeDurationMinutes excludes awake stages and falls back to span when stages empty`() {
        val start = Instant.parse("2026-12-07T23:00:00Z")
        val end = Instant.parse("2026-12-08T07:00:00Z")

        // Without stages -> full 8h = 480m
        assertEquals(480L, SleepSessionSelector.computeDurationMinutes(start, end, emptyList()))

        // With 45m awake stage -> 435m asleep
        val stages = listOf(
            SleepStageSegment(start, Instant.parse("2026-12-08T02:00:00Z"), isAwake = false),
            SleepStageSegment(Instant.parse("2026-12-08T02:00:00Z"), Instant.parse("2026-12-08T02:45:00Z"), isAwake = true),
            SleepStageSegment(Instant.parse("2026-12-08T02:45:00Z"), end, isAwake = false)
        )
        assertEquals(435L, SleepSessionSelector.computeDurationMinutes(start, end, stages))
    }

    @Test
    fun `selectMainSleep merges gaps under 60m and breaks ties by earliest`() {
        val offset = ZoneOffset.ofHours(-5)
        val s1 = SleepSessionResult(
            startTime = Instant.parse("2026-12-08T04:00:00Z"),
            endTime = Instant.parse("2026-12-08T07:00:00Z"),
            durationMinutes = 180,
            startZoneOffset = offset,
            endZoneOffset = offset
        )
        // 30m gap -> should merge with s1 for 360m total
        val s2 = SleepSessionResult(
            startTime = Instant.parse("2026-12-08T07:30:00Z"),
            endTime = Instant.parse("2026-12-08T10:30:00Z"),
            durationMinutes = 180,
            startZoneOffset = offset,
            endZoneOffset = offset
        )
        // Later 360m block -> tie should pick earliest (s1+s2)
        val s3 = SleepSessionResult(
            startTime = Instant.parse("2026-12-08T14:00:00Z"),
            endTime = Instant.parse("2026-12-08T20:00:00Z"),
            durationMinutes = 360,
            startZoneOffset = offset,
            endZoneOffset = offset
        )

        val selected = SleepSessionSelector.selectMainSleep(listOf(s3, s2, s1))
        assertNotNull(selected)
        assertEquals(360L, selected!!.durationMinutes)
        assertEquals(s1.startTime, selected.startTime)
        assertEquals(s2.endTime, selected.endTime)
    }

    @Test
    fun `circular bedtime difference handles 23_50 vs 00_10 as 20 minutes`() = runTest {
        val txDao = FakeRewardTransactionDao()
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), txDao)
        val sleepRepo = SleepRepository(FakeSummaryDao(), rewardsRepo)
        val offset = ZoneOffset.ofHours(2)

        // Target 23:50, tolerance 20m, actual bedtime 00:10 (+2h offset)
        val start = ZonedDateTime.of(2026, 12, 8, 0, 10, 0, 0, offset).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 8, 7, 30, 0, 0, offset).toInstant().toEpochMilli()

        val result = sleepRepo.evaluateSleepSession(
            date = "2026-12-08",
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 50,
            bedtimeToleranceMinutes = 20,
            minDurationMinutes = 420,
            zone = offset
        )
        assertTrue(result.bedtimeOnTime)
        assertTrue(result.durationMet)
        assertEquals(10, result.totalMinutesAwarded)
    }

    @Test
    fun `evaluateSleepSession uses computedDurationMinutes instead of recomputing end minus start`() = runTest {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val sleepRepo = SleepRepository(FakeSummaryDao(), rewardsRepo)
        val zone = ZoneOffset.UTC

        // Span is 8h (480m), but computedDurationMinutes (after removing awake stages) is 390m (< 420m goal)
        val start = ZonedDateTime.of(2026, 12, 7, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, zone).toInstant().toEpochMilli()

        val result = sleepRepo.evaluateSleepSession(
            date = "2026-12-08",
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 0,
            bedtimeToleranceMinutes = 30,
            minDurationMinutes = 420,
            zone = zone,
            computedDurationMinutes = 390
        )

        assertEquals(390, result.durationMinutes)
        assertTrue(result.bedtimeOnTime)
        assertFalse(result.durationMet)
        assertEquals(5, result.totalMinutesAwarded) // bedtime only
    }

    @Test
    fun `manual sleep entry labels history and is blocked if sleep already logged for date`() = runTest {
        val txDao = FakeRewardTransactionDao()
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), txDao)
        val summaryDao = FakeSummaryDao()
        val sleepRepo = SleepRepository(summaryDao, rewardsRepo)
        val zone = ZoneOffset.UTC
        val date = "2026-12-08"

        assertFalse(sleepRepo.hasSleepLoggedOrRewarded(date))

        val start = ZonedDateTime.of(2026, 12, 7, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
        val result = sleepRepo.evaluateSleepSession(
            date = date,
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            zone = zone,
            sourceLabel = "Manual"
        )
        assertEquals(10, result.totalMinutesAwarded)
        assertTrue(sleepRepo.hasSleepLoggedOrRewarded(date))

        val txs = txDao.getTransactionsForDate(date).first()
        assertTrue(txs.all { it.description.startsWith("Manual:") })

        // Duplicate award on same wake date returns 0
        val duplicate = sleepRepo.evaluateSleepSession(
            date = date,
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            zone = zone,
            sourceLabel = "Manual"
        )
        assertEquals(0, duplicate.totalMinutesAwarded)
    }

    @Test
    fun `partial permission check validates steps and sleep independently`() = runTest {
        val stepsPerm = "android.permission.health.READ_STEPS"
        val sleepPerm = "android.permission.health.READ_SLEEP"
        val grantedOnlySteps = setOf(stepsPerm)

        assertTrue(SleepSessionSelector.checkPermissionsSafely(setOf(stepsPerm)) { grantedOnlySteps })
        assertFalse(SleepSessionSelector.checkPermissionsSafely(setOf(sleepPerm)) { grantedOnlySteps })
        assertFalse(SleepSessionSelector.checkPermissionsSafely(setOf(stepsPerm, sleepPerm)) { grantedOnlySteps })
    }
}
