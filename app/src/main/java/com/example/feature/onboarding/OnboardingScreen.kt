package com.example.feature.onboarding

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.CapabilityItemStatus
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@Composable
fun OnboardingScreen(
    capabilities: CapabilityReport,
    initialMode: EnforcementMode,
    onRefreshCapabilities: () -> Unit,
    onComplete: (EnforcementMode) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var selectedMode by remember {
        mutableStateOf(
            if (capabilities.statusForMode(initialMode) == CapabilityItemStatus.AVAILABLE) {
                initialMode
            } else {
                EnforcementMode.LAUNCHER_VAULT
            },
        )
    }
    var acknowledgedLimitations by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onRefreshCapabilities()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top step indicator
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SETUP ${step + 1} / 4",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(width = if (idx == step) 28.dp else 10.dp, height = 4.dp)
                                    .background(
                                        color = if (idx <= step) palette.primaryText else palette.divider,
                                        shape = RoundedCornerShape(2.dp),
                                    ),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                when (step) {
                    0 -> OnboardingWelcomeStep()
                    1 -> OnboardingCapabilitiesStep(
                        capabilities = capabilities,
                        selectedMode = selectedMode,
                        onSelectMode = { selectedMode = it },
                    )
                    2 -> OnboardingPermissionsStep(
                        capabilities = capabilities,
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenExactAlarmSettings = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                runCatching { context.startActivity(intent) }
                            }
                        },
                    )
                    else -> OnboardingRecoveryStep(
                        acknowledged = acknowledgedLimitations,
                        onAcknowledgeChange = { acknowledgedLimitations = it },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    MonochromeOutlinedButton(
                        text = "Back",
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_back_button"),
                    )
                }
                if (step < 3) {
                    MonochromePrimaryButton(
                        text = "Continue",
                        onClick = { step += 1 },
                        icon = Icons.AutoMirrored.Outlined.ArrowForward,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_next_button"),
                    )
                } else {
                    MonochromePrimaryButton(
                        text = "Enter Invisible Locker",
                        enabled = acknowledgedLimitations,
                        onClick = { onComplete(selectedMode) },
                        icon = Icons.Outlined.Lock,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_complete_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep() {
    val palette = LocalMonochromePalette.current
    AppBrandLogo(size = 76.dp)
    Spacer(modifier = Modifier.height(24.dp))
    Text(
        text = "Invisible Locker",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Offline-first focus vaults with persisted deadlines and verified app restoration.",
        style = MaterialTheme.typography.bodyLarge,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(24.dp))

    MonochromeCard {
        Text(
            text = "What Invisible Locker does",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primaryText,
        )
        Spacer(modifier = Modifier.height(10.dp))
        BulletRow("Groups selected launchable apps into named vaults.")
        BulletRow("Persists a real local deadline — never relies on an in-memory timer.")
        BulletRow("Automatically restores only package states changed by this app.")
        BulletRow("Stores zero accounts, zero analytics, and zero cloud telemetry.")
    }

    Spacer(modifier = Modifier.height(14.dp))

    MonochromeCard(elevated = true) {
        Text(
            text = "What Invisible Locker does NOT do",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primaryText,
        )
        Spacer(modifier = Modifier.height(10.dp))
        BulletRow("Never uninstalls apps, clears app data, or revokes runtime permissions.")
        BulletRow("Never claims system-wide hiding under an ordinary APK installation.")
        BulletRow("Never blocks Android Settings, emergency calls, or device recovery.")
    }
}

@Composable
private fun OnboardingCapabilitiesStep(
    capabilities: CapabilityReport,
    selectedMode: EnforcementMode,
    onSelectMode: (EnforcementMode) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    Text(
        text = "Operating Mode",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Android restricts system-wide package suspension to verified Device Owners. Invisible Locker detects your device authority honestly.",
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(20.dp))

    val modes = listOf(EnforcementMode.LAUNCHER_VAULT, EnforcementMode.DEVICE_OWNER_SUSPEND)
    modes.forEach { mode ->
        val status = capabilities.statusForMode(mode)
        val isAvailable = status == CapabilityItemStatus.AVAILABLE
        val isSelected = selectedMode == mode

        Surface(
            onClick = { if (isAvailable) onSelectMode(mode) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("mode_card_${mode.name.lowercase()}"),
            shape = MaterialTheme.shapes.medium,
            color = if (isSelected) palette.elevatedSurface else palette.surface,
            border = BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) palette.primaryText else palette.divider,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mode.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isAvailable) palette.primaryText else palette.disabled,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusChip(
                        label = status.label,
                        icon = if (isAvailable) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                        inverted = isSelected && isAvailable,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isAvailable) palette.secondaryText else palette.disabled,
                )
            }
        }
    }

    MonochromeCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.AdminPanelSettings,
                contentDescription = null,
                tint = palette.primaryText,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Device Owner Status: ${if (capabilities.deviceOwnerAvailable) "ACTIVE" else "NOT CONFIGURED (Read-Only)"}",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryText,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (capabilities.deviceOwnerAvailable) {
                "Device Owner authority is verified. OS-level suspension via DevicePolicyManager is available."
            } else {
                "Ordinary installations cannot grant Device Owner authority automatically. Provisioning Device Owner requires a dedicated managed device setup. Never factory-reset your everyday phone for casual testing."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText,
        )
    }
}

