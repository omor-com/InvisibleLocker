package com.example.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.datastore.UserPreferences
import com.example.core.model.CapabilityReport
import com.example.core.model.ThemePreference
import com.example.core.time.TimerPresets
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeDivider
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    capabilities: CapabilityReport,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectDefaultMinutes: (Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenCapabilities: () -> Unit,
    onBuildDiagnosticReport: () -> String,
    onRefreshCapabilities: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf<SettingsInfoDialog?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onToggleNotifications(granted)
        onRefreshCapabilities()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.primaryText,
                )
            }

            // Theme preference (System / Light / Dark monochrome)
            item {
                MonochromeCard {
                    Text(
                        text = "Monochrome Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Both light and dark themes remain strictly black, white, and neutral grey.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemePreference.entries.forEach { option ->
                            val selected = preferences.themePreference == option
                            Surface(
                                onClick = { onSelectTheme(option) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_${option.name.lowercase()}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) palette.primaryText else palette.elevatedSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryText else palette.divider,
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.background else palette.primaryText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Default timer duration
            item {
                MonochromeCard {
                    Text(
                        text = "Default Timer Preset",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TimerPresets.defaultPresets.forEach { preset ->
                            val selected = preferences.defaultTimerMinutes == preset.durationMinutes
                            Surface(
                                onClick = { onSelectDefaultMinutes(preset.durationMinutes) },
                                modifier = Modifier.testTag("default_timer_${preset.label}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) palette.primaryText else palette.elevatedSurface,
                                border = BorderStroke(1.dp, if (selected) palette.primaryText else palette.divider),
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.background else palette.primaryText,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Notifications & Exact Alarms
            item {
                MonochromeCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Restoration Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = "Notify when a session completes or requires attention.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.notificationsEnabled && capabilities.notificationsGranted,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@Switch
                                    }
                                }
                                onToggleNotifications(wantEnabled)
                            },
                            modifier = Modifier.testTag("settings_notifications_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.background,
                                checkedTrackColor = palette.primaryText,
                                uncheckedThumbColor = palette.secondaryText,
                                uncheckedTrackColor = palette.elevatedSurface,
                                uncheckedBorderColor = palette.divider,
                            ),
                        )
                    }

                    if (!capabilities.exactAlarmAccessAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromeDivider()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Exact alarm permission is currently off. Granting it reduces Doze restoration delays.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = "Open Exact Alarm Settings",
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Capability Status & Information links
            item {
                MonochromeCard(
                    onClick = onOpenCapabilities,
                    modifier = Modifier.testTag("settings_capability_status_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Capability Status",
                        subtitle = if (capabilities.deviceOwnerAvailable) {
                            "Device Owner Active • System Suspension Ready"
                        } else {
                            "Ordinary Install • Mode A In-App Vault Only"
                        },
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = { activeDialog = SettingsInfoDialog.RECOVERY },
                    modifier = Modifier.testTag("settings_recovery_info_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Info,
                        title = "Recovery & Limitations",
                        subtitle = "Reboot recovery, clock changes, and Device Owner boundaries",
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = { activeDialog = SettingsInfoDialog.PRIVACY },
                    modifier = Modifier.testTag("settings_privacy_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = "Privacy Information",
                        subtitle = "Offline storage, zero telemetry, and narrow package queries",
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = { activeDialog = SettingsInfoDialog.OPEN_SOURCE },
                    modifier = Modifier.testTag("settings_licenses_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Description,
                        title = "Open-Source Acknowledgements",
                        subtitle = "Jetpack Compose, Room, DataStore, WorkManager, Kotlinx",
                    )
                }
            }

            // Local Diagnostic Export
            item {
                MonochromeOutlinedButton(
                    text = "Export Local Diagnostic Report",
                    icon = Icons.Outlined.Share,
                    onClick = {
                        val report = onBuildDiagnosticReport()
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Invisible Locker Diagnostic Report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Export Diagnostic Report"))
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_export_diagnostics_button"),
                )
            }

            // Version footer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppBrandLogo(size = 28.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Invisible Locker • Version 1.0 • Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText,
                    )
                }
            }
        }
    }

    activeDialog?.let { dialog ->
        val (title, body) = when (dialog) {
            SettingsInfoDialog.RECOVERY -> "Recovery & Limitations" to
                "• Deadlines are stored locally in Room and checked on launch, alarm, WorkManager retry, and device boot.\n\n" +
                "• Mode A hides apps only inside Invisible Locker's own shelf. It does not remove apps from your device launcher or Android Settings.\n\n" +
                "• Mode B (Device Owner) uses Android's DevicePolicyManager.setPackagesSuspended() and requires legitimate Device Owner provisioning on a dedicated/managed device.\n\n" +
                "• Critical system components, active launcher, keyboards, Settings, and emergency calling are always excluded."

            SettingsInfoDialog.PRIVACY -> "Privacy Notice" to
                "Invisible Locker operates 100% offline.\n\n" +
                "• No accounts, analytics SDKs, advertising, or cloud sync.\n" +
                "• Installed launchable app labels and package names are read locally using narrow MAIN/LAUNCHER queries and never transmitted off your device.\n" +
                "• App data is never cleared or uninstalled."

            SettingsInfoDialog.OPEN_SOURCE -> "Open-Source Acknowledgements" to
                "Built independently for Invisible Locker using:\n" +
                "• Android Jetpack (Compose, Material 3, Room, DataStore, WorkManager, Navigation)\n" +
                "• Kotlin & Kotlinx Coroutines / Serialization\n" +
                "• Space Grotesk, Inter, and JetBrains Mono fonts (SIL Open Font License)"
        }

        AlertDialog(
            onDismissRequest = { activeDialog = null },
            containerColor = palette.surface,
            titleContentColor = palette.primaryText,
            textContentColor = palette.secondaryText,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { activeDialog = null }) {
                    Text("Close", color = palette.primaryText)
                }
            },
        )
    }
}

@Composable
private fun SettingsLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    val palette = LocalMonochromePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.primaryText)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.secondaryText,
        )
    }
}

private enum class SettingsInfoDialog {
    RECOVERY,
    PRIVACY,
    OPEN_SOURCE,
}
