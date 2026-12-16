package com.earnreels.app.features.goals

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.StudyGoalCategory
import com.earnreels.app.ui.components.DurationSliders
import com.earnreels.app.ui.components.PrimaryButton
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.ErrorRed
import com.earnreels.app.ui.theme.GraphiteBackground
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.SleepAccent
import com.earnreels.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddGoalScreen(
    viewModel: AddGoalViewModel,
    onGoalAdded: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    val targetMinutes by viewModel.targetMinutes.collectAsStateWithLifecycle()
    val selectedCategoryLabel by viewModel.selectedCategoryLabel.collectAsStateWithLifecycle()
    val isCustomSelected by viewModel.isCustomSelected.collectAsStateWithLifecycle()
    val customCategoryInput by viewModel.customCategoryInput.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val titleError by viewModel.titleError.collectAsStateWithLifecycle()
    val durationError by viewModel.durationError.collectAsStateWithLifecycle()
    val customCategoryError by viewModel.customCategoryError.collectAsStateWithLifecycle()
    val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
    val reminderHour by viewModel.reminderHour.collectAsStateWithLifecycle()
    val reminderMinute by viewModel.reminderMinute.collectAsStateWithLifecycle()

    var expanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = GraphiteBackground,
        topBar = {
            TopAppBar(
                title = { Text("Add Goal", color = PrimaryText) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = GraphiteBackground),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.resetForm()
                            onCancel()
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = PrimaryText)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.save(onGoalAdded) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save", tint = LimeAccent)
                    }
                }
            )
        },
        modifier = modifier
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(GraphiteBackground)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { viewModel.updateTitle(it) },
                label = { Text("Goal title") },
                isError = titleError != null,
                supportingText = titleError?.let { err ->
                    { Text(err, color = ErrorRed) }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LimeAccent,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = PrimaryText,
                    unfocusedTextColor = PrimaryText
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isCustomSelected && selectedCategoryLabel == StudyGoalCategory.HEALTH.displayName) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "Quick suggestions",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        AddGoalViewModel.HEALTH_EXAMPLE_TITLES.forEach { example ->
                            FilterChip(
                                selected = title.equals(example, ignoreCase = true),
                                onClick = { viewModel.updateTitle(example) },
                                label = { Text(example) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SleepAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = PrimaryText,
                                    labelColor = SecondaryText
                                )
                            )
                        }
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    readOnly = true,
                    value = selectedCategoryLabel,
                    onValueChange = {},
                    label = { Text("Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LimeAccent,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = PrimaryText,
                        unfocusedTextColor = PrimaryText
                    ),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    StudyGoalCategory.DEFAULT_OPTIONS.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.displayName) },
                            onClick = {
                                viewModel.selectCategory(cat.displayName)
                                expanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(AddGoalViewModel.CUSTOM_OPTION_LABEL, color = LimeAccent) },
                        onClick = {
                            viewModel.selectCustomCategoryOption()
                            expanded = false
                        }
                    )
                }
            }

            if (isCustomSelected) {
                OutlinedTextField(
                    value = customCategoryInput,
                    onValueChange = { viewModel.updateCustomCategoryInput(it) },
                    label = { Text("Custom category name") },
                    isError = customCategoryError != null,
                    supportingText = customCategoryError?.let { err ->
                        { Text(err, color = ErrorRed) }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LimeAccent,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = PrimaryText,
                        unfocusedTextColor = PrimaryText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (customCategories.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        customCategories.forEach { savedLabel ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InputChip(
                                    selected = customCategoryInput.equals(savedLabel, ignoreCase = true),
                                    onClick = { viewModel.selectSavedCustomSuggestion(savedLabel) },
                                    label = { Text(savedLabel) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { viewModel.deleteCustomCategory(savedLabel) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Delete category $savedLabel",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = LimeAccent.copy(alpha = 0.2f),
                                        selectedLabelColor = PrimaryText,
                                        labelColor = SecondaryText
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Target duration",
                style = MaterialTheme.typography.labelLarge,
                color = PrimaryText
            )

            DurationSliders(
                totalMinutes = targetMinutes,
                onMinutesChange = { viewModel.updateTargetMinutes(it) },
                presets = AddGoalViewModel.GOAL_DURATION_PRESETS,
                minMinutes = 0,
                maxMinutes = FocusSession.MAX_DURATION_MINUTES
            )

            if (!durationError.isNullOrBlank()) {
                Text(
                    text = durationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily reminder",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryText
                    )
                    Text(
                        text = if (reminderEnabled) {
                            "Notify at ${com.earnreels.app.domain.model.AppSettings.formatTime(reminderHour, reminderMinute)} if incomplete"
                        } else {
                            "Off"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { viewModel.setReminderEnabled(it) }
                )
            }

            if (reminderEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(9 to 0, 14 to 0, 19 to 0, 21 to 0).forEach { (h, m) ->
                        val selected = reminderHour == h && reminderMinute == m
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setReminderTime(h, m) },
                            label = { Text(com.earnreels.app.domain.model.AppSettings.formatTime(h, m)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { viewModel.setReminderTime((reminderHour + 23) % 24, reminderMinute) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text("-1h") }
                    OutlinedButton(
                        onClick = { viewModel.setReminderTime((reminderHour + 1) % 24, reminderMinute) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text("+1h") }
                    OutlinedButton(
                        onClick = { viewModel.setReminderTime(reminderHour, (reminderMinute + 45) % 60) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text("-15m") }
                    OutlinedButton(
                        onClick = { viewModel.setReminderTime(reminderHour, (reminderMinute + 15) % 60) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text("+15m") }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            val context = androidx.compose.ui.platform.LocalContext.current
            OutlinedButton(
                onClick = {
                    com.earnreels.app.config.ExternalIntentHelper.openGoogleTasks(
                        context = context,
                        taskTitle = title.ifBlank { "EarnReels Goal" },
                        targetMinutes = targetMinutes
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Set reminder in Google Tasks")
            }

            PrimaryButton(
                text = "Save Goal",
                onClick = { viewModel.save(onGoalAdded) }
            )

            Spacer(modifier = Modifier.height(Spacing.xl))
        }
    }
}
