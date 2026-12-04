package com.example.feature.locked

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.LockSession
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveLockedScreen(
    session: LockSession?,
    nowEpochMillis: Long,
    onBack: () -> Unit,
    onRetryRestoration: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    var showRecoveryInfo by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(session?.vaultNameSnapshot ?: "Locked Vault") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("active_locked_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back to dashboard",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showRecoveryInfo = true },
                        modifier = Modifier.testTag("active_locked_recovery_info_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "Recovery and limitations info",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.primaryText,
                    navigationIconContentColor = palette.primaryText,
                    actionIconContentColor = palette.primaryText,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.background),
            contentAlignment = Alignment.Center,
        ) {
            if (session == null) {
                Text(
                    text = "Session completed or unavailable.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.secondaryText,
                )
            } else {
                val remaining = TimerCalculator.remainingMillis(session.deadlineEpochMillis, nowEpochMillis)
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    StatusChip(
                        label = session.status.name.replace('_', ' '),
                        icon = Icons.Outlined.Lock,
                        inverted = true,
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = TimerCalculator.formatCountdown(remaining),
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("active_locked_countdown"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Vault is locked until the timer ends",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Unlocks ${TimerCalculator.formatDateTime(session.deadlineEpochMillis)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    MonochromeCard(elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Vault", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                            Text(session.vaultNameSnapshot, style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Protected apps", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                            Text("${session.appCount}", style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Mode", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                            Text(session.enforcementMode.shortLabel, style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (session.status in setOf(
                            SessionStatus.RESTORATION_REQUIRED,
                            SessionStatus.RECOVERY_REQUIRED,
                            SessionStatus.RESTORE_RETRY,
                        )
                    ) {
                        MonochromeCard {
                            Text(
                                text = session.errorSummary ?: "Automatic restoration requires attention.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primaryText,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            MonochromePrimaryButton(
                                text = "Retry Restoration Now",
                                onClick = { onRetryRestoration(session.id) },
                                icon = Icons.Outlined.Refresh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("active_locked_retry_button"),
                            )
                        }
                    } else if (session.status == SessionStatus.COMPLETED) {
                        MonochromeCard {
                            Text(
                                text = "Restoration verified for all apps.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primaryText,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            MonochromePrimaryButton(
                                text = "Return to Dashboard",
                                onClick = onBack,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        // Strict UI: no app launch buttons, no edit/remove controls, no early unlock button.
                        MonochromeOutlinedButton(
                            text = "Recovery & Safety Information",
                            onClick = { showRecoveryInfo = true },
                            icon = Icons.Outlined.Info,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    if (showRecoveryInfo) {
        AlertDialog(
            onDismissRequest = { showRecoveryInfo = false },
            containerColor = palette.surface,
            titleContentColor = palette.primaryText,
            textContentColor = palette.secondaryText,
            title = { Text("Recovery & System Safety") },
            text = {
                Text(
                    "Invisible Locker does not offer an early-unlock control in the normal UI during an active session.\n\n" +
                        "• Android Settings, emergency calling, keyboards, and device maintenance remain accessible.\n" +
                        "• If your device reboots, the persisted deadline is re-evaluated on startup and due apps are restored.\n" +
                        "• In Device Owner mode, a device administrator can always manage device policy through standard Android enterprise recovery tools.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showRecoveryInfo = false }) {
                    Text("Close", color = palette.primaryText)
                }
            },
        )
    }
}
