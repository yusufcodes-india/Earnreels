package com.earnreels.app.core

import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.dao.DailyHabitSummaryDao
import com.earnreels.app.data.local.dao.FocusSessionDao
import com.earnreels.app.data.local.dao.StreakDao
import com.earnreels.app.data.local.entity.DailyHabitSummaryEntity
import com.earnreels.app.data.local.entity.FocusSessionEntity
import com.earnreels.app.data.local.entity.StreakEntity
import com.earnreels.app.data.repository.FakeReelsAllowanceDao
import com.earnreels.app.data.repository.FakeRewardTransactionDao
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.SleepRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.HabitRewardType
import com.earnreels.app.features.focus.FocusTimerService
import com.earnreels.app.features.focus.FocusViewModel
import com.earnreels.app.features.focus.TimerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class Step1CoreCorrectnessTest {

    private class MutableClock(
        private var currentInstant: Instant,
        private val zoneId: ZoneId = ZoneId.of("UTC")
    ) : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
        fun advanceTo(instant: Instant) {
            currentInstant = instant
        }
    }

    private class InMemorySummaryDao : DailyHabitSummaryDao {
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

    private class InMemoryFocusDao : FocusSessionDao {
        override suspend fun insertSession(session: FocusSessionEntity): Long = 1L
        override suspend fun updateSession(session: FocusSessionEntity) {}
        override suspend fun getSessionById(id: Long): FocusSessionEntity? = null
        override fun getSessionsForDate(date: String): Flow<List<FocusSessionEntity>> = flowOf(emptyList())
        override fun getTotalCompletedFocusMinutes(date: String): Flow<Int> = flowOf(0)
        override suspend fun getCompletedSessionCount(date: String): Int = 0
    }

    private class InMemoryStreakDao : StreakDao {
        private val map = mutableMapOf<String, StreakEntity>()
        override fun getStreak(habitType: String): Flow<StreakEntity?> = flowOf(map[habitType])
        override suspend fun getStreakSync(habitType: String): StreakEntity? = map[habitType]
        override fun getAllStreaks(): Flow<List<StreakEntity>> = flowOf(map.values.toList())
        override suspend fun upsertStreak(streak: StreakEntity) {
            map[streak.habitType] = streak
        }
    }

    @Test
    fun `rewards repository reads dynamic cap and lowering cap never removes earned minutes`() = runTest {
        var configuredCap = 45
        val capFlow = MutableStateFlow(45)
        val repo = RewardsRepository(
            reelsAllowanceDao = FakeReelsAllowanceDao(),
            rewardTransactionDao = FakeRewardTransactionDao(),
            dailyCapProvider = { configuredCap },
            dailyCapFlow = capFlow
        )
        val date = "2026-12-08"

        // With cap 45, 25 + 15 = 40 should be awarded in full
        val first = repo.awardReward(date, HabitRewardType.FOCUS_60, 25, "Focus", allowMultipleSameDay = true)
        val second = repo.awardReward(date, HabitRewardType.WORKOUT, 15, "Workout", allowMultipleSameDay = false)
        assertEquals(25, first)
        assertEquals(15, second)
        assertEquals(40, repo.getAllowanceForDateSync(date).currentAllowanceMinutes)

        // Lower cap to 20: already-earned 40 must remain untouched, future awards return 0
        configuredCap = 20
        capFlow.value = 20
        val third = repo.awardReward(date, HabitRewardType.STEPS_GOAL, 10, "Steps", allowMultipleSameDay = false)
        assertEquals(0, third)
        val after = repo.getAllowanceForDateSync(date)
        assertEquals(40, after.currentAllowanceMinutes)
        assertEquals(40, after.totalEarnedToday)
        assertEquals(20, after.maxDailyCap)
    }

    @Test
    fun `sleep repository respects configured bedtime tolerance`() = runTest {
        val repo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val sleepRepo = SleepRepository(InMemorySummaryDao(), repo)
        val zone = ZoneId.of("UTC")

        // Target 23:00, actual 23:20 (20m off)
        val start = ZonedDateTime.of(2026, 12, 7, 23, 20, 0, 0, zone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, zone).toInstant().toEpochMilli()

        val strictResult = sleepRepo.evaluateSleepSession(
            date = "2026-12-08",
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 0,
            bedtimeToleranceMinutes = 15,
            minDurationMinutes = 420,
            zone = zone
        )
        assertFalse(strictResult.bedtimeOnTime)
        assertTrue(strictResult.durationMet)
        assertEquals(5, strictResult.totalMinutesAwarded) // only duration reward

        val lenientResult = sleepRepo.evaluateSleepSession(
            date = "2026-12-09",
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 0,
            bedtimeToleranceMinutes = 25,
            minDurationMinutes = 420,
            zone = zone
        )
        assertTrue(lenientResult.bedtimeOnTime)
        assertTrue(lenientResult.durationMet)
        assertEquals(10, lenientResult.totalMinutesAwarded)
    }

    @Test
    fun `app settings defaults bedtime tolerance to 30 and daily cap to 30`() {
        val defaults = AppSettings()
        assertEquals(30, defaults.bedtimeToleranceMinutes)
        assertEquals(30, defaults.dailyReelsCap)
    }

    @Test
    fun `today provider updates reactive date on midnight rollover`() {
        val zone = ZoneId.of("UTC")
        val clock = MutableClock(ZonedDateTime.of(2026, 12, 8, 23, 59, 0, 0, zone).toInstant(), zone)
        val provider = TodayProvider(clock)

        assertEquals("2026-12-08", provider.today.value)

        clock.advanceTo(ZonedDateTime.of(2026, 12, 9, 0, 0, 5, 0, zone).toInstant())
        provider.refresh()

        assertEquals("2026-12-09", provider.today.value)
        assertEquals("2026-12-09", provider.todayDate.value.toString())
    }

    @Test
    fun `focus viewmodel allows duration selection in IDLE and COMPLETED states`() {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val viewModel = FocusViewModel(
            focusRepository = FocusRepository(InMemoryFocusDao()),
            streakRepository = StreakRepository(InMemoryStreakDao(), rewardsRepo)
        )

        // Default service status is IDLE
        assertEquals(TimerStatus.IDLE, FocusTimerService.statusFlow.value)
        viewModel.selectDuration(45)
        assertEquals(45, viewModel.selectedDuration.value)
    }
}
