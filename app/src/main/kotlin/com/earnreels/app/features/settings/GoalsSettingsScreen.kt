package com.earnreels.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.HabitRewardType
import com.earnreels.app.ui.components.PrimaryButton
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.CharcoalBackground
import com.earnreels.app.ui.theme.ErrorRed
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.SleepAccent
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.TextMain
import com.earnreels.app.ui.theme.TextSecondary

@Composable
fun GoalsSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val savedSettings by viewModel.settings.collectAsStateWithLifecycle()

    GoalsSettingsContent(
        savedSettings = savedSettings,
        onSave = { steps, bedH, bedM, tol, sleep, cap ->
            viewModel.saveGoalsAndLimits(
                dailyStepGoal = steps,
                targetBedtimeHour = bedH,
                targetBedtimeMinute = bedM,
                bedtimeToleranceMinutes = tol,
                minSleepDurationMinutes = sleep,
                dailyReelsCap = cap
            )
            onBack()
        },
        onCancelPendingSteps = { viewModel.cancelPendingStepGoal() },
        onCancelPendingBedtime = { viewModel.cancelPendingTargetBedtime() },
        onCancelPendingTolerance = { viewModel.cancelPendingBedtimeTolerance() },
        onCancelPendingMinSleep = { viewModel.cancelPendingMinSleep() },
        onCancelPendingDailyCap = { viewModel.cancelPendingDailyCap() },
        onBack = onBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalsSettingsContent(
    savedSettings: AppSettings,
    onSave: (
        dailyStepGoal: Int,
        targetBedtimeHour: Int,
        targetBedtimeMinute: Int,
        bedtimeToleranceMinutes: Int,
        minSleepDurationMinutes: Int,
        dailyReelsCap: Int
    ) -> Unit,
    onCancelPendingSteps: () -> Unit,
    onCancelPendingBedtime: () -> Unit,
    onCancelPendingTolerance: () -> Unit,
    onCancelPendingMinSleep: () -> Unit,
    onCancelPendingDailyCap: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initialSteps = savedSettings.pendingDailyStepGoal?.value ?: savedSettings.dailyStepGoal
    var stepsText by remember(savedSettings.dailyStepGoal, savedSettings.pendingDailyStepGoal) {
        mutableStateOf(initialSteps.toString())
    }
    var stepsCustomSelected by remember(savedSettings.dailyStepGoal, savedSettings.pendingDailyStepGoal) {
        mutableStateOf(initialSteps !in GoalsLimitsValidator.STEP_PRESETS)
    }

    val initialBedHour = savedSettings.pendingTargetBedtime?.hour ?: savedSettings.targetBedtimeHour
    val initialBedMinute = savedSettings.pendingTargetBedtime?.minute ?: savedSettings.targetBedtimeMinute
    var bedtimeHour by remember(savedSettings.targetBedtimeHour, savedSettings.pendingTargetBedtime) {
        mutableIntStateOf(initialBedHour)
    }
    var bedtimeMinute by remember(savedSettings.targetBedtimeMinute, savedSettings.pendingTargetBedtime) {
        mutableIntStateOf(initialBedMinute)
    }
    var bedtimeCustomSelected by remember(
        savedSettings.targetBedtimeHour,
        savedSettings.targetBedtimeMinute,
        savedSettings.pendingTargetBedtime
    ) {
        mutableStateOf((initialBedHour to initialBedMinute) !in GoalsLimitsValidator.BEDTIME_PRESETS)
    }
    var showBedtimePicker by remember { mutableStateOf(false) }

    val initialTolerance = savedSettings.pendingBedtimeToleranceMinutes?.value
        ?: savedSettings.bedtimeToleranceMinutes
    var toleranceMinutes by remember(
        savedSettings.bedtimeToleranceMinutes,
        savedSettings.pendingBedtimeToleranceMinutes
    ) {
        mutableIntStateOf(initialTolerance)
    }
    var toleranceCustomSelected by remember(
        savedSettings.bedtimeToleranceMinutes,
        savedSettings.pendingBedtimeToleranceMinutes
    ) {
        mutableStateOf(initialTolerance !in GoalsLimitsValidator.TOLERANCE_PRESETS)
    }

    val initialSleep = savedSettings.pendingMinSleepDurationMinutes?.value
        ?: savedSettings.minSleepDurationMinutes
    var minSleepMinutes by remember(
        savedSettings.minSleepDurationMinutes,
        savedSettings.pendingMinSleepDurationMinutes
    ) {
        mutableIntStateOf(initialSleep)
    }
    var sleepCustomSelected by remember(
        savedSettings.minSleepDurationMinutes,
        savedSettings.pendingMinSleepDurationMinutes
    ) {
        mutableStateOf(initialSleep !in GoalsLimitsValidator.SLEEP_PRESETS)
    }

    val initialCap = savedSettings.pendingDailyReelsCap?.value ?: savedSettings.dailyReelsCap
    var dailyCapMinutes by remember(savedSettings.dailyReelsCap, savedSettings.pendingDailyReelsCap) {
        mutableIntStateOf(initialCap)
    }
    var capCustomSelected by remember(savedSettings.dailyReelsCap, savedSettings.pendingDailyReelsCap) {
        mutableStateOf(initialCap !in GoalsLimitsValidator.DAILY_CAP_PRESETS)
    }

    val parsedSteps = stepsText.toIntOrNull()
    val stepsError = GoalsLimitsValidator.validateSteps(parsedSteps)
    val bedtimeError = GoalsLimitsValidator.validateBedtime(bedtimeHour, bedtimeMinute)
    val toleranceError = GoalsLimitsValidator.validateToleranceMinutes(toleranceMinutes)
    val sleepError = GoalsLimitsValidator.validateMinSleepMinutes(minSleepMinutes)
    val capError = GoalsLimitsValidator.validateDailyCapMinutes(dailyCapMinutes)

    val isFormValid = stepsError == null &&
        bedtimeError == null &&
        toleranceError == null &&
        sleepError == null &&
        capError == null

    val canDelay = !savedSettings.isFirstTimeGoalsSetup
    val stepsDelayed = canDelay && parsedSteps != null && stepsError == null &&
        GoalLooseningGuard.isStepGoalDelayed(savedSettings.dailyStepGoal, parsedSteps)
    val bedtimeDelayed = canDelay && bedtimeError == null &&
        GoalLooseningGuard.isBedtimeDelayed(
            savedSettings.targetBedtimeHour,
            savedSettings.targetBedtimeMinute,
            bedtimeHour,
            bedtimeMinute
        )
    val toleranceDelayed = canDelay && toleranceError == null &&
        GoalLooseningGuard.isToleranceDelayed(savedSettings.bedtimeToleranceMinutes, toleranceMinutes)
    val sleepDelayed = canDelay && sleepError == null &&
        GoalLooseningGuard.isMinSleepDelayed(savedSettings.minSleepDurationMinutes, minSleepMinutes)
    val capDelayed = canDelay && capError == null &&
        GoalLooseningGuard.isDailyCapDelayed(savedSettings.dailyReelsCap, dailyCapMinutes)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBackground)
            .padding(horizontal = Spacing.screenMargin)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(Spacing.base))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextMain
                )
            }
            Spacer(modifier = Modifier.size(Spacing.sm))
            Text(
                text = "Goals & Limits",
                style = MaterialTheme.typography.titleLarge,
                color = TextMain
            )
        }

        Spacer(modifier = Modifier.height(Spacing.lg))

        // 1. Daily Step Goal
        val effectivePreviewSteps = if (stepsDelayed || parsedSteps == null || stepsError != null) {
            savedSettings.dailyStepGoal
        } else {
            parsedSteps
        }
        GoalEditorCard(
            title = "Daily Step Goal",
            preview = "+${HabitRewardType.STEPS_GOAL.defaultMinutes} min when you reach %,d steps".format(effectivePreviewSteps),
            error = stepsError,
            delayedNote = if (stepsDelayed) {
                "Easier goals start tomorrow. Today's goal stays at %,d steps.".format(savedSettings.dailyStepGoal)
            } else null,
            pendingSummary = savedSettings.pendingDailyStepGoal?.let { pending ->
                "Today: %,d steps / From tomorrow: %,d steps".format(savedSettings.dailyStepGoal, pending.value)
            },
            onCancelPending = onCancelPendingSteps
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.STEP_PRESETS.forEach { preset ->
                    val selected = !stepsCustomSelected && parsedSteps == preset
                    GoalPresetChip(
                        label = "%,d".format(preset),
                        selected = selected,
                        onClick = {
                            stepsCustomSelected = false
                            stepsText = preset.toString()
                        }
                    )
                }
                GoalPresetChip(
                    label = "Custom",
                    selected = stepsCustomSelected || (parsedSteps !in GoalsLimitsValidator.STEP_PRESETS),
                    onClick = { stepsCustomSelected = true }
                )
            }

            if (stepsCustomSelected || (parsedSteps !in GoalsLimitsValidator.STEP_PRESETS)) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    StepperIconButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Decrease step goal, currently ${parsedSteps ?: savedSettings.dailyStepGoal} steps",
                        onClick = {
                            val current = (parsedSteps ?: 8000)
                            val next = (current - GoalsLimitsValidator.STEPS_STEP)
                                .coerceIn(GoalsLimitsValidator.MIN_STEPS, GoalsLimitsValidator.MAX_STEPS)
                            stepsText = next.toString()
                        }
                    )
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { input ->
                            stepsText = input.filter { it.isDigit() }.take(5)
                        },
                        label = { Text("Daily steps") },
                        singleLine = true,
                        isError = stepsError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LimeAccent,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextMain,
                            unfocusedTextColor = TextMain
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    StepperIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Increase step goal, currently ${parsedSteps ?: savedSettings.dailyStepGoal} steps",
                        onClick = {
                            val current = (parsedSteps ?: 8000)
                            val next = (current + GoalsLimitsValidator.STEPS_STEP)
                                .coerceIn(GoalsLimitsValidator.MIN_STEPS, GoalsLimitsValidator.MAX_STEPS)
                            stepsText = next.toString()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        // 2. Target Bedtime
        val effectivePreviewBedtime = savedSettings.formattedBedtime
        val effectivePreviewTolerance = if (toleranceDelayed) {
            savedSettings.bedtimeToleranceMinutes
        } else {
            toleranceMinutes
        }
        GoalEditorCard(
            title = "Target Bedtime",
            preview = "+${HabitRewardType.SLEEP_BEDTIME.defaultMinutes} min when you fall asleep within ${effectivePreviewTolerance}m of $effectivePreviewBedtime",
            error = bedtimeError,
            delayedNote = if (bedtimeDelayed) {
                "Easier goals start tomorrow. Today's goal stays at ${savedSettings.formattedBedtime}."
            } else null,
            pendingSummary = savedSettings.pendingTargetBedtime?.let { pending ->
                "Today: ${savedSettings.formattedBedtime} / From tomorrow: ${AppSettings.formatTime(pending.hour, pending.minute)}"
            },
            onCancelPending = onCancelPendingBedtime
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.BEDTIME_PRESETS.forEach { (h, m) ->
                    val selected = !bedtimeCustomSelected && bedtimeHour == h && bedtimeMinute == m
                    GoalPresetChip(
                        label = AppSettings.formatTime(h, m),
                        selected = selected,
                        onClick = {
                            bedtimeCustomSelected = false
                            bedtimeHour = h
                            bedtimeMinute = m
                        }
                    )
                }
                GoalPresetChip(
                    label = "Custom",
                    selected = bedtimeCustomSelected || (bedtimeHour to bedtimeMinute) !in GoalsLimitsValidator.BEDTIME_PRESETS,
                    onClick = {
                        bedtimeCustomSelected = true
                        showBedtimePicker = true
                    }
                )
            }
            if (bedtimeCustomSelected || (bedtimeHour to bedtimeMinute) !in GoalsLimitsValidator.BEDTIME_PRESETS) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                OutlinedButton(
                    onClick = { showBedtimePicker = true },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Pick time (${AppSettings.formatTime(bedtimeHour, bedtimeMinute)})",
                        color = LimeAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        // 3. Bedtime Tolerance
        GoalEditorCard(
            title = "Bedtime Tolerance",
            preview = "Window: ±${effectivePreviewTolerance} min around $effectivePreviewBedtime",
            error = toleranceError,
            delayedNote = if (toleranceDelayed) {
                "Easier goals start tomorrow. Today's goal stays at ${savedSettings.bedtimeToleranceMinutes} min."
            } else null,
            pendingSummary = savedSettings.pendingBedtimeToleranceMinutes?.let { pending ->
                "Today: ${savedSettings.bedtimeToleranceMinutes} min / From tomorrow: ${pending.value} min"
            },
            onCancelPending = onCancelPendingTolerance
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.TOLERANCE_PRESETS.forEach { preset ->
                    val selected = !toleranceCustomSelected && toleranceMinutes == preset
                    GoalPresetChip(
                        label = "${preset}m",
                        selected = selected,
                        onClick = {
                            toleranceCustomSelected = false
                            toleranceMinutes = preset
                        }
                    )
                }
                GoalPresetChip(
                    label = "Custom",
                    selected = toleranceCustomSelected || toleranceMinutes !in GoalsLimitsValidator.TOLERANCE_PRESETS,
                    onClick = { toleranceCustomSelected = true }
                )
            }
            if (toleranceCustomSelected || toleranceMinutes !in GoalsLimitsValidator.TOLERANCE_PRESETS) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                ValueStepperRow(
                    label = "$toleranceMinutes min",
                    decreaseDescription = "Decrease bedtime tolerance, currently $toleranceMinutes minutes",
                    increaseDescription = "Increase bedtime tolerance, currently $toleranceMinutes minutes",
                    onDecrease = {
                        toleranceMinutes = (toleranceMinutes - GoalsLimitsValidator.TOLERANCE_STEP_MINUTES)
                            .coerceAtLeast(GoalsLimitsValidator.MIN_TOLERANCE_MINUTES)
                    },
                    onIncrease = {
                        toleranceMinutes = (toleranceMinutes + GoalsLimitsValidator.TOLERANCE_STEP_MINUTES)
                            .coerceAtMost(GoalsLimitsValidator.MAX_TOLERANCE_MINUTES)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        // 4. Minimum Sleep Duration
        val sleepHours = minSleepMinutes / 60
        val sleepMins = minSleepMinutes % 60
        val effectivePreviewSleep = if (sleepDelayed) savedSettings.minSleepDurationMinutes else minSleepMinutes
        GoalEditorCard(
            title = "Minimum Sleep Duration",
            preview = "+${HabitRewardType.SLEEP_DURATION.defaultMinutes} min when you sleep at least ${AppSettings.formatDuration(effectivePreviewSleep)}",
            error = sleepError,
            delayedNote = if (sleepDelayed) {
                "Easier goals start tomorrow. Today's goal stays at ${savedSettings.formattedMinSleep}."
            } else null,
            pendingSummary = savedSettings.pendingMinSleepDurationMinutes?.let { pending ->
                "Today: ${savedSettings.formattedMinSleep} / From tomorrow: ${AppSettings.formatDuration(pending.value)}"
            },
            onCancelPending = onCancelPendingMinSleep
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.SLEEP_PRESETS.forEach { preset ->
                    val selected = !sleepCustomSelected && minSleepMinutes == preset
                    GoalPresetChip(
                        label = AppSettings.formatDuration(preset),
                        selected = selected,
                        onClick = {
                            sleepCustomSelected = false
                            minSleepMinutes = preset
                        }
                    )
                }
                GoalPresetChip(
                    label = "Custom",
                    selected = sleepCustomSelected || minSleepMinutes !in GoalsLimitsValidator.SLEEP_PRESETS,
                    onClick = { sleepCustomSelected = true }
                )
            }
            if (sleepCustomSelected || minSleepMinutes !in GoalsLimitsValidator.SLEEP_PRESETS) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hours",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        ValueStepperRow(
                            label = "${sleepHours}h",
                            decreaseDescription = "Decrease sleep hours, currently $sleepHours hours",
                            increaseDescription = "Increase sleep hours, currently $sleepHours hours",
                            onDecrease = {
                                val nextH = (sleepHours - 1).coerceAtLeast(5)
                                minSleepMinutes = (nextH * 60 + sleepMins)
                                    .coerceIn(GoalsLimitsValidator.MIN_SLEEP_MINUTES, GoalsLimitsValidator.MAX_SLEEP_MINUTES)
                            },
                            onIncrease = {
                                val nextH = (sleepHours + 1).coerceAtMost(12)
                                minSleepMinutes = (nextH * 60 + sleepMins)
                                    .coerceIn(GoalsLimitsValidator.MIN_SLEEP_MINUTES, GoalsLimitsValidator.MAX_SLEEP_MINUTES)
                            }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Minutes",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        ValueStepperRow(
                            label = "${sleepMins}m",
                            decreaseDescription = "Decrease sleep minutes, currently $sleepMins minutes",
                            increaseDescription = "Increase sleep minutes, currently $sleepMins minutes",
                            onDecrease = {
                                minSleepMinutes = (minSleepMinutes - GoalsLimitsValidator.SLEEP_STEP_MINUTES)
                                    .coerceAtLeast(GoalsLimitsValidator.MIN_SLEEP_MINUTES)
                            },
                            onIncrease = {
                                minSleepMinutes = (minSleepMinutes + GoalsLimitsValidator.SLEEP_STEP_MINUTES)
                                    .coerceAtMost(GoalsLimitsValidator.MAX_SLEEP_MINUTES)
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        // 5. Daily Reels Cap
        val effectivePreviewCap = if (capDelayed) savedSettings.dailyReelsCap else dailyCapMinutes
        GoalEditorCard(
            title = "Daily Allowance Cap",
            preview = "Maximum $effectivePreviewCap min of Reels/Shorts can be earned per day",
            error = capError,
            delayedNote = if (capDelayed) {
                "Easier goals start tomorrow. Today's goal stays at ${savedSettings.dailyReelsCap} min."
            } else null,
            pendingSummary = savedSettings.pendingDailyReelsCap?.let { pending ->
                "Today: ${savedSettings.dailyReelsCap} min / From tomorrow: ${pending.value} min"
            },
            onCancelPending = onCancelPendingDailyCap
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.DAILY_CAP_PRESETS.forEach { preset ->
                    val selected = !capCustomSelected && dailyCapMinutes == preset
                    GoalPresetChip(
                        label = "${preset}m",
                        selected = selected,
                        onClick = {
                            capCustomSelected = false
                            dailyCapMinutes = preset
                        }
                    )
                }
                GoalPresetChip(
                    label = "Custom",
                    selected = capCustomSelected || dailyCapMinutes !in GoalsLimitsValidator.DAILY_CAP_PRESETS,
                    onClick = { capCustomSelected = true }
                )
            }
            if (capCustomSelected || dailyCapMinutes !in GoalsLimitsValidator.DAILY_CAP_PRESETS) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                ValueStepperRow(
                    label = "$dailyCapMinutes min",
                    decreaseDescription = "Decrease daily cap, currently $dailyCapMinutes minutes",
                    increaseDescription = "Increase daily cap, currently $dailyCapMinutes minutes",
                    onDecrease = {
                        dailyCapMinutes = (dailyCapMinutes - GoalsLimitsValidator.DAILY_CAP_STEP_MINUTES)
                            .coerceAtLeast(GoalsLimitsValidator.MIN_DAILY_CAP_MINUTES)
                    },
                    onIncrease = {
                        dailyCapMinutes = (dailyCapMinutes + GoalsLimitsValidator.DAILY_CAP_STEP_MINUTES)
                            .coerceAtMost(GoalsLimitsValidator.MAX_DAILY_CAP_MINUTES)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        PrimaryButton(
            text = "Save Goals & Limits",
            enabled = isFormValid,
            onClick = {
                val steps = parsedSteps ?: return@PrimaryButton
                onSave(
                    steps,
                    bedtimeHour,
                    bedtimeMinute,
                    toleranceMinutes,
                    minSleepMinutes,
                    dailyCapMinutes
                )
            }
        )

        Spacer(modifier = Modifier.height(Spacing.xxl))
    }

    if (showBedtimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = bedtimeHour,
            initialMinute = bedtimeMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showBedtimePicker = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Select Target Bedtime",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        bedtimeHour = timePickerState.hour
                        bedtimeMinute = timePickerState.minute
                        showBedtimePicker = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Set Time", color = LimeAccent)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBedtimePicker = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun GoalEditorCard(
    title: String,
    preview: String,
    error: String?,
    delayedNote: String? = null,
    pendingSummary: String? = null,
    onCancelPending: () -> Unit = {},
    content: @Composable () -> Unit
) {
    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.cardPadding)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextMain
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = LimeAccent
            )
            if (!pendingSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Pending change: $pendingSummary"
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pendingSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = SleepAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onCancelPending,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Cancel",
                            color = ErrorRed,
                            modifier = Modifier.semantics {
                                contentDescription = "Cancel pending change for $title"
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(Spacing.sm))
            content()
            if (!delayedNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = delayedNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = SleepAccent
                )
            }
            if (!error.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed
                )
            }
        }
    }
}

@Composable
private fun GoalPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = LimeAccent.copy(alpha = 0.2f),
            selectedLabelColor = LimeAccent,
            labelColor = TextSecondary
        )
    )
}

@Composable
private fun StepperIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = LimeAccent
        )
    }
}

@Composable
private fun ValueStepperRow(
    label: String,
    decreaseDescription: String,
    increaseDescription: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        StepperIconButton(
            icon = Icons.Rounded.Remove,
            contentDescription = decreaseDescription,
            onClick = onDecrease
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = TextMain
        )
        StepperIconButton(
            icon = Icons.Rounded.Add,
            contentDescription = increaseDescription,
            onClick = onIncrease
        )
    }
}
