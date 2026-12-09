package com.earnreels.app.features.focus

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earnreels.app.domain.model.FocusMode
import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.SessionMode
import com.earnreels.app.domain.model.StudyGoal
import com.earnreels.app.domain.usecase.CalculateRewardUseCase
import com.earnreels.app.ui.components.DurationSliders
import com.earnreels.app.ui.components.PrimaryButton
import com.earnreels.app.ui.theme.BlockedRed
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.ButtonShape
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.CardSurfaceVariant
import com.earnreels.app.ui.theme.EarnReelsTheme
import com.earnreels.app.ui.theme.GraphiteBackground
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.PillShape
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.ProgressAccent
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.SuccessAccent
import com.earnreels.app.ui.theme.TextMain
import com.earnreels.app.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun FocusScreen(
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val selectedDuration by viewModel.selectedDuration.collectAsStateWithLifecycle()
    val focusMode by viewModel.focusMode.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val status by viewModel.timerStatus.collectAsStateWithLifecycle()
    val remainingSeconds by viewModel.remainingSeconds.collectAsStateWithLifecycle()
    val totalSeconds by viewModel.totalSeconds.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val todayCompletedMinutes by viewModel.todayCompletedMinutes.collectAsStateWithLifecycle()
    val activeGoalTitle by viewModel.activeGoalTitle.collectAsStateWithLifecycle()
    val linkedGoalTitle by viewModel.linkedGoalTitle.collectAsStateWithLifecycle()
    val linkedGoalId by viewModel.linkedGoalId.collectAsStateWithLifecycle()
    val studyGoals by viewModel.studyGoals.collectAsStateWithLifecycle()
    val completionSummary by viewModel.lastCompletionSummary.collectAsStateWithLifecycle()
    val interruptedMessage by viewModel.interruptedMessage.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.restoreRunningSessionIfNeeded(context)
    }

    val linkedGoalRemainingMinutes = remember(studyGoals, linkedGoalId) {
        studyGoals.firstOrNull { it.id == linkedGoalId }?.remainingMinutes
    }

    FocusTimerContent(
        selectedDuration = selectedDuration,
        focusMode = focusMode,
        activeMode = activeMode,
        status = status,
        remainingSeconds = remainingSeconds,
        totalSeconds = totalSeconds,
        elapsedSeconds = elapsedSeconds,
        todayCompletedMinutes = todayCompletedMinutes,
        goalTitle = activeGoalTitle ?: linkedGoalTitle,
        linkedGoalRemainingMinutes = linkedGoalRemainingMinutes,
        completionSummary = completionSummary,
        interruptedMessage = interruptedMessage,
        onDismissInterrupted = { viewModel.dismissInterruptedMessage() },
        onSelectMode = { viewModel.selectMode(it) },
        onSelectDuration = { viewModel.selectDuration(it) },
        onStart = { viewModel.startSession(context) },
        onPause = { viewModel.pauseSession(context) },
        onResume = { viewModel.resumeSession(context) },
        onCancel = { viewModel.cancelSession(context) },
        onStopAndFinish = { viewModel.stopAndFinishStopwatch(context) },
        onAcknowledgeCompletion = { viewModel.acknowledgeCompletion() },
        onBack = onBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerContent(
    selectedDuration: Int,
    status: TimerStatus,
    remainingSeconds: Int,
    totalSeconds: Int,
    todayCompletedMinutes: Int,
    onSelectDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focusMode: FocusMode = FocusMode.TIMER,
    activeMode: SessionMode = SessionMode.COUNTDOWN,
    elapsedSeconds: Int = 0,
    goalTitle: String? = null,
    linkedGoalRemainingMinutes: Int? = null,
    completionSummary: FocusCompletionSummary? = null,
    interruptedMessage: String? = null,
    onDismissInterrupted: () -> Unit = {},
    onSelectMode: (FocusMode) -> Unit = {},
    onStopAndFinish: () -> Unit = {},
    onAcknowledgeCompletion: () -> Unit = {}
) {
    val isRunning = status == TimerStatus.RUNNING
    val isPaused = status == TimerStatus.PAUSED
    val isIdle = status == TimerStatus.IDLE || status == TimerStatus.COMPLETED
    val isStopwatchSessionActive = !isIdle && activeMode == SessionMode.COUNT_UP
    val displayStopwatch = if (!isIdle) {
        activeMode == SessionMode.COUNT_UP
    } else {
        focusMode == FocusMode.STOPWATCH
    }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showUnderTenMinDialog by remember { mutableStateOf(false) }
    var pendingExitAfterDiscard by remember { mutableStateOf(false) }

    BackHandler(enabled = isStopwatchSessionActive) {
        pendingExitAfterDiscard = true
        showDiscardDialog = true
    }

    val currentTotal = if (isIdle) selectedDuration * 60 else totalSeconds
    val currentRemaining = if (isIdle) selectedDuration * 60 else remainingSeconds

    val progress = if (displayStopwatch) {
        if (isIdle) 0f else (elapsedSeconds.toFloat() / FocusTimerController.MAX_STOPWATCH_SECONDS.toFloat()).coerceIn(0f, 1f)
    } else if (currentTotal > 0) {
        (currentRemaining.toFloat() / currentTotal.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "focus_timer_ring"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GraphiteBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.base)
    ) {
        // Top Header
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(Spacing.base))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (isStopwatchSessionActive) {
                            pendingExitAfterDiscard = true
                            showDiscardDialog = true
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = SecondaryText
                    )
                }

                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )

                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        // Mode Switch (Timer | Stopwatch)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = focusMode == FocusMode.TIMER,
                onClick = { onSelectMode(FocusMode.TIMER) },
                enabled = isIdle,
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = CardSurfaceVariant,
                    activeContentColor = PrimaryText,
                    inactiveContainerColor = CardSurface,
                    inactiveContentColor = SecondaryText
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = "Timer mode" }
            ) {
                Text("Timer")
            }
            SegmentedButton(
                selected = focusMode == FocusMode.STOPWATCH,
                onClick = { onSelectMode(FocusMode.STOPWATCH) },
                enabled = isIdle,
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = CardSurfaceVariant,
                    activeContentColor = PrimaryText,
                    inactiveContainerColor = CardSurface,
                    inactiveContentColor = SecondaryText
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics { contentDescription = "Stopwatch mode" }
            ) {
                Text("Stopwatch")
            }
        }

        // Active Linked Goal Pill
        if (!goalTitle.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .background(CardSurface, PillShape)
                    .border(1.dp, BorderSubtle, PillShape)
                    .padding(horizontal = Spacing.md, vertical = Spacing.fine)
            ) {
                Text(
                    text = "Goal: $goalTitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = ProgressAccent
                )
            }
        }

        // Reboot interruption banner
        if (!interruptedMessage.isNullOrBlank()) {
            Card(
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = interruptedMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockedRed
                    )
                    TextButton(
                        onClick = onDismissInterrupted,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Dismiss", color = LimeAccent)
                    }
                }
            }
        }

        // Completion Banner when finishing a session
        if (status == TimerStatus.COMPLETED && completionSummary != null) {
            Card(
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(Spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Text(
                        text = if (completionSummary.earnedMinutes > 0) {
                            "Session complete • +${completionSummary.earnedMinutes} min earned"
                        } else {
                            "No minutes earned - under 10 min"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (completionSummary.earnedMinutes > 0) SuccessAccent else SecondaryText
                    )
                    Text(
                        text = "Elapsed: ${completionSummary.elapsedMinutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                    TextButton(
                        onClick = onAcknowledgeCompletion,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Done", color = LimeAccent)
                    }
                }
            }
        }

        // Thin Circular Timer / Stopwatch Display
        if (displayStopwatch) {
            val activeElapsed = if (isIdle) 0 else elapsedSeconds
            val swHours = activeElapsed / 3600
            val swMinutes = (activeElapsed % 3600) / 60
            val swSecs = activeElapsed % 60
            val totalElapsedMinutes = activeElapsed / 60
            val earnedSoFar = remember(totalElapsedMinutes) {
                CalculateRewardUseCase().forFocusSession(totalElapsedMinutes)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(240.dp)
                ) {
                    Canvas(modifier = Modifier.size(240.dp)) {
                        val stroke = 8.dp.toPx()
                        drawCircle(
                            color = BorderSubtle,
                            style = Stroke(width = stroke)
                        )
                        drawArc(
                            color = ProgressAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format(Locale.ROOT, "%02d:%02d:%02d", swHours, swMinutes, swSecs),
                            style = MaterialTheme.typography.headlineLarge,
                            color = PrimaryText,
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = "Elapsed $swHours hours $swMinutes minutes"
                            }
                        )
                        Spacer(modifier = Modifier.height(Spacing.fine))
                        Text(
                            text = if (isIdle) "Ready" else "Counting up",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isRunning) ProgressAccent else SecondaryText
                        )
                    }
                }

                if (isIdle) {
                    Text(
                        text = "Work as long as you need. Stop when you're done.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                } else {
                    Text(
                        text = "Earns +$earnedSoFar min so far",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (earnedSoFar > 0) ProgressAccent else SecondaryText
                    )
                    if (linkedGoalRemainingMinutes != null &&
                        linkedGoalRemainingMinutes > 0 &&
                        totalElapsedMinutes >= linkedGoalRemainingMinutes
                    ) {
                        Text(
                            text = "Goal reached",
                            style = MaterialTheme.typography.labelMedium,
                            color = SuccessAccent
                        )
                    }
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(240.dp)
            ) {
                Canvas(modifier = Modifier.size(240.dp)) {
                    val stroke = 8.dp.toPx()
                    drawCircle(
                        color = BorderSubtle,
                        style = Stroke(width = stroke)
                    )
                    drawArc(
                        color = ProgressAccent,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val minutes = currentRemaining / 60
                    val seconds = currentRemaining % 60
                    Text(
                        text = String.format(Locale.ROOT, "%02d:%02d", minutes, seconds),
                        style = MaterialTheme.typography.displayLarge,
                        color = PrimaryText
                    )
                    Spacer(modifier = Modifier.height(Spacing.fine))
                    Text(
                        text = when (status) {
                            TimerStatus.RUNNING -> "In focus"
                            TimerStatus.PAUSED -> "Paused"
                            TimerStatus.COMPLETED -> "Completed"
                            TimerStatus.IDLE -> "Ready"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRunning) ProgressAccent else SecondaryText
                    )
                }
            }

            // Duration Selector (Timer mode only)
            val previewReward = remember(selectedDuration) {
                CalculateRewardUseCase().forFocusSession(selectedDuration)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Session length",
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryText
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                DurationSliders(
                    totalMinutes = selectedDuration,
                    onMinutesChange = onSelectDuration,
                    presets = FocusSession.PRESET_DURATIONS,
                    enabled = isIdle,
                    minMinutes = 0,
                    maxMinutes = FocusSession.MAX_DURATION_MINUTES
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = when {
                        selectedDuration == 0 -> "Select at least 1 minute to start"
                        previewReward == 0 -> "Under 10 min earns +0 min"
                        selectedDuration > 120 -> "Earns +$previewReward min • Reward maxes out at 20 min"
                        else -> "Earns +$previewReward min"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (previewReward > 0) ProgressAccent else SecondaryText
                )
            }
        }

        // Action Buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Spacing.xl)
        ) {
            if (isIdle) {
                if (displayStopwatch) {
                    PrimaryButton(
                        text = "Start",
                        enabled = true,
                        onClick = onStart
                    )
                } else {
                    val hours = selectedDuration / 60
                    val mins = selectedDuration % 60
                    val startLabel = if (hours > 0) {
                        "Start Focus (${hours}h ${mins}m)"
                    } else {
                        "Start Focus (${mins} min)"
                    }
                    PrimaryButton(
                        text = startLabel,
                        enabled = FocusSession.isValidDuration(selectedDuration),
                        onClick = onStart
                    )
                }
            } else if (activeMode == SessionMode.COUNT_UP) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Card(
                        shape = ButtonShape,
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .height(Spacing.buttonHeight)
                            .clickable {
                                pendingExitAfterDiscard = false
                                showDiscardDialog = true
                            }
                            .semantics { contentDescription = "Discard stopwatch session" }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = "Discard",
                                style = MaterialTheme.typography.labelLarge,
                                color = BlockedRed
                            )
                        }
                    }

                    Card(
                        shape = ButtonShape,
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceVariant),
                        border = BorderStroke(1.dp, ProgressAccent),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .height(Spacing.buttonHeight)
                            .clickable {
                                if (elapsedSeconds < 600) {
                                    showUnderTenMinDialog = true
                                } else {
                                    onStopAndFinish()
                                }
                            }
                            .semantics { contentDescription = "Stop and finish stopwatch session" }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = "Stop & finish",
                                style = MaterialTheme.typography.labelLarge,
                                color = PrimaryText
                            )
                        }
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Card(
                        shape = ButtonShape,
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .height(Spacing.buttonHeight)
                            .clickable { onCancel() }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = BlockedRed
                            )
                        }
                    }

                    Card(
                        shape = ButtonShape,
                        colors = CardDefaults.cardColors(containerColor = CardSurfaceVariant),
                        border = BorderStroke(1.dp, ProgressAccent),
                        modifier = Modifier
                            .weight(1f)
                            .height(Spacing.buttonHeight)
                            .clickable {
                                if (isRunning) onPause()
                                else onResume()
                            }
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isRunning) "Pause" else "Resume",
                                tint = PrimaryText
                            )
                            Spacer(modifier = Modifier.size(Spacing.sm))
                            Text(
                                text = if (isRunning) "Pause" else "Resume",
                                style = MaterialTheme.typography.labelLarge,
                                color = PrimaryText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.base))

            // Completed Focus Today Stats Card
            Card(
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.cardPadding, vertical = Spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Completed today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                    Text(
                        text = "$todayCompletedMinutes min",
                        style = MaterialTheme.typography.titleSmall,
                        color = PrimaryText
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = {
                showDiscardDialog = false
                pendingExitAfterDiscard = false
            },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Discard focus session?",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Text(
                    text = "Discarding this session means no Reels minutes will be earned.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onCancel()
                        if (pendingExitAfterDiscard) {
                            pendingExitAfterDiscard = false
                            onBack()
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Discard", color = BlockedRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        pendingExitAfterDiscard = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Keep going", color = TextSecondary)
                }
            }
        )
    }

    if (showUnderTenMinDialog) {
        AlertDialog(
            onDismissRequest = { showUnderTenMinDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Under 10 minutes",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Text(
                    text = "Less than 10 minutes earns no Reels time. Finish anyway or discard?",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnderTenMinDialog = false
                        onStopAndFinish()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Finish anyway", color = LimeAccent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUnderTenMinDialog = false
                        onCancel()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Discard", color = BlockedRed)
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
fun FocusTimerPreview() {
    EarnReelsTheme {
        FocusTimerContent(
            selectedDuration = 25,
            status = TimerStatus.RUNNING,
            remainingSeconds = 21 * 60 + 40,
            totalSeconds = 25 * 60,
            todayCompletedMinutes = 25,
            goalTitle = "Calculus Lecture 4",
            onSelectDuration = {},
            onStart = {},
            onPause = {},
            onResume = {},
            onCancel = {},
            onBack = {}
        )
    }
}
