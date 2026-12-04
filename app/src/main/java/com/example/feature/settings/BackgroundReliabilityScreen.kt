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
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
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
                    MonochromeCard(elevated = true) {
                        Text(
                            text = if (isBn) {
                                "অ্যান্ড্রয়েড ব্যাকগ্রাউন্ড সীমাবদ্ধতা ও নির্ভরযোগ্যতা"
                            } else {
                                "Keep Focus Blocking Reliable"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "অনেক অ্যান্ড্রয়েড ডিভাইস ব্যাটারি বাঁচাতে ব্যাকগ্রাউন্ড সার্ভিস বন্ধ করে দেয়। তবে টাইমারের ডেডলাইন রুম ডাটাবেসে সংরক্ষিত থাকায় অ্যাপ বা ফোন রিবুট হলেও টাইমার হারায় না।"
                            } else {
                                "Android OEMs aggressively hibernate background processes to save battery. Session deadlines remain persisted in Room across app kills and reboots, while these steps keep Accessibility detection responsive."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }

                // Battery optimization check
                item {
                    MonochromeCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.BatteryAlert, contentDescription = null, tint = palette.primaryText)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "ব্যাটারি অপ্টিমাইজেশন" else "Battery Optimization",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primaryText,
                                    )
                                    Text(
                                        text = if (isBn) "অ্যাপ ইনফো -> ব্যাটারি -> Unrestricted নির্বাচন করুন" else "Set Invisible Locker to Unrestricted / Don't optimize",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText,
                                    )
                                }
                            }
                            StatusChip(
                                label = if (capabilities.batteryOptimizationIgnored) "Unrestricted" else "Optimized",
                                icon = Icons.Outlined.CheckCircle,
                                inverted = capabilities.batteryOptimizationIgnored,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "ব্যাটারি অপ্টিমাইজেশন সেটিংস" else "Open Battery Optimization List",
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            },
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reliability_battery_button"),
                        )
                    }
                }

                // Background Activity & App Info
                item {
                    MonochromeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = palette.primaryText)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "OEM ব্যাকগ্রাউন্ড গাইড (Samsung / Xiaomi / Oppo / Vivo / OnePlus)" else "OEM Battery & Auto-Start Checklist",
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
                        Spacer(modifier = Modifier.height(10.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "অ্যাপ ইনফো খুলুন" else "Open Invisible Locker App Info",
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
                    }
                }

                // Accessibility & Notifications shortcuts
                item {
                    MonochromeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AccessibilityNew, contentDescription = null, tint = palette.primaryText)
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
                    }
                }

                // Honest disclaimer
                item {
                    MonochromeCard {
                        Text(
                            text = if (isBn) "সৎ সীমাবদ্ধতা" else "Honest Android Disclaimer",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "কোনো সাধারণ অ্যান্ড্রয়েড অ্যাপ নির্মাতার ব্যাটারি-সেভিং বা Force Stop সিদ্ধান্তের বিরুদ্ধে ১০০% গ্যারান্টি দিতে পারে না। তবে পুনরুদ্ধার ওয়ার্কার ও বুট রিসিভার সময়মতো সেশন যাচাই করে।"
                            } else {
                                "No ordinary Android app can guarantee immunity if the user force-stops the app or if an OEM OS kills Accessibility services. However, persisted deadlines ensure your apps are always restored accurately on launch, alarm, or reboot."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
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
