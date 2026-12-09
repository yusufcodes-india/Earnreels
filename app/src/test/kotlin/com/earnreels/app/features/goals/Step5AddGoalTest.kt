package com.earnreels.app.features.goals

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.dao.StudyGoalDao
import com.earnreels.app.data.local.entity.StudyGoalEntity
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoalCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class Step5AddGoalTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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
    fun `legacy study categories map to STUDY, HEALTH round-trips, and custom labels survive`() {
        val legacyNames = listOf("LECTURE", "LESSON", "ASSIGNMENT", "REVISION", "READING", "PROJECT", "PRACTICE")
        legacyNames.forEach { legacy ->
            val entity = StudyGoalEntity(
                id = 1,
                title = "Legacy Goal",
                targetMinutes = 30,
                date = "2026-12-08",
                category = legacy
            )
            val domain = entity.toDomain()
            assertEquals("$legacy should map to STUDY", StudyGoalCategory.STUDY, domain.category)
            assertEquals("Study", domain.categoryLabel)
        }

        val healthEntity = StudyGoalEntity(
            id = 2,
            title = "Meditate",
            targetMinutes = 25,
            date = "2026-12-08",
            category = "HEALTH"
        )
        val healthDomain = healthEntity.toDomain()
        assertEquals(StudyGoalCategory.HEALTH, healthDomain.category)
        assertEquals("Health", healthDomain.categoryLabel)
        assertEquals("HEALTH", StudyGoalEntity.fromDomain(healthDomain).category)

        val customEntity = StudyGoalEntity(
            id = 3,
            title = "Wet Lab",
            targetMinutes = 60,
            date = "2026-12-08",
            category = "Lab Work"
        )
        val customDomain = customEntity.toDomain()
        assertEquals(StudyGoalCategory.OTHER, customDomain.category)
        assertEquals("Lab Work", customDomain.categoryLabel)
        assertEquals("Lab Work", StudyGoalEntity.fromDomain(customDomain).category)
    }

    @Test
    fun `custom category validator rejects empty, long, default duplicates, and over-limit entries`() {
        assertNotNull(GoalCategoryValidator.validateCustomCategory("   ", emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("A".repeat(25), emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("study", emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("Health", emptyList()))
        assertNotNull(GoalCategoryValidator.validateCustomCategory("Guitar", listOf("guitar")))

        val maxList = (1..10).map { "Cat $it" }
        assertNotNull(GoalCategoryValidator.validateCustomCategory("Cat 11", maxList))

        assertNull(GoalCategoryValidator.validateCustomCategory("Guitar", listOf("Piano")))
    }

    @Test
    fun `saved custom categories respect limit of 10 and deletion in DataStore`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "custom_cats_${System.nanoTime()}.preferences_pb") }
        )
        val prefs = UserPreferences.forTest(dataStore)

        for (i in 1..10) {
            assertTrue(prefs.addCustomGoalCategory("Cat $i"))
        }
        assertFalse(prefs.addCustomGoalCategory("Cat 11"))
        assertEquals(10, prefs.customGoalCategoriesFlow.first().size)

        prefs.removeCustomGoalCategory("Cat 3")
        val afterDelete = prefs.customGoalCategoriesFlow.first()
        assertEquals(9, afterDelete.size)
        assertFalse(afterDelete.contains("Cat 3"))
    }

    @Test
    fun `addGoalViewModel validates inputs and saves Health and custom categories`() = runTest {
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

        // Valid Health category
        viewModel.updateTitle("Meditate")
        viewModel.updateTargetMinutes(25)
        viewModel.selectCategory("Health")
        viewModel.save { saved = true }
        advanceUntilIdle()
        assertTrue(saved)
        assertEquals(1, dao.items.value.size)
        assertEquals("HEALTH", dao.items.value[0].category)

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
