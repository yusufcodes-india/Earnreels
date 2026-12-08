package com.earnreels.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.ProgressAccent
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.Spacing
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DurationSliders(
    totalMinutes: Int,
    onMinutesChange: (Int) -> Unit,
    presets: List<Int>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minMinutes: Int = 0,
    maxMinutes: Int = 419,
    accentColor: androidx.compose.ui.graphics.Color = ProgressAccent
) {
    val clamped = totalMinutes.coerceIn(minMinutes, maxMinutes)
    val hours = clamped / 60
    val minutes = clamped % 60

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onMinutesChange((clamped - 1).coerceIn(minMinutes, maxMinutes)) },
                enabled = enabled && clamped > minMinutes,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease duration by 1 minute, currently $hours hours $minutes minutes",
                    tint = if (enabled && clamped > minMinutes) accentColor else SecondaryText
                )
            }

            Text(
                text = "${hours}h ${minutes}m",
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText,
                modifier = Modifier.semantics {
                    contentDescription = "Selected duration $hours hours $minutes minutes"
                }
            )

            IconButton(
                onClick = { onMinutesChange((clamped + 1).coerceIn(minMinutes, maxMinutes)) },
                enabled = enabled && clamped < maxMinutes,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase duration by 1 minute, currently $hours hours $minutes minutes",
                    tint = if (enabled && clamped < maxMinutes) accentColor else SecondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xs))

        // Quick preset chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            presets.forEach { preset ->
                val presetLabel = if (preset >= 60 && preset % 60 == 0) {
                    "${preset / 60}h"
                } else if (preset > 60) {
                    "${preset / 60}h ${preset % 60}m"
                } else {
                    "${preset}m"
                }
                FilterChip(
                    selected = clamped == preset,
                    enabled = enabled,
                    onClick = { onMinutesChange(preset.coerceIn(minMinutes, maxMinutes)) },
                    label = { Text(presetLabel) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.2f),
                        selectedLabelColor = PrimaryText,
                        labelColor = SecondaryText
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        // Hours slider (0..6)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text(
                text = "Hours: $hours",
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText,
                modifier = Modifier.defaultMinSize(minWidth = 72.dp)
            )
            Slider(
                value = hours.toFloat(),
                onValueChange = { newH ->
                    val targetH = newH.roundToInt().coerceIn(0, 6)
                    onMinutesChange((targetH * 60 + minutes).coerceIn(minMinutes, maxMinutes))
                },
                valueRange = 0f..6f,
                steps = 5,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = BorderSubtle
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Hours slider, $hours hours" }
            )
        }

        // Minutes slider (0..59)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text(
                text = "Mins: $minutes",
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText,
                modifier = Modifier.defaultMinSize(minWidth = 72.dp)
            )
            Slider(
                value = minutes.toFloat(),
                onValueChange = { newM ->
                    val targetM = newM.roundToInt().coerceIn(0, 59)
                    onMinutesChange((hours * 60 + targetM).coerceIn(minMinutes, maxMinutes))
                },
                valueRange = 0f..59f,
                steps = 58,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = LimeAccent,
                    activeTrackColor = LimeAccent,
                    inactiveTrackColor = BorderSubtle
                ),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Minutes slider, $minutes minutes" }
            )
        }
    }
}
