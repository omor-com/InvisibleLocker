package com.example.feature.timer

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.core.time.TimerCalculator
import com.example.core.time.TimerPresets
import com.example.domain.model.VaultSummary
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerSetupScreen(
    vault: VaultSummary?,
    capabilities: CapabilityReport,
    defaultTimerMinutes: Int,
    preferredMode: EnforcementMode,
    nowEpochMillis: Long,
    onBack: () -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onStartConfirmed: (durationMinutes: Int, mode: EnforcementMode, scheduledStartEpochMillis: Long?) -> Unit,
) {
    val palette = LocalMonochromePalette.current

    var useCustom by remember { mutableStateOf(false) }
    var selectedPresetMinutes by remember(defaultTimerMinutes) { mutableIntStateOf(defaultTimerMinutes) }
    var customHoursText by remember { mutableStateOf("1") }
    var customMinutesText by remember { mutableStateOf("0") }
    var scheduleLater by remember { mutableStateOf(false) }
    var startDelayMinutesText by remember { mutableStateOf("15") }
    var selectedMode by remember(preferredMode) { mutableStateOf(preferredMode) }
    var showFinalConfirmDialog by remember { mutableStateOf(false) }

    val customValidation = remember(customHoursText, customMinutesText) {
        val h = customHoursText.toIntOrNull() ?: -1
        val m = customMinutesText.toIntOrNull() ?: -1
        TimerCalculator.validateDurationMinutes(h, m)
    }

    val effectiveMinutes: Int? = if (useCustom) {
        customValidation.getOrNull()
    } else {
        selectedPresetMinutes
    }

    val delayMinutes = if (scheduleLater) {
        (startDelayMinutesText.toIntOrNull() ?: 0).coerceIn(1, 1440)
    } else {
        0
    }
    val scheduledStartMillis: Long? = if (scheduleLater) nowEpochMillis + delayMinutes * 60_000L else null

    val modeReady = when (selectedMode) {
        EnforcementMode.ACCESSIBILITY_BLOCK -> capabilities.accessibilityServiceEnabled
        EnforcementMode.LAUNCHER_AND_ACCESSIBILITY ->
            capabilities.accessibilityServiceEnabled || capabilities.customLauncherDefault
    }

    val canProceed = vault != null &&
        vault.apps.isNotEmpty() &&
        vault.isEditable &&
        effectiveMinutes != null &&
        modeReady

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Timer Setup") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("timer_setup_back_button"),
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
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (vault == null) {
                    Text("Vault not found.", color = palette.secondaryText)
                    return@Column
                }

                // Missing permission warning before starting (Section 3.8)
                if (!capabilities.accessibilityServiceEnabled || !capabilities.notificationsGranted) {
                    MonochromeCard(elevated = true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AccessibilityNew,
                                contentDescription = null,
                                tint = palette.primaryText,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Important Permissions Missing",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                if (!capabilities.accessibilityServiceEnabled) {
                                    append("• Accessibility Service is off (required for App Guard).\n")
                                }
                                if (!capabilities.notificationsGranted) {
                                    append("• Notifications are off (alerts won't display when the session ends).")
                                }
                            }.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        MonochromeOutlinedButton(
                            text = "Open Permission Center",
                            onClick = onOpenPermissionCenter,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                MonochromeCard {
                    Text(
                        text = vault.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${vault.apps.size} app(s): ${vault.apps.joinToString { it.appLabel }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                    )
                }

                // Presets + Custom
                Column {
                    Text(
                        text = "Duration",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TimerPresets.defaultPresets.forEach { preset ->
                            val selected = !useCustom && selectedPresetMinutes == preset.durationMinutes
                            Surface(
                                onClick = {
                                    useCustom = false
                                    selectedPresetMinutes = preset.durationMinutes
                                },
                                modifier = Modifier.testTag("preset_${preset.label}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) palette.primaryText else palette.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryText else palette.divider,
                                ),
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.background else palette.primaryText,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }

                        Surface(
                            onClick = { useCustom = true },
                            modifier = Modifier.testTag("preset_custom"),
                            shape = MaterialTheme.shapes.small,
                            color = if (useCustom) palette.primaryText else palette.surface,
                            border = BorderStroke(1.dp, if (useCustom) palette.primaryText else palette.divider),
                        ) {
                            Text(
                                text = "Custom",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (useCustom) palette.background else palette.primaryText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    if (useCustom) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = customHoursText,
                                onValueChange = { if (it.length <= 3) customHoursText = it.filter(Char::isDigit) },
                                label = { Text("Hours") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_hours_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.primaryText,
                                    unfocusedBorderColor = palette.divider,
                                    focusedTextColor = palette.primaryText,
                                    unfocusedTextColor = palette.primaryText,
                                    cursorColor = palette.primaryText,
                                ),
                            )
                            OutlinedTextField(
                                value = customMinutesText,
                                onValueChange = { if (it.length <= 3) customMinutesText = it.filter(Char::isDigit) },
                                label = { Text("Minutes") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_minutes_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.primaryText,
                                    unfocusedBorderColor = palette.divider,
                                    focusedTextColor = palette.primaryText,
                                    unfocusedTextColor = palette.primaryText,
                                    cursorColor = palette.primaryText,
                                ),
                            )
                        }
                        customValidation.exceptionOrNull()?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = err.message ?: "Invalid duration.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryText,
                            )
                        }
                    }
                }

                // Optional scheduled start
                MonochromeCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = palette.primaryText)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Schedule Start Later", style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                                Text("Optional delay before blocking activates", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                            }
                        }
                        Switch(
                            checked = scheduleLater,
                            onCheckedChange = { scheduleLater = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.background,
                                checkedTrackColor = palette.primaryText,
                                uncheckedThumbColor = palette.secondaryText,
                                uncheckedTrackColor = palette.elevatedSurface,
                                uncheckedBorderColor = palette.divider,
                            ),
                        )
                    }
                    if (scheduleLater) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = startDelayMinutesText,
                            onValueChange = { if (it.length <= 4) startDelayMinutesText = it.filter(Char::isDigit) },
                            label = { Text("Start after (minutes)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primaryText,
                                unfocusedBorderColor = palette.divider,
                                focusedTextColor = palette.primaryText,
                                unfocusedTextColor = palette.primaryText,
                                cursorColor = palette.primaryText,
                            ),
                        )
                    }
                }

                if (effectiveMinutes != null) {
                    val effectiveStart = scheduledStartMillis ?: nowEpochMillis
                    val previewDeadline = TimerCalculator.calculateDeadline(
                        effectiveStart,
                        effectiveMinutes * 60_000L,
                    )
                    MonochromeCard(elevated = true) {
                        if (scheduledStartMillis != null) {
                            Text(
                                text = "STARTS: ${TimerCalculator.formatDateTime(effectiveStart)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryText,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Text(
                            text = "EXACT COMPLETION TIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = TimerCalculator.formatDateTime(previewDeadline),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = palette.primaryText,
                        )
                    }
                }

                // Guard mode selection
                Column {
                    Text(
                        text = "Protection Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    EnforcementMode.entries.forEach { mode ->
                        val isSelected = selectedMode == mode
                        val available = when (mode) {
                            EnforcementMode.ACCESSIBILITY_BLOCK -> capabilities.accessibilityServiceEnabled
                            EnforcementMode.LAUNCHER_AND_ACCESSIBILITY ->
                                capabilities.accessibilityServiceEnabled || capabilities.customLauncherDefault
                        }

                        Surface(
                            onClick = { selectedMode = mode },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("timer_mode_${mode.name.lowercase()}"),
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) palette.elevatedSurface else palette.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.primaryText else palette.divider,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.primaryText,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StatusChip(
                                        label = if (available) "Ready" else "Setup Needed",
                                        icon = if (available) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                        inverted = isSelected && available,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                )
                            }
                        }
                    }
                }

                MonochromePrimaryButton(
                    text = if (modeReady) "Review & Start Session" else "Enable Guard in Permission Center",
                    enabled = canProceed,
                    onClick = { showFinalConfirmDialog = true },
                    icon = Icons.Outlined.Lock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_timer_review_button"),
                )
            }
        }
    }

    if (showFinalConfirmDialog && effectiveMinutes != null) {
        val effectiveStart = scheduledStartMillis ?: nowEpochMillis
        val confirmDeadline = TimerCalculator.calculateDeadline(effectiveStart, effectiveMinutes * 60_000L)
        AlertDialog(
            onDismissRequest = { showFinalConfirmDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.primaryText,
            textContentColor = palette.secondaryText,
            title = { Text("Confirm Focus Session") },
            text = {
                Text(
                    text = "Activate \"${vault?.name}\" (${vault?.apps?.size ?: 0} app(s)) using ${selectedMode.shortLabel} until ${TimerCalculator.formatDateTime(confirmDeadline)}?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalConfirmDialog = false
                        onStartConfirmed(effectiveMinutes, selectedMode, scheduledStartMillis)
                    },
                    modifier = Modifier.testTag("confirm_start_lock_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryText,
                        contentColor = palette.background,
                    ),
                ) {
                    Text("Start Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinalConfirmDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            },
        )
    }
}
