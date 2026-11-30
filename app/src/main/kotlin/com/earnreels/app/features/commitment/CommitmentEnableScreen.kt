package com.earnreels.app.features.commitment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.GraphiteBackground
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.ProgressAccent
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.Spacing

@Composable
fun CommitmentEnableScreen(
    onConfirmEnable: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pledgeText by rememberSaveable { mutableStateOf("") }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val sanitizedPledge = PledgeValidator.sanitizeForStorage(pledgeText)
    val isValid = PledgeValidator.isValidPledge(pledgeText)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GraphiteBackground)
            .imePadding()
            .padding(horizontal = Spacing.screenMargin)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(Spacing.base))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.defaultMinSize(
                    minWidth = Spacing.minTouchTarget,
                    minHeight = Spacing.minTouchTarget
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = PrimaryText
                )
            }
            Spacer(modifier = Modifier.size(Spacing.sm))
            Text(
                text = "Commitment mode",
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryText,
                modifier = Modifier.semantics { heading() }
            )
        }

        Spacer(modifier = Modifier.height(Spacing.lg))

        Card(
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Voluntary reflection step",
                        style = MaterialTheme.typography.titleSmall,
                        color = PrimaryText
                    )
                }

                Spacer(modifier = Modifier.height(Spacing.sm))

                Text(
                    text = "When enabled, turning Commitment mode off inside EarnReels asks you to re-type your personal pledge first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )

                Spacer(modifier = Modifier.height(Spacing.sm))

                Text(
                    text = "This is a voluntary habit aid stored only on your device. It does not prevent uninstalling EarnReels through Android Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.lg))

        Text(
            text = "YOUR PLEDGE",
            style = MaterialTheme.typography.labelMedium,
            color = SecondaryText,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        OutlinedTextField(
            value = pledgeText,
            onValueChange = { next ->
                if (next.length <= PledgeValidator.MAX_PLEDGE_LENGTH) {
                    pledgeText = next
                }
            },
            label = { Text("Write a short pledge") },
            placeholder = { Text(PledgeValidator.DEFAULT_SUGGESTED_PLEDGE) },
            supportingText = {
                Text(
                    text = "${pledgeText.length} / ${PledgeValidator.MAX_PLEDGE_LENGTH} characters",
                    color = SecondaryText
                )
            },
            minLines = 2,
            maxLines = 5,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PrimaryText,
                unfocusedTextColor = PrimaryText,
                focusedBorderColor = ProgressAccent,
                unfocusedBorderColor = BorderSubtle,
                focusedLabelColor = ProgressAccent,
                unfocusedLabelColor = SecondaryText,
                cursorColor = ProgressAccent
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        TextButton(
            onClick = { pledgeText = PledgeValidator.DEFAULT_SUGGESTED_PLEDGE },
            modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
        ) {
            Text(
                text = "Use example: \"${PledgeValidator.DEFAULT_SUGGESTED_PLEDGE}\"",
                color = ProgressAccent
            )
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        Button(
            onClick = { showConfirmDialog = true },
            enabled = isValid,
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryText,
                contentColor = GraphiteBackground,
                disabledContainerColor = BorderSubtle,
                disabledContentColor = SecondaryText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Spacing.buttonHeight)
        ) {
            Text("Review & Enable")
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        OutlinedButton(
            onClick = onCancel,
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Spacing.buttonHeight)
        ) {
            Text("Cancel", color = SecondaryText)
        }

        Spacer(modifier = Modifier.height(Spacing.xxl))
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Confirm your pledge",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )
            },
            text = {
                Column {
                    Text(
                        text = "You will be asked to enter this pledge before turning Commitment mode off inside EarnReels:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                    Spacer(modifier = Modifier.height(Spacing.md))
                    Card(
                        shape = CardShape,
                        colors = CardDefaults.cardColors(containerColor = GraphiteBackground),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = sanitizedPledge,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimaryText,
                            modifier = Modifier.padding(Spacing.md)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        onConfirmEnable(sanitizedPledge)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Enable", color = PrimaryText)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }
}
