package com.earnreels.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.earnreels.app.blocking.LiteBlockerService
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.features.commitment.CommitmentDisableScreen
import com.earnreels.app.features.commitment.CommitmentEnableScreen
import com.earnreels.app.features.focus.FocusScreen
import com.earnreels.app.features.focus.FocusViewModel
import com.earnreels.app.features.history.HistoryScreen
import com.earnreels.app.features.history.HistoryViewModel
import com.earnreels.app.features.goals.GoalListScreen
import com.earnreels.app.features.goals.AddGoalScreen
import com.earnreels.app.features.rewards.RewardsViewModel
import com.earnreels.app.features.rewards.RewardsScreen
import com.earnreels.app.features.settings.AboutScreen
import com.earnreels.app.features.settings.GoalsSettingsScreen
import com.earnreels.app.features.settings.HealthRationaleScreen
import com.earnreels.app.features.settings.SettingsScreen
import com.earnreels.app.features.settings.SettingsViewModel
import com.earnreels.app.health.HealthConnectManager
import com.earnreels.app.features.today.TodayScreen
import com.earnreels.app.features.today.TodayViewModel
import com.earnreels.app.ui.components.NavTab
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun MainNavigation(initialKey: NavKey = TodayNavKey) {
    val context = LocalContext.current
    val backStack = rememberNavBackStack(initialKey)

    val todayViewModel = remember(context) { TodayViewModel.create(context) }
    val rewardsViewModel = remember(context) { RewardsViewModel.create(context) }
    val historyViewModel = remember(context) { HistoryViewModel.create(context) }
    val settingsViewModel = remember(context) { SettingsViewModel.create(context) }

    val activeSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
    LaunchedEffect(
        activeSettings.blockingEnabled,
        activeSettings.blockingMode,
        activeSettings.liteMeterInstagram,
        activeSettings.liteMeterYouTube
    ) {
        LiteBlockerService.syncState(context, activeSettings)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        TodayProvider.shared.refresh()
        settingsViewModel.promoteDuePendingGoals()
    }

    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = LocalDateTime.of(now.toLocalDate().plusDays(1), LocalTime.MIDNIGHT)
            val delayMillis = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
            delay(delayMillis + 250L)
            TodayProvider.shared.refresh()
            settingsViewModel.promoteDuePendingGoals()
        }
    }
    val goalListViewModel = remember(context) {
        val db = EarnReelsDatabase.getInstance(context)
        val goalRepo = com.earnreels.app.data.repository.StudyGoalRepository(db.studyGoalDao())
        com.earnreels.app.features.goals.GoalListViewModel(goalRepo)
    }
    val addGoalViewModel = remember(context) {
        val db = EarnReelsDatabase.getInstance(context)
        val prefs = UserPreferences(context)
        val goalRepo = com.earnreels.app.data.repository.StudyGoalRepository(db.studyGoalDao())
        com.earnreels.app.features.goals.AddGoalViewModel(goalRepo, prefs, TodayProvider.shared, context.applicationContext)
    }
    val focusViewModel = remember(context) {
        val db = EarnReelsDatabase.getInstance(context)
        val prefs = UserPreferences(context)
        val focusRepo = FocusRepository(db.focusSessionDao())
        val rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), prefs)
        val streakRepo = StreakRepository(db.streakDao(), rewardsRepo)
        val goalRepo = com.earnreels.app.data.repository.StudyGoalRepository(db.studyGoalDao())
        FocusViewModel(focusRepo, streakRepo, goalRepo, TodayProvider.shared, prefs)
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            // --- Goals feature ---
            entry<GoalsNavKey> {
                GoalListScreen(
                    viewModel = goalListViewModel,
                    onAddGoal = { backStack.add(GoalsAddNavKey) },
                    onNavigateBack = { backStack.removeLastOrNull() }
                )
            }
            entry<GoalsAddNavKey> {
                AddGoalScreen(
                    viewModel = addGoalViewModel,
                    onGoalAdded = { backStack.removeLastOrNull() },
                    onCancel = { backStack.removeLastOrNull() }
                )
            }
            // --- Main app screens ---
            entry<TodayNavKey> {
                TodayScreen(
                    viewModel = todayViewModel,
                    onStartFocus = { backStack.add(FocusNavKey) },
                    onAddGoal = { backStack.add(GoalsAddNavKey) },
                    onFocusGoal = { goal ->
                        focusViewModel.setLinkedGoal(goal.id, goal.title)
                        backStack.add(FocusNavKey)
                    },
                    onOpenSettings = { backStack.add(SettingsNavKey) },
                    onSelectTab = { tab ->
                        when (tab) {
                            NavTab.TODAY -> {}
                            NavTab.REWARDS -> backStack.add(RewardsNavKey)
                            NavTab.HISTORY -> backStack.add(HistoryNavKey)
                            NavTab.GOALS -> backStack.add(GoalsNavKey)
                        }
                    },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<RewardsNavKey> {
                RewardsScreen(
                    viewModel = rewardsViewModel,
                    onSelectTab = { tab: NavTab ->
                        when (tab) {
                            NavTab.TODAY -> backStack.removeLastOrNull()
                            NavTab.REWARDS -> {}
                            NavTab.HISTORY -> {
                                backStack.removeLastOrNull()
                                backStack.add(HistoryNavKey)
                            }
                            NavTab.GOALS -> backStack.add(GoalsNavKey)
                        }
                    },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<HistoryNavKey> {
                HistoryScreen(
                    viewModel = historyViewModel,
                    onSelectTab = { tab ->
                        when (tab) {
                            NavTab.TODAY -> backStack.removeLastOrNull()
                            NavTab.REWARDS -> {
                                backStack.removeLastOrNull()
                                backStack.add(RewardsNavKey)
                            }
                            NavTab.HISTORY -> {}
                            NavTab.GOALS -> backStack.add(GoalsNavKey)
                        }
                    },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<FocusNavKey> {
                FocusScreen(
                    viewModel = focusViewModel,
                    onBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<SettingsNavKey> {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { backStack.removeLastOrNull() },
                    onOpenGoalsSettings = { backStack.add(GoalsSettingsNavKey) },
                    onOpenAbout = { backStack.add(AboutNavKey) },
                    onEnableCommitment = { backStack.add(CommitmentEnableNavKey) },
                    onDisableCommitment = { backStack.add(CommitmentDisableNavKey(proceedToUninstall = false)) },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<GoalsSettingsNavKey> {
                GoalsSettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<AboutNavKey> {
                val commitmentState by settingsViewModel.commitmentState.collectAsStateWithLifecycle()
                AboutScreen(
                    commitmentEnabled = commitmentState.enabled,
                    onBack = { backStack.removeLastOrNull() },
                    onStartUninstallWithPledge = {
                        backStack.add(CommitmentDisableNavKey(proceedToUninstall = true))
                    },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<CommitmentEnableNavKey> {
                CommitmentEnableScreen(
                    onConfirmEnable = { pledge ->
                        settingsViewModel.enableCommitmentMode(pledge)
                        backStack.removeLastOrNull()
                    },
                    onCancel = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<CommitmentDisableNavKey> { key ->
                val commitmentState by settingsViewModel.commitmentState.collectAsStateWithLifecycle()
                CommitmentDisableScreen(
                    savedPledge = commitmentState.pledge,
                    proceedToUninstall = key.proceedToUninstall,
                    onDisableConfirmed = { settingsViewModel.disableCommitmentMode() },
                    onCancel = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
            entry<HealthRationaleNavKey> {
                HealthRationaleScreen(
                    onOpenSettings = {
                        val intent = HealthConnectManager(context).openHealthConnectSettingsIntent()
                        runCatching { context.startActivity(intent) }
                    },
                    onClose = {
                        if (backStack.size > 1) {
                            backStack.removeLastOrNull()
                        } else {
                            backStack.add(TodayNavKey)
                        }
                    },
                    modifier = Modifier.fillMaxSize().safeDrawingPadding()
                )
            }
        }
    )
}
