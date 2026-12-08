package com.earnreels.app.features.goals

import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.dao.StudyGoalDao
import com.earnreels.app.data.local.entity.StudyGoalEntity
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoalCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class Step5AddGoalTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeStudyGoalDao : StudyGoalDao {
        val items = MutableStateFlow<List<StudyGoalEntity>>(emptyList())
        private var nextId = 1L

        override fun getGoalsForDate(date: String): Flow<List<StudyGoalEntity>> =
            items.map { list -> list.filter { it.date == date } }

        override suspend fun updateGoal(goal: StudyGoalEntity) {
            items.value = items.value.map { if (it.id == goal.id) goal else it }
        }

        override suspend fun clearAll() {
            items.value = emptyList()
        }

        override suspend fun getGoalById(goalId: Long): StudyGoalEntity? =
            items.value.firstOrNull { it.id == goalId }

        override suspend fun insertGoal(goal: StudyGoalEntity): Long {
            val id = nextId++
            items.value = items.value + goal.copy(id = id)
            return id
        }

        override suspend fun addCompletedMinutes(goalId: Long, minutes: Int) {}

        override suspend fun deleteGoal(goalId: Long) {
            items.value = items.value.filterNot { it.id == goalId }
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `entity mapping preserves custom category labels and legacy default enum names`() {
        val defaultEntity = StudyGoalEntity(
            id = 1,
            title = "Algo Lecture",
            targetMinutes = 45,
            date = "2026-12-08",
            category = "LECTURE"
        )
        val defaultDomain = defaultEntity.toDomain()
        assertEquals(StudyGoalCategory.LECTURE, defaultDomain.category)
        assertEquals("Lecture", defaultDomain.categoryLabel)

        val customEntity = StudyGoalEntity(
            id = 2,
            title = "Wet Lab",
            targetMinutes = 60,
            date = "2026-12-08",
            category = "Lab Work"
        )
        val customDomain = customEntity.toDomain()
        assertEquals(StudyGoalCategory.OTHER, customDomain.category)
        assertEquals("Lab Work", customDomain.categoryLabel)
    }

    @Test
    fun `custom category validator rejects empty, long, duplicate, and over-limit entries`() {
        assertNotNull(GoalCategoryValidator.validateCustomCategory("   ", emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("A".repeat(25), emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("study", emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("Lecture", emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("Guitar", listOf("guitar")))

        val maxList = (1..10).map { "Cat $it" }
        assertNotNull(GoalCategoryValidator.validateCustomCategory("Cat 11", maxList))

        assertNull(GoalCategoryValidator.validateCustomCategory("Guitar", listOf("Piano")))
    }

    @Test
    fun `addGoalViewModel validates inputs and saves default and custom categories`() = runTest {
        val dao = FakeStudyGoalDao()
        val repo = StudyGoalRepository(dao)
        val fixedClock = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC)
        val viewModel = AddGoalViewModel(repo, preferences = null, todayProvider = TodayProvider(fixedClock))

        // Invalid: blank title & 0 duration
        var saved = false
        viewModel.updateTargetMinutes(0)
        viewModel.save { saved = true }
        advanceUntilIdle()
        assertFalse(saved)
        assertNotNull(viewModel.titleError.value)
        assertNotNull(viewModel.durationError.value)

        // Valid default category
        viewModel.updateTitle("Chapter 4")
        viewModel.updateTargetMinutes(90)
        viewModel.selectCategory("Reading")
        viewModel.save { saved = true }
        advanceUntilIdle()
        assertTrue(saved)
        assertEquals(1, dao.items.value.size)
        assertEquals("READING", dao.items.value[0].category)

        // Valid custom category
        saved = false
        viewModel.updateTitle("Scale Practice")
        viewModel.updateTargetMinutes(45)
        viewModel.selectCustomCategoryOption()
        viewModel.updateCustomCategoryInput("Guitar")
        viewModel.save { saved = true }
        advanceUntilIdle()
        assertTrue(saved)
        assertEquals(2, dao.items.value.size)
        assertEquals("Guitar", dao.items.value[1].category)
        assertEquals("Guitar", dao.items.value[1].toDomain().categoryLabel)
    }
}
