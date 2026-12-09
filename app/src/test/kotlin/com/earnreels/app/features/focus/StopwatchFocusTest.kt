package com.earnreels.app.features.focus

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.earnreels.app.data.local.dao.FocusSessionDao
import com.earnreels.app.data.local.dao.StreakDao
import com.earnreels.app.data.local.dao.StudyGoalDao
import com.earnreels.app.data.local.entity.FocusSessionEntity
import com.earnreels.app.data.local.entity.StreakEntity
import com.earnreels.app.data.local.entity.StudyGoalEntity
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.FakeReelsAllowanceDao
import com.earnreels.app.data.repository.FakeRewardTransactionDao
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.SessionMode
import com.earnreels.app.domain.model.StudyGoalCategory
import com.earnreels.app.domain.usecase.CalculateRewardUseCase
import com.earnreels.app.domain.usecase.CompleteFocusSessionUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class StopwatchFocusTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class InMemoryFocusDao : FocusSessionDao {
        private val sessions = mutableMapOf<Long, FocusSessionEntity>()
        private var nextId = 1L

        override suspend fun insertSession(session: FocusSessionEntity): Long {
            val id = nextId++
            sessions[id] = session.copy(id = id)
            return id
        }

        override suspend fun updateSession(session: FocusSessionEntity) {
            sessions[session.id] = session
        }

        override suspend fun getSessionById(sessionId: Long): FocusSessionEntity? = sessions[sessionId]

        override fun getSessionsForDate(date: String): Flow<List<FocusSessionEntity>> =
            flowOf(sessions.values.filter { it.date == date })

        override fun getTotalCompletedFocusMinutes(date: String): Flow<Int> =
            flowOf(sessions.values.filter { it.date == date && it.isCompleted }.sumOf { it.durationMinutes })

        override suspend fun getCompletedSessionCount(date: String): Int =
            sessions.values.count { it.date == date && it.isCompleted }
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

    private class InMemoryGoalDao : StudyGoalDao {
        private val items = MutableStateFlow<List<StudyGoalEntity>>(emptyList())
        private var nextId = 1L

        override suspend fun insertGoal(goal: StudyGoalEntity): Long {
            val id = nextId++
            items.value = items.value + goal.copy(id = id)
            return id
        }

        override suspend fun updateGoal(goal: StudyGoalEntity) {
            items.value = items.value.map { if (it.id == goal.id) goal else it }
        }

        override suspend fun getGoalById(goalId: Long): StudyGoalEntity? =
            items.value.firstOrNull { it.id == goalId }

        override fun getGoalsForDate(date: String): Flow<List<StudyGoalEntity>> =
            items.map { list -> list.filter { it.date == date } }

        override suspend fun addCompletedMinutes(goalId: Long, minutes: Int) {
            items.value = items.value.map {
                if (it.id == goalId) it.copy(completedMinutes = it.completedMinutes + minutes) else it
            }
        }

        override suspend fun deleteGoal(goalId: Long) {
            items.value = items.value.filterNot { it.id == goalId }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }
    }

    @Test
    fun `elapsed to reward mapping matches formula, 20m session cap, and daily cap`() = runTest {
        val calc = CalculateRewardUseCase()
        val expected = mapOf(
            0 to 0,
            9 to 0,
            10 to 2,
            15 to 3,
            60 to 10,
            119 to 19,
            120 to 20,
            419 to 20
        )
        expected.forEach { (mins, reward) ->
            assertEquals("Expected $reward for ${mins}m", reward, calc.forFocusSession(mins))
        }

        // Daily cap of 30 applies after 20m session cap
        val rewardsRepo = RewardsRepository(
            FakeReelsAllowanceDao(),
            FakeRewardTransactionDao(),
            dailyCapProvider = { 30 },
            dailyCapFlow = MutableStateFlow(30)
        )
        val focusRepo = FocusRepository(InMemoryFocusDao())
        val streakRepo = StreakRepository(InMemoryStreakDao(), rewardsRepo)
        val useCase = CompleteFocusSessionUseCase(focusRepo, rewardsRepo, streakRepo)

        val s1 = focusRepo.startSession(0, "2026-12-09")
        val s2 = focusRepo.startSession(0, "2026-12-09")
        assertEquals(20, useCase(s1, 120, isStopwatch = true, sessionDate = "2026-12-09"))
        assertEquals(10, useCase(s2, 120, isStopwatch = true, sessionDate = "2026-12-09"))
    }

    @Test
    fun `session persistence, restoration, reboot detection, and auto-finish at 419m`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "sw_restore_${System.nanoTime()}.preferences_pb") }
        )
        val prefs = UserPreferences.forTest(dataStore)
        val state = ActiveFocusSessionState(
            sessionId = 42L,
            mode = SessionMode.COUNT_UP,
            startDate = "2026-12-09",
            startElapsedRealtime = 100_000L,
            startWallClockMillis = 1_765_200_000_000L,
            durationMinutes = 0,
            linkedGoalId = 7L,
            linkedGoalTitle = "Deep Reading"
        )
        prefs.saveActiveFocusSession(state)
        assertEquals(state, prefs.activeFocusSessionFlow.first())

        // Normal resume (10 min elapsed)
        val resumeDecision = FocusSessionRestorer.decide(state, currentElapsedRealtime = 700_000L)
        assertTrue(resumeDecision is FocusRestoreDecision.ResumeStopwatch)

        // Reboot detected (elapsedRealtime < startElapsedRealtime)
        val rebootDecision = FocusSessionRestorer.decide(state, currentElapsedRealtime = 5_000L)
        assertTrue(rebootDecision is FocusRestoreDecision.InterruptedByReboot)

        // Auto-finish at 419 minutes
        val autoFinishDecision = FocusSessionRestorer.decide(
            state,
            currentElapsedRealtime = 100_000L + 419 * 60_000L
        )
        assertTrue(autoFinishDecision is FocusRestoreDecision.AutoCompleteStopwatch)
        assertEquals(419, (autoFinishDecision as FocusRestoreDecision.AutoCompleteStopwatch).elapsedMinutes)

        // Controller cap check
        var fakeElapsed = 1_000L
        val controller = FocusTimerController { fakeElapsed }
        controller.startCountUp(initialStartElapsedRealtime = 1_000L, initialStartWallClockMillis = 5_000L)
        assertFalse(controller.hasReachedStopwatchCap())
        fakeElapsed += 419 * 60_000L
        assertTrue(controller.hasReachedStopwatchCap())

        prefs.clearActiveFocusSession()
        assertNull(prefs.activeFocusSessionFlow.first())
    }

    @Test
    fun `double finish awards once, discard gives 0, goal progress added only on finish`() = runTest {
        val focusRepo = FocusRepository(InMemoryFocusDao())
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val streakRepo = StreakRepository(InMemoryStreakDao(), rewardsRepo)
        val goalRepo = StudyGoalRepository(InMemoryGoalDao())
        val useCase = CompleteFocusSessionUseCase(focusRepo, rewardsRepo, streakRepo, goalRepo)

        val goalId = goalRepo.addGoal("Study Algorithms", 60, StudyGoalCategory.STUDY, "2026-12-09")
        val sessionId = focusRepo.startSession(0, "2026-12-09")

        // First finish awards +5 min for 25m and adds 25m to goal
        assertEquals(5, useCase(sessionId, 25, linkedGoalId = goalId, isStopwatch = true, sessionDate = "2026-12-09"))
        // Second finish with same sessionId is a no-op
        assertEquals(0, useCase(sessionId, 25, linkedGoalId = goalId, isStopwatch = true, sessionDate = "2026-12-09"))
        assertEquals(25, goalRepo.getGoalById(goalId)?.completedMinutes)

        // Discarded session: controller.cancel() never calls useCase -> 0 reward, 0 goal progress
        val controller = FocusTimerController { 1000L }
        controller.startCountUp(1000L, 2000L)
        controller.cancel()
        assertEquals(TimerStatus.IDLE, controller.status)
        assertEquals(25, goalRepo.getGoalById(goalId)?.completedMinutes)
    }

    @Test
    fun `zero-reward stopwatch does not count streak, and midnight rollover attributes to start date`() = runTest {
        val dayAfterClock = Clock.fixed(Instant.parse("2026-12-10T00:30:00Z"), ZoneOffset.UTC)
        val focusRepo = FocusRepository(InMemoryFocusDao())
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao())
        val streakRepo = StreakRepository(InMemoryStreakDao(), rewardsRepo, dayAfterClock)
        val useCase = CompleteFocusSessionUseCase(focusRepo, rewardsRepo, streakRepo, clock = dayAfterClock)

        // 9-min stopwatch: 0 reward, no streak increment, but total focus minutes still recorded
        val shortId = focusRepo.startSession(0, "2026-12-09")
        assertEquals(0, useCase(shortId, 9, isStopwatch = true, sessionDate = "2026-12-09"))
        assertEquals(0, streakRepo.getStreakSync(StreakRepository.FOCUS).currentStreak)
        assertEquals(9, focusRepo.getTotalCompletedFocusMinutes("2026-12-09").first())

        // 25-min stopwatch started 2026-12-09, finished after midnight -> attributed to 2026-12-09
        val overnightId = focusRepo.startSession(0, "2026-12-09")
        assertEquals(5, useCase(overnightId, 25, isStopwatch = true, sessionDate = "2026-12-09"))
        assertEquals(5, rewardsRepo.getAllowanceForDateSync("2026-12-09").currentAllowanceMinutes)
        assertEquals(0, rewardsRepo.getAllowanceForDateSync("2026-12-10").currentAllowanceMinutes)
        assertEquals("2026-12-09", streakRepo.getStreakSync(StreakRepository.FOCUS).lastCompletedDate)
    }
}
