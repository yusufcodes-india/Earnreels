package com.earnreels.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.ErrorRed
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.SleepAccent
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.TextMain
import com.earnreels.app.ui.theme.TextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SleepStatusRow(
    metadata: SleepSyncMetadata,
    onGrantPermission: () -> Unit,
    onInstallOrUpdate: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onLogManualSleep: (() -> Unit)? = null,
    showManualLogAction: Boolean = false
) {
    val statusText = remember(metadata) {
        when (metadata.state) {
            SleepSyncState.SYNCED -> {
                val ts = metadata.lastSyncedAtMillis
                if (ts != null) {
                    val formatted = Instant.ofEpochMilli(ts)
                        .atZone(ZoneId.systemDefault())
                        .toLocalTime()
                        .format(DateTimeFormatter.ofPattern("h:mm", Locale.getDefault()))
                    "Last synced $formatted"
                } else {
                    "Last synced just now"
                }
            }
            SleepSyncState.PERMISSION_MISSING -> "Permission needed"
            SleepSyncState.NOT_INSTALLED -> "Health Connect not installed"
            SleepSyncState.NEEDS_UPDATE -> "Health Connect update required"
            SleepSyncState.NOT_SUPPORTED -> "Health Connect not supported on this device"
            SleepSyncState.NO_DATA, SleepSyncState.NEVER_SYNCED ->
                "No sleep data yet - check your watch or sleep app"
            SleepSyncState.ERROR -> "Sync error - try again"
        }
    }

    val (actionLabel, actionCallback) = when (metadata.state) {
        SleepSyncState.PERMISSION_MISSING -> "Grant permission" to onGrantPermission
        SleepSyncState.NOT_INSTALLED, SleepSyncState.NEEDS_UPDATE ->
            "Install or update Health Connect" to onInstallOrUpdate
        SleepSyncState.SYNCED,
        SleepSyncState.NO_DATA,
        SleepSyncState.NEVER_SYNCED,
        SleepSyncState.NOT_SUPPORTED,
        SleepSyncState.ERROR -> "Open Health Connect settings" to onOpenHealthConnectSettings
    }

    Card(
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Spacing.cardPadding)) {
            Text(
                text = "Sleep data status",
                style = MaterialTheme.typography.titleSmall,
                color = TextMain
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(Spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = actionCallback,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(text = actionLabel, color = SleepAccent)
                }
                if (showManualLogAction && onLogManualSleep != null) {
                    OutlinedButton(
                        onClick = onLogManualSleep,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(text = "Log manually", color = LimeAccent)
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
