package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.SleepSyncState
import com.earnreels.app.ui.components.CompactHealthStatusLine
import com.earnreels.app.ui.theme.EarnReelsTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SleepStatusRowUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun compactStatusLine_rendersEveryStateAt130FontScale_withoutButtonSqueeze() {
        var metadata by mutableStateOf(SleepSyncMetadata(SleepSyncState.PERMISSION_MISSING))
        var isLogged by mutableStateOf(false)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)
            ) {
                EarnReelsTheme {
                    CompactHealthStatusLine(
                        metadata = metadata,
                        isSleepLoggedOrRewarded = isLogged,
                        onGrantPermission = {},
                        onInstallOrUpdate = {},
                        onOpenHealthConnectSettings = {},
                        onLogManualSleep = {},
                        modifier = Modifier.width(360.dp)
                    )
                }
            }
        }

        // 1. Permission needed -> "Allow access"
        composeRule.onNodeWithText("Health Connect permission needed").assertIsDisplayed()
        val allowBounds = composeRule.onNodeWithText("Allow access").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(allowBounds.right > allowBounds.left)

        // Overflow menu exposes secondary actions
        composeRule.onNodeWithContentDescription("Sleep data options").performClick()
        composeRule.onNodeWithText("Log manually").assertIsDisplayed()
        composeRule.onNodeWithText("Open Health Connect settings").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { }
        // Dismiss dropdown
        composeRule.onNodeWithText("Open Health Connect settings").performClick()

        // 2. Not installed -> "Install"
        composeRule.runOnUiThread { metadata = SleepSyncMetadata(SleepSyncState.NOT_INSTALLED) }
        composeRule.onNodeWithText("Health Connect not installed").assertIsDisplayed()
        composeRule.onNodeWithText("Install").assertIsDisplayed()

        // 3. Needs update -> "Update"
        composeRule.runOnUiThread { metadata = SleepSyncMetadata(SleepSyncState.NEEDS_UPDATE) }
        composeRule.onNodeWithText("Update Health Connect").assertIsDisplayed()
        composeRule.onNodeWithText("Update").assertIsDisplayed()

        // 4. No data -> "Log manually" primary action, not squeezed
        composeRule.runOnUiThread { metadata = SleepSyncMetadata(SleepSyncState.NO_DATA) }
        composeRule.onNodeWithText("No sleep data yet").assertIsDisplayed()
        val manualBounds = composeRule.onNodeWithText("Log manually").assertIsDisplayed().getUnclippedBoundsInRoot()
        val widthDp = manualBounds.right - manualBounds.left
        val heightDp = manualBounds.bottom - manualBounds.top
        assertTrue("Expected horizontal pill button, got ${widthDp}x${heightDp}", widthDp > heightDp)

        // 5. Synced & logged -> collapses to one-line status and hides "Log manually"
        composeRule.runOnUiThread {
            metadata = SleepSyncMetadata(SleepSyncState.SYNCED, lastSyncedAtMillis = 1_765_180_800_000L)
            isLogged = true
        }
        composeRule.onNodeWithText("Log manually").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Sleep data options").assertIsDisplayed()

        // 6. Not supported -> status text only, no action
        composeRule.runOnUiThread {
            metadata = SleepSyncMetadata(SleepSyncState.NOT_SUPPORTED)
            isLogged = false
        }
        composeRule.onNodeWithText("Health Connect not supported").assertIsDisplayed()
        composeRule.onNodeWithText("Allow access").assertDoesNotExist()
        composeRule.onNodeWithText("Log manually").assertDoesNotExist()
    }
}
