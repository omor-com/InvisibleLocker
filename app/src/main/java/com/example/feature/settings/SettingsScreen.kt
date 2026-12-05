package com.example.feature.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeDivider
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.StatusChip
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
    onOpenPermissionCenter: () -> Unit,
    onOpenBackgroundReliability: () -> Unit,
    onOpenLauncherIntegration: () -> Unit,
    onOpenUninstallProtection: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenDeveloperSupport: () -> Unit,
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
                                color = if (selected) palette.primaryAccent else palette.elevatedSurface,
                                border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.divider),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = lang.nativeName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.onAccent else palette.primaryText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Theme preference (System / Light / Dark)
            item {
                MonochromeCard {
                    Text(
                        text = strings.themeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isBn) {
                            "V3 রঙিন ইনডিগো-সায়ান ডার্ক, লাইট অথবা সিস্টেম থিম বেছে নিন।"
                        } else {
                            "Modern V3 indigo & slate appearance in System, Light, or Dark mode."
                        },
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
                                color = if (selected) palette.primaryAccent else palette.elevatedSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryAccent else palette.divider,
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) palette.onAccent else palette.primaryText,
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
                                color = if (selected) palette.primaryAccent else palette.elevatedSurface,
                                border = BorderStroke(1.dp, if (selected) palette.primaryAccent else palette.divider),
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText,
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
                                text = if (isBn) "সেশন নোটিফিকেশন" else "Session & Keep-Alive Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = if (isBn) {
                                    "সেশন শেষ হলে বা সুরক্ষা পরিবর্তিত হলে সতর্কবার্তা পাঠায়।"
                                } else {
                                    "Required for active timer countdown supervision & alerts."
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
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.primaryAccent,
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
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Always-on Settings & Uninstaller Lock Badge (no toggle)
            item {
                MonochromeCard(accentColor = palette.successAccent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "সেটিংস ও আনইনস্টল লক (সর্বদা চালু)" else "Settings & Uninstaller Lock",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = if (isBn) {
                                    "সকল সক্রিয় টাইমারে অ্যান্ড্রয়েড সেটিংস ও আনইনস্টলার বাধ্যতামূলকভাবে লক থাকে। ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা ও কলিং সবসময় চালু থাকবে।"
                                } else {
                                    "Always locked on every active timer. Wi-Fi, Bluetooth, Mobile Data, and Default Caller remain accessible."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusChip(
                            label = "ALWAYS ON",
                            icon = Icons.Outlined.Lock,
                            inverted = true,
                            tone = ChipTone.SUCCESS,
                        )
                    }
                }
            }

            // Guard & Reliability Navigation Cards
            item {
                MonochromeCard(
                    onClick = onOpenPermissionCenter,
                    modifier = Modifier.testTag("settings_permission_center_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.AccessibilityNew,
                        iconTint = palette.primaryAccent,
                        title = strings.permissionCenter,
                        subtitle = if (capabilities.isReadyForAppBlocking) {
                            "All required permissions granted • Ready to lock"
                        } else {
                            "Action Needed: Review Accessibility, Device Admin & Notifications"
                        },
                    )
                }
            }

            item {
                val batteryOk = capabilities.batteryOptimizationIgnored && capabilities.backgroundUnrestricted
                MonochromeCard(
                    onClick = onOpenBackgroundReliability,
                    modifier = Modifier.testTag("settings_background_reliability_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.BatterySaver,
                        iconTint = if (batteryOk) palette.successAccent else palette.secondaryAccent,
                        title = strings.backgroundReliability,
                        subtitle = if (batteryOk) {
                            "Battery Unrestricted • V3 Keep-Alive Service Enabled"
                        } else {
                            "Optional: Set App Info -> Battery -> Unrestricted for extra stability"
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
                        iconTint = palette.secondaryAccent,
                        title = strings.launcherIntegration,
                        subtitle = if (capabilities.customLauncherDefault) {
                            "Mode B Ready • Dedicated Focus Home Active"
                        } else {
                            "${preferences.launcherMode.shortLabel} • Mode A / Mode B Focus Home"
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
                        iconTint = palette.successAccent,
                        title = strings.uninstallProtection,
                        subtitle = "Device Admin guard, mandatory Settings lock & session recovery",
                    )
                }
            }

            // Legal, Developer, Source Code & Donate Cards
            item {
                MonochromeCard(
                    onClick = onOpenPrivacyPolicy,
                    modifier = Modifier.testTag("settings_privacy_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.PrivacyTip,
                        iconTint = palette.secondaryAccent,
                        title = strings.privacyTitle,
                        subtitle = "100% offline • Zero screen-content capture • Zero telemetry",
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = onOpenTerms,
                    modifier = Modifier.testTag("settings_terms_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Gavel,
                        iconTint = palette.warningAccent,
                        title = strings.termsTitle,
                        subtitle = "Allowlist rules, strict timers & Android OS disclosures",
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = onOpenDeveloperSupport,
                    modifier = Modifier.testTag("settings_developer_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Person,
                        iconTint = palette.primaryAccent,
                        title = strings.developerSupportTitle,
                        subtitle = "${ExternalLinks.DEVELOPER_NAME} • ${ExternalLinks.DEVELOPER_EMAIL}",
                    )
                }
            }

            item {
                MonochromeCard(
                    accentColor = palette.supportAccent,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ExternalLinks.DONATE_URL)))
                        }
                    },
                    modifier = Modifier.testTag("settings_donate_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Favorite,
                        iconTint = palette.supportAccent,
                        title = strings.donateTitle,
                        subtitle = ExternalLinks.DONATE_URL,
                    )
                }
            }

            item {
                MonochromeCard(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ExternalLinks.SOURCE_CODE_URL)))
                        }
                    },
                    modifier = Modifier.testTag("settings_source_code_row"),
                ) {
                    SettingsLinkRow(
                        icon = Icons.Outlined.Code,
                        iconTint = palette.primaryAccent,
                        title = strings.sourceCodeTitle,
                        subtitle = ExternalLinks.SOURCE_CODE_URL,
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
                        iconTint = palette.primaryText,
                        title = strings.aboutTitle,
                        subtitle = "Allowlist Focus Engine • Architecture & Open-Source stack",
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
                        iconTint = palette.secondaryText,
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
                            putExtra(Intent.EXTRA_SUBJECT, "Invisible Locker V3.1 Diagnostic Report")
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
                        text = "Invisible Locker • Version 3.1 • ${ExternalLinks.DEVELOPER_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryText,
                    )
                }
            }
        }
    }

    activeDialog?.let { dialog ->
        val (title, body) = when (dialog) {
            SettingsInfoDialog.ABOUT -> "About Invisible Locker V3.1" to
                "Invisible Locker V3.1 is an Allowlist digital-wellbeing application built by ${ExternalLinks.DEVELOPER_NAME} using Kotlin, Jetpack Compose, Room, DataStore, and WorkManager.\n\n" +
                "• Allowlist Focus Mode: Select ONLY the apps you need during focus; everything else stays locked.\n" +
                "• Instant Boot Recovery & One-Time Setup: Automatically resumes active sessions on device reboot and preserves onboarding completion.\n" +
                "• Pre-Start Permission Gate: Checks Accessibility, Device Admin, Notifications & Mode B Default Home before starting (Battery Unrestricted is optional).\n" +
                "• Mandatory Settings Lock & Device Admin: Always blocks Settings, Home switcher & Uninstaller during active timers while keeping Wi-Fi, Bluetooth, Data, and Default Calls open."

            SettingsInfoDialog.OPEN_SOURCE -> "Open-Source Acknowledgements" to
                "Built for Invisible Locker V3.1 using:\n" +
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
                    Text("Close", color = palette.primaryAccent)
                }
            },
        )
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
) {
    val palette = LocalMonochromePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint)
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
    ABOUT,
    OPEN_SOURCE,
}
