package com.example.feature.locked

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.IntegrityWarning
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.LockSession
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActiveLockedScreen(
    session: LockSession?,
    integrityWarnings: List<IntegrityWarning>,
    nowEpochMillis: Long,
    onBack: () -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onRetryRestoration: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(session?.vaultNameSnapshot ?: "Focus Session") },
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
            contentAlignment = Alignment.Center,
        ) {
            if (session == null) {
                Text(
                    text = "Session completed or unavailable.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.secondaryText,
                )
            } else {
                val isScheduledWait = session.scheduledStartEpochMillis != null &&
                    nowEpochMillis < session.scheduledStartEpochMillis
                val targetTime = if (isScheduledWait) session.scheduledStartEpochMillis!! else session.deadlineEpochMillis
                val remaining = TimerCalculator.remainingMillis(targetTime, nowEpochMillis)

                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (integrityWarnings.isNotEmpty() && session.status == SessionStatus.ACTIVE_LOCK) {
                        MonochromeCard(
                            elevated = true,
                            accentColor = palette.warningAccent,
                            onClick = onOpenPermissionCenter,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = palette.warningAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = integrityWarnings.first().titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primaryText,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = integrityWarnings.first().detailEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    StatusChip(
                        label = if (isScheduledWait) "Scheduled" else session.status.name.replace('_', ' '),
                        icon = Icons.Outlined.Lock,
                        inverted = true,
                        tone = ChipTone.PRIMARY,
                    )
                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = TimerCalculator.formatCountdown(remaining),
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.primaryAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("active_locked_countdown"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isScheduledWait) {
                            "Session starts soon"
                        } else {
                            "Allowlist active — only selected apps + essentials open"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ends ${TimerCalculator.formatDateTime(session.deadlineEpochMillis)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    MonochromeCard(elevated = true, accentColor = palette.primaryAccent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Profile", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                            Text(session.vaultNameSnapshot, style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Allowed apps", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                            Text("${session.appCount}", style = MaterialTheme.typography.titleSmall, color = palette.successAccent)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Guard mode", style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
                            Text(session.enforcementMode.shortLabel, style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                        }
                        if (session.appResults.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                session.appResults.forEach { app ->
                                    StatusChip(
                                        label = app.appLabel,
                                        icon = Icons.Outlined.CheckCircle,
                                        tone = ChipTone.SUCCESS,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (session.status in setOf(SessionStatus.RECOVERING, SessionStatus.FAILED) ||
                        (session.status == SessionStatus.ACTIVE_LOCK && nowEpochMillis >= session.deadlineEpochMillis)
                    ) {
                        MonochromeCard(accentColor = palette.warningAccent) {
                            Text(
                                text = session.errorSummary ?: "Session deadline reached; tap below to verify restoration.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primaryText,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            MonochromePrimaryButton(
                                text = strings.retryPostDeadlineRecovery,
                                onClick = { onRetryRestoration(session.id) },
                                icon = Icons.Outlined.Refresh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("active_locked_retry_button"),
                            )
                        }
                    } else if (session.status == SessionStatus.COMPLETED) {
                        MonochromeCard(accentColor = palette.successAccent) {
                            Text(
                                text = "Session completed and all apps unlocked.",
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
                        MonochromeCard {
                            Text(
                                text = strings.strictTimerNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }
        }
    }
}
