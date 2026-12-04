package com.example.feature.settings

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.CapabilityItemStatus
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapabilityStatusScreen(
    capabilities: CapabilityReport,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Capability Status") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("capability_back_button"),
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
                    CapabilityRowCard(
                        title = "In-App Vault Hiding (Mode A)",
                        detail = "Hides selected apps inside Invisible Locker's own shelf during active sessions.",
                        status = capabilities.statusForMode(EnforcementMode.LAUNCHER_VAULT),
                    )
                }
                item {
                    CapabilityRowCard(
                        title = "Device Owner Authority",
                        detail = "Required for OS-level package suspension. Ordinary installs cannot grant this privilege.",
                        status = if (capabilities.deviceOwnerAvailable) {
                            CapabilityItemStatus.VERIFIED
                        } else {
                            CapabilityItemStatus.NOT_CONFIGURED
                        },
                    )
                }
                item {
                    CapabilityRowCard(
                        title = "Package Suspension (Mode B)",
                        detail = "DevicePolicyManager.setPackagesSuspended() with verification.",
                        status = capabilities.statusForMode(EnforcementMode.DEVICE_OWNER_SUSPEND),
                    )
                }
                item {
                    CapabilityRowCard(
                        title = "Application Hiding (Mode B+)",
                        detail = "DevicePolicyManager.setApplicationHidden() where supported.",
                        status = capabilities.statusForMode(EnforcementMode.DEVICE_OWNER_HIDE),
                    )
                }
                item {
                    CapabilityRowCard(
                        title = "Exact Alarm Scheduling",
                        detail = "Wakes recovery promptly at deadline; falls back to WorkManager if unavailable.",
                        status = if (capabilities.exactAlarmAccessAvailable) {
                            CapabilityItemStatus.AVAILABLE
                        } else {
                            CapabilityItemStatus.PERMISSION_REQUIRED
                        },
                    )
                }
                item {
                    CapabilityRowCard(
                        title = "Boot & Reboot Recovery",
                        detail = "Reconciles persisted deadlines after device restart or time updates.",
                        status = if (capabilities.bootRecoveryAvailable) {
                            CapabilityItemStatus.AVAILABLE
                        } else {
                            CapabilityItemStatus.UNSUPPORTED
                        },
                    )
                }
                item {
                    CapabilityRowCard(
                        title = "Notifications",
                        detail = "Alerts when restoration completes or requires attention.",
                        status = if (capabilities.notificationsGranted) {
                            CapabilityItemStatus.AVAILABLE
                        } else {
                            CapabilityItemStatus.PERMISSION_REQUIRED
                        },
                    )
                }

                if (capabilities.unsupportedReasons.isNotEmpty()) {
                    item {
                        MonochromeCard(elevated = true) {
                            Text(
                                text = "Disclosed Limitations",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            capabilities.unsupportedReasons.forEach { reason ->
                                Text(
                                    text = "• $reason",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    modifier = Modifier.padding(vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                item {
                    MonochromeOutlinedButton(
                        text = "Re-check Device Capabilities",
                        onClick = onRefresh,
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refresh_capabilities_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun CapabilityRowCard(
    title: String,
    detail: String,
    status: CapabilityItemStatus,
) {
    val palette = LocalMonochromePalette.current
    val positive = status == CapabilityItemStatus.AVAILABLE || status == CapabilityItemStatus.VERIFIED
    MonochromeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                Spacer(modifier = Modifier.height(4.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
            }
            StatusChip(
                label = status.label,
                icon = if (positive) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                inverted = positive,
            )
        }
    }
}
