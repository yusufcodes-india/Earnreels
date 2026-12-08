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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earnreels.app.domain.model.HabitRewardType
import com.earnreels.app.ui.components.PrimaryButton
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.CharcoalBackground
import com.earnreels.app.ui.theme.ErrorRed
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.TextMain
import com.earnreels.app.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalsSettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val savedSettings by viewModel.settings.collectAsStateWithLifecycle()

    var stepsText by remember(savedSettings.dailyStepGoal) {
        mutableStateOf(savedSettings.dailyStepGoal.toString())
    }
    var stepsCustomSelected by remember(savedSettings.dailyStepGoal) {
        mutableStateOf(savedSettings.dailyStepGoal !in GoalsLimitsValidator.STEP_PRESETS)
    }

    var bedtimeHour by remember(savedSettings.targetBedtimeHour) {
        mutableIntStateOf(savedSettings.targetBedtimeHour)
    }
    var bedtimeMinute by remember(savedSettings.targetBedtimeMinute) {
        mutableIntStateOf(savedSettings.targetBedtimeMinute)
    }
    var bedtimeCustomSelected by remember(savedSettings.targetBedtimeHour, savedSettings.targetBedtimeMinute) {
        mutableStateOf((savedSettings.targetBedtimeHour to savedSettings.targetBedtimeMinute) !in GoalsLimitsValidator.BEDTIME_PRESETS)
    }
    var showBedtimePicker by remember { mutableStateOf(false) }

    var toleranceMinutes by remember(savedSettings.bedtimeToleranceMinutes) {
        mutableIntStateOf(savedSettings.bedtimeToleranceMinutes)
    }
    var toleranceCustomSelected by remember(savedSettings.bedtimeToleranceMinutes) {
        mutableStateOf(savedSettings.bedtimeToleranceMinutes !in GoalsLimitsValidator.TOLERANCE_PRESETS)
    }

    var minSleepMinutes by remember(savedSettings.minSleepDurationMinutes) {
        mutableIntStateOf(savedSettings.minSleepDurationMinutes)
    }
    var sleepCustomSelected by remember(savedSettings.minSleepDurationMinutes) {
        mutableStateOf(savedSettings.minSleepDurationMinutes !in GoalsLimitsValidator.SLEEP_PRESETS)
    }

    var dailyCapMinutes by remember(savedSettings.dailyReelsCap) {
        mutableIntStateOf(savedSettings.dailyReelsCap)
    }
    var capCustomSelected by remember(savedSettings.dailyReelsCap) {
        mutableStateOf(savedSettings.dailyReelsCap !in GoalsLimitsValidator.DAILY_CAP_PRESETS)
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
        GoalEditorCard(
            title = "Daily Step Goal",
            preview = if (parsedSteps != null && stepsError == null) {
                "+${HabitRewardType.STEPS_GOAL.defaultMinutes} min when you reach %,d steps".format(parsedSteps)
            } else {
                "Range: 3,000 – 30,000 steps"
            },
            error = stepsError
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
                        contentDescription = "Decrease step goal",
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
                        contentDescription = "Increase step goal",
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
        GoalEditorCard(
            title = "Target Bedtime",
            preview = "+${HabitRewardType.SLEEP_BEDTIME.defaultMinutes} min when you fall asleep within ${toleranceMinutes}m of ${formatTime(bedtimeHour, bedtimeMinute)}",
            error = bedtimeError
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.BEDTIME_PRESETS.forEach { (h, m) ->
                    val selected = !bedtimeCustomSelected && bedtimeHour == h && bedtimeMinute == m
                    GoalPresetChip(
                        label = formatTime(h, m),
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
                        text = "Pick time (${formatTime(bedtimeHour, bedtimeMinute)})",
                        color = LimeAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        // 3. Bedtime Tolerance
        GoalEditorCard(
            title = "Bedtime Tolerance",
            preview = "Window: ±${toleranceMinutes} min around ${formatTime(bedtimeHour, bedtimeMinute)}",
            error = toleranceError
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
                    decreaseDescription = "Decrease bedtime tolerance",
                    increaseDescription = "Increase bedtime tolerance",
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
        GoalEditorCard(
            title = "Minimum Sleep Duration",
            preview = "+${HabitRewardType.SLEEP_DURATION.defaultMinutes} min when you sleep at least ${formatDuration(minSleepMinutes)}",
            error = sleepError
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                GoalsLimitsValidator.SLEEP_PRESETS.forEach { preset ->
                    val selected = !sleepCustomSelected && minSleepMinutes == preset
                    GoalPresetChip(
                        label = formatDuration(preset),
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
                            decreaseDescription = "Decrease sleep hours",
                            increaseDescription = "Increase sleep hours",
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
                            decreaseDescription = "Decrease sleep minutes",
                            increaseDescription = "Increase sleep minutes",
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
        GoalEditorCard(
            title = "Daily Allowance Cap",
            preview = "Maximum $dailyCapMinutes min of Reels/Shorts can be earned per day",
            error = capError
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
                    decreaseDescription = "Decrease daily cap",
                    increaseDescription = "Increase daily cap",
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
                viewModel.saveGoalsAndLimits(
                    dailyStepGoal = steps,
                    targetBedtimeHour = bedtimeHour,
                    targetBedtimeMinute = bedtimeMinute,
                    bedtimeToleranceMinutes = toleranceMinutes,
                    minSleepDurationMinutes = minSleepMinutes,
                    dailyReelsCap = dailyCapMinutes
                )
                onBack()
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
            Spacer(modifier = Modifier.height(Spacing.sm))
            content()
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

private fun formatTime(hour: Int, minute: Int): String {
    val period = if (hour >= 12) "PM" else "AM"
    val displayHour = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, minute, period)
}

private fun formatDuration(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
