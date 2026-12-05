package com.example.feature.onboarding

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.platform.devicepolicy.LockerDeviceAdminReceiver
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.ChipTone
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var step by remember { mutableIntStateOf(0) }
    var selectedLanguage by remember(initialLanguage) { mutableStateOf(initialLanguage) }
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var acknowledgedTerms by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

    val canAdvanceFromStep = when (step) {
        2 -> acknowledgedTerms
        else -> true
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
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SETUP ${step + 1} / 4 • V3.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryAccent,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { idx ->
                            val pillWidth by animateDpAsState(
                                targetValue = if (idx == step) 30.dp else 10.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "step_width_$idx",
                            )
                            val pillColor by animateColorAsState(
                                targetValue = if (idx <= step) palette.primaryAccent else palette.divider,
                                animationSpec = tween(240),
                                label = "step_color_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = pillWidth, height = 5.dp)
                                    .background(
                                        color = pillColor,
                                        shape = RoundedCornerShape(3.dp),
                                    ),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        (slideInHorizontally(tween(260)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(220)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180)))
                    },
                    label = "onboarding_step_anim",
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) { currentStep ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        when (currentStep) {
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
                            2 -> OnboardingTermsAndPrivacyStep(
                                selectedLanguage = selectedLanguage,
                                acknowledged = acknowledgedTerms,
                                onAcknowledgeChange = { acknowledgedTerms = it },
                            )
                            else -> OnboardingPermissionsStep(
                                selectedLanguage = selectedLanguage,
                                selectedMode = selectedMode,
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
                                onOpenBatteryAppInfo = {
                                    val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { activityResultLauncher.launch(appInfo) }
                                },
                                onOpenExactAlarmSettings = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                },
                                            )
                                        }
                                    }
                                },
                                onChooseHomeLauncher = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                        val rm = context.getSystemService(RoleManager::class.java)
                                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                                            activityResultLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                                            return@OnboardingPermissionsStep
                                        }
                                    }
                                    runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                                },
                            )
                        }
                    }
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
                        enabled = canAdvanceFromStep,
                        onClick = { step += 1 },
                        icon = Icons.AutoMirrored.Outlined.ArrowForward,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_next_button"),
                    )
                } else {
                    MonochromePrimaryButton(
                        text = if (selectedLanguage == AppLanguage.BENGALI) "অ্যাপে প্রবেশ করুন" else "Enter Invisible Locker",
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
    Spacer(modifier = Modifier.height(18.dp))
    Text(
        text = "Invisible Locker V3",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "নতুন V3 অ্যালাউলিস্ট ফোকাস মোড: সেশন চলাকালীন শুধুমাত্র আপনার নির্বাচিত অ্যাপগুলোই খোলা থাকবে — বাকি সব অ্যাপ, সেটিংস ও আনইনস্টল স্বয়ংক্রিয়ভাবে লক থাকবে।"
        } else {
            "New V3 Allowlist Focus Mode: during a session, ONLY your chosen allowed apps stay open — all other apps, Settings, and app deletion stay locked."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = palette.secondaryText,
    )

    Spacer(modifier = Modifier.height(18.dp))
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
                color = if (selected) palette.primaryAccent else palette.surface,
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

    Spacer(modifier = Modifier.height(18.dp))

    MonochromeCard(accentColor = palette.primaryAccent) {
        Text(
            text = if (isBn) "V3-এর মূল পরিবর্তন" else "What Makes V3 Powerful",
            style = MaterialTheme.typography.titleMedium,
            color = palette.primaryText,
        )
        Spacer(modifier = Modifier.height(10.dp))
        BulletRow(if (isBn) "অ্যালাউলিস্ট মোড: শুধু দরকারি অ্যাপ বেছে নিন, বাকি সব অ্যাপ স্বয়ংক্রিয়ভাবে ব্লক হবে।" else "Allowlist Mode: Pick only the apps you need; everything else is automatically locked.")
        BulletRow(if (isBn) "টাইমার শুরু হলে সময় শেষ না হওয়া পর্যন্ত বন্ধ করা বা সেটিংসে ঢোকা যাবে না।" else "Active timers cannot be cancelled early, and Android Settings stays locked throughout.")
        BulletRow(if (isBn) "ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা, কীবোর্ড ও ডিফল্ট ফোন কল সবসময় খোলা থাকবে।" else "Wi-Fi, Bluetooth, Mobile Data, Keyboards, and Default Caller stay open automatically.")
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
        text = if (isBn) "সুরক্ষা ও লঞ্চার মোড" else "Choose Focus Experience",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "মোড A-তে বর্তমান হোম স্ক্রিন থাকবে, আর মোড B-তে ফোকাসের সময় ডেডিকেটেড হোম স্ক্রিনে শুধু অনুমোদিত অ্যাপ দেখাবে।"
        } else {
            "Keep your existing launcher (Mode A) or use Invisible Locker's Dedicated Focus Home screen showing ONLY allowed apps while locked (Mode B)."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(18.dp))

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
                color = if (isSelected) palette.primaryAccent else palette.divider,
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
                        tone = if (isSelected) ChipTone.PRIMARY else ChipTone.NEUTRAL,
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
private fun OnboardingTermsAndPrivacyStep(
    selectedLanguage: AppLanguage,
    acknowledged: Boolean,
    onAcknowledgeChange: (Boolean) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val isBn = selectedLanguage == AppLanguage.BENGALI

    Text(
        text = if (isBn) "শর্তাবলী ও গোপনীয়তা নীতি" else "Terms & Privacy Policy",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "শুরু করার আগে নিচের নিয়মাবলী এবং গোপনীয়তা নিশ্চয়তাগুলো মনোযোগ দিয়ে পড়ুন।"
        } else {
            "Please review the strict timer terms and offline privacy policy before granting permissions."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(14.dp))

    MonochromeCard(accentColor = palette.warningAccent) {
        Text(
            text = if (isBn) "১. শর্তাবলী ও ব্যবহারকারীর দায়বদ্ধতা" else "1. Strict Session Terms",
            style = MaterialTheme.typography.titleSmall,
            color = palette.primaryText,
        )
        Spacer(modifier = Modifier.height(6.dp))
        BulletRow(if (isBn) "অ্যালাউলিস্ট নিয়ম: সেশন চালু থাকলে কেবল নির্বাচিত অ্যাপ (+ কল, ওয়াই-ফাই, ব্লুটুথ, ডাটা) চলবে।" else "Allowlist Rule: Only apps selected in your profile (+ Calls, Wi-Fi, Bluetooth, Data) stay open during a session.")
        BulletRow(if (isBn) "কঠোর টাইমার: সময় শেষ হওয়ার আগে টাইমার বন্ধ বা বাতিল করা যাবে না।" else "Unbreakable Timer: Active timers cannot be cancelled early until the countdown completes.")
        BulletRow(if (isBn) "বাধ্যতামূলক সেটিংস লক ও ডিভাইস অ্যাডমিন: সেশন চলাকালীন সেটিংস ও আনইনস্টল সর্বদা লক থাকবে।" else "Mandatory Settings Lock & Device Admin: Settings and Package Installer stay locked during every timer.")
    }

    Spacer(modifier = Modifier.height(12.dp))

    MonochromeCard(accentColor = palette.secondaryAccent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = palette.secondaryAccent)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isBn) "২. প্রাইভেসি পলিসি (১০০% অফলাইন)" else "2. Privacy Policy (100% Offline)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primaryText,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        BulletRow(if (isBn) "কোনো লেখা, পাসওয়ার্ড, মেসেজ বা স্ক্রিন কনটেন্ট কখনোই পড়া বা সংগ্রহ করা হয় না।" else "Never reads typed text, passwords, notifications, or screen content (`canRetrieveWindowContent = false`).")
        BulletRow(if (isBn) "কোনো ব্যক্তিগত তথ্য ইন্টারনেটে বা সার্ভারে পাঠানো হয় না; সবকিছু ফোনেই সংরক্ষিত থাকে।" else "Zero analytics, zero tracking, zero ads; all profiles and timers remain local on-device.")
        BulletRow(if (isBn) "ডেভেলপার: Muhammed Omor (muhammedomor.dev@gmail.com)" else "Developer: Muhammed Omor (muhammedomor.dev@gmail.com)")
    }

    Spacer(modifier = Modifier.height(16.dp))

    Surface(
        onClick = { onAcknowledgeChange(!acknowledged) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("acknowledge_limitations_row"),
        shape = MaterialTheme.shapes.medium,
        color = palette.elevatedSurface,
        border = BorderStroke(1.5.dp, if (acknowledged) palette.successAccent else palette.divider),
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
                    checkedColor = palette.successAccent,
                    checkmarkColor = palette.onAccent,
                    uncheckedColor = palette.secondaryText,
                ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isBn) {
                    "আমি শর্তাবলী ও প্রাইভেসি পলিসি পড়েছি এবং কঠোর অ্যালাউলিস্ট টাইমার নিয়ম মেনে নিয়েছি।"
                } else {
                    "I have read the Terms & Privacy Policy and accept the strict Allowlist timer & Settings lock rules."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText,
            )
        }
    }
}

