package com.earnreels.app.features.today

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earnreels.app.blocking.LitePermissionHelper
import com.earnreels.app.blocking.PaymentPauseScheduler
import com.earnreels.app.config.ExternalIntentHelper
import com.earnreels.app.data.preferences.GoalReminderConfig
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.SleepSyncState
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.BlockingMode
import com.earnreels.app.domain.model.DailyHabitSummary
import com.earnreels.app.domain.model.ReelsAllowance
import com.earnreels.app.domain.model.StudyGoal
import com.earnreels.app.domain.model.StudyGoalCategory
import com.earnreels.app.health.HealthConnectManager
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.components.BottomNavBar
import com.earnreels.app.ui.components.CompactHealthStatusLine
import com.earnreels.app.ui.components.HabitCard
import com.earnreels.app.ui.components.ManualSleepEntryDialog
import com.earnreels.app.ui.components.NavTab
import com.earnreels.app.ui.components.PrimaryButton
import com.earnreels.app.ui.components.ReelsWalletRing
import com.earnreels.app.ui.components.RewardCard
import com.earnreels.app.ui.theme.EarnReelsTheme
import com.earnreels.app.ui.theme.GraphiteBackground
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.ProgressAccent
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.SleepAccent
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.SuccessAccent

/**
 * Calm Graphite Home Screen:
 * Centers exclusively on one question: "How much Reels time do I have, and how do I earn more?"
 *
 * Minimal composition:
 * 1. App title "EarnReels" and settings icon
 * 2. Large thin circular progress ring (Reels Wallet)
 * 3. Primary button: "Start Focus"
 * 4. Three compact neutral cards: Focus, Steps, Sleep
 * 5. Today's reward card showing the next achievable reward
 * 6. Bottom navigation: Today, Rewards, History
 */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onStartFocus: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (NavTab) -> Unit,
    onAddGoal: () -> Unit = {},
    onFocusGoal: (StudyGoal) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allowance by viewModel.allowance.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val studyGoals by viewModel.studyGoals.collectAsStateWithLifecycle()
    val goalReminders by viewModel.goalReminders.collectAsStateWithLifecycle()
    val googleTasksState by viewModel.googleTasksState.collectAsStateWithLifecycle()
    val isSyncingGoogleTasks by viewModel.isSyncingGoogleTasks.collectAsStateWithLifecycle()
    val completedFocus by viewModel.completedFocusMinutes.collectAsStateWithLifecycle()
    val sleepSyncMetadata by viewModel.sleepSyncMetadata.collectAsStateWithLifecycle()
    val stepsHealthState by viewModel.stepsHealthState.collectAsStateWithLifecycle()
    val paymentPauseUntilMillis by viewModel.paymentPauseUntilMillis.collectAsStateWithLifecycle()
    val manualSleepError by viewModel.manualSleepError.collectAsStateWithLifecycle()
    var showManualSleepDialog by remember { mutableStateOf(false) }
    var showPaymentPauseDialog by remember { mutableStateOf(false) }
    var hasAllLitePermissions by remember {
        mutableStateOf(LitePermissionHelper.hasAllLitePermissions(context))
    }

    val healthManager = remember(context) { HealthConnectManager(context) }
    val healthPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.refreshHealthData()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshHealthData()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshHealthData()
        hasAllLitePermissions = LitePermissionHelper.hasAllLitePermissions(context)
        if (PaymentPauseScheduler.isPauseExpired(paymentPauseUntilMillis, System.currentTimeMillis())) {
            PaymentPauseScheduler.resumeFromPause(context)
        }
    }

    TodayDashboardContent(
        allowance = allowance,
        summary = summary,
        settings = settings,
        studyGoals = studyGoals,
        goalReminders = goalReminders,
        googleTasksConnected = googleTasksState.isConnected,
        isSyncingGoogleTasks = isSyncingGoogleTasks,
        onSyncGoogleTasks = { viewModel.syncGoogleTasks() },
        completedFocusMinutes = completedFocus,
        sleepSyncMetadata = sleepSyncMetadata,
        stepsHealthState = stepsHealthState,
        paymentPauseUntilMillis = paymentPauseUntilMillis,
        onPauseForPayments = { showPaymentPauseDialog = true },
        onResumeFromPause = { PaymentPauseScheduler.resumeFromPause(context) },
        showLitePermissionsMissing = settings.blockingEnabled &&
            settings.blockingMode == BlockingMode.LITE &&
            !hasAllLitePermissions,
        onGrantSleepPermission = {
            healthPermissionLauncher.launch(healthManager.permissions)
        },
        onInstallOrUpdateHealthConnect = {
            ExternalIntentHelper.openExternalUrl(
                context,
                HealthConnectManager.PLAY_STORE_HEALTH_CONNECT_URL
            )
        },
        onOpenHealthConnectSettings = {
            runCatching { context.startActivity(healthManager.openHealthConnectSettingsIntent()) }
        },
        onLogManualSleep = {
            viewModel.clearManualSleepError()
            showManualSleepDialog = true
        },
        onStartFocus = onStartFocus,
        onAddGoal = onAddGoal,
        onFocusGoal = onFocusGoal,
        onOpenSettings = onOpenSettings,
        onSelectTab = onSelectTab,
        modifier = modifier
    )

    if (showManualSleepDialog) {
        ManualSleepEntryDialog(
            defaultBedHour = settings.targetBedtimeHour,
            defaultBedMinute = settings.targetBedtimeMinute,
            errorMessage = manualSleepError,
            onDismiss = {
                viewModel.clearManualSleepError()
                showManualSleepDialog = false
            },
            onConfirm = { bedH, bedM, wakeH, wakeM ->
                viewModel.logManualSleep(bedH, bedM, wakeH, wakeM) {
                    showManualSleepDialog = false
                }
            }
        )
    }

    if (showPaymentPauseDialog) {
        AlertDialog(
            onDismissRequest = { showPaymentPauseDialog = false },
            containerColor = com.earnreels.app.ui.theme.CardSurface,
            title = {
                Text(
                    text = "Pause for payments",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "Temporarily turns blocking off while you use Google Pay or banking apps, then resumes automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                    listOf(5, 15, 30).forEach { mins ->
                        TextButton(
                            onClick = {
                                showPaymentPauseDialog = false
                                PaymentPauseScheduler.pauseForPayments(context, mins)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Pause for $mins minutes")
                        }
                    }
                    TextButton(
                        onClick = {
                            showPaymentPauseDialog = false
                            PaymentPauseScheduler.pauseForPayments(context, null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Pause until I resume")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showPaymentPauseDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }
}

@Composable
fun TodayDashboardContent(
    allowance: ReelsAllowance,
    summary: DailyHabitSummary?,
    settings: AppSettings,
    completedFocusMinutes: Int,
    sleepSyncMetadata: SleepSyncMetadata = SleepSyncMetadata(),
    stepsHealthState: SleepSyncState? = null,
    paymentPauseUntilMillis: Long? = null,
    onPauseForPayments: () -> Unit = {},
    onResumeFromPause: () -> Unit = {},
    showLitePermissionsMissing: Boolean = false,
    onGrantSleepPermission: () -> Unit = {},
    onInstallOrUpdateHealthConnect: () -> Unit = {},
    onOpenHealthConnectSettings: () -> Unit = {},
    onLogManualSleep: () -> Unit = {},
    onStartFocus: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (NavTab) -> Unit,
    studyGoals: List<StudyGoal> = emptyList(),
    goalReminders: Map<Long, GoalReminderConfig> = emptyMap(),
    googleTasksConnected: Boolean = false,
    isSyncingGoogleTasks: Boolean = false,
    onSyncGoogleTasks: () -> Unit = {},
    onAddGoal: () -> Unit = {},
    onFocusGoal: (StudyGoal) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Scaffold(
        bottomBar = {
            BottomNavBar(
                selectedTab = NavTab.TODAY,
                onTabSelected = onSelectTab
            )
        },
        containerColor = GraphiteBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(Spacing.base))

            // 1. App Title & Settings Icon (Uncluttered)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "EarnReels",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.padding(Spacing.fine)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = SecondaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // 2. Large Thin Circular Progress Ring (Centerpiece)
            ReelsWalletRing(
                remainingMinutes = allowance.currentAllowanceMinutes,
                maxMinutes = settings.dailyReelsCap
            )

            Spacer(modifier = Modifier.height(Spacing.xl))

            // 3. Primary Button: Start Focus
            PrimaryButton(
                text = "Start Focus",
                onClick = onStartFocus
            )

            if (showLitePermissionsMissing) {
                Spacer(modifier = Modifier.height(Spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lite mode needs Usage Access and Display over apps",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text("Set up")
                    }
                }
            }

            if (paymentPauseUntilMillis != null) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Blocking paused for payments",
                        style = MaterialTheme.typography.bodySmall,
                        color = SleepAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onResumeFromPause,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Resume")
                    }
                }
            } else if (settings.blockingEnabled) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                OutlinedButton(
                    onClick = onPauseForPayments,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Pause for payments")
                }
            }

            Spacer(modifier = Modifier.height(Spacing.xl))

            // 4. Three Compact Neutral Habit Cards: Focus, Steps, Sleep
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.cardGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Focus Card
                val focusBlocks = completedFocusMinutes / 25
                HabitCard(
                    title = "Focus",
                    icon = Icons.Rounded.HourglassEmpty,
                    primaryMetric = "$completedFocusMinutes min",
                    secondaryMetric = if (focusBlocks > 0) "$focusBlocks block${if (focusBlocks > 1) "s" else ""} done" else "Goal: 25m blocks",
                    progress = (completedFocusMinutes.toFloat() / 25f).coerceIn(0f, 1f),
                    accentColor = ProgressAccent,
                    onClick = onStartFocus
                )

                // Steps Card
                val steps = summary?.stepsCompleted ?: 0
                val stepGoal = settings.dailyStepGoal
                val stepsReached = steps >= stepGoal
                val showStepsStatus = stepsHealthState in setOf(
                    SleepSyncState.PERMISSION_MISSING,
                    SleepSyncState.NOT_INSTALLED,
                    SleepSyncState.NEEDS_UPDATE
                )
                HabitCard(
                    title = "Steps",
                    icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                    primaryMetric = "%,d / %,d".format(steps, stepGoal),
                    secondaryMetric = if (stepsReached) "Goal reached" else "Health Connect",
                    progress = if (stepGoal > 0) (steps.toFloat() / stepGoal.toFloat()).coerceIn(0f, 1f) else 0f,
                    accentColor = if (stepsReached) SuccessAccent else ProgressAccent,
                    footer = if (showStepsStatus && stepsHealthState != null) {
                        {
                            CompactHealthStatusLine(
                                metadata = SleepSyncMetadata(state = stepsHealthState),
                                onGrantPermission = onGrantSleepPermission,
                                onInstallOrUpdate = onInstallOrUpdateHealthConnect,
                                onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                                overflowLabel = "Steps data options"
                            )
                        }
                    } else null
                )

                // Sleep Card (with merged compact status line)
                val sleepMinutes = summary?.sleepDurationMinutes ?: 0
                val sleepHours = sleepMinutes / 60
                val sleepRemainMin = sleepMinutes % 60
                val sleepTargetMet = summary?.sleepGoalMet == true
                val isSleepLogged = sleepMinutes > 0 || sleepTargetMet || summary?.sleepBedtimeOnTime == true
                HabitCard(
                    title = "Sleep",
                    icon = Icons.Rounded.Bedtime,
                    primaryMetric = if (sleepMinutes > 0) "${sleepHours}h ${sleepRemainMin}m" else "No session logged",
                    secondaryMetric = if (sleepTargetMet) "Target reached" else "Target: ${settings.formattedMinSleep}",
                    progress = if (sleepMinutes > 0 && settings.minSleepDurationMinutes > 0) {
                        (sleepMinutes.toFloat() / settings.minSleepDurationMinutes.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                    accentColor = SleepAccent,
                    footer = {
                        CompactHealthStatusLine(
                            metadata = sleepSyncMetadata,
                            onGrantPermission = onGrantSleepPermission,
                            onInstallOrUpdate = onInstallOrUpdateHealthConnect,
                            onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                            isSleepLoggedOrRewarded = isSleepLogged,
                            onLogManualSleep = onLogManualSleep,
                            overflowLabel = "Sleep data options"
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // 5. Today's Goals Section
            TodayGoalsSection(
                goals = studyGoals,
                goalReminders = goalReminders,
                googleTasksConnected = googleTasksConnected,
                isSyncingGoogleTasks = isSyncingGoogleTasks,
                onSyncGoogleTasks = onSyncGoogleTasks,
                onAddGoal = onAddGoal,
                onFocusGoal = onFocusGoal
            )

            Spacer(modifier = Modifier.height(Spacing.lg))

            // 6. Today's Reward Card: Next Achievable Action
            RewardCard(
                rewardTitle = "Today's reward",
                rewardDescription = if (allowance.canEarnMore) "Complete a 25-minute focus session" else "Daily cap reached (30 min)",
                rewardAmountMinutes = if (allowance.canEarnMore) 5 else 0
            )

            Spacer(modifier = Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun TodayGoalsSection(
    goals: List<StudyGoal>,
    goalReminders: Map<Long, GoalReminderConfig> = emptyMap(),
    googleTasksConnected: Boolean = false,
    isSyncingGoogleTasks: Boolean = false,
    onSyncGoogleTasks: () -> Unit = {},
    onAddGoal: () -> Unit,
    onFocusGoal: (StudyGoal) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Today's Goals",
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (googleTasksConnected) {
                    TextButton(
                        onClick = onSyncGoogleTasks,
                        enabled = !isSyncingGoogleTasks,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (isSyncingGoogleTasks) "Syncing..." else "Sync Tasks")
                    }
                }
                TextButton(
                    onClick = onAddGoal,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add goal")
                }
            }
        }

        if (goals.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "No goals for today yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                    TextButton(
                        onClick = onAddGoal,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Create")
                    }
                }
            }
        } else {
            goals.forEach { goal ->
                val isDone = goal.isCompleted
                val progress = if (goal.targetMinutes > 0) {
                    (goal.completedMinutes.toFloat() / goal.targetMinutes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val accent = when {
                    isDone -> SuccessAccent
                    goal.category == StudyGoalCategory.HEALTH -> SleepAccent
                    else -> ProgressAccent
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PrimaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = accent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = goal.categoryLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isDone) "Completed" else "${goal.completedMinutes} / ${goal.targetMinutes} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isDone) SuccessAccent else SecondaryText
                                    )
                                    val reminder = goalReminders[goal.id]
                                    if (reminder != null && reminder.enabled && !isDone) {
                                        Text(
                                            text = "· ${AppSettings.formatTime(reminder.hour, reminder.minute)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SecondaryText
                                        )
                                    }
                                }
                            }
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Goal completed",
                                    tint = SuccessAccent,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                            } else {
                                TextButton(
                                    onClick = { onFocusGoal(goal) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text("Focus")
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = accent,
                            trackColor = BorderSubtle,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun TodayDashboardPreview() {
    EarnReelsTheme {
        TodayDashboardContent(
            allowance = ReelsAllowance(
                date = "2026-11-17",
                currentAllowanceMinutes = 12,
                totalEarnedToday = 15,
                totalUsedToday = 3,
                maxDailyCap = 30
            ),
            summary = DailyHabitSummary(
                date = "2026-11-17",
                focusMinutesCompleted = 25,
                stepsCompleted = 6240,
                stepGoal = 8000,
                stepRewardAwarded = false,
                workoutCompleted = false,
                sleepBedtimeOnTime = true,
                sleepDurationMinutes = 435,
                sleepGoalMet = true
            ),
            settings = AppSettings(),
            completedFocusMinutes = 25,
            onStartFocus = {},
            onOpenSettings = {},
            onSelectTab = {}
        )
    }
}
