package com.example.feature.settings

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.core.time.TimerCalculator
import com.example.domain.model.PermissionStatusRecord
import com.example.platform.devicepolicy.LockerDeviceAdminReceiver
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

private data class PermissionGuideItem(
    val id: String,
    val icon: ImageVector,
    val titleEn: String,
    val titleBn: String,
    val statusOk: Boolean,
    val statusTextEn: String,
    val statusTextBn: String,
    val whyEn: String,
    val whyBn: String,
    val stepsEn: String,
    val stepsBn: String,
    val actionLabelEn: String?,
    val actionLabelBn: String?,
    val onOpenSettings: (() -> Unit)?,
)

@SuppressLint("BatteryLife")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionCenterScreen(
    capabilities: CapabilityReport,
    permissionStatuses: List<PermissionStatusRecord>,
    language: AppLanguage,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBn = language == AppLanguage.BENGALI

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onRefresh()
    }

    val activityResultRefresh = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { _ ->
        onRefresh()
    }

    val statusTimestamps = permissionStatuses.associateBy { it.id }

    val items = listOf(
        PermissionGuideItem(
            id = "accessibility_service",
            icon = Icons.Outlined.AccessibilityNew,
            titleEn = "1. Accessibility Service (App & Settings Guard)",
            titleBn = "১. অ্যাক্সেসিবিলিটি সার্ভিস (অ্যাপ ও সেটিংস গার্ড)",
            statusOk = capabilities.accessibilityServiceEnabled,
            statusTextEn = if (capabilities.accessibilityServiceEnabled) "Enabled" else "Required",
            statusTextBn = if (capabilities.accessibilityServiceEnabled) "চালু" else "প্রয়োজন",
            whyEn = "Detects selected apps and Settings/Uninstaller during an active timer while leaving Wi-Fi, Bluetooth, Mobile Data, and Phone Calls accessible. Collects zero text or passwords.",
            whyBn = "সক্রিয় টাইমার চলাকালীন নির্বাচিত অ্যাপ ও সেটিংস/আনইনস্টলার ব্লক করে, তবে ওয়াই-ফাই, ব্লুটুথ, ডাটা ও কলিং খোলা রাখে। কোনো পাসওয়ার্ড বা লেখা সংগ্রহ করে না।",
            stepsEn = "Tap Open Settings -> Installed/Downloaded Services -> Invisible Locker App Guard -> Enable.",
            stepsBn = "সেটিংস খুলুন -> ডাউনলোডেড সার্ভিসেস -> Invisible Locker App Guard -> চালু করুন।",
            actionLabelEn = "Open Accessibility Settings",
            actionLabelBn = "অ্যাক্সেসিবিলিটি সেটিংস খুলুন",
            onOpenSettings = {
                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            },
        ),
        PermissionGuideItem(
            id = "device_admin",
            icon = Icons.Outlined.AdminPanelSettings,
            titleEn = "2. Device Admin (Uninstall Protection)",
            titleBn = "২. ডিভাইস অ্যাডমিন (আনইনস্টল সুরক্ষা)",
            statusOk = capabilities.deviceAdminEnabled,
            statusTextEn = if (capabilities.deviceAdminEnabled) "Active" else "Recommended",
            statusTextBn = if (capabilities.deviceAdminEnabled) "চালু" else "প্রয়োজন",
            whyEn = "Prevents users from easily uninstalling Invisible Locker from Settings or the Home launcher unless Device Admin is explicitly deactivated first.",
            whyBn = "ডিভাইস অ্যাডমিন বন্ধ না করা পর্যন্ত কেউ সহজে অ্যাপ ডিলিট বা আনইনস্টল করতে পারবে না।",
            stepsEn = "Tap Activate Device Admin and confirm on Android's Device Admin screen.",
            stepsBn = "ডিভাইস অ্যাডমিন চালু বোতামে চাপুন এবং অ্যান্ড্রয়েড স্ক্রিনে Activate নির্বাচন করুন।",
            actionLabelEn = if (capabilities.deviceAdminEnabled) "Manage Device Admin" else "Activate Device Admin",
            actionLabelBn = if (capabilities.deviceAdminEnabled) "ডিভাইস অ্যাডমিন দেখুন" else "ডিভাইস অ্যাডমিন চালু করুন",
            onOpenSettings = {
                val addIntent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(
                        DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                        LockerDeviceAdminReceiver.componentName(context),
                    )
                    putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        context.getString(com.example.R.string.device_admin_description),
                    )
                }
                runCatching { activityResultRefresh.launch(addIntent) }
            },
        ),
        PermissionGuideItem(
            id = "notifications",
            icon = Icons.Outlined.Notifications,
            titleEn = "3. Notifications",
            titleBn = "৩. নোটিফিকেশন",
            statusOk = capabilities.notificationsGranted,
            statusTextEn = if (capabilities.notificationsGranted) "Granted" else "Recommended",
            statusTextBn = if (capabilities.notificationsGranted) "অনুমোদিত" else "প্রস্তাবিত",
            whyEn = "Notifies when focus sessions end, when apps are restored, or if protection changes mid-session.",
            whyBn = "সেশন শেষ হলে, অ্যাপ পুনরুদ্ধার হলে অথবা সুরক্ষা পরিবর্তিত হলে সতর্কবার্তা পাঠায়।",
            stepsEn = "Tap Request/Open Settings and allow Invisible Locker notifications.",
            stepsBn = "সেটিংস বা অনুমতি বোতামে চাপুন এবং নোটিফিকেশন অনুমোদন দিন।",
            actionLabelEn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !capabilities.notificationsGranted) {
                "Allow Notifications"
            } else {
                "Notification Settings"
            },
            actionLabelBn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !capabilities.notificationsGranted) {
                "নোটিফিকেশন অনুমতি দিন"
            } else {
                "নোটিফিকেশন সেটিংস"
            },
            onOpenSettings = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !capabilities.notificationsGranted) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    runCatching { context.startActivity(intent) }
                }
            },
        ),
        PermissionGuideItem(
            id = "exact_alarm",
            icon = Icons.Outlined.Alarm,
            titleEn = "4. Exact Alarms",
            titleBn = "৪. সঠিক সময় অ্যালার্ম (Exact Alarms)",
            statusOk = capabilities.exactAlarmAccessAvailable,
            statusTextEn = if (capabilities.exactAlarmAccessAvailable) "Granted" else "WorkManager Fallback",
            statusTextBn = if (capabilities.exactAlarmAccessAvailable) "অনুমোদিত" else "ফলব্যাক মোড",
            whyEn = "Triggers automatic session completion promptly at your stored deadline even during Android Doze mode.",
            whyBn = "অ্যান্ড্রয়েড ডোজ মোডেও নির্ধারিত সময়ে সেশন স্বয়ংক্রিয়ভাবে শেষ করতে সাহায্য করে।",
            stepsEn = "Open Alarms & Reminders for Invisible Locker and toggle Allow setting alarms and reminders.",
            stepsBn = "Alarms & Reminders সেটিংস খুলে Invisible Locker এর জন্য অনুমতি চালু করুন।",
            actionLabelEn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Open Alarm Settings" else null,
            actionLabelBn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "অ্যালার্ম সেটিংস খুলুন" else null,
            onOpenSettings = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }
                }
            } else {
                null
            },
        ),
        PermissionGuideItem(
            id = "battery_optimization",
            icon = Icons.Outlined.BatterySaver,
            titleEn = "5. Battery Optimization",
            titleBn = "৫. ব্যাটারি অপ্টিমাইজেশন",
            statusOk = capabilities.batteryOptimizationIgnored,
            statusTextEn = if (capabilities.batteryOptimizationIgnored) "Unrestricted" else "Optimized",
            statusTextBn = if (capabilities.batteryOptimizationIgnored) "অবাধ" else "সীমিত",
            whyEn = "Prevents aggressive OEM background killing from stopping Accessibility Service or delayed timers.",
            whyBn = "ফোনের ব্যাকগ্রাউন্ড কিলার যাতে অ্যাক্সেসিবিলিটি সার্ভিস বা টাইমার বন্ধ না করে।",
            stepsEn = "Open Battery settings for Invisible Locker and select Unrestricted / Don't optimize.",
            stepsBn = "অ্যাপ ব্যাটারি সেটিংসে গিয়ে Unrestricted বা Don't optimize নির্বাচন করুন।",
            actionLabelEn = "Open Battery Settings",
            actionLabelBn = "ব্যাটারি সেটিংস খুলুন",
            onOpenSettings = {
                val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                val batteryListIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                runCatching { context.startActivity(batteryListIntent) }
                    .onFailure { runCatching { context.startActivity(appDetailsIntent) } }
            },
        ),
        PermissionGuideItem(
            id = "home_launcher",
            icon = Icons.Outlined.Home,
            titleEn = "6. Optional Home Launcher (Mode B)",
            titleBn = "৬. ঐচ্ছিক হোম লঞ্চার (মোড B)",
            statusOk = capabilities.customLauncherDefault,
            statusTextEn = if (capabilities.customLauncherDefault) "Default Home" else "Optional",
            statusTextBn = if (capabilities.customLauncherDefault) "ডিফল্ট হোম" else "ঐচ্ছিক",
            whyEn = "Only needed if you choose Mode B to hide blocked apps inside Invisible Locker's own monochrome Home launcher.",
            whyBn = "শুধুমাত্র মোড B-তে ইনভিজিবল লকারের নিজস্ব হোম লঞ্চার থেকে ব্লককৃত অ্যাপ লুকাতে প্রয়োজন।",
            stepsEn = "Tap Choose Home App and select Invisible Locker Home, or keep your existing launcher for Mode A.",
            stepsBn = "ডিফল্ট হোম হিসেবে Invisible Locker নির্বাচন করুন, অথবা মোড A-তে আগের লঞ্চার রাখুন।",
            actionLabelEn = "Choose Home App",
            actionLabelBn = "হোম অ্যাপ নির্বাচন করুন",
            onOpenSettings = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val rm = context.getSystemService(RoleManager::class.java)
                    if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                        activityResultRefresh.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                        return@PermissionGuideItem
                    }
                }
                runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            },
        ),
        PermissionGuideItem(
            id = "package_visibility",
            icon = Icons.Outlined.Apps,
            titleEn = "7. Package Visibility Queries",
            titleBn = "৭. প্যাকেজ দৃশ্যমানতা (Package Visibility)",
            statusOk = capabilities.packageVisibilityConfigured,
            statusTextEn = "Configured",
            statusTextBn = "কনফিগার্ড",
            whyEn = "Uses narrow MAIN/LAUNCHER, HOME, and DIAL intent queries to list apps and keep Default Caller exempt.",
            whyBn = "অ্যাপ তালিকাভুক্ত করতে ও ডিফল্ট ডায়ালার/কলিং অ্যাপ সুরক্ষিত রাখতে সীমিত কোয়েরি ব্যবহার করে।",
            stepsEn = "Configured automatically — no manual permission required.",
            stepsBn = "স্বয়ংক্রিয়ভাবে সেট করা আছে — কোনো অতিরিক্ত অনুমতি প্রয়োজন নেই।",
            actionLabelEn = null,
            actionLabelBn = null,
            onOpenSettings = null,
        ),
    )

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.permissionCenter) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("permission_center_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.primaryText,
                    navigationIconContentColor = palette.primaryText,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    MonochromeCard(elevated = true) {
                        Text(
                            text = if (isBn) {
                                "অ্যাক্সেসিবিলিটি + ডিভাইস অ্যাডমিন সুরক্ষা"
                            } else {
                                "Accessibility + Device Admin Guard"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "ডিভাইস অ্যাডমিন অ্যাপ সহজে ডিলিট হওয়া আটকায় এবং অ্যাক্সেসিবিলিটি সার্ভিস সক্রিয় টাইমারে অ্যাপ ও সেটিংস লক করে (ওয়াই-ফাই, ব্লুটুথ, ডাটা ও কল খোলা রেখে)।"
                            } else {
                                "Device Admin protects against casual uninstallation, while Accessibility Service locks chosen apps and Settings during active timers (keeping Wi-Fi, Bluetooth, Data, and Calls accessible)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromePrimaryButton(
                            text = if (isBn) "সব অনুমতি পুনরায় যাচাই করুন" else "Verify All Permissions Now",
                            onClick = onRefresh,
                            icon = Icons.Outlined.Refresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("permission_center_verify_button"),
                        )
                    }
                }

                items(items, key = { it.id }) { item ->
                    val record = statusTimestamps[item.id]
                    val highlight = !item.statusOk && (item.id == "accessibility_service" || item.id == "device_admin")
                    MonochromeCard(
                        elevated = highlight,
                        modifier = Modifier.testTag("permission_card_${item.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = palette.primaryText,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isBn) item.titleBn else item.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryText,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusChip(
                                label = if (isBn) item.statusTextBn else item.statusTextEn,
                                icon = if (item.statusOk) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                inverted = item.statusOk,
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isBn) item.whyBn else item.whyEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) "করণীয়: ${item.stepsBn}" else "Setup: ${item.stepsEn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primaryText,
                        )

                        record?.let { rec ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Verified: ${TimerCalculator.formatShortDateTime(rec.lastVerifiedAt)} (${rec.currentStatus})",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText,
                            )
                        }

                        val actionLabel = if (isBn) item.actionLabelBn else item.actionLabelEn
                        if (actionLabel != null && item.onOpenSettings != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MonochromeOutlinedButton(
                                text = actionLabel,
                                onClick = item.onOpenSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("permission_action_${item.id}"),
                            )
                        }
                    }
                }
            }
        }
    }
}