@Composable
private fun OnboardingPermissionsStep(
    selectedLanguage: AppLanguage,
    selectedMode: EnforcementMode,
    capabilities: CapabilityReport,
    onOpenAccessibilitySettings: () -> Unit,
    onActivateDeviceAdmin: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBatteryAppInfo: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onChooseHomeLauncher: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val isBn = selectedLanguage == AppLanguage.BENGALI

    Text(
        text = if (isBn) "প্রয়োজনীয় পারমিশন সেটআপ" else "Grant Required Permissions",
        style = MaterialTheme.typography.displaySmall,
        color = palette.primaryText,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (isBn) {
            "সেশন শুরু করার আগে এই পারমিশনগুলো চালু থাকতে হবে — এখনই চালু করতে পারেন অথবা যেকোনো সময় টাইমার সেটআপ গেট থেকে সম্পন্ন করতে পারবেন।"
        } else {
            "All required permissions are checked before any session can start. Grant them below now or from the Timer Setup gate."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = palette.secondaryText,
    )
    Spacer(modifier = Modifier.height(16.dp))

    OnboardingPermissionCard(
        title = if (isBn) "১. অ্যাক্সেসিবিলিটি সার্ভিস" else "1. Accessibility Service",
        body = if (isBn) "অনুমোদিত অ্যাপ ছাড়া বাকি সব অ্যাপ ও সেটিংস লক করে।" else "Enforces Allowlist blocking and mandatory Settings lock.",
        ok = capabilities.accessibilityServiceEnabled,
        buttonText = if (isBn) "অ্যাক্সেসিবিলিটি খুলুন" else "Open Accessibility Settings",
        buttonTag = "onboarding_accessibility_button",
        icon = Icons.Outlined.AccessibilityNew,
        onClick = onOpenAccessibilitySettings,
    )

    Spacer(modifier = Modifier.height(10.dp))

    OnboardingPermissionCard(
        title = if (isBn) "২. ডিভাইস অ্যাডমিন" else "2. Device Admin Protection",
        body = if (isBn) "সক্রিয় অবস্থায় অ্যাপ আনইনস্টল বা ডিলিট হওয়া আটকায়।" else "Protects Invisible Locker from casual uninstallation.",
        ok = capabilities.deviceAdminEnabled,
        buttonText = if (isBn) "ডিভাইস অ্যাডমিন চালু করুন" else "Activate Device Admin",
        buttonTag = "onboarding_device_admin_button",
        icon = Icons.Outlined.AdminPanelSettings,
        onClick = onActivateDeviceAdmin,
    )

    Spacer(modifier = Modifier.height(10.dp))

    val batteryOk = capabilities.batteryOptimizationIgnored && capabilities.backgroundUnrestricted
    OnboardingPermissionCard(
        title = if (isBn) "৩. ব্যাটারি আনরেস্ট্রিক্টেড (ঐচ্ছিক)" else "3. Battery Unrestricted (Optional)",
        body = if (isBn) "ঐচ্ছিক: অ্যাক্সেসিবিলিটি সুরক্ষার জন্য App Info -> Battery -> Unrestricted চালু করতে পারেন, অথবা এটি ছাড়াও সেশন শুরু করা যাবে।" else "Recommended only: App Info -> Battery -> Unrestricted helps prevent OS kills; sessions can still start without it.",
        ok = batteryOk,
        buttonText = if (isBn) "অ্যাপ ব্যাটারি সেটিংস খুলুন" else "Open App Battery Settings",
        buttonTag = "onboarding_battery_button",
        icon = Icons.Outlined.BatterySaver,
        onClick = onOpenBatteryAppInfo,
    )

    Spacer(modifier = Modifier.height(10.dp))

    OnboardingPermissionCard(
        title = if (isBn) "৪. নোটিফিকেশন" else "4. Notifications",
        body = if (isBn) "কিপ-অ্যালাইভ ফোকাস সার্ভিস ও টাইমার অ্যালার্টের জন্য আবশ্যক।" else "Required for Keep-Alive timer service & completion alerts.",
        ok = capabilities.notificationsGranted,
        buttonText = if (isBn) "নোটিফিকেশন অনুমতি দিন" else "Allow Notifications",
        buttonTag = "onboarding_allow_notifications_button",
        icon = Icons.Outlined.Notifications,
        onClick = onRequestNotifications,
    )

    if (selectedMode == EnforcementMode.LAUNCHER_AND_ACCESSIBILITY) {
        Spacer(modifier = Modifier.height(10.dp))
        OnboardingPermissionCard(
            title = if (isBn) "৫. ডিফল্ট হোম লঞ্চার (মোড B)" else "5. Default Focus Home Launcher (Mode B)",
            body = if (isBn) "মোড B-তে ফোকাস হোম স্ক্রিন চালানোর জন্য আবশ্যক।" else "Required for Mode B Dedicated Focus Home Screen.",
            ok = capabilities.customLauncherDefault,
            buttonText = if (isBn) "ডিফল্ট হোম নির্বাচন করুন" else "Set Default Home Launcher",
            buttonTag = "onboarding_home_launcher_button",
            icon = Icons.Outlined.Home,
            onClick = onChooseHomeLauncher,
        )
    }

    if (!capabilities.exactAlarmAccessAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Spacer(modifier = Modifier.height(10.dp))
        OnboardingPermissionCard(
            title = if (isBn) "সঠিক সময় অ্যালার্ম (ঐচ্ছিক)" else "Exact Alarms (Recommended)",
            body = if (isBn) "ডোজ মোডেও নির্ভুল সমাপ্তির জন্য অনুমোদন দিন।" else "Improves deadline precision during Android Doze.",
            ok = capabilities.exactAlarmAccessAvailable,
            buttonText = if (isBn) "অ্যালার্ম অ্যাক্সেস খুলুন" else "Review Alarm Access",
            buttonTag = "onboarding_exact_alarm_button",
            icon = Icons.Outlined.Shield,
            onClick = onOpenExactAlarmSettings,
        )
    }
}

@Composable
private fun OnboardingPermissionCard(
    title: String,
    body: String,
    ok: Boolean,
    buttonText: String,
    buttonTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    MonochromeCard(
        elevated = !ok,
        accentColor = if (ok) palette.successAccent else palette.warningAccent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (ok) palette.successAccent else palette.warningAccent,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusChip(
                label = if (ok) "Ready" else "Required",
                icon = icon,
                inverted = ok,
                tone = if (ok) ChipTone.SUCCESS else ChipTone.WARNING,
            )
        }
        if (!ok) {
            Spacer(modifier = Modifier.height(10.dp))
            MonochromeOutlinedButton(
                text = buttonText,
                onClick = onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(buttonTag),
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
            color = palette.primaryAccent,
            modifier = Modifier.padding(end = 10.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText,
        )
    }
}
