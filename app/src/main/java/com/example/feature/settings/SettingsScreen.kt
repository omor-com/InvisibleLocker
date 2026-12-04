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
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.datastore.UserPreferences
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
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
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectDefaultMinutes: (Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleBlockSettings: (Boolean) -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onOpenBackgroundReliability: () -> Unit,
    onOpenLauncherIntegration: () -> Unit,
    onOpenUninstallProtection: () -> Unit,
    onBuildDiagnosticReport: () -> String,
    onRefreshCapabilities: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isBn = preferences.language == AppLanguage.BENGALI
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
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.primaryText,
                )
            }

            // Language selector (Bengali + English)
            item {
                MonochromeCard {
                    Text(
                        text = strings.languageLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isBn) {
                            "যেকোনো সময় বাংলা এবং ইংরেজি ভাষার মধ্যে পরিবর্তন করুন।"
                        } else {
                            "Switch seamlessly between English and Bengali across the app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = preferences.language == lang
                            Surface(
                                onClick = { onSelectLanguage(lang) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_lang_${lang.name.lowercase()}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) palette.primaryText else palette.elevatedSurface,
                                border = BorderStroke(1.dp, if (selected) palette.primaryText else palette.divider),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = lang.nativeName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.background else palette.primaryText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Theme preference (System / Light / Dark monochrome)
            item {
                MonochromeCard {
                    Text(
                        text = strings.themeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pure Black, White, and neutral monochrome tones only.",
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
                        text = if (isBn) "ডিফল্ট টাইমার প্রিসেট" else "Default Timer Preset",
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
                                text = if (isBn) "সেশন নোটিফিকেশন" else "Session & Guard Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = if (isBn) {
                                    "সেশন শেষ হলে বা সুরক্ষা পরিবর্তিত হলে সতর্কবার্তা পাঠায়।"
                                } else {
                                    "Notify when a session completes or protection requires attention."
                                },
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
                            text = if (isBn) {
                                "সঠিক সময় অ্যালার্ম অনুমতি বন্ধ আছে। চালু করলে ডোজ মোডে বিলম্ব কম হবে।"
                            } else {
                                "Exact alarm permission is off. Granting it reduces Android Doze completion delays."
                            },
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

            // Mid-session Settings & Uninstaller Lock
            item {
                MonochromeCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "সেশন চলাকালীন সেটিংস ও আনইনস্টল লক" else "Lock Settings & Uninstaller During Session",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = if (isBn) {
                                    "সক্রিয় টাইমারে অ্যান্ড্রয়েড সেটিংস ও আনইনস্টলার বন্ধ রাখে। ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা ও কলিং সবসময় চালু থাকবে।"
                                } else {
                                    "Blocks Android Settings and App Uninstaller while a timer runs. Wi-Fi, Bluetooth, Mobile Data, and Default Caller always stay allowed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.blockSettingsDuringSession,
                            onCheckedChange = onToggleBlockSettings,
                            modifier = Modifier.testTag("settings_block_settings_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.background,
                                checkedTrackColor = palette.primaryText,
                                uncheckedThumbColor = palette.secondaryText,
                                uncheckedTrackColor = palette.elevatedSurface,
                                uncheckedBorderColor = palette.divider,
                            ),
                        )
                    }
                }
            }

            // V2 Navigation Cards
            item {
                MonochromeCard(
                    onClick = onOpenPermissionCenter,
                    modifier = Modifier.testTag("settings_permission_center_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.AccessibilityNew,
                        title = strings.permissionCenter,
                        subtitle = when {
                            capabilities.accessibilityServiceEnabled && capabilities.deviceAdminEnabled ->
                                "App Guard & Device Admin Active • Exact Alarm & Notifications"
                            capabilities.accessibilityServiceEnabled ->
                                "App Guard Enabled • Enable Device Admin for Uninstall Lock"
                            else ->
                                "Action Needed: Enable Accessibility Service & Device Admin"
                        },
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = onOpenBackgroundReliability,
                    modifier = Modifier.testTag("settings_background_reliability_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.BatterySaver,
                        title = strings.backgroundReliability,
                        subtitle = if (capabilities.batteryOptimizationIgnored) {
                            "Battery Optimization Unrestricted • OEM Checklist"
                        } else {
                            "Battery Optimization Active • Review OEM Keep-Alive Steps"
                        },
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = onOpenLauncherIntegration,
                    modifier = Modifier.testTag("settings_launcher_integration_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Home,
                        title = strings.launcherIntegration,
                        subtitle = if (capabilities.customLauncherDefault) {
                            "Mode B Active • Invisible Locker Home Default"
                        } else {
                            "${preferences.launcherMode.shortLabel} • Mode A / Optional Mode B"
                        },
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = onOpenUninstallProtection,
                    modifier = Modifier.testTag("settings_uninstall_protection_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Shield,
                        title = strings.uninstallProtection,
                        subtitle = "Settings Guard status, transparent limits, and safe session recovery",
                    )
                }
            }

            // Info Dialogs
            item {
                MonochromeCard(
                    onClick = { activeDialog = SettingsInfoDialog.PRIVACY },
                    modifier = Modifier.testTag("settings_privacy_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = strings.privacyTitle,
                        subtitle = "Zero screen-content capture, zero telemetry, offline Room storage",
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = { activeDialog = SettingsInfoDialog.ABOUT },
                    modifier = Modifier.testTag("settings_about_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Info,
                        title = strings.aboutTitle,
                        subtitle = "Invisible Locker V2.0 • Build capabilities & architecture",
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
                            putExtra(Intent.EXTRA_SUBJECT, "Invisible Locker V2 Diagnostic Report")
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
                        text = "Invisible Locker • Version 2.0 • Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText,
                    )
                }
            }
        }
    }

    activeDialog?.let { dialog ->
        val (title, body) = when (dialog) {
            SettingsInfoDialog.PRIVACY -> "Privacy & Data Guarantees" to
                "Invisible Locker V2 operates 100% offline.\n\n" +
                "• AccessibilityService inspects only foreground window package transitions (`typeWindowStateChanged`) with `canRetrieveWindowContent = false`.\n" +
                "• Never reads typed text, passwords, notifications, messages, or screen pixels.\n" +
                "• Uses narrow MAIN/LAUNCHER, MAIN/HOME, and ACTION_DIAL package queries instead of broad `QUERY_ALL_PACKAGES`.\n" +
                "• Device Admin only protects against accidental/mid-session app deletion and never reads personal data or wipes devices.\n" +
                "• All vaults, timers, and permission logs are stored locally on-device."

            SettingsInfoDialog.ABOUT -> "About Invisible Locker V2" to
                "Invisible Locker V2 is a monochrome digital-wellbeing vault application built with Kotlin, Jetpack Compose, Room, DataStore, and WorkManager.\n\n" +
                "• Strict Non-Cancellable Timer: Active sessions stay locked until the scheduled countdown completes.\n" +
                "• Device Admin & Settings Guard: Prevents mid-session app deletion while always keeping Wi-Fi, Bluetooth, Mobile Data, Emergency, and Default Phone Calls open.\n" +
                "• Mode A: Accessibility App Guard overlays a pure B&W blocking screen when locked apps or Settings open.\n" +
                "• Mode B: Optional Invisible Locker Home launcher hides blocked vault apps inside its launcher drawer until your timer completes."

            SettingsInfoDialog.OPEN_SOURCE -> "Open-Source Acknowledgements" to
                "Built for Invisible Locker V2 using:\n" +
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
    icon: ImageVector,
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
    PRIVACY,
    ABOUT,
    OPEN_SOURCE,
}
