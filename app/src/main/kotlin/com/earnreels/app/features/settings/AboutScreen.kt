package com.earnreels.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earnreels.app.R
import com.earnreels.app.config.AppMetadata
import com.earnreels.app.config.ExternalIntentHelper
import com.earnreels.app.ui.theme.BlockedRed
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.GraphiteBackground
import com.earnreels.app.ui.theme.PrimaryText
import com.earnreels.app.ui.theme.SecondaryText
import com.earnreels.app.ui.theme.Spacing
import kotlinx.coroutines.launch

@Composable
fun AboutScreen(
    commitmentEnabled: Boolean,
    onBack: () -> Unit,
    onStartUninstallWithPledge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val versionInfo = remember(context) { ExternalIntentHelper.getAppVersionInfo(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showUninstallDialog by remember { mutableStateOf(false) }

    fun launchUrl(url: String) {
        val opened = ExternalIntentHelper.openExternalUrl(context, url)
        if (!opened) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("No browser app found to open this link.")
            }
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
                    text = "About",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrimaryText,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            // App Identity Card
            Card(
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(GraphiteBackground, RoundedCornerShape(20.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "EarnReels app icon",
                            modifier = Modifier.size(64.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.base))

                    Text(
                        text = AppMetadata.APP_NAME,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PrimaryText
                    )

                    Spacer(modifier = Modifier.height(Spacing.xs))

                    Text(
                        text = "Version ${versionInfo.versionName} (${versionInfo.versionCode})",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Text(
                        text = AppMetadata.SHORT_DESCRIPTION,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.xl))

            // Developer & Links
            Text(
                text = "DEVELOPER",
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
                Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Developed by",
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText
                            )
                            Text(
                                text = AppMetadata.DEVELOPER_NAME,
                                style = MaterialTheme.typography.titleSmall,
                                color = PrimaryText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.md))
                    HorizontalDivider(color = BorderSubtle)
                    Spacer(modifier = Modifier.height(Spacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        OutlinedButton(
                            onClick = { launchUrl(AppMetadata.GITHUB_PROFILE_URL) },
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = Spacing.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = PrimaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(Spacing.xs))
                            Text("GitHub profile", color = PrimaryText)
                        }

                        OutlinedButton(
                            onClick = { launchUrl(AppMetadata.SOURCE_CODE_URL) },
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = Spacing.minTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Code,
                                contentDescription = null,
                                tint = PrimaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(Spacing.xs))
                            Text("Source code", color = PrimaryText)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.xl))

            // Privacy & Secondary Uninstall
            Text(
                text = "PRIVACY & APP ACTIONS",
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
                Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                    AboutActionRow(
                        icon = Icons.Outlined.Shield,
                        title = "Privacy information",
                        subtitle = "100% on-device storage, no internet permission",
                        onClick = { showPrivacyDialog = true }
                    )

                    Spacer(modifier = Modifier.height(Spacing.sm))
                    HorizontalDivider(color = BorderSubtle)
                    Spacer(modifier = Modifier.height(Spacing.sm))

                    AboutActionRow(
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        title = "Privacy policy",
                        subtitle = "Open full privacy policy (privacy.html) in browser",
                        onClick = { launchUrl(AppMetadata.PRIVACY_POLICY_URL) }
                    )

                    Spacer(modifier = Modifier.height(Spacing.sm))
                    HorizontalDivider(color = BorderSubtle)
                    Spacer(modifier = Modifier.height(Spacing.sm))

                    AboutActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Uninstall EarnReels",
                        subtitle = if (commitmentEnabled) {
                            "Requires your commitment pledge first. Uninstalling from Android Settings bypasses this."
                        } else {
                            "Opens Android's standard uninstall confirmation. Uninstalling from Android Settings also works anytime."
                        },
                        titleColor = BlockedRed,
                        onClick = {
                            if (commitmentEnabled) {
                                onStartUninstallWithPledge()
                            } else {
                                showUninstallDialog = true
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.xxl))
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Privacy & On-Device Data",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )
            },
            text = {
                Text(
                    text = "EarnReels does not request internet permission, does not include analytics or tracking SDKs, and keeps all focus sessions, Health Connect readings, allowances, and Commitment Mode pledges strictly on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Close", color = PrimaryText)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPrivacyDialog = false
                        launchUrl(AppMetadata.PRIVACY_POLICY_URL)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Full policy", color = SecondaryText)
                }
            }
        )
    }

    if (showUninstallDialog) {
        AlertDialog(
            onDismissRequest = { showUninstallDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Uninstall EarnReels?",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryText
                )
            },
            text = {
                Text(
                    text = "This opens Android's standard uninstall confirmation. You can also uninstall EarnReels anytime from Android Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUninstallDialog = false
                        val launched = ExternalIntentHelper.openAppUninstall(context)
                        if (!launched) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Unable to open Android uninstall screen.")
                            }
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Continue", color = BlockedRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUninstallDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = Spacing.minTouchTarget)
                ) {
                    Text("Cancel", color = SecondaryText)
                }
            }
        )
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    titleColor: androidx.compose.ui.graphics.Color = PrimaryText
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Spacing.minTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (titleColor == BlockedRed) BlockedRed else SecondaryText,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = SecondaryText
        )
    }
}
