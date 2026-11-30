package com.earnreels.app.features.commitment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.earnreels.app.config.ExternalIntentHelper
import com.earnreels.app.ui.theme.BlockedRed
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.GraphiteBackground
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.ProgressAccent
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun CommitmentDisableScreen(
    savedPledge: String,
    proceedToUninstall: Boolean,
    onDisableConfirmed: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var enteredText by rememberSaveable { mutableStateOf("") }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var showUninstallConfirmDialog by remember { mutableStateOf(false) }

    val isMatch = PledgeValidator.matchesPledge(savedPledge, enteredText)

    fun handleSuccessfulReflection() {
        onDisableConfirmed()
        if (proceedToUninstall) {
            showUninstallConfirmDialog = true
        } else {
            onCancel()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = GraphiteBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
                    text = if (proceedToUninstall) "Reflect before uninstall" else "Disable commitment mode",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrimaryText,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Text(
                text = "SAVED PLEDGE",
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(Spacing.sm))

            Card(
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = savedPledge.ifBlank { PledgeValidator.DEFAULT_SUGGESTED_PLEDGE },
                    style = MaterialTheme.typography.bodyLarge,
                    color = PrimaryText,
                    modifier = Modifier.padding(Spacing.cardPadding)
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            OutlinedTextField(
                value = enteredText,
                onValueChange = { enteredText = it },
                label = { Text("Type your pledge to continue") },
                supportingText = {
                    Text(
                        text = "Matching ignores capitalization and extra spaces.",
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

            Spacer(modifier = Modifier.height(Spacing.xl))

            Button(
                onClick = { handleSuccessfulReflection() },
                enabled = isMatch,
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
                Text(
                    text = if (proceedToUninstall) "Continue to uninstall" else "Turn off commitment mode"
                )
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

            Spacer(modifier = Modifier.height(Spacing.md))

            TextButton(
                onClick = { showRecoveryDialog = true },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .defaultMinSize(minHeight = Spacing.minTouchTarget)
            ) {
                Text(
                    text = "Unable to complete the pledge?",
                    color = SecondaryText
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xxl))
        }
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Accessible recovery",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )
            },
            text = {
                Text(
                    text = "Commitment mode is a voluntary reflection tool, not a lock. You can always uninstall EarnReels through Android Settings, or turn commitment mode off directly below if you cannot complete the pledge entry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRecoveryDialog = false
                        handleSuccessfulReflection()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Turn off commitment mode", color = PrimaryText)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRecoveryDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }

    if (showUninstallConfirmDialog) {
        AlertDialog(
            onDismissRequest = {
                showUninstallConfirmDialog = false
                onCancel()
            },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Open Android uninstall?",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )
            },
            text = {
                Text(
                    text = "Commitment mode is now off. Tap Continue to open Android's standard uninstall confirmation, or Cancel to keep EarnReels installed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUninstallConfirmDialog = false
                        val launched = ExternalIntentHelper.openAppUninstall(context)
                        if (!launched) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Unable to open Android uninstall screen.")
                            }
                        } else {
                            onCancel()
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Continue", color = BlockedRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUninstallConfirmDialog = false
                        onCancel()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }
}
