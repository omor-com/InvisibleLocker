package com.example.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.feature.LockerMainUiState
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.AppPackageIcon
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeDivider
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.components.VaultNameDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette

@Composable
fun HomeScreen(
    state: LockerMainUiState,
    onCreateVault: (String) -> Unit,
    onViewVaults: () -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onOpenActiveSession: (String) -> Unit,
    onRetryRestoration: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val isBn = state.preferences.language == AppLanguage.BENGALI
    var showCreateDialog by remember { mutableStateOf(false) }

    val capability = state.capabilityReport
    val statusLabel: String
    val statusTone: ChipTone
    val statusIcon = when {
        state.needsAttentionSession != null -> {
            statusLabel = strings.statusRecoveryNeeded
            statusTone = ChipTone.DANGER
            Icons.Outlined.WarningAmber
        }
        state.primaryActiveSession != null -> {
            statusLabel = strings.statusActiveSession
            statusTone = ChipTone.PRIMARY
            Icons.Outlined.Lock
        }
        capability != null && !capability.isReadyForAppBlocking -> {
            statusLabel = strings.statusPermissionNeeded
            statusTone = ChipTone.WARNING
            Icons.Outlined.AccessibilityNew
        }
        else -> {
            statusLabel = strings.statusReady
            statusTone = ChipTone.SUCCESS
            Icons.Outlined.CheckCircle
        }
    }

    val isFocusRunning = state.isFocusSessionRunning
    val allowedSet = state.allowedPackageNamesInActiveSession
    val visibleShelfApps = remember(state.installedApps, isFocusRunning, allowedSet) {
        if (isFocusRunning) {
            state.installedApps.filter { it.packageName in allowedSet }
        } else {
            state.installedApps
        }
    }
    val lockedCountInShelf = if (isFocusRunning) {
        (state.installedApps.size - visibleShelfApps.size).coerceAtLeast(0)
    } else {
        0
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppBrandLogo(size = 46.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.primaryText,
                            )
                            Text(
                                text = "V3.1 • ${state.preferences.launcherMode.shortLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryAccent,
                            )
                        }
                    }
                    StatusChip(
                        label = statusLabel,
                        icon = statusIcon,
                        inverted = true,
                        tone = statusTone,
                    )
                }
            }

            // Integrity / Permission Gate Warnings
            if (state.integrityWarnings.isNotEmpty()) {
                item {
                    val topWarning = state.integrityWarnings.first()
                    MonochromeCard(
                        elevated = true,
                        accentColor = palette.warningAccent,
                        onClick = onOpenPermissionCenter,
                        modifier = Modifier.testTag("home_settings_guard_card"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = palette.warningAccent,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) topWarning.titleBn else topWarning.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) topWarning.detailBn else topWarning.detailEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${strings.permissionCenter} →",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.warningAccent,
                        )
                    }
                }
            }

            // Metrics strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MonochromeCard(
                        modifier = Modifier.weight(1f),
                        accentColor = palette.primaryAccent,
                    ) {
                        Text(
                            text = strings.vaultsMetricLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.vaults.size}",
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = palette.primaryAccent,
                        )
                    }
                    MonochromeCard(
                        modifier = Modifier.weight(1f),
                        accentColor = palette.successAccent,
                    ) {
                        Text(
                            text = strings.protectedMetricLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${state.protectedAppCount}",
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = palette.successAccent,
                        )
                    }
                }
            }

            // Recovery attention card
            state.needsAttentionSession?.let { brokenSession ->
                item {
                    MonochromeCard(
                        elevated = true,
                        accentColor = palette.dangerAccent,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = palette.dangerAccent,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.statusRecoveryNeeded,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = brokenSession.errorSummary ?: "${brokenSession.vaultNameSnapshot} requires restoration verification.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromePrimaryButton(
                            text = "Verify & Restore",
                            onClick = { onRetryRestoration(brokenSession.id) },
                            icon = Icons.Outlined.Refresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_retry_restoration_button"),
                        )
                    }
                }
            }

            // Active countdown card
            state.primaryActiveSession?.let { active ->
                val isScheduledFuture = active.scheduledStartEpochMillis != null &&
                    state.nowEpochMillis < active.scheduledStartEpochMillis
                val targetTime = if (isScheduledFuture) active.scheduledStartEpochMillis!! else active.deadlineEpochMillis
                val remaining = TimerCalculator.remainingMillis(targetTime, state.nowEpochMillis)
                item {
                    MonochromeCard(
                        elevated = true,
                        accentColor = palette.primaryAccent,
                        onClick = { onOpenActiveSession(active.id) },
                        modifier = Modifier.testTag("home_active_session_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = active.vaultNameSnapshot,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            StatusChip(
                                label = if (isScheduledFuture) "Scheduled" else active.enforcementMode.shortLabel,
                                icon = Icons.Outlined.Lock,
                                inverted = true,
                                tone = ChipTone.PRIMARY,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = TimerCalculator.formatCountdown(remaining),
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.primaryAccent,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isScheduledFuture) {
                                "Starts ${TimerCalculator.formatDateTime(targetTime)} • ${active.appCount} allowed app(s)"
                            } else {
                                "Ends ${TimerCalculator.formatDateTime(active.deadlineEpochMillis)} • ${active.appCount} allowed app(s)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }
            }

            // Quick Start CTAs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MonochromePrimaryButton(
                        text = strings.createVault,
                        onClick = { showCreateDialog = true },
                        icon = Icons.Outlined.Add,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_create_vault_button"),
                    )
                    MonochromeOutlinedButton(
                        text = strings.viewVaults,
                        onClick = onViewVaults,
                        icon = Icons.Outlined.Folder,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_view_vaults_button"),
                    )
                }
            }

            // Permission status summary row
            item {
                val ready = capability?.isReadyForAppBlocking == true
                MonochromeCard(
                    accentColor = if (ready) palette.successAccent else palette.warningAccent,
                    onClick = onOpenPermissionCenter,
                    modifier = Modifier.testTag("home_permission_status_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = if (ready) palette.successAccent else palette.warningAccent,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = strings.permissionCenter,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryText,
                                )
                                Text(
                                    text = "Guard: ${if (capability?.accessibilityServiceEnabled == true) "ON" else "OFF"} • Admin: ${if (capability?.deviceAdminEnabled == true) "ON" else "OFF"} • Battery: ${if (capability?.backgroundUnrestricted == true) "OK" else "FIX"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                )
                            }
                        }
                        StatusChip(
                            label = if (ready) "All Ready" else "Setup",
                            icon = Icons.Outlined.AccessibilityNew,
                            inverted = ready,
                            tone = if (ready) ChipTone.SUCCESS else ChipTone.WARNING,
                        )
                    }
                }
            }

            // Recent session summary
            val lastCompleted = state.sessions.firstOrNull { it.status == SessionStatus.COMPLETED }
            if (lastCompleted != null) {
                item {
                    MonochromeCard {
                        Text(
                            text = "RECENT FOCUS SESSION",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = lastCompleted.vaultNameSnapshot,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = "${lastCompleted.appCount} allowed app(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.successAccent,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Completed ${TimerCalculator.formatShortDateTime(lastCompleted.completedAtEpochMillis ?: lastCompleted.updatedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }
            }

            // App Shelf (shows ONLY allowed apps when focus timer is active)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isFocusRunning) "Allowed Apps Now" else "App Shelf",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primaryText,
                        )
                        Text(
                            text = if (isFocusRunning) {
                                "Allowlist active — $lockedCountInShelf unselected app(s) locked until deadline."
                            } else {
                                "Launchable apps installed on this device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                    if (isFocusRunning) {
                        StatusChip(
                            label = "${visibleShelfApps.size} open",
                            icon = Icons.Outlined.CheckCircle,
                            inverted = true,
                            tone = ChipTone.SUCCESS,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                MonochromeDivider()
            }

            items(visibleShelfApps, key = { it.packageName }) { app ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLaunchApp(app.packageName) }
                        .testTag("shelf_app_${app.packageName}"),
                    shape = MaterialTheme.shapes.small,
                    color = palette.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isFocusRunning) palette.successAccent.copy(alpha = 0.45f) else palette.divider,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppPackageIcon(
                            packageName = app.packageName,
                            appLabel = app.label,
                            size = 38.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (app.assignedVaultNames.isNotEmpty()) {
                                Text(
                                    text = "Allowed in: ${app.assignedVaultNames.joinToString()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Open ${app.label}",
                            tint = if (isFocusRunning) palette.successAccent else palette.secondaryText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        VaultNameDialog(
            title = strings.createVault,
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                onCreateVault(name)
            },
        )
    }
}
