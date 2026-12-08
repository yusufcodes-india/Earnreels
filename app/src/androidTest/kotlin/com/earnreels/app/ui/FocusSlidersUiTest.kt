package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.features.focus.FocusTimerContent
import com.earnreels.app.features.focus.TimerStatus
import com.earnreels.app.ui.theme.EarnReelsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FocusSlidersUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun presetsAndSteppers_updateLabelPreviewAndStartEnabledState() {
        var duration by mutableIntStateOf(25)

        composeRule.setContent {
            EarnReelsTheme {
                FocusTimerContent(
                    selectedDuration = duration,
                    status = TimerStatus.IDLE,
                    remainingSeconds = duration * 60,
                    totalSeconds = duration * 60,
                    todayCompletedMinutes = 0,
                    onSelectDuration = { duration = it },
                    onStart = {},
                    onPause = {},
                    onResume = {},
                    onCancel = {},
                    onBack = {}
                )
            }
        }

        // Initial 25m -> 0h 25m and Earns +5 min
        composeRule.onNodeWithText("0h 25m").assertIsDisplayed()
        composeRule.onNodeWithText("Earns +5 min").assertIsDisplayed()

        // - / + buttons change by exactly 1 minute
        composeRule.onNode(hasContentDescription("Decrease duration by 1 minute", substring = true))
            .performClick()
        assertEquals(24, duration)
        composeRule.onNodeWithText("0h 24m").assertIsDisplayed()

        composeRule.onNode(hasContentDescription("Increase duration by 1 minute", substring = true))
            .performClick()
        assertEquals(25, duration)

        // Preset chip 60m -> 1h 0m and Earns +10 min
        composeRule.onNodeWithText("1h").performClick()
        assertEquals(60, duration)
        composeRule.onNodeWithText("1h 0m").assertIsDisplayed()
        composeRule.onNodeWithText("Earns +10 min").assertIsDisplayed()

        // At 0h 0m Start is disabled
        composeRule.runOnUiThread { duration = 0 }
        composeRule.onNodeWithText("0h 0m").assertIsDisplayed()
        composeRule.onNodeWithText("Start Focus (0 min)").assertIsNotEnabled()

        // Selecting 15m re-enables Start
        composeRule.onNodeWithText("15m").performClick()
        composeRule.onNodeWithText("Start Focus (15 min)").assertIsEnabled()
    }
}
