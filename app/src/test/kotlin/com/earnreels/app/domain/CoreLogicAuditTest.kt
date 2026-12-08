package com.earnreels.app.domain

import com.earnreels.app.data.local.dao.DailyHabitSummaryDao
import com.earnreels.app.data.local.dao.ReelsAllowanceDao
import com.earnreels.app.data.local.dao.RewardTransactionDao
import com.earnreels.app.data.local.dao.WorkoutLogDao
import com.earnreels.app.data.local.entity.DailyHabitSummaryEntity
import com.earnreels.app.data.local.entity.ReelsAllowanceEntity
import com.earnreels.app.data.local.entity.RewardTransactionEntity
import com.earnreels.app.data.local.entity.WorkoutLogEntity
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.SleepRepository
import com.earnreels.app.data.repository.StepsRepository
import com.earnreels.app.data.repository.WorkoutRepository
import com.earnreels.app.domain.model.HabitRewardType
import com.earnreels.app.domain.model.WorkoutType
import com.earnreels.app.domain.usecase.CalculateRewardUseCase
import com.earnreels.app.domain.usecase.CalculateStreakUseCase
import com.earnreels.app.domain.usecase.DeductAllowanceUseCase
import com.earnreels.app.domain.usecase.ResetDailyAllowanceUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CoreLogicAuditTest {

    // --- In-memory fake DAOs for deterministic repository tests ---
    private class FakeReelsAllowanceDao : ReelsAllowanceDao {
        private val store = MutableStateFlow<Map<String, ReelsAllowanceEntity>>(emptyMap())
        override fun getAllowanceForDate(date: String): Flow<ReelsAllowanceEntity?> = store.map { it[date] }
        override suspend fun getAllowanceForDateSync(date: String): ReelsAllowanceEntity? = store.value[date]
        override suspend fun upsertAllowance(allowance: ReelsAllowanceEntity) {
            store.value = store.value + (allowance.date to allowance)
        }
        override suspend fun updateRemainingMinutes(date: String, remaining: Int) {
            val current = store.value[date] ?: return
            store.value = store.value + (date to current.copy(currentAllowanceMinutes = remaining))
        }
        override suspend fun clearAll() {
            store.value = emptyMap()
        }
    }

    private class FakeRewardTransactionDao : RewardTransactionDao {
        private val store = MutableStateFlow<List<RewardTransactionEntity>>(emptyList())
        private var nextId = 1L
        override fun getTransactionsForDate(date: String): Flow<List<RewardTransactionEntity>> =
            store.map { list -> list.filter { it.date == date } }
        override fun getRecentTransactions(limit: Int): Flow<List<RewardTransactionEntity>> =
            store.map { list -> list.sortedByDescending { it.timestamp }.take(limit) }
        override suspend fun insertTransaction(transaction: RewardTransactionEntity): Long {
            val id = nextId++
            store.value = store.value + transaction.copy(id = id)
            return id
        }
        override suspend fun hasRewardForDate(date: String, habitType: String): Boolean =
            store.value.any { it.date == date && it.habitType == habitType }
        override fun getTotalEarnedForDate(date: String): Flow<Int> =
            store.map { list -> list.filter { it.date == date }.sumOf { it.amountMinutes } }
        override suspend fun getTotalEarnedForDateSync(date: String): Int =
            store.value.filter { it.date == date }.sumOf { it.amountMinutes }
    }

    private class FakeDailyHabitSummaryDao : DailyHabitSummaryDao {
        private val store = MutableStateFlow<Map<String, DailyHabitSummaryEntity>>(emptyMap())
        override fun getSummaryForDate(date: String): Flow<DailyHabitSummaryEntity?> = store.map { it[date] }
        override suspend fun getSummaryForDateSync(date: String): DailyHabitSummaryEntity? = store.value[date]
        override fun getRecentSummaries(limit: Int): Flow<List<DailyHabitSummaryEntity>> =
            store.map { it.values.sortedByDescending { e -> e.date }.take(limit) }
        override suspend fun upsertSummary(summary: DailyHabitSummaryEntity) {
            store.value = store.value + (summary.date to summary)
        }
        override suspend fun clearAll() {
            store.value = emptyMap()
        }
    }

    private class FakeWorkoutLogDao : WorkoutLogDao {
        private val store = MutableStateFlow<List<WorkoutLogEntity>>(emptyList())
        private var nextId = 1L
        override fun getWorkoutForDate(date: String): Flow<WorkoutLogEntity?> =
            store.map { list -> list.firstOrNull { it.date == date } }
        override suspend fun getWorkoutForDateSync(date: String): WorkoutLogEntity? =
            store.value.firstOrNull { it.date == date }
        override suspend fun hasWorkoutForDate(date: String): Boolean =
            store.value.any { it.date == date }
        override suspend fun insertWorkout(workout: WorkoutLogEntity): Long {
            val id = nextId++
            store.value = store.value + workout.copy(id = id)
            return id
        }
        override fun getRecentWorkouts(limit: Int): Flow<List<WorkoutLogEntity>> =
            store.map { list -> list.sortedByDescending { it.completedAt }.take(limit) }
    }

    @Test
    fun `reward calculation covers all focus lengths, habits, and streak milestones`() {
        val calc = CalculateRewardUseCase()
        assertEquals(0, calc.forFocusSession(9))
        assertEquals(2, calc.forFocusSession(10))
        assertEquals(3, calc.forFocusSession(15))
        assertEquals(5, calc.forFocusSession(25))
        assertEquals(8, calc.forFocusSession(45))
        assertEquals(10, calc.forFocusSession(60))

        assertEquals(10, calc.forHabitType(HabitRewardType.STEPS_GOAL))
        assertEquals(15, calc.forHabitType(HabitRewardType.WORKOUT))
        assertEquals(5, calc.forHabitType(HabitRewardType.SLEEP_BEDTIME))
        assertEquals(5, calc.forHabitType(HabitRewardType.SLEEP_DURATION))
        assertEquals(10, calc.forStreakMilestone(3))
        assertEquals(20, calc.forStreakMilestone(7))
        assertEquals(0, calc.forStreakMilestone(5))
    }

    @Test
    fun `applyCap never returns negative even with negative requested minutes`() {
        val calc = CalculateRewardUseCase()
        assertEquals(0, calc.applyCap(requestedMinutes = -5, currentEarnedToday = 10, maxDailyCap = 30))
        assertEquals(0, calc.applyCap(requestedMinutes = 10, currentEarnedToday = 35, maxDailyCap = 30))
        assertEquals(5, calc.applyCap(requestedMinutes = 15, currentEarnedToday = 25, maxDailyCap = 30))
    }

    @Test
    fun `deductAllowance ignores negative deduction and never goes negative`() = runTest {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val deduct = DeductAllowanceUseCase(rewardsRepo)
        val date = "2026-11-30"

        rewardsRepo.awardReward(date, HabitRewardType.WORKOUT, 15, "Workout")
        // Negative deduction must not increase balance
        assertTrue(deduct(date, -10))
        assertEquals(15, rewardsRepo.getAllowanceForDateSync(date).currentAllowanceMinutes)
        assertEquals(0, rewardsRepo.getAllowanceForDateSync(date).totalUsedToday)

        // Deducting more than remaining clamps to 0 and returns false
        assertFalse(deduct(date, 20))
        val after = rewardsRepo.getAllowanceForDateSync(date)
        assertEquals(0, after.currentAllowanceMinutes)
        assertEquals(15, after.totalUsedToday)
    }

    @Test
    fun `streak calculation handles backward clock or westward timezone travel without resetting`() {
        val calc = CalculateStreakUseCase()
        // Last completed 2026-11-30, device travels west to 2026-11-29: should preserve currentStreak (4)
        assertEquals(4, calc.computeNextStreak(currentStreak = 4, lastCompletedDateStr = "2026-11-30", currentDateStr = "2026-11-29"))
        assertEquals(5, calc.computeNextStreak(currentStreak = 4, lastCompletedDateStr = "2026-11-30", currentDateStr = "2026-12-01"))
        assertEquals(1, calc.computeNextStreak(currentStreak = 4, lastCompletedDateStr = "2026-11-28", currentDateStr = "2026-11-30"))
    }

    @Test
    fun `steps repository rejects negative steps and zero or negative goal`() = runTest {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val summaryDao = FakeDailyHabitSummaryDao()
        val stepsRepo = StepsRepository(summaryDao, rewardsRepo)
        val date = "2026-11-30"

        // Zero goal must not award free reward
        assertEquals(0, stepsRepo.updateSteps(date, steps = 0, goal = 0))
        assertEquals(0, stepsRepo.updateSteps(date, steps = -100, goal = 8000))
        assertEquals(0, summaryDao.getSummaryForDateSync(date)?.stepsCompleted)

        // Valid goal reached twice awards only once
        assertEquals(10, stepsRepo.updateSteps(date, steps = 8500, goal = 8000))
        assertEquals(0, stepsRepo.updateSteps(date, steps = 12000, goal = 8000))
    }

    @Test
    fun `workout repository prevents duplicate workout reward on same day`() = runTest {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val workoutRepo = WorkoutRepository(FakeWorkoutLogDao(), FakeDailyHabitSummaryDao(), rewardsRepo)
        val date = "2026-11-30"

        assertEquals(15, workoutRepo.logWorkout(date, WorkoutType.GYM))
        assertEquals(0, workoutRepo.logWorkout(date, WorkoutType.RUNNING))
        assertTrue(workoutRepo.hasWorkoutForDate(date))
    }

    @Test
    fun `sleep evaluation handles overnight crossing midnight and rejects invalid reversed timestamps`() = runTest {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val summaryDao = FakeDailyHabitSummaryDao()
        val sleepRepo = SleepRepository(summaryDao, rewardsRepo)
        val zone = ZoneId.of("UTC")

        // Valid overnight sleep: 23:15 to 07:00 next day (7h 45m = 465m), target 23:00 (+/- 30m)
        val start = ZonedDateTime.of(2026, 11, 29, 23, 15, 0, 0, zone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 11, 30, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
        val result = sleepRepo.evaluateSleepSession(
            date = "2026-11-30",
            startTimeEpochMillis = start,
            endTimeEpochMillis = end,
            zone = zone
        )
        assertTrue(result.bedtimeOnTime)
        assertTrue(result.durationMet)
        assertEquals(465, result.durationMinutes)
        assertEquals(10, result.totalMinutesAwarded)

        // Reversed timestamps must yield 0 duration and 0 rewards
        val invalid = sleepRepo.evaluateSleepSession(
            date = "2026-12-01",
            startTimeEpochMillis = end,
            endTimeEpochMillis = start,
            zone = zone
        )
        assertEquals(0, invalid.durationMinutes)
        assertEquals(0, invalid.totalMinutesAwarded)
    }

    @Test
    fun `midnight reset expires unused allowance and starts fresh day`() = runTest {
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val reset = ResetDailyAllowanceUseCase(rewardsRepo)

        rewardsRepo.awardReward("2026-11-29", HabitRewardType.WORKOUT, 15, "Workout")
        reset("2026-11-30", maxDailyCap = 30)

        val today = rewardsRepo.getAllowanceForDateSync("2026-11-30")
        assertEquals(0, today.currentAllowanceMinutes)
        assertEquals(0, today.totalEarnedToday)
        assertEquals(0, today.totalUsedToday)
    }
}
