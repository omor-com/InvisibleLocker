package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundReliabilityScreen(
    capabilities: CapabilityReport,
    language: AppLanguage,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBn = language == AppLanguage.BENGALI
    val batteryFullyUnrestricted = capabilities.batteryOptimizationIgnored && capabilities.backgroundUnrestricted

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.backgroundReliability) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("background_reliability_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
                    MonochromeCard(elevated = true, accentColor = palette.primaryAccent) {
                        Text(
                            text = if (isBn) {
                                "V3 কিপ-অ্যালাইভ ও অ্যাক্সেসিবিলিটি সুরক্ষা"
                            } else {
                                "V3 Keep-Alive & Accessibility Stability"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "সেশন চলাকালীন Invisible Locker এখন একটি Play-সম্মত Keep-Alive ফোরগ্রাউন্ড সার্ভিস চালায় এবং একই সাথে PowerManager ও Background Restriction উভয়ই যাচাই করে—ফলে অ্যাক্সেসিবিলিটি সার্ভিস সহজে বন্ধ হয় না।"
                            } else {
                                "During active sessions, Invisible Locker runs a dedicated Keep-Alive foreground service and verifies BOTH battery optimization and background restriction flags so Android won't silently freeze AccessibilityService."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }

                // Direct App Info -> Battery -> Unrestricted
                item {
                    MonochromeCard(
                        elevated = !batteryFullyUnrestricted,
                        accentColor = if (batteryFullyUnrestricted) palette.successAccent else palette.warningAccent,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Outlined.BatteryAlert,
                                    contentDescription = null,
                                    tint = if (batteryFullyUnrestricted) palette.successAccent else palette.warningAccent,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "ব্যাটারি ও ব্যাকগ্রাউন্ড ব্যবহার" else "Battery & Background Usage",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primaryText,
                                    )
                                    Text(
                                        text = if (isBn) {
                                            "App Info -> Battery -> Unrestricted এবং Allow background usage চালু করুন"
                                        } else {
                                            "Tap below -> Battery -> Select 'Unrestricted' & Allow background usage"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText,
                                    )
                                }
                            }
                            StatusChip(
                                label = if (batteryFullyUnrestricted) "Unrestricted" else "Restricted",
                                icon = Icons.Outlined.CheckCircle,
                                inverted = true,
                                tone = if (batteryFullyUnrestricted) ChipTone.SUCCESS else ChipTone.WARNING,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromePrimaryButton(
                            text = if (isBn) "অ্যাপ ব্যাটারি সেটিংস খুলুন (App Info)" else "Open App Info -> Battery Settings",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        },
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reliability_app_info_button"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "ব্যাটারি অপ্টিমাইজেশন তালিকা খুলুন" else "Open System Battery Optimization List",
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reliability_battery_button"),
                        )
                    }
                }

                // OEM Checklist
                item {
                    MonochromeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "OEM ব্যাকগ্রাউন্ড গাইড (Samsung / Xiaomi / Oppo / Vivo)" else "OEM Battery & Auto-Start Checklist",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isBn) {
                                "• Samsung: Device care -> Battery -> Background usage limits -> Never auto sleeping apps-এ Invisible Locker যোগ করুন।\n" +
                                    "• Xiaomi / MIUI / HyperOS: App info -> Autostart চালু করুন এবং Battery saver -> No restrictions নির্বাচন করুন।\n" +
                                    "• Oppo / Realme / OnePlus: App info -> Battery usage -> Allow background activity ও Allow auto launch চালু করুন।\n" +
                                    "• Vivo / iQOO: Background power consumption -> High background power usage অনুমোদন করুন।"
                            } else {
                                "• Samsung: Device Care -> Battery -> Background usage limits -> Add Invisible Locker to Never sleeping apps.\n" +
                                    "• Xiaomi / HyperOS: App Info -> Enable Autostart & set Battery Saver to No restrictions.\n" +
                                    "• Oppo / Realme / OnePlus: App Info -> Battery usage -> Allow background activity & Auto-launch.\n" +
                                    "• Vivo / iQOO: App Info -> Battery -> High background power usage."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }

                // Accessibility & Notifications shortcuts
                item {
                    MonochromeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AccessibilityNew, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "অ্যাক্সেসিবিলিটি এবং নোটিফিকেশন শর্টকাট" else "Service & Alert Shortcuts",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "অ্যাক্সেসিবিলিটি সেটিংস" else "Accessibility Settings",
                            icon = Icons.Outlined.AccessibilityNew,
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "নোটিফিকেশন সেটিংস" else "Notification Settings",
                            icon = Icons.Outlined.Notifications,
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(modifier = Modifier.height(8.dp))
                            MonochromeOutlinedButton(
                                text = if (isBn) "অ্যালার্ম ও রিমাইন্ডার সেটিংস" else "Exact Alarm Settings",
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "অবস্থা রিফ্রেশ করুন" else "Refresh Status",
                            icon = Icons.Outlined.Refresh,
                            onClick = onRefresh,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
