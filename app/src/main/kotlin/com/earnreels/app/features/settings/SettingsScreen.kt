package com.earnreels.app.features.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.PermissionController
import com.earnreels.app.blocking.AccessibilitySecureToggle
import com.earnreels.app.blocking.LitePermissionHelper
import com.earnreels.app.config.ExternalIntentHelper
import com.earnreels.app.domain.model.BlockingMode
import com.earnreels.app.health.HealthConnectManager
import com.earnreels.app.health.HealthConnectStatus
import com.earnreels.app.ui.components.CompactHealthStatusLine
import com.earnreels.app.ui.theme.BorderSubtle
import com.earnreels.app.ui.theme.CardShape
import com.earnreels.app.ui.theme.CardSurface
import com.earnreels.app.ui.theme.CharcoalBackground
import com.earnreels.app.ui.theme.ErrorRed
import com.earnreels.app.ui.theme.LimeAccent
import com.earnreels.app.ui.theme.Spacing
import com.earnreels.app.ui.theme.TextMain
import com.earnreels.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenGoalsSettings: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onEnableCommitment: () -> Unit = {},
    onDisableCommitment: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val commitmentState by viewModel.commitmentState.collectAsStateWithLifecycle()
    val healthConnectStatus by viewModel.healthConnectStatus.collectAsStateWithLifecycle()
    val hasHealthPermissions by viewModel.hasHealthPermissions.collectAsStateWithLifecycle()
    val hasUsageAccess by viewModel.hasUsageAccessPermission.collectAsStateWithLifecycle()
    val hasOverlay by viewModel.hasOverlayPermission.collectAsStateWithLifecycle()
    val hasWriteSecureSettings by viewModel.hasWriteSecureSettings.collectAsStateWithLifecycle()
    val isAccessibilityEnabled by viewModel.isAccessibilityServiceEnabled.collectAsStateWithLifecycle()
    val sleepSyncMetadata by viewModel.sleepSyncMetadata.collectAsStateWithLifecycle()
    val googleTasksState by viewModel.googleTasksState.collectAsStateWithLifecycle()
    val isSyncingGoogleTasks by viewModel.isSyncingGoogleTasks.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.checkHealthPermissions()
        viewModel.refreshLitePermissions(context)
    }

    var showResetDialog by remember { mutableStateOf(false) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var showUsageAccessDisclosure by remember { mutableStateOf(false) }
    var showOverlayDisclosure by remember { mutableStateOf(false) }
    var showQuickToggleSetupDialog by remember { mutableStateOf(false) }
    var showHealthDisclosure by remember { mutableStateOf(false) }

    val healthConnectLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.checkHealthPermissions()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBackground)
            .padding(horizontal = Spacing.screenMargin)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(Spacing.base))

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextMain
                )
            }
            Spacer(modifier = Modifier.size(Spacing.sm))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = TextMain
            )
        }

        Spacer(modifier = Modifier.height(Spacing.lg))

        // SECTION: Goals & Limits
        SectionTitle("Goals & Limits")
        Spacer(modifier = Modifier.height(Spacing.sm))

        Card(
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                SettingRow(
                    label = "Edit Goals & Limits",
                    value = "%,d steps • %s • %s ±%dm • %dm cap".format(
                        settings.dailyStepGoal,
                        settings.formattedBedtime,
                        settings.formattedMinSleep,
                        settings.bedtimeToleranceMinutes,
                        settings.dailyReelsCap
                    ),
                    onClick = onOpenGoalsSettings
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        // SECTION: Reels/Shorts Blocking
        SectionTitle("Reels & Shorts Blocker")
        Spacer(modifier = Modifier.height(Spacing.sm))

        Card(
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                // Enable Blocking Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Blocker",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextMain
                        )
                        Text(
                            text = "Intercepts Reels and Shorts when allowance is 0",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.blockingEnabled,
                        onCheckedChange = { viewModel.setBlockingEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CharcoalBackground,
                            checkedTrackColor = LimeAccent,
                            checkedBorderColor = LimeAccent,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = BorderSubtle,
                            uncheckedBorderColor = BorderSubtle
                        )
                    )
                }

                Spacer(modifier = Modifier.height(Spacing.md))

                Text(
                    text = "Blocking mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextMain
                )
                Spacer(modifier = Modifier.height(Spacing.xs))
                @OptIn(ExperimentalMaterial3Api::class)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = settings.blockingMode == BlockingMode.PRECISE,
                        onClick = { viewModel.setBlockingMode(BlockingMode.PRECISE) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Precise")
                    }
                    SegmentedButton(
                        selected = settings.blockingMode == BlockingMode.LITE,
                        onClick = { viewModel.setBlockingMode(BlockingMode.LITE) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Lite")
                    }
                }
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = if (settings.blockingMode == BlockingMode.LITE) {
                        "Lite mode counts the whole app (Instagram/YouTube), not just Reels or Shorts, and avoids banking/payment app warnings."
                    } else {
                        "Precise mode detects Reels and Shorts using Accessibility."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(Spacing.md))

                if (settings.blockingMode == BlockingMode.PRECISE) {
                    // Strict Mode Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Strict Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextMain
                            )
                            Text(
                                text = "Block entire Instagram/YouTube app instead of only Reels/Shorts surfaces",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.strictModeAppBlocking,
                            onCheckedChange = { viewModel.setStrictMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CharcoalBackground,
                                checkedTrackColor = LimeAccent,
                                checkedBorderColor = LimeAccent,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = BorderSubtle,
                                uncheckedBorderColor = BorderSubtle
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.md))

                    // Accessibility Settings Shortcut
                    SettingRow(
                        label = "Accessibility Permission",
                        value = "View Disclosure & Setup",
                        onClick = { showAccessibilityDisclosure = true }
                    )

                    Spacer(modifier = Modifier.height(Spacing.md))

                    if (hasWriteSecureSettings) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Quick Toggle (Payment-Safe)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextMain
                                )
                                Text(
                                    text = "Turn Accessibility on or off without leaving EarnReels",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = isAccessibilityEnabled,
                                onCheckedChange = { enable ->
                                    viewModel.toggleAccessibilityViaSecureSettings(context, enable)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = CharcoalBackground,
                                    checkedTrackColor = LimeAccent,
                                    checkedBorderColor = LimeAccent,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = BorderSubtle,
                                    uncheckedBorderColor = BorderSubtle
                                )
                            )
                        }
                    } else {
                        SettingRow(
                            label = "Quick Toggle (Sideload)",
                            value = "Setup required",
                            onClick = { showQuickToggleSetupDialog = true }
                        )
                    }
                } else {
                    // Lite mode: metered apps + permissions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Meter Instagram",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextMain
                        )
                        Switch(
                            checked = settings.liteMeterInstagram,
                            onCheckedChange = { viewModel.setLiteMeterInstagram(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CharcoalBackground,
                                checkedTrackColor = LimeAccent,
                                checkedBorderColor = LimeAccent,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = BorderSubtle,
                                uncheckedBorderColor = BorderSubtle
                            )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Meter YouTube",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextMain
                        )
                        Switch(
                            checked = settings.liteMeterYouTube,
                            onCheckedChange = { viewModel.setLiteMeterYouTube(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CharcoalBackground,
                                checkedTrackColor = LimeAccent,
                                checkedBorderColor = LimeAccent,
                                uncheckedThumbColor = TextSecondary,
                                uncheckedTrackColor = BorderSubtle,
                                uncheckedBorderColor = BorderSubtle
                            )
                        )
                    }
                    SettingRow(
                        label = "Usage Access",
                        value = if (hasUsageAccess) "Granted" else "Setup required",
                        onClick = { showUsageAccessDisclosure = true }
                    )
                    SettingRow(
                        label = "Display over other apps",
                        value = if (hasOverlay) "Granted" else "Setup required",
                        onClick = { showOverlayDisclosure = true }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        // SECTION: Health Connect & Privacy
        SectionTitle("Privacy & Health Connect")
        Spacer(modifier = Modifier.height(Spacing.sm))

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
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = LimeAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "100% On-Device & Offline",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextMain
                    )
                }
                Spacer(modifier = Modifier.height(Spacing.fine))
                Text(
                    text = "EarnReels has no internet permission. Your habits, focus times, step counts, and sleep logs never leave your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(Spacing.md))

                SettingRow(
                    label = "Health Connect Status",
                    value = when {
                        hasHealthPermissions -> "Connected & Active"
                        healthConnectStatus == HealthConnectStatus.AVAILABLE -> "Permissions Required"
                        healthConnectStatus == HealthConnectStatus.NOT_INSTALLED -> "Not Installed"
                        healthConnectStatus == HealthConnectStatus.NEEDS_UPDATE -> "Update Required"
                        else -> "Unavailable"
                    },
                    onClick = {
                        showHealthDisclosure = true
                    }
                )

                Spacer(modifier = Modifier.height(Spacing.xs))

                val healthManager = remember(context) { HealthConnectManager(context) }
                CompactHealthStatusLine(
                    metadata = sleepSyncMetadata,
                    onGrantPermission = {
                        healthConnectLauncher.launch(healthManager.permissions)
                    },
                    onInstallOrUpdate = {
                        ExternalIntentHelper.openExternalUrl(
                            context,
                            HealthConnectManager.PLAY_STORE_HEALTH_CONNECT_URL
                        )
                    },
                    onOpenHealthConnectSettings = {
                        runCatching { context.startActivity(healthManager.openHealthConnectSettingsIntent()) }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        // SECTION: Commitment Mode
        SectionTitle("Commitment Mode")
        Spacer(modifier = Modifier.height(Spacing.sm))

        Card(
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = Spacing.sm)
                    ) {
                        Text(
                            text = "Commitment mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextMain
                        )
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        Text(
                            text = "Add a reflection step before disabling commitment mode inside EarnReels. You can still uninstall the app through Android Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = commitmentState.enabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled) {
                                onEnableCommitment()
                            } else {
                                onDisableCommitment()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CharcoalBackground,
                            checkedTrackColor = LimeAccent,
                            checkedBorderColor = LimeAccent,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = BorderSubtle,
                            uncheckedBorderColor = BorderSubtle
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        // SECTION: Google Tasks & Reminders
        SectionTitle("Google Tasks Sync")
        Spacer(modifier = Modifier.height(Spacing.sm))

        var clientIdInput by remember(googleTasksState.clientId) {
            mutableStateOf(googleTasksState.clientId)
        }

        Card(
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(Spacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text(
                    text = if (googleTasksState.isConnected) {
                        "Connected${googleTasksState.accountEmail?.let { " as $it" } ?: ""}"
                    } else {
                        "Two-way sync with Google Tasks"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (googleTasksState.isConnected) LimeAccent else TextMain
                )
                Text(
                    text = "Goals added in EarnReels sync with your default Google Tasks list. Enable Google Tasks API & create an Installed/Android OAuth Client ID in Google Cloud Console.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = clientIdInput,
                    onValueChange = { clientIdInput = it },
                    label = { Text("Google OAuth Client ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!googleTasksState.lastError.isNullOrBlank()) {
                    Text(
                        text = googleTasksState.lastError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed
                    )
                }

                if (googleTasksState.lastSyncMs != null) {
                    val syncTime = remember(googleTasksState.lastSyncMs) {
                        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
                            .format(java.util.Date(googleTasksState.lastSyncMs!!))
                    }
                    Text(
                        text = "Last synced $syncTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    if (googleTasksState.isConnected) {
                        OutlinedButton(
                            onClick = { viewModel.syncGoogleTasksNow() },
                            enabled = !isSyncingGoogleTasks,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(if (isSyncingGoogleTasks) "Syncing..." else "Sync now")
                        }
                        TextButton(
                            onClick = { viewModel.disconnectGoogleTasks() },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Disconnect", color = ErrorRed)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.startGoogleTasksAuth(context, clientIdInput) },
                            enabled = clientIdInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Connect Google Tasks")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        // SECTION: About
        SectionTitle("About")
        Spacer(modifier = Modifier.height(Spacing.sm))

        Card(
            shape = CardShape,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(Spacing.cardPadding)) {
                SettingRow(
                    label = "About EarnReels",
                    value = "Version, developer & source",
                    onClick = onOpenAbout
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xl))

        // SECTION: Data Management
        SectionTitle("Data Management")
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
                        .clickable { showResetDialog = true }
                        .padding(vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Reset All Data",
                            style = MaterialTheme.typography.titleSmall,
                            color = ErrorRed
                        )
                        Text(
                            text = "Clears all focus sessions, allowances, and habit history",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = "Warning",
                        tint = ErrorRed
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xxl))
    }

    // Confirmation Dialog for Data Reset
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Reset All App Data?",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Text(
                    text = "This will permanently delete all your focus sessions, habit history, and reset your Reels Wallet. This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetAllData()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset Everything", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Prominent In-App Accessibility Disclosure Dialog (Google Play Compliant)
    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Accessibility Service Disclosure",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "EarnReels uses the Android Accessibility Service exclusively to detect when Instagram Reels or YouTube Shorts are currently on-screen, in order to enforce your daily time allowance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "• Zero Personal Data: EarnReels does NOT read, collect, or store personal messages, keystrokes, passwords, or contacts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "• 100% Offline: Zero screen content is transmitted off your device. The app has no internet permission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "• User Controlled: You can disable this permission at any time in Android Settings or turn off blocking above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "• Payment & Banking Apps: While Accessibility is enabled, some payment or banking apps (such as Google Pay) may show security warnings or refuse to work. You can switch to Lite mode (no Accessibility) or use the quick toggle options in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LimeAccent
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccessibilityDisclosure = false
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(intent)
                    }
                ) {
                    Text("Continue to Settings", color = LimeAccent)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showAccessibilityDisclosure = false
                            viewModel.setBlockingMode(BlockingMode.LITE)
                        }
                    ) {
                        Text("Switch to Lite", color = LimeAccent)
                    }
                    TextButton(onClick = { showAccessibilityDisclosure = false }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            }
        )
    }

    if (showUsageAccessDisclosure) {
        AlertDialog(
            onDismissRequest = { showUsageAccessDisclosure = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Usage Access Disclosure",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Text(
                    text = "Lite mode uses Android Usage Access strictly to check whether Instagram or YouTube is currently in the foreground while your screen is on. No screen content is read, and only consumed minutes are stored locally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUsageAccessDisclosure = false
                        runCatching { context.startActivity(LitePermissionHelper.usageAccessSettingsIntent()) }
                    }
                ) {
                    Text("Open Usage Access", color = LimeAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUsageAccessDisclosure = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showOverlayDisclosure) {
        AlertDialog(
            onDismissRequest = { showOverlayDisclosure = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Display Over Other Apps",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Text(
                    text = "EarnReels uses this permission in Lite mode only to show the calm blocker screen when your allowance reaches 0 while Instagram or YouTube is open. Payment and banking apps are never blocked or overlaid.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOverlayDisclosure = false
                        runCatching { context.startActivity(LitePermissionHelper.overlaySettingsIntent(context)) }
                    }
                ) {
                    Text("Allow Display Over Apps", color = LimeAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayDisclosure = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showQuickToggleSetupDialog) {
        val adbCommand = AccessibilitySecureToggle.adbGrantCommand(context.packageName)
        AlertDialog(
            onDismissRequest = { showQuickToggleSetupDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Quick Toggle Setup (Sideload)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "For personal/sideloaded builds, grant WRITE_SECURE_SETTINGS once via ADB so EarnReels and its Quick Settings tile can toggle Accessibility cleanly before opening payment apps:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = adbCommand,
                        style = MaterialTheme.typography.labelMedium,
                        color = LimeAccent
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickToggleSetupDialog = false }) {
                    Text("Done", color = LimeAccent)
                }
            }
        )
    }

    // Health Connect Permission Disclosure Dialog
    if (showHealthDisclosure) {
        AlertDialog(
            onDismissRequest = { showHealthDisclosure = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Health Connect Privacy",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMain
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "EarnReels connects to Health Connect to read two specific daily metrics:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "1. Daily Steps: Aggregated total steps to award allowance when your goal is reached.\n2. Sleep Duration: Last night's sleep duration and bedtime adherence.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "• No health data is shared, sold, or uploaded.\n• No health stages (REM, Deep), calories, or heart rate are accessed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHealthDisclosure = false
                        if (healthConnectStatus == HealthConnectStatus.AVAILABLE) {
                            val healthManager = HealthConnectManager(context)
                            healthConnectLauncher.launch(healthManager.permissions)
                        } else if (healthConnectStatus == HealthConnectStatus.NOT_INSTALLED ||
                            healthConnectStatus == HealthConnectStatus.NEEDS_UPDATE
                        ) {
                            ExternalIntentHelper.openExternalUrl(
                                context,
                                HealthConnectManager.PLAY_STORE_HEALTH_CONNECT_URL
                            )
                        } else {
                            viewModel.checkHealthPermissions()
                        }
                    }
                ) {
                    Text("Manage Permissions", color = LimeAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHealthDisclosure = false }) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = LimeAccent
    )
}

@Composable
fun SettingRow(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onClick() }
            .padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMain,
            modifier = Modifier.padding(end = Spacing.sm)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = LimeAccent
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
