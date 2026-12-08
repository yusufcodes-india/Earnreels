package com.earnreels.app.features.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.dao.DailyHabitSummaryDao
import com.earnreels.app.data.local.entity.DailyHabitSummaryEntity
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.FakeReelsAllowanceDao
import com.earnreels.app.data.repository.FakeRewardTransactionDao
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.StepsRepository
import com.earnreels.app.domain.model.HabitRewardType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class Step6GoalLooseningGuardTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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

    private fun createPrefs(
        scope: TestScope,
        clock: MutableClock,
        fileName: String = "test_prefs_${System.nanoTime()}.preferences_pb"
    ): Pair<UserPreferences, androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>> {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { File(tempFolder.root, fileName) }
        )
        return UserPreferences.forTest(dataStore, TodayProvider(clock)) to dataStore
    }

    @Test
    fun `fresh install first save applies immediately without pending state`() = runTest {
        val clock = MutableClock(Instant.parse("2026-12-08T10:00:00Z"))
        val (prefs, _) = createPrefs(this, clock)

        val initial = prefs.appSettingsFlow.first()
        assertTrue(initial.isFirstTimeGoalsSetup)

        // Looser values on first-time setup must apply immediately
        prefs.saveGoalsAndLimits(
            dailyStepGoal = 6000,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 45,
            bedtimeToleranceMinutes = 60,
            minSleepDurationMinutes = 360,
            dailyReelsCap = 60
        )

        val after = prefs.appSettingsFlow.first()
        assertFalse(after.isFirstTimeGoalsSetup)
        assertEquals(6000, after.dailyStepGoal)
        assertEquals(23, after.targetBedtimeHour)
        assertEquals(45, after.targetBedtimeMinute)
        assertEquals(60, after.bedtimeToleranceMinutes)
        assertEquals(360, after.minSleepDurationMinutes)
        assertEquals(60, after.dailyReelsCap)
        assertNull(after.pendingDailyStepGoal)
        assertNull(after.pendingTargetBedtime)
        assertNull(after.pendingBedtimeToleranceMinutes)
        assertNull(after.pendingMinSleepDurationMinutes)
        assertNull(after.pendingDailyReelsCap)
    }

    @Test
    fun `migration from DataStore without pending keys treats existing install as initialized`() = runTest {
        val clock = MutableClock(Instant.parse("2026-12-08T10:00:00Z"))
        val (prefs, dataStore) = createPrefs(this, clock)

        // Simulate legacy DataStore with only daily_step_goal set
        dataStore.edit { it[intPreferencesKey("daily_step_goal")] = 8000 }

        val migrated = prefs.appSettingsFlow.first()
        assertFalse(migrated.isFirstTimeGoalsSetup)
        assertNull(migrated.pendingDailyStepGoal)

        // Lowering steps on migrated install must be delayed until tomorrow
        prefs.saveGoalsAndLimits(
            dailyStepGoal = 6000,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 0,
            bedtimeToleranceMinutes = 30,
            minSleepDurationMinutes = 420,
            dailyReelsCap = 30
        )
        val after = prefs.appSettingsFlow.first()
        assertEquals(8000, after.dailyStepGoal)
        assertEquals(6000, after.pendingDailyStepGoal?.value)
        assertEquals("2026-12-09", after.pendingDailyStepGoal?.effectiveDate)
    }

    @Test
    fun `harder goals apply immediately and easier goals wait until tomorrow`() = runTest {
        val clock = MutableClock(Instant.parse("2026-12-08T10:00:00Z"))
        val (prefs, _) = createPrefs(this, clock)

        // Initial setup
        prefs.saveGoalsAndLimits(8000, 23, 0, 30, 420, 30)

        // 1. Harder across the board (except bedtime which is always tomorrow)
        prefs.saveGoalsAndLimits(
            dailyStepGoal = 10000, // raised -> immediate
            targetBedtimeHour = 22,
            targetBedtimeMinute = 30, // changed -> tomorrow
            bedtimeToleranceMinutes = 15, // lowered -> immediate
            minSleepDurationMinutes = 480, // raised -> immediate
            dailyReelsCap = 20 // lowered -> immediate
        )
        val harder = prefs.appSettingsFlow.first()
        assertEquals(10000, harder.dailyStepGoal)
        assertNull(harder.pendingDailyStepGoal)
        assertEquals(15, harder.bedtimeToleranceMinutes)
        assertNull(harder.pendingBedtimeToleranceMinutes)
        assertEquals(480, harder.minSleepDurationMinutes)
        assertNull(harder.pendingMinSleepDurationMinutes)
        assertEquals(20, harder.dailyReelsCap)
        assertNull(harder.pendingDailyReelsCap)
        // Bedtime stayed at 23:00 today, 22:30 pending tomorrow
        assertEquals(23, harder.targetBedtimeHour)
        assertEquals(0, harder.targetBedtimeMinute)
        assertEquals(22, harder.pendingTargetBedtime?.hour)
        assertEquals(30, harder.pendingTargetBedtime?.minute)

        // 2. Easier across the board -> all delayed until tomorrow
        prefs.saveGoalsAndLimits(
            dailyStepGoal = 6000,
            targetBedtimeHour = 23,
            targetBedtimeMinute = 30,
            bedtimeToleranceMinutes = 45,
            minSleepDurationMinutes = 360,
            dailyReelsCap = 60
        )
        val easier = prefs.appSettingsFlow.first()
        assertEquals(10000, easier.dailyStepGoal)
        assertEquals(6000, easier.pendingDailyStepGoal?.value)
        assertEquals(15, easier.bedtimeToleranceMinutes)
        assertEquals(45, easier.pendingBedtimeToleranceMinutes?.value)
        assertEquals(480, easier.minSleepDurationMinutes)
        assertEquals(360, easier.pendingMinSleepDurationMinutes?.value)
        assertEquals(20, easier.dailyReelsCap)
        assertEquals(60, easier.pendingDailyReelsCap?.value)
        assertEquals(23, easier.targetBedtimeHour)
        assertEquals(23, easier.pendingTargetBedtime?.hour)
        assertEquals(30, easier.pendingTargetBedtime?.minute)
    }

    @Test
    fun `pending changes promote automatically at midnight rollover even while app stays alive`() = runTest {
        val zone = ZoneId.of("UTC")
        val clock = MutableClock(ZonedDateTime.of(2026, 12, 8, 23, 55, 0, 0, zone).toInstant(), zone)
        val todayProvider = TodayProvider(clock)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "rollover_${System.nanoTime()}.preferences_pb") }
        )
        val prefs = UserPreferences.forTest(dataStore, todayProvider)

        prefs.saveGoalsAndLimits(8000, 23, 0, 30, 420, 30)
        prefs.saveGoalsAndLimits(6000, 23, 30, 45, 360, 45)

        val beforeMidnight = prefs.appSettingsFlow.first()
        assertEquals(8000, beforeMidnight.dailyStepGoal)
        assertNotNull(beforeMidnight.pendingDailyStepGoal)

        // Advance clock past midnight and refresh TodayProvider (app stayed alive)
        clock.advanceTo(ZonedDateTime.of(2026, 12, 9, 0, 1, 0, 0, zone).toInstant())
        todayProvider.refresh()

        val afterMidnight = prefs.appSettingsFlow.first()
        assertEquals(6000, afterMidnight.dailyStepGoal)
        assertEquals(23, afterMidnight.targetBedtimeHour)
        assertEquals(30, afterMidnight.targetBedtimeMinute)
        assertEquals(45, afterMidnight.bedtimeToleranceMinutes)
        assertEquals(360, afterMidnight.minSleepDurationMinutes)
        assertEquals(45, afterMidnight.dailyReelsCap)
        assertNull(afterMidnight.pendingDailyStepGoal)
        assertNull(afterMidnight.pendingTargetBedtime)

        // Persist promotion and verify clean state
        val promoted = prefs.promoteDuePendingGoals(LocalDate.of(2026, 12, 9))
        assertEquals(6000, promoted.dailyStepGoal)
        assertNull(promoted.pendingDailyStepGoal)
    }

    @Test
    fun `second edit replaces pending and reverting to effective cancels pending`() = runTest {
        val clock = MutableClock(Instant.parse("2026-12-08T10:00:00Z"))
        val (prefs, _) = createPrefs(this, clock)

        prefs.saveGoalsAndLimits(8000, 23, 0, 30, 420, 30)
        prefs.saveGoalsAndLimits(6000, 23, 0, 30, 420, 30)
        assertEquals(6000, prefs.appSettingsFlow.first().pendingDailyStepGoal?.value)

        // Replace pending 6000 -> 5000
        prefs.saveGoalsAndLimits(5000, 23, 0, 30, 420, 30)
        assertEquals(5000, prefs.appSettingsFlow.first().pendingDailyStepGoal?.value)

        // Revert back to current effective 8000 -> cancels pending
        prefs.saveGoalsAndLimits(8000, 23, 0, 30, 420, 30)
        assertNull(prefs.appSettingsFlow.first().pendingDailyStepGoal)

        // Explicit cancel API also clears pending
        prefs.saveGoalsAndLimits(5500, 23, 0, 30, 420, 30)
        assertNotNull(prefs.appSettingsFlow.first().pendingDailyStepGoal)
        prefs.cancelPendingStepGoal()
        assertNull(prefs.appSettingsFlow.first().pendingDailyStepGoal)
    }

    @Test
    fun `already rewarded day is unchanged after goal edit and lowered cap preserves earned minutes`() = runTest {
        val clock = MutableClock(Instant.parse("2026-12-08T10:00:00Z"))
        val (prefs, _) = createPrefs(this, clock)
        prefs.saveGoalsAndLimits(8000, 23, 0, 30, 420, 30)

        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao(), prefs)
        val stepsRepo = StepsRepository(FakeSummaryDao(), rewardsRepo)
        val date = "2026-12-08"

        // Hit 8,500 steps -> earns +10 min; plus workout +15 min = 25 min earned
        assertEquals(10, stepsRepo.updateSteps(date, 8500, prefs.appSettingsFlow.first().dailyStepGoal))
        assertEquals(15, rewardsRepo.awardReward(date, HabitRewardType.WORKOUT, 15, "Workout"))

        // Lower daily cap to 20 (immediate) and lower steps to 6000 (pending)
        prefs.saveGoalsAndLimits(6000, 23, 0, 30, 420, 20)
        val settingsAfter = prefs.appSettingsFlow.first()
        assertEquals(20, settingsAfter.dailyReelsCap)
        assertEquals(8000, settingsAfter.dailyStepGoal)

        // Already-earned 25 min is preserved, and steps cannot re-award
        assertEquals(25, rewardsRepo.getAllowanceForDateSync(date).currentAllowanceMinutes)
        assertEquals(0, stepsRepo.updateSteps(date, 9000, settingsAfter.dailyStepGoal))
        assertEquals(0, rewardsRepo.awardReward(date, HabitRewardType.FOCUS_25, 5, "Focus", allowMultipleSameDay = true))
    }
}
