package com.example.feature.onboarding

import android.Manifest
import android.app.admin.DevicePolicyManager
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
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.R
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.platform.devicepolicy.LockerDeviceAdminReceiver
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
    initialLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onRefreshCapabilities: () -> Unit,
    onComplete: (EnforcementMode, AppLanguage) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var selectedLanguage by remember(initialLanguage) { mutableStateOf(initialLanguage) }
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var acknowledgedLimitations by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onRefreshCapabilities()
    }

    val activityResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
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
                        text = "SETUP ${step + 1} / 4 • V2.0",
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

                Spacer(modifier = Modifier.height(24.dp))

                when (step) {
                    0 -> OnboardingWelcomeStep(
                        selectedLanguage = selectedLanguage,
                        onSelectLanguage = {
                            selectedLanguage = it
                            onSelectLanguage(it)
                        },
                    )
                    1 -> OnboardingModesStep(
                        selectedLanguage = selectedLanguage,
                        selectedMode = selectedMode,
                        onSelectMode = { selectedMode = it },
                    )
                    2 -> OnboardingPermissionsStep(
                        selectedLanguage = selectedLanguage,
                        capabilities = capabilities,
                        onOpenAccessibilitySettings = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        },
                        onActivateDeviceAdmin = {
                            val addIntent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(
                                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                    LockerDeviceAdminReceiver.componentName(context),
                                )
                                putExtra(
                                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                    context.getString(R.string.device_admin_description),
                                )
                            }
                            runCatching { activityResultLauncher.launch(addIntent) }
                        },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenExactAlarmSettings = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                                }
                            }
                        },
                    )
                    else -> OnboardingRecoveryStep(
                        selectedLanguage = selectedLanguage,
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
                        text = if (selectedLanguage == AppLanguage.BENGALI) "পেছনে" else "Back",
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_back_button"),
                    )
                }
                if (step < 3) {
                    MonochromePrimaryButton(
                        text = if (selectedLanguage == AppLanguage.BENGALI) "পরবর্তী" else "Continue",
                        onClick = { step += 1 },
                        icon = Icons.AutoMirrored.Outlined.ArrowForward,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_next_button"),
                    )
                } else {
                    MonochromePrimaryButton(
                        text = if (selectedLanguage == AppLanguage.BENGALI) "শুরু করুন" else "Enter Invisible Locker",
                        enabled = acknowledgedLimitations,
                        onClick = { onComplete(selectedMode, selectedLanguage) },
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
private fun OnboardingWelcomeStep(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val isBn = selectedLanguage == AppLanguage.BENGALI

    AppBrandLogo(size = 76.dp)
    Spacer(modifier = Modifier.height(20.dp))
    Text(
        text = "Invisible Locker V2",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "কঠোর ফোকাস টাইমার ভল্ট — একবার চালু হলে সময় শেষ হওয়ার আগে বন্ধ করা যায় না, সাথে ডিভাইস অ্যাডমিন আনইনস্টল সুরক্ষা এবং সেটিংস লক।"
        } else {
            "Strict focus vaults powered by Accessibility App & Settings Guard, Device Admin uninstall protection, and unbreakable persisted timers."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = palette.secondaryText,
    )

    Spacer(modifier = Modifier.height(20.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppLanguage.entries.forEach { lang ->
            val selected = selectedLanguage == lang
            Surface(
                onClick = { onSelectLanguage(lang) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_lang_${lang.name.lowercase()}"),
                shape = MaterialTheme.shapes.small,
                color = if (selected) palette.primaryText else palette.surface,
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

    Spacer(modifier = Modifier.height(20.dp))

    MonochromeCard {
        Text(
            text = if (isBn) "প্রধান সুরক্ষা বৈশিষ্ট্য" else "Built for Strict Focus",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primaryText,
        )
        Spacer(modifier = Modifier.height(10.dp))
        BulletRow(if (isBn) "টাইমার চালু হলে সময় শেষ না হওয়া পর্যন্ত কোনোভাবেই তা বন্ধ করা যাবে না।" else "Active timers cannot be cancelled early until the scheduled completion time.")
        BulletRow(if (isBn) "ডিভাইস অ্যাডমিন ও সেটিংস লকের মাধ্যমে সহজে অ্যাপ ডিলিট হওয়া আটকায়।" else "Device Admin + mid-session Settings Lock prevent casual app deletion.")
        BulletRow(if (isBn) "ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা ও ডিফল্ট কলার অ্যাপ সবসময় খোলা থাকবে।" else "Wi-Fi, Bluetooth, Mobile Data, and Default Phone Caller remain accessible at all times.")
    }
}

@Composable
private fun OnboardingModesStep(
    selectedLanguage: AppLanguage,
    selectedMode: EnforcementMode,
    onSelectMode: (EnforcementMode) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val isBn = selectedLanguage == AppLanguage.BENGALI

    Text(
        text = if (isBn) "সুরক্ষা ও লঞ্চার মোড" else "How Blocking Works",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "সৎভাবে জানুন অ্যান্ড্রয়েড কী করতে পারে এবং আপনার পছন্দ বেছে নিন।"
        } else {
            "Choose whether to keep your current launcher or optionally use Invisible Locker's lightweight monochrome Home launcher."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(20.dp))

    EnforcementMode.entries.forEach { mode ->
        val isSelected = selectedMode == mode
        Surface(
            onClick = { onSelectMode(mode) },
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
                        color = palette.primaryText,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusChip(
                        label = if (isSelected) "Selected" else "Available",
                        icon = Icons.Outlined.CheckCircle,
                        inverted = isSelected,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun OnboardingPermissionsStep(
    selectedLanguage: AppLanguage,
    capabilities: CapabilityReport,
    onOpenAccessibilitySettings: () -> Unit,
    onActivateDeviceAdmin: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val isBn = selectedLanguage == AppLanguage.BENGALI

    Text(
        text = if (isBn) "পারমিশন সেটআপ" else "Permissions & Uninstall Guard",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "সেশন শুরু করার আগে আপনি পারমিশন সেন্টার থেকে এগুলো যেকোনো সময় চালু করতে পারবেন।"
        } else {
            "Grant Accessibility Guard and Device Admin now, or configure them anytime in Permission Center."
        },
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
                    text = if (isBn) "অ্যাক্সেসিবিলিটি সার্ভিস (অ্যাপ ও সেটিংস গার্ড)" else "Accessibility Service (App & Settings Guard)",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isBn) {
                        "ব্লক করা অ্যাপ ও সেটিংস আটকায় (ওয়াই-ফাই, ব্লুটুথ, ডাটা ও কল খোলা রেখে)।"
                    } else {
                        "Blocks chosen apps and Settings/Uninstaller during active sessions while allowing Wi-Fi, Bluetooth, Data, and Calls."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusChip(
                label = if (capabilities.accessibilityServiceEnabled) "Enabled" else "Required",
                icon = Icons.Outlined.AccessibilityNew,
                inverted = capabilities.accessibilityServiceEnabled,
            )
        }
        if (!capabilities.accessibilityServiceEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            MonochromeOutlinedButton(
                text = if (isBn) "অ্যাক্সেসিবিলিটি সেটিংস খুলুন" else "Open Accessibility Settings",
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_accessibility_button"),
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    MonochromeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "ডিভাইস অ্যাডমিন (আনইনস্টল সুরক্ষা)" else "Device Admin (Uninstall Protection)",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isBn) {
                        "ডিভাইস অ্যাডমিন চালু থাকলে অ্যাপটি সহজে আনইনস্টল বা ডিলিট করা যাবে না।"
                    } else {
                        "Prevents Invisible Locker from being casually uninstalled from your phone."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusChip(
                label = if (capabilities.deviceAdminEnabled) "Active" else "Recommended",
                icon = Icons.Outlined.AdminPanelSettings,
                inverted = capabilities.deviceAdminEnabled,
            )
        }
        if (!capabilities.deviceAdminEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            MonochromeOutlinedButton(
                text = if (isBn) "ডিভাইস অ্যাডমিন চালু করুন" else "Activate Device Admin",
                onClick = onActivateDeviceAdmin,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_device_admin_button"),
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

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
                    text = "Alerts when timers expire or if protection is disabled mid-session.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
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

    Spacer(modifier = Modifier.height(12.dp))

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
                    text = "Falls back safely to WorkManager if not granted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryText,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusChip(
                label = if (capabilities.exactAlarmAccessAvailable) "Available" else "Fallback",
                icon = Icons.Outlined.Shield,
            )
        }
        if (!capabilities.exactAlarmAccessAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(modifier = Modifier.height(12.dp))
            MonochromeOutlinedButton(
                text = "Review Alarm Access",
                onClick = onOpenExactAlarmSettings,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OnboardingRecoveryStep(
    selectedLanguage: AppLanguage,
    acknowledged: Boolean,
    onAcknowledgeChange: (Boolean) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val isBn = selectedLanguage == AppLanguage.BENGALI

    Text(
        text = if (isBn) "কঠোর টাইমার ও নিরাপদ নিয়মাবলী" else "Strict Lock Rules & Essential Access",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(16.dp))

    MonochromeCard {
        BulletRow(if (isBn) "একবার টাইমার শুরু হলে সময় শেষ হওয়ার আগে তা কোনোভাবেই বাতিল বা বন্ধ করা যাবে না।" else "Once started, an active timer cannot be stopped or cancelled early until the countdown completes.")
        BulletRow(if (isBn) "সক্রিয় সেশন চলাকালীন মোবাইল সেটিংস ও অ্যাপ আনইনস্টলার লক থাকবে এবং ডিভাইস অ্যাডমিন সহজে ডিলিট হওয়া আটকায়।" else "During active sessions, Settings and Package Installer are guarded, and Device Admin prevents casual uninstallation.")
        BulletRow(if (isBn) "ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা, কীবোর্ড, ইমার্জেন্সি এবং ডিফল্ট কলার/ফোন অ্যাপ কখনোই ব্লক করা হবে না।" else "Wi-Fi, Bluetooth, Mobile Data, Default Caller/Phone app, Emergency dialer, and keyboards are always exempt by default.")
        BulletRow(if (isBn) "সময় শেষ হলে স্বয়ংক্রিয়ভাবে অ্যাপ ও সেটিংস পুনরুদ্ধার হয়ে যাবে।" else "Everything restores automatically when the persisted deadline expires (verified on alarm, WorkManager, and boot).")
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
                text = if (isBn) {
                    "আমি বুঝতে পেরেছি যে টাইমার শেষ না হওয়া পর্যন্ত তা বন্ধ করা যাবে না এবং ওয়াই-ফাই, ব্লুটুথ, ডাটা ও কল খোলা থাকবে।"
                } else {
                    "I understand that active timers cannot be stopped early, Settings/Uninstaller are guarded, and Wi-Fi, Bluetooth, Data, and Calls stay open."
                },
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
