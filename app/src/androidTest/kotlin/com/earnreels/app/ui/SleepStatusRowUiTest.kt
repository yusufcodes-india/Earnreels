package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.SleepSyncState
import com.earnreels.app.ui.components.SleepStatusRow
import com.earnreels.app.ui.theme.EarnReelsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SleepStatusRowUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rendersExpectedTextAndActionForEveryHealthConnectState() {
        var metadata by mutableStateOf(SleepSyncMetadata(SleepSyncState.PERMISSION_MISSING))

        composeRule.setContent {
            EarnReelsTheme {
                SleepStatusRow(
                    metadata = metadata,
                    onGrantPermission = {},
                    onInstallOrUpdate = {},
                    onOpenHealthConnectSettings = {}
                )
            }
        }

        // 1. Permission needed
        composeRule.onNodeWithText("Permission needed").assertIsDisplayed()
        composeRule.onNodeWithText("Grant permission").assertIsDisplayed()

        // 2. Not installed
        composeRule.runOnUiThread {
            metadata = SleepSyncMetadata(SleepSyncState.NOT_INSTALLED)
        }
        composeRule.onNodeWithText("Health Connect not installed").assertIsDisplayed()
        composeRule.onNodeWithText("Install or update Health Connect").assertIsDisplayed()

        // 3. Needs update
        composeRule.runOnUiThread {
            metadata = SleepSyncMetadata(SleepSyncState.NEEDS_UPDATE)
        }
        composeRule.onNodeWithText("Health Connect update required").assertIsDisplayed()
        composeRule.onNodeWithText("Install or update Health Connect").assertIsDisplayed()

        // 4. No data
        composeRule.runOnUiThread {
            metadata = SleepSyncMetadata(SleepSyncState.NO_DATA)
        }
        composeRule.onNodeWithText("No sleep data yet - check your watch or sleep app").assertIsDisplayed()
        composeRule.onNodeWithText("Open Health Connect settings").assertIsDisplayed()

        // 5. Synced
        composeRule.runOnUiThread {
            metadata = SleepSyncMetadata(SleepSyncState.SYNCED, lastSyncedAtMillis = 1_765_180_800_000L)
        }
        composeRule.onNodeWithText("Open Health Connect settings").assertIsDisplayed()
    }
}
