package com.example.feature.vaults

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.domain.model.VaultSummary
import com.example.ui.components.AppPackageIcon
import com.example.ui.components.ChipTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultDetailScreen(
    vault: VaultSummary?,
    capabilities: CapabilityReport,
    preferredMode: EnforcementMode,
    onBack: () -> Unit,
    onAddApps: () -> Unit,
    onRemoveApp: (String) -> Unit,
    onStartTimer: () -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onOpenLockedSession: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = vault?.name ?: "Focus Profile",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("vault_detail_back_button"),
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
            if (vault == null) {
                Text(
                    text = "Profile not found.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.secondaryText,
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!capabilities.isReadyForAppBlocking) {
                        item {
                            MonochromeCard(
                                elevated = true,
                                accentColor = palette.warningAccent,
                                onClick = onOpenPermissionCenter,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccessibilityNew,
                                        contentDescription = null,
                                        tint = palette.warningAccent,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Permissions Needed Before Starting — Tap Permission Center",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primaryText,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        MonochromeCard(
                            elevated = !vault.isEditable,
                            accentColor = if (!vault.isEditable) palette.primaryAccent else palette.successAccent,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "${vault.apps.size} Allowed App(s)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.primaryText,
                                    )
                                    Text(
                                        text = "Mode: ${preferredMode.shortLabel} • Others Locked",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText,
                                    )
                                }
                                StatusChip(
                                    label = vault.displayStatus.label,
                                    icon = Icons.Outlined.Lock,
                                    inverted = !vault.isEditable,
                                    tone = if (!vault.isEditable) ChipTone.PRIMARY else ChipTone.SUCCESS,
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            if (!vault.isEditable && vault.activeSession != null) {
                                Text(
                                    text = "This profile is locked until the timer completes. Only these allowed apps (+ essentials) work right now.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                MonochromePrimaryButton(
                                    text = "View Active Session",
                                    onClick = { onOpenLockedSession(vault.activeSession.id) },
                                    icon = Icons.Outlined.Lock,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_detail_open_locked_button"),
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MonochromeOutlinedButton(
                                        text = "Choose Allowed",
                                        onClick = onAddApps,
                                        icon = Icons.Outlined.Add,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("vault_detail_select_apps_button"),
                                    )
                                    MonochromePrimaryButton(
                                        text = "Start Timer",
                                        onClick = onStartTimer,
                                        enabled = vault.apps.isNotEmpty(),
                                        icon = Icons.Outlined.Timer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("vault_detail_start_timer_button"),
                                    )
                                }
                            }
                        }
                    }

                    if (vault.apps.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Outlined.Apps,
                                title = "No allowed apps chosen yet",
                                body = "Select the apps you CAN use during this focus session. Every other non-essential app and Settings will be blocked automatically.",
                                actionLabel = "Choose Allowed Apps",
                                actionTestTag = "vault_detail_empty_add_button",
                                onAction = onAddApps,
                            )
                        }
                    } else {
                        items(vault.apps, key = { it.packageName }) { app ->
                            MonochromeCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppPackageIcon(
                                        packageName = app.packageName,
                                        appLabel = app.appLabel,
                                        size = 40.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Allowed during session",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.successAccent,
                                        )
                                    }
                                    if (vault.isEditable) {
                                        IconButton(
                                            onClick = { onRemoveApp(app.packageName) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("remove_app_${app.packageName}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Remove ${app.appLabel}",
                                                tint = palette.secondaryText,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
