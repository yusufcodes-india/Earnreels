package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.domain.model.FocusMode
import com.earnreels.app.domain.model.SessionMode
import com.earnreels.app.features.focus.FocusTimerContent
import com.earnreels.app.features.focus.TimerStatus
import com.earnreels.app.ui.theme.EarnReelsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StopwatchFocusUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun modeSwitch_stopwatchStartStopDiscardAndUnder10MinDialog() {
        var mode by mutableStateOf(FocusMode.TIMER)
        var status by mutableStateOf(TimerStatus.IDLE)
        var activeMode by mutableStateOf(SessionMode.COUNTDOWN)
        var elapsedSeconds by mutableIntStateOf(0)

        composeRule.setContent {
            EarnReelsTheme {
                FocusTimerContent(
                    selectedDuration = 25,
                    focusMode = mode,
                    activeMode = activeMode,
                    status = status,
                    remainingSeconds = 25 * 60,
                    totalSeconds = 25 * 60,
                    elapsedSeconds = elapsedSeconds,
                    todayCompletedMinutes = 0,
                    onSelectMode = { mode = it },
                    onSelectDuration = {},
                    onStart = {
                        if (mode == FocusMode.STOPWATCH) {
                            activeMode = SessionMode.COUNT_UP
                            status = TimerStatus.RUNNING
                        }
                    },
                    onPause = {},
                    onResume = {},
                    onCancel = { status = TimerStatus.IDLE },
                    onStopAndFinish = { status = TimerStatus.COMPLETED },
                    onBack = {}
                )
            }
        }

        // Segmented control switches from Timer to Stopwatch
        composeRule.onNodeWithText("Session length").assertIsDisplayed()
        composeRule.onNodeWithText("Stopwatch").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(FocusMode.STOPWATCH, mode)
        composeRule.onNodeWithText("Session length").assertDoesNotExist()
        composeRule.onNodeWithText("00:00:00").assertIsDisplayed()
        composeRule.onNodeWithText("Work as long as you need. Stop when you're done.").assertIsDisplayed()
        composeRule.onNodeWithText("Start").assertHeightIsAtLeast(48.dp).performClick()

        // Running: segmented control disabled (one session at a time), Stop & finish + Discard >= 48dp
        assertEquals(TimerStatus.RUNNING, status)
        composeRule.onNodeWithContentDescription("Timer mode").assertIsNotEnabled()
        composeRule.onNodeWithText("Earns +0 min so far").assertIsDisplayed()
        composeRule.onNodeWithText("Stop & finish").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Discard").assertHeightIsAtLeast(48.dp)

        // Under 10 min Stop & finish shows confirmation dialog
        composeRule.onNodeWithText("Stop & finish").performClick()
        composeRule.onNodeWithText("Less than 10 minutes earns no Reels time. Finish anyway or discard?")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Finish anyway").performClick()
        assertEquals(TimerStatus.COMPLETED, status)

        // Restart and test Discard confirmation
        composeRule.runOnUiThread {
            status = TimerStatus.RUNNING
            elapsedSeconds = 600
        }
        composeRule.onNodeWithText("Earns +2 min so far").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.onNodeWithText("Discarding this session means no Reels minutes will be earned.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Discard").performClick()
        assertEquals(TimerStatus.IDLE, status)
    }
}
