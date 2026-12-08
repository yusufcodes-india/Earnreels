package com.earnreels.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.earnreels.app.data.preferences.SleepSyncMetadata
import com.earnreels.app.data.preferences.SleepSyncState
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.ErrorRed
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.SleepAccent
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.SuccessAccent
import com.earnreels.app.ui.theme.TextMain
import com.earnreels.app.ui.theme.TextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactHealthStatusLine(
    metadata: SleepSyncMetadata,
    onGrantPermission: () -> Unit,
    onInstallOrUpdate: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isSleepLoggedOrRewarded: Boolean = false,
    onLogManualSleep: (() -> Unit)? = null,
    overflowLabel: String = "Sleep data options"
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val statusText = remember(metadata, isSleepLoggedOrRewarded) {
        when (metadata.state) {
            SleepSyncState.SYNCED -> {
                val ts = metadata.lastSyncedAtMillis
                if (ts != null) {
                    val formatted = Instant.ofEpochMilli(ts)
                        .atZone(ZoneId.systemDefault())
                        .toLocalTime()
                        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
                    "Synced $formatted"
                } else {
                    "Synced"
                }
            }
            SleepSyncState.PERMISSION_MISSING -> "Health Connect permission needed"
            SleepSyncState.NOT_INSTALLED -> "Health Connect not installed"
            SleepSyncState.NEEDS_UPDATE -> "Update Health Connect"
            SleepSyncState.NOT_SUPPORTED -> "Health Connect not supported"
            SleepSyncState.NO_DATA, SleepSyncState.NEVER_SYNCED -> "No sleep data yet"
            SleepSyncState.ERROR -> "Sleep sync error"
        }
    }

    val dotColor = when (metadata.state) {
        SleepSyncState.SYNCED -> SuccessAccent
        SleepSyncState.PERMISSION_MISSING,
        SleepSyncState.NOT_INSTALLED,
        SleepSyncState.NEEDS_UPDATE,
        SleepSyncState.ERROR -> ErrorRed
        SleepSyncState.NO_DATA,
        SleepSyncState.NEVER_SYNCED,
        SleepSyncState.NOT_SUPPORTED -> TextSecondary
    }

    val primaryAction: Pair<String, () -> Unit>? = when (metadata.state) {
        SleepSyncState.PERMISSION_MISSING -> "Allow access" to onGrantPermission
        SleepSyncState.NOT_INSTALLED -> "Install" to onInstallOrUpdate
        SleepSyncState.NEEDS_UPDATE -> "Update" to onInstallOrUpdate
        SleepSyncState.NO_DATA,
        SleepSyncState.NEVER_SYNCED,
        SleepSyncState.ERROR -> {
            if (!isSleepLoggedOrRewarded && onLogManualSleep != null) {
                "Log manually" to onLogManualSleep
            } else {
                null
            }
        }
        SleepSyncState.SYNCED,
        SleepSyncState.NOT_SUPPORTED -> null
    }

    val showManualInOverflow = !isSleepLoggedOrRewarded &&
        onLogManualSleep != null &&
        primaryAction?.first != "Log manually"
    val showSettingsInOverflow = metadata.state != SleepSyncState.NOT_SUPPORTED
    val hasOverflow = showManualInOverflow || showSettingsInOverflow

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.wrapContentWidth()
        ) {
            if (primaryAction != null) {
                TextButton(
                    onClick = primaryAction.second,
                    modifier = Modifier
                        .wrapContentWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = primaryAction.first,
                        color = SleepAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (hasOverflow) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = overflowLabel,
                            tint = TextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (showManualInOverflow && onLogManualSleep != null) {
                            DropdownMenuItem(
                                text = { Text("Log manually") },
                                onClick = {
                                    menuExpanded = false
                                    onLogManualSleep()
                                }
                            )
                        }
                        if (showSettingsInOverflow) {
                            DropdownMenuItem(
                                text = { Text("Open Health Connect settings") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenHealthConnectSettings()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualSleepEntryDialog(
    defaultBedHour: Int,
    defaultBedMinute: Int,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (bedHour: Int, bedMinute: Int, wakeHour: Int, wakeMinute: Int) -> Unit
) {
    val bedState = rememberTimePickerState(
        initialHour = defaultBedHour,
        initialMinute = defaultBedMinute,
        is24Hour = false
    )
    val wakeState = rememberTimePickerState(
        initialHour = 7,
        initialMinute = 0,
        is24Hour = false
    )
    var editingBedtime by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Text(
                text = "Log Last Night's Sleep",
                style = MaterialTheme.typography.titleMedium,
                color = TextMain
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Manual entry can be used once per day when Health Connect has not logged sleep.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    TextButton(
                        onClick = { editingBedtime = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Bedtime",
                            color = if (editingBedtime) LimeAccent else TextSecondary
                        )
                    }
                    TextButton(
                        onClick = { editingBedtime = false },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Wake time",
                            color = if (!editingBedtime) LimeAccent else TextSecondary
                        )
                    }
                }
                if (editingBedtime) {
                    TimeInput(state = bedState)
                } else {
                    TimeInput(state = wakeState)
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(bedState.hour, bedState.minute, wakeState.hour, wakeState.minute)
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Save Sleep", color = LimeAccent)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
