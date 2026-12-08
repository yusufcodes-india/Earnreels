package com.earnreels.app.features.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import com.earnreels.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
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
                            text = { Text("${cat.iconEmoji} ${cat.displayName}") },
                            onClick = {
                                viewModel.selectCategory(cat.displayName)
                                expanded = false
                            }
                        )
                    }

                    if (customCategories.isNotEmpty()) {
                        HorizontalDivider(color = BorderSubtle)
                        customCategories.forEach { customLabel ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(customLabel, modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = { viewModel.deleteCustomCategory(customLabel) },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete category $customLabel",
                                                tint = SecondaryText
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    viewModel.selectCategory(customLabel)
                                    expanded = false
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = BorderSubtle)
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

            Spacer(modifier = Modifier.height(Spacing.sm))

            PrimaryButton(
                text = "Save Goal",
                onClick = { viewModel.save(onGoalAdded) }
            )

            Spacer(modifier = Modifier.height(Spacing.xl))
        }
    }
}
