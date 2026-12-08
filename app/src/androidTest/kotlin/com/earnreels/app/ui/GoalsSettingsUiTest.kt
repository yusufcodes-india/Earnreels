package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.PendingChange
import com.earnreels.app.features.settings.GoalsSettingsContent
import com.earnreels.app.ui.theme.EarnReelsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GoalsSettingsUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun outOfRangeValue_disablesSaveAndShowsInlineError() {
        val settings = AppSettings(
            dailyStepGoal = 8000,
            isFirstTimeGoalsSetup = false
        )
        composeRule.setContent {
            EarnReelsTheme {
                GoalsSettingsContent(
                    savedSettings = settings,
                    onSave = { _, _, _, _, _, _ -> },
                    onCancelPendingSteps = {},
                    onCancelPendingBedtime = {},
                    onCancelPendingTolerance = {},
                    onCancelPendingMinSleep = {},
                    onCancelPendingDailyCap = {},
                    onBack = {}
                )
            }
        }

        // Open Custom steps and enter out-of-range value 1000 (< 3,000)
        composeRule.onNodeWithText("Custom").performClick()
        composeRule.onNodeWithText("Daily steps").performTextReplacement("1000")

        composeRule.onNodeWithText("Steps must be between 3,000 and 30,000").assertIsDisplayed()
        composeRule.onNodeWithText("Save Goals & Limits").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun delayedChange_showsNoteBeforeSaveAndFromTomorrowRowAfterSave() {
        var settings by mutableStateOf(
            AppSettings(
                dailyStepGoal = 8000,
                isFirstTimeGoalsSetup = false
            )
        )

        composeRule.setContent {
            EarnReelsTheme {
                GoalsSettingsContent(
                    savedSettings = settings,
                    onSave = { steps, _, _, _, _, _ ->
                        settings = settings.copy(
                            pendingDailyStepGoal = PendingChange(steps, "2026-12-09")
                        )
                    },
                    onCancelPendingSteps = {
                        settings = settings.copy(pendingDailyStepGoal = null)
                    },
                    onCancelPendingBedtime = {},
                    onCancelPendingTolerance = {},
                    onCancelPendingMinSleep = {},
                    onCancelPendingDailyCap = {},
                    onBack = {}
                )
            }
        }

        // Lower steps from 8000 -> 6000 -> delayed note appears before saving
        composeRule.onNodeWithText("6,000").performClick()
        composeRule.onNodeWithText("Easier goals start tomorrow. Today's goal stays at 8,000 steps.")
            .assertIsDisplayed()

        // Reward preview stays on currently effective 8,000 steps
        composeRule.onNodeWithText("+10 min when you reach 8,000 steps").assertIsDisplayed()

        // Save -> "Today: X / From tomorrow: Y" row appears
        composeRule.onNodeWithText("Save Goals & Limits").performScrollTo().performClick()
        composeRule.onNodeWithText("Today: 8,000 steps / From tomorrow: 6,000 steps")
            .assertIsDisplayed()
    }
}
