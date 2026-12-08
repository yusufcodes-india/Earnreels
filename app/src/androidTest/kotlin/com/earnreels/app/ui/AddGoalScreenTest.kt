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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.dao.StudyGoalDao
import com.earnreels.app.data.local.entity.StudyGoalEntity
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoalCategory
import com.earnreels.app.features.goals.AddGoalScreen
import com.earnreels.app.features.goals.AddGoalViewModel
import com.earnreels.app.ui.theme.EarnReelsTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class AddGoalScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class FakeStudyGoalDao : StudyGoalDao {
        private val items = MutableStateFlow<List<StudyGoalEntity>>(emptyList())
        override suspend fun insertGoal(goal: StudyGoalEntity): Long = 1L
        override suspend fun updateGoal(goal: StudyGoalEntity) {}
        override suspend fun getGoalById(goalId: Long): StudyGoalEntity? = null
        override fun getGoalsForDate(date: String): Flow<List<StudyGoalEntity>> =
            items.map { list -> list.filter { it.date == date } }
        override suspend fun addCompletedMinutes(goalId: Long, minutes: Int) {}
        override suspend fun deleteGoal(goalId: Long) {}
        override suspend fun clearAll() {}
    }

    private fun createViewModel(): AddGoalViewModel {
        val clock = Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC)
        return AddGoalViewModel(
            repository = StudyGoalRepository(FakeStudyGoalDao()),
            preferences = null,
            todayProvider = TodayProvider(clock)
        )
    }

    @Test
    fun dropdownOpens_allDefaultCategoriesSelectable_andCustomShowsValidationErrors() {
        val viewModel = createViewModel()
        composeRule.setContent {
            EarnReelsTheme {
                AddGoalScreen(
                    viewModel = viewModel,
                    onGoalAdded = {},
                    onCancel = {}
                )
            }
        }

        // Verify every default category can be opened and selected
        StudyGoalCategory.DEFAULT_OPTIONS.forEach { cat ->
            composeRule.onNodeWithText("Category").performClick()
            composeRule.onNodeWithText("${cat.iconEmoji} ${cat.displayName}").performClick()
            composeRule.onNodeWithText(cat.displayName).assertIsDisplayed()
        }

        // Selecting Custom... reveals the custom category name field
        composeRule.onNodeWithText("Category").performClick()
        composeRule.onNodeWithText(AddGoalViewModel.CUSTOM_OPTION_LABEL).performClick()
        composeRule.onNodeWithText("Custom category name").assertIsDisplayed()

        // Empty custom category + empty title -> Save shows errors
        composeRule.onNodeWithText("Save Goal").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter a goal title").assertIsDisplayed()
        composeRule.onNodeWithText("Enter a category name").assertIsDisplayed()

        // Duplicate default category name -> inline error
        composeRule.onNodeWithText("Goal title").performTextInput("Algorithms")
        composeRule.onNodeWithText("Custom category name").performTextInput("Study")
        composeRule.onNodeWithText("Save Goal").performScrollTo().performClick()
        composeRule.onNodeWithText("Already in default categories").assertIsDisplayed()

        // Over-length custom category name -> inline error
        composeRule.onNodeWithText("Custom category name").performTextReplacement("A".repeat(25))
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Max 24 characters").assertIsDisplayed()
    }
}
