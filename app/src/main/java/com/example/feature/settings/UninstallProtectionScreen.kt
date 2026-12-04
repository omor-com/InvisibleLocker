package com.example.feature.settings

import android.app.admin.DevicePolicyManager
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.core.model.IntegrityWarning
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.LockSession
import com.example.platform.devicepolicy.LockerDeviceAdminReceiver
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UninstallProtectionScreen(
    activeSessions: List<LockSession>,
    integrityWarnings: List<IntegrityWarning>,
    capabilities: CapabilityReport,
    nowEpochMillis: Long,
    blockSettingsDuringSession: Boolean,
    language: AppLanguage,
    onToggleBlockSettings: (Boolean) -> Unit,
    onRetryRestoration: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isBn = language == AppLanguage.BENGALI

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        onRefresh()
    }

    val hasRunningStrictSession = activeSessions.any {
        it.status == SessionStatus.ACTIVE_LOCK && nowEpochMillis < it.deadlineEpochMillis
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.uninstallProtection) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("uninstall_protection_back_button"),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = palette.primaryText)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "কঠোর সেশন, ডিভাইস অ্যাডমিন ও সেটিংস লক" else "Strict Timer, Device Admin & Settings Lock",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isBn) {
                                "• কঠোর টাইমার: সেশন শুরু হয়ে গেলে নির্ধারিত সময় শেষ হওয়ার আগে কোনোভাবেই টাইমার বাতিল বা বন্ধ করা যাবে না।\n" +
                                    "• ডিভাইস অ্যাডমিন সুরক্ষা: সক্রিয় থাকলে কেউ সরাসরি ইনভিজিবল লকার আনইনস্টল করতে পারবে না।\n" +
                                    "• সেটিংস ও আনইনস্টলার লক: সেশন চলাকালীন সেটিংস ও অ্যাপ ডিলিট স্ক্রিন ব্লক থাকবে, তবে ওয়াই-ফাই, ব্লুটুথ, মোবাইল ডাটা, কলার অ্যাপ ও জরুরি কল সবসময় খোলা থাকবে।"
                            } else {
                                "• Strict Unbreakable Timer: Once a session starts, the timer cannot be cancelled or ended early before the deadline.\n" +
                                    "• Device Admin Guard: Prevents casual or accidental uninstallation of Invisible Locker.\n" +
                                    "• Mid-Session Settings Lock: Locks Android Settings and App Uninstaller during active sessions while keeping Wi-Fi, Bluetooth, Mobile Data, Default Caller/Phone, Emergency Calls, and Keyboards accessible by default."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }

                // Device Admin card
                item {
                    MonochromeCard(elevated = !capabilities.deviceAdminEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = palette.primaryText)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "ডিভাইস অ্যাডমিন আনইনস্টল সুরক্ষা" else "Device Admin Uninstall Protection",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primaryText,
                                    )
                                    Text(
                                        text = if (capabilities.deviceAdminEnabled) {
                                            if (isBn) "সক্রিয় আছে — অ্যাপ সরাসরি ডিলিট করা যাবে না।" else "Active — Invisible Locker cannot be uninstalled directly."
                                        } else {
                                            if (isBn) "বন্ধ আছে — অ্যাপ ডিলিট প্রতিরোধ করতে চালু করুন।" else "Inactive — Activate to prevent deleting Invisible Locker."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusChip(
                                label = if (capabilities.deviceAdminEnabled) "ACTIVE" else "OFF",
                                icon = Icons.Outlined.AdminPanelSettings,
                                inverted = capabilities.deviceAdminEnabled,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (!capabilities.deviceAdminEnabled) {
                            MonochromePrimaryButton(
                                text = if (isBn) "ডিভাইস অ্যাডমিন সক্রিয় করুন" else "Activate Device Admin",
                                onClick = {
                                    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                        putExtra(
                                            DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                            LockerDeviceAdminReceiver.componentName(context),
                                        )
                                        putExtra(
                                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                            context.getString(R.string.device_admin_description),
                                        )
                                    }
                                    runCatching { deviceAdminLauncher.launch(intent) }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("activate_device_admin_button"),
                            )
                        } else {
                            MonochromeOutlinedButton(
                                text = if (isBn) "স্ট্যাটাস রিফ্রেশ করুন" else "Refresh Admin Status",
                                onClick = onRefresh,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Mid-session Settings Lock toggle
                item {
                    MonochromeCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "সেশন চলাকালীন সেটিংস ও আনইনস্টলার লক" else "Lock Settings & Uninstaller in Session",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryText,
                                )
                                Text(
                                    text = if (hasRunningStrictSession && blockSettingsDuringSession) {
                                        if (isBn) "সক্রিয় টাইমার চলাকালীন এটি বন্ধ করা যাবে না।" else "Locked ON while an active timer is running."
                                    } else if (isBn) {
                                        "ওয়াই-ফাই, ব্লুটুথ, ডাটা ও কলার অ্যাপ সবসময় অনুমোদিত থাকবে।"
                                    } else {
                                        "Wi-Fi, Bluetooth, Mobile Data, and Default Caller remain allowed."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = blockSettingsDuringSession,
                                onCheckedChange = { wantEnabled ->
                                    if (!hasRunningStrictSession || wantEnabled) {
                                        onToggleBlockSettings(wantEnabled)
                                    }
                                },
                                enabled = !hasRunningStrictSession || !blockSettingsDuringSession,
                                modifier = Modifier.testTag("protection_block_settings_switch"),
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

                if (integrityWarnings.isNotEmpty()) {
                    item {
                        MonochromeCard(elevated = true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = palette.primaryText)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isBn) "সক্রিয় সতর্কবার্তা" else "Detected Integrity Warnings",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryText,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            integrityWarnings.forEach { w ->
                                Text(
                                    text = "• ${if (isBn) w.titleBn else w.titleEn}: ${if (isBn) w.detailBn else w.detailEn}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    modifier = Modifier.padding(vertical = 3.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            MonochromeOutlinedButton(
                                text = strings.permissionCenter,
                                onClick = onOpenPermissionCenter,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (activeSessions.isNotEmpty()) {
                    item {
                        MonochromeCard {
                            Text(
                                text = if (isBn) "চলমান ও পুনরুদ্ধারযোগ্য সেশন" else "Active & Pending Sessions",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            activeSessions.forEach { session ->
                                val isStillLocked = session.status == SessionStatus.ACTIVE_LOCK &&
                                    nowEpochMillis < session.deadlineEpochMillis
                                val remaining = TimerCalculator.remainingMillis(
                                    deadlineMillis = session.deadlineEpochMillis,
                                    nowMillis = nowEpochMillis,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                if (isStillLocked) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = palette.primaryText)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${session.vaultNameSnapshot} • ${TimerCalculator.formatCountdown(remaining)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.primaryText,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = strings.strictTimerNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText,
                                    )
                                } else {
                                    MonochromePrimaryButton(
                                        text = "${strings.retryPostDeadlineRecovery}: ${session.vaultNameSnapshot}",
                                        icon = Icons.Outlined.Refresh,
                                        onClick = { onRetryRestoration(session.id) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("protection_retry_restore_${session.id}"),
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    MonochromeCard {
                        Text(
                            text = if (isBn) "সেশন শেষ হওয়ার পর আনইনস্টলের নিয়ম" else "How to Uninstall After Timer Ends",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "১. সকল চলমান টাইমার স্বাভাবিকভাবে শেষ হওয়া পর্যন্ত অপেক্ষা করুন।\n" +
                                    "২. সেশন শেষ হলে ডিভাইস অ্যাডমিন (Device Admin) নিষ্ক্রিয় করুন।\n" +
                                    "৩. প্রয়োজনে অ্যাক্সেসিবিলিটি সার্ভিস ও হোম লঞ্চার স্বাভাবিক করুন।\n" +
                                    "৪. এরপর সেটিংস থেকে অ্যাপটি আনইনস্টল করতে পারবেন।"
                            } else {
                                "1. Wait until every active timer countdown completes.\n" +
                                    "2. Deactivate Invisible Locker in Security -> Device Admin apps.\n" +
                                    "3. Turn off Accessibility App Guard and restore your original Home launcher if used.\n" +
                                    "4. Uninstall normally from Android Settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        if (!hasRunningStrictSession) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MonochromeOutlinedButton(
                                text = if (isBn) "ডিভাইস অ্যাডমিন / সিকিউরিটি সেটিংস" else "Device Admin & Security Settings",
                                onClick = {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
