package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.SleepSyncState
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.features.settings.GoalsSettingsContent
import com.earnreels.app.ui.components.CompactHealthStatusLine
import com.earnreels.app.ui.components.DurationSliders
import com.earnreels.app.ui.theme.EarnReelsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccessibilityUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun slidersAndSteppersExposeUnitsAndValues_andTouchTargetsAreAtLeast48dp() {
        composeRule.setContent {
            EarnReelsTheme {
                Column {
                    DurationSliders(
                        totalMinutes = 90,
                        onMinutesChange = {},
                        presets = FocusSession.PRESET_DURATIONS
                    )
                    CompactHealthStatusLine(
                        metadata = SleepSyncMetadata(SleepSyncState.PERMISSION_MISSING),
                        onGrantPermission = {},
                        onInstallOrUpdate = {},
                        onOpenHealthConnectSettings = {}
                    )
                }
            }
        }

        // Sliders & steppers expose unit and current value
        composeRule.onNode(hasContentDescription("Hours slider, 1 hours")).assertExists()
        composeRule.onNode(hasContentDescription("Minutes slider, 30 minutes")).assertExists()
        composeRule.onNode(
            hasContentDescription("Decrease duration by 1 minute, currently 1 hours 30 minutes")
        ).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        composeRule.onNode(
            hasContentDescription("Increase duration by 1 minute, currently 1 hours 30 minutes")
        ).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        // Preset chips and status action button >= 48dp
        composeRule.onNodeWithText("25m").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Allow access").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun goalsSettingsSteppersExposeUnitsAndValues_andSaveTargetIs48dp() {
        composeRule.setContent {
            EarnReelsTheme {
                GoalsSettingsContent(
                    savedSettings = AppSettings(dailyStepGoal = 8500, isFirstTimeGoalsSetup = false),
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

        composeRule.onNode(
            hasContentDescription("Decrease step goal, currently 8500 steps")
        ).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        composeRule.onNode(
            hasContentDescription("Increase step goal, currently 8500 steps")
        ).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Save Goals & Limits").assertHeightIsAtLeast(48.dp)
    }
}
