package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.dao.StudyGoalDao
import com.earnreels.app.data.local.entity.StudyGoalEntity
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.features.goals.AddGoalScreen
import com.earnreels.app.features.goals.AddGoalViewModel
import com.earnreels.app.ui.theme.EarnReelsTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class AddGoalScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class FakeStudyGoalDao : StudyGoalDao {
        val items = MutableStateFlow<List<StudyGoalEntity>>(emptyList())
        override suspend fun insertGoal(goal: StudyGoalEntity): Long {
            items.value = items.value + goal.copy(id = (items.value.size + 1).toLong())
            return items.value.size.toLong()
        }
        override suspend fun updateGoal(goal: StudyGoalEntity) {}
        override suspend fun getGoalById(goalId: Long): StudyGoalEntity? = null
        override fun getGoalsForDate(date: String): Flow<List<StudyGoalEntity>> =
            items.map { list -> list.filter { it.date == date } }
        override suspend fun addCompletedMinutes(goalId: Long, minutes: Int) {}
        override suspend fun deleteGoal(goalId: Long) {}
        override suspend fun clearAll() {}
    }

    @Test
    fun dropdownShowsOnlyThreeEntries_healthShowsHints_customShowsSuggestionsAndSavesLabel() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dsFile = File(context.filesDir, "add_goal_ui_test_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { dsFile }
        val prefs = UserPreferences.forTest(dataStore)
        runBlocking { prefs.addCustomGoalCategory("Guitar") }

        val dao = FakeStudyGoalDao()
        val clock = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC)
        val viewModel = AddGoalViewModel(
            repository = StudyGoalRepository(dao),
            preferences = prefs,
            todayProvider = TodayProvider(clock)
        )

        composeRule.setContent {
            EarnReelsTheme {
                AddGoalScreen(
                    viewModel = viewModel,
                    onGoalAdded = {},
                    onCancel = {}
                )
            }
        }

        // Open dropdown: shows only Study, Health, Custom... (legacy Lecture does not exist)
        composeRule.onNodeWithText("Category").performClick()
        composeRule.onNodeWithText("Health").assertIsDisplayed()
        composeRule.onNodeWithText(AddGoalViewModel.CUSTOM_OPTION_LABEL).assertIsDisplayed()
        composeRule.onNodeWithText("Lecture").assertDoesNotExist()
        // Saved custom category is NOT in dropdown
        composeRule.onNodeWithText("Guitar").assertDoesNotExist()

        // Selecting Health shows hint chips and tapping fills title
        composeRule.onNodeWithText("Health").performClick()
        composeRule.onNodeWithText("Meditate").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Stretch").assertIsDisplayed()

        // Selecting Custom... shows name field and saved suggestion chips
        composeRule.onNodeWithText("Category").performClick()
        composeRule.onNodeWithText(AddGoalViewModel.CUSTOM_OPTION_LABEL).performClick()
        composeRule.onNodeWithText("Custom category name").assertIsDisplayed()
        composeRule.onNodeWithText("Guitar").assertIsDisplayed()

        // Duplicate "Study" -> inline error
        composeRule.onNodeWithText("Custom category name").performTextInput("Study")
        composeRule.onNodeWithText("Save Goal").performScrollTo().performClick()
        composeRule.onNodeWithText("Already in default categories").assertIsDisplayed()

        // Over-length -> inline error
        composeRule.onNodeWithText("Custom category name").performTextReplacement("A".repeat(25))
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Max 24 characters").assertIsDisplayed()

        // Tap saved suggestion chip "Guitar" and save -> goal stores "Guitar"
        composeRule.onNodeWithText("Guitar").performClick()
        composeRule.onNodeWithText("Save Goal").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3000) { dao.items.value.isNotEmpty() }
        assertEquals("Guitar", dao.items.value.first().category)
    }
}
