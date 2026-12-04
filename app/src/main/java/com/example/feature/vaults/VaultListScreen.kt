package com.example.feature.vaults

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.time.TimerCalculator
import com.example.domain.model.VaultDisplayStatus
import com.example.domain.model.VaultSummary
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonochromeCard
import com.example.ui.components.StatusChip
import com.example.ui.components.VaultNameDialog
import com.example.ui.theme.LocalMonochromePalette

@Composable
fun VaultListScreen(
    vaults: List<VaultSummary>,
    nowEpochMillis: Long,
    onCreateVault: (String) -> Unit,
    onRenameVault: (String, String) -> Unit,
    onDeleteVault: (String) -> Unit,
    onOpenVault: (String) -> Unit,
    onOpenLockedSession: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VaultSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<VaultSummary?>(null) }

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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = strings.navVaults,
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.primaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Each vault maintains its own app list and timer settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (vaults.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.FolderOpen,
                        title = "No vaults yet",
                        body = "Create a named vault, choose launchable apps, and start a persisted focus session.",
                        actionLabel = strings.createVault,
                        actionTestTag = "vaults_empty_create_button",
                        onAction = { showCreateDialog = true },
                    )
                }
            } else {
                items(vaults, key = { it.id }) { vault ->
                    val statusIcon = when (vault.displayStatus) {
                        VaultDisplayStatus.READY -> Icons.Outlined.CheckCircle
                        VaultDisplayStatus.LOCKED -> Icons.Outlined.Lock
                        VaultDisplayStatus.RESTORING -> Icons.Outlined.Refresh
                        VaultDisplayStatus.NEEDS_ATTENTION -> Icons.Outlined.WarningAmber
                    }

                    MonochromeCard(
                        elevated = !vault.isEditable,
                        onClick = {
                            val active = vault.activeSession
                            if (active != null && !vault.isEditable) {
                                onOpenLockedSession(active.id)
                            } else {
                                onOpenVault(vault.id)
                            }
                        },
                        modifier = Modifier.testTag("vault_card_${vault.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vault.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.primaryText,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${vault.apps.size} app(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.secondaryText,
                                )
                            }
                            StatusChip(
                                label = vault.displayStatus.label,
                                icon = statusIcon,
                                inverted = !vault.isEditable,
                            )
                        }

                        vault.activeSession?.let { session ->
                            Spacer(modifier = Modifier.height(10.dp))
                            val remaining = TimerCalculator.remainingMillis(session.deadlineEpochMillis, nowEpochMillis)
                            Text(
                                text = "Locked • ${TimerCalculator.formatCountdown(remaining)} remaining",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryText,
                            )
                        }

                        if (vault.isEditable) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { renameTarget = vault },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("rename_vault_${vault.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Rename ${vault.name}",
                                        tint = palette.secondaryText,
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        if (vault.apps.isEmpty()) {
                                            onDeleteVault(vault.id)
                                        } else {
                                            deleteTarget = vault
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_vault_${vault.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete ${vault.name}",
                                        tint = palette.secondaryText,
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Editing disabled until session completes or recovers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = palette.primaryText,
            contentColor = palette.background,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_create_vault"),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Create vault")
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

    renameTarget?.let { target ->
        VaultNameDialog(
            title = "Rename Vault",
            confirmLabel = "Save",
            initialValue = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenameVault(target.id, newName)
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = palette.surface,
            titleContentColor = palette.primaryText,
            textContentColor = palette.secondaryText,
            title = { Text("Delete \"${target.name}\"?") },
            text = {
                Text("This removes the vault and its ${target.apps.size} app selection(s). Your installed apps themselves are never modified.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        onDeleteVault(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryText,
                        contentColor = palette.background,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            },
        )
    }
}
