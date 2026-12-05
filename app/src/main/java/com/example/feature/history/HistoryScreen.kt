package com.example.feature.history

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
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
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.LockSession
import com.example.ui.components.ChipTone
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeDivider
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@Composable
fun HistoryScreen(
    sessions: List<LockSession>,
    onRetryRestoration: (String) -> Unit,
    onOpenActiveSession: (String) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    var expandedSessionId by remember { mutableStateOf<String?>(null) }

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
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = strings.historyTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.primaryText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Local record of allowlist focus sessions, start/end times, duration, guard mode, and restoration results.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (sessions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.History,
                        title = "No sessions recorded",
                        body = "Completed, active, and recovered allowlist focus sessions will appear here with per-app restoration status.",
                    )
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    val isExpanded = expandedSessionId == session.id
                    val needsAttention = session.status in setOf(
                        SessionStatus.RECOVERING,
                        SessionStatus.RESTORING,
                        SessionStatus.FAILED,
                    )
                    val isActive = session.status == SessionStatus.ACTIVE_LOCK
                    val icon = when (session.status) {
                        SessionStatus.COMPLETED -> Icons.Outlined.CheckCircle
                        SessionStatus.ACTIVE_LOCK -> Icons.Outlined.Lock
                        else -> Icons.Outlined.WarningAmber
                    }
                    val chipTone = when {
                        isActive -> ChipTone.PRIMARY
                        session.status == SessionStatus.COMPLETED -> ChipTone.SUCCESS
                        session.status == SessionStatus.FAILED -> ChipTone.DANGER
                        else -> ChipTone.WARNING
                    }
                    val durationMinutes = ((session.deadlineEpochMillis - session.startedAtEpochMillis) / 60_000L)
                        .toInt()
                        .coerceAtLeast(1)

                    MonochromeCard(
                        elevated = isActive || needsAttention,
                        accentColor = when {
                            isActive -> palette.primaryAccent
                            needsAttention -> palette.warningAccent
                            else -> null
                        },
                        onClick = {
                            if (isActive) {
                                onOpenActiveSession(session.id)
                            } else {
                                expandedSessionId = if (isExpanded) null else session.id
                            }
                        },
                        modifier = Modifier.testTag("history_session_${session.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.vaultNameSnapshot,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText,
                                )
                                Text(
                                    text = "${session.appCount} allowed app(s) • ${TimerCalculator.formatDurationHuman(durationMinutes)} • ${session.enforcementMode.shortLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusChip(
                                label = session.status.name.replace('_', ' '),
                                icon = icon,
                                inverted = needsAttention || isActive,
                                tone = chipTone,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Start: ${TimerCalculator.formatShortDateTime(session.startedAtEpochMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Text(
                            text = "Deadline: ${TimerCalculator.formatShortDateTime(session.deadlineEpochMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        session.completedAtEpochMillis?.let { doneAt ->
                            Text(
                                text = "Ended: ${TimerCalculator.formatShortDateTime(doneAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText,
                            )
                        }

                        session.errorSummary?.let { err ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryText,
                            )
                        }

                        if (needsAttention) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MonochromePrimaryButton(
                                text = "Retry Restoration",
                                onClick = { onRetryRestoration(session.id) },
                                icon = Icons.Outlined.Refresh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_retry_${session.id}"),
                            )
                        }

                        if (session.appResults.isNotEmpty() && !isActive) {
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = {
                                    expandedSessionId = if (isExpanded) null else session.id
                                },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text(
                                    text = if (isExpanded) "Hide App Results" else "Show App Results (${session.appResults.size})",
                                    color = palette.primaryText,
                                )
                            }
                        }

                        if (isExpanded && session.appResults.isNotEmpty()) {
                            MonochromeDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            session.appResults.forEach { appRes ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appRes.appLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.primaryText,
                                        )
                                        appRes.lastErrorCode?.let { code ->
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.secondaryText,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${appRes.blockingStatus} / ${appRes.restorationStatus}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryText,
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
