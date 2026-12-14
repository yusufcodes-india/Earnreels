package com.earnreels.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.BlockingMode
import com.earnreels.app.domain.model.ReelsAllowance
import com.earnreels.app.features.settings.SettingsScreen
import com.earnreels.app.features.settings.SettingsViewModel
import com.earnreels.app.features.today.TodayDashboardContent
import com.earnreels.app.health.HealthConnectManager
import com.earnreels.app.ui.theme.EarnReelsTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BlockingModeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun settingsScreen_modeSelectorSwitchesToLite_andShowsPermissionsAndQuickToggle() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dsFile = File(context.filesDir, "blocking_mode_ui_test_${System.nanoTime()}.preferences_pb")
        val prefs = UserPreferences.forTest(PreferenceDataStoreFactory.create(scope = scope) { dsFile })
        val db = EarnReelsDatabase.getInstance(context)
        val vm = SettingsViewModel(prefs, HealthConnectManager(context), db)

        composeRule.setContent {
            EarnReelsTheme {
                SettingsScreen(
                    viewModel = vm,
                    onBack = {}
                )
            }
        }

        // Default Precise mode shows Quick Toggle (Sideload) row
        composeRule.onNodeWithText("Precise").assertHeightIsAtLeast(48.dp).assertIsDisplayed()
        composeRule.onNodeWithText("Lite").assertHeightIsAtLeast(48.dp).assertIsDisplayed()
        composeRule.onNodeWithText("Quick Toggle (Sideload)").performScrollTo().assertIsDisplayed()

        // Switch to Lite mode -> metered toggles and Usage Access / Overlay rows appear
        composeRule.onNodeWithText("Lite").performScrollTo().performClick()
        composeRule.onNodeWithText("Meter Instagram").assertIsDisplayed()
        composeRule.onNodeWithText("Meter YouTube").assertIsDisplayed()
        composeRule.onNodeWithText("Usage Access").assertIsDisplayed()
        composeRule.onNodeWithText("Display over other apps").assertIsDisplayed()
    }

    @Test
    fun todayScreen_showsLitePermissionStatusAndPauseShortcutAndPausedBanner() {
        var pauseUntil by mutableStateOf<Long?>(null)

        composeRule.setContent {
            EarnReelsTheme {
                TodayDashboardContent(
                    allowance = ReelsAllowance(date = "2026-12-09", currentAllowanceMinutes = 10),
                    summary = null,
                    settings = AppSettings(blockingEnabled = true, blockingMode = BlockingMode.LITE),
                    completedFocusMinutes = 0,
                    paymentPauseUntilMillis = pauseUntil,
                    showLitePermissionsMissing = true,
                    onPauseForPayments = { pauseUntil = 1_999_999_999_999L },
                    onResumeFromPause = { pauseUntil = null },
                    onStartFocus = {},
                    onOpenSettings = {},
                    onSelectTab = {}
                )
            }
        }

        composeRule.onNodeWithText("Lite mode needs Usage Access and Display over apps").assertIsDisplayed()
        composeRule.onNodeWithText("Pause for payments").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Blocking paused for payments").assertIsDisplayed()
        composeRule.onNodeWithText("Resume").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Pause for payments").assertIsDisplayed()
    }
}