@Composable
private fun OnboardingPermissionsStep(
    capabilities: CapabilityReport,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    Text(
        text = "Permissions & Timing",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Permissions are optional during setup and only requested when you choose to enable them.",
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(20.dp))

    MonochromeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Used only to report when a vault unlocks or if restoration requires your attention.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            StatusChip(
                label = if (capabilities.notificationsGranted) "Granted" else "Optional",
                icon = Icons.Outlined.Notifications,
            )
        }
        if (!capabilities.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(modifier = Modifier.height(12.dp))
            MonochromeOutlinedButton(
                text = "Allow Notifications",
                onClick = onRequestNotifications,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_allow_notifications_button"),
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    MonochromeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Exact Alarm Scheduling",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (capabilities.exactAlarmAccessAvailable) {
                        "Exact alarms are available for prompt deadline restoration."
                    } else {
                        "Exact alarm access is not granted. Restoration uses WorkManager and inexact alarms, which Android Doze may delay."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            StatusChip(
                label = if (capabilities.exactAlarmAccessAvailable) "Available" else "Fallback",
                icon = Icons.Outlined.Shield,
            )
        }
        if (!capabilities.exactAlarmAccessAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(modifier = Modifier.height(12.dp))
            MonochromeOutlinedButton(
                text = "Review Alarm Access in Settings",
                onClick = onOpenExactAlarmSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_alarm_settings_button"),
            )
        }
    }
}

@Composable
private fun OnboardingRecoveryStep(
    acknowledged: Boolean,
    onAcknowledgeChange: (Boolean) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    Text(
        text = "Recovery & Honest Limits",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Before creating your first vault, review how active sessions and recovery behave.",
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(20.dp))

    MonochromeCard {
        BulletRow("Active focus sessions have no early-unlock button inside the normal app UI.")
        BulletRow("In Mode A (ordinary install), apps are hidden only inside Invisible Locker's shelf; other launchers and Android Settings still show them.")
        BulletRow("If the device restarts during a session, Invisible Locker checks the persisted deadline on boot and restores due packages.")
        BulletRow("Emergency calling, Android Settings, keyboards, and device maintenance remain accessible at all times.")
    }

    Spacer(modifier = Modifier.height(16.dp))

    Surface(
        onClick = { onAcknowledgeChange(!acknowledged) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("acknowledge_limitations_row"),
        shape = MaterialTheme.shapes.medium,
        color = palette.elevatedSurface,
        border = BorderStroke(1.dp, if (acknowledged) palette.primaryText else palette.divider),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = acknowledged,
                onCheckedChange = onAcknowledgeChange,
                modifier = Modifier.testTag("acknowledge_limitations_checkbox"),
                colors = CheckboxDefaults.colors(
                    checkedColor = palette.primaryText,
                    checkmarkColor = palette.background,
                    uncheckedColor = palette.secondaryText,
                ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "I understand the operating mode limits, non-cancellable active timer UI, and safe recovery behavior.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText,
            )
        }
    }
}

@Composable
private fun BulletRow(text: String) {
    val palette = LocalMonochromePalette.current
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.primaryText,
            modifier = Modifier.padding(end = 10.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText,
        )
    }
}
