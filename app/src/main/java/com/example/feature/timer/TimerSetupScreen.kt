package com.example.feature.timer

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.core.time.TimerCalculator
import com.example.core.time.TimerPresets
import com.example.domain.model.VaultSummary
import com.example.platform.devicepolicy.LockerDeviceAdminReceiver
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette

private data class GateRequirement(
    val id: String,
    val title: String,
    val subtitle: String,
    val granted: Boolean,
    val required: Boolean = true,
    val actionLabel: String,
    val icon: ImageVector,
    val onGrant: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerSetupScreen(
    vault: VaultSummary?,
    capabilities: CapabilityReport,
    defaultTimerMinutes: Int,
    preferredMode: EnforcementMode,
    nowEpochMillis: Long,
    onBack: () -> Unit,
    onRefreshCapabilities: () -> Unit,
    onOpenPermissionCenter: () -> Unit,
    onStartConfirmed: (durationMinutes: Int, mode: EnforcementMode, scheduledStartEpochMillis: Long?) -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onRefreshCapabilities()
    }

    val activityResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { _ ->
        onRefreshCapabilities()
    }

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

    val batteryOk = capabilities.batteryOptimizationIgnored && capabilities.backgroundUnrestricted
    val modeSpecificHomeOk = selectedMode != EnforcementMode.LAUNCHER_AND_ACCESSIBILITY || capabilities.customLauncherDefault

    val gateRequirements = buildList {
        add(
            GateRequirement(
                id = "accessibility",
                title = "Accessibility Service",
                subtitle = "Enforces Allowlist blocking & mandatory Settings lock.",
                granted = capabilities.accessibilityServiceEnabled,
                actionLabel = "Enable Accessibility",
                icon = Icons.Outlined.AccessibilityNew,
                onGrant = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                },
            ),
        )
        add(
            GateRequirement(
                id = "device_admin",
                title = "Device Admin Protection",
                subtitle = "Prevents app deletion during active timers.",
                granted = capabilities.deviceAdminEnabled,
                actionLabel = "Activate Device Admin",
                icon = Icons.Outlined.AdminPanelSettings,
                onGrant = {
                    val addIntent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(
                            DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                            LockerDeviceAdminReceiver.componentName(context),
                        )
                        putExtra(
                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            context.getString(R.string.device_admin_description),
                        )
                    }
                    runCatching { activityResultLauncher.launch(addIntent) }
                },
            ),
        )
        add(
            GateRequirement(
                id = "battery",
                title = "Battery Unrestricted (Optional)",
                subtitle = "Recommended: App Info -> Battery -> Unrestricted helps prevent OS background kills, or skip and start now.",
                granted = batteryOk,
                required = false,
                actionLabel = "Open App Battery Settings",
                icon = Icons.Outlined.BatterySaver,
                onGrant = {
                    val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { activityResultLauncher.launch(appInfo) }
                },
            ),
        )
        add(
            GateRequirement(
                id = "notifications",
                title = "Notifications",
                subtitle = "Keeps active Keep-Alive timer service visible and sends session alerts.",
                granted = capabilities.notificationsGranted,
                actionLabel = "Allow Notifications",
                icon = Icons.Outlined.Notifications,
                onGrant = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                },
            ),
        )
        if (selectedMode == EnforcementMode.LAUNCHER_AND_ACCESSIBILITY) {
            add(
                GateRequirement(
                    id = "home_launcher",
                    title = "Default Focus Home Launcher (Mode B)",
                    subtitle = "Shows ONLY allowed session apps on Home while locked.",
                    granted = capabilities.customLauncherDefault,
                    actionLabel = "Set Invisible Home Default",
                    icon = Icons.Outlined.Home,
                    onGrant = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val rm = context.getSystemService(RoleManager::class.java)
                            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                                activityResultLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                                return@GateRequirement
                            }
                        }
                        runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                    },
                ),
            )
        }
    }

    val missingRequirements = gateRequirements.filter { it.required && !it.granted }
    val allPermissionsReady = missingRequirements.isEmpty()

    val canProceed = vault != null &&
        vault.apps.isNotEmpty() &&
        vault.isEditable &&
        effectiveMinutes != null &&
        allPermissionsReady &&
        modeSpecificHomeOk

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Focus Session Setup") },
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
                    Text("Profile not found.", color = palette.secondaryText)
                    return@Column
                }

                // Allowlist summary
                MonochromeCard(accentColor = palette.primaryAccent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = vault.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primaryText,
                        )
                        StatusChip(
                            label = "${vault.apps.size} Allowed",
                            icon = Icons.Outlined.CheckCircle,
                            inverted = true,
                            tone = ChipTone.SUCCESS,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Allowed apps: ${vault.apps.joinToString { it.appLabel }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "All other non-essential apps + Android Settings will be locked until timer ends. Wi-Fi, Bluetooth, Data & Phone Calls stay open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText,
                    )
                }

                // Presets + Custom
                Column {
                    Text(
                        text = "Focus Duration",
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
                                color = if (selected) palette.primaryAccent else palette.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primaryAccent else palette.divider,
                                ),
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.onAccent else palette.primaryText,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }

                        Surface(
                            onClick = { useCustom = true },
                            modifier = Modifier.testTag("preset_custom"),
                            shape = MaterialTheme.shapes.small,
                            color = if (useCustom) palette.primaryAccent else palette.surface,
                            border = BorderStroke(1.dp, if (useCustom) palette.primaryAccent else palette.divider),
                        ) {
                            Text(
                                text = "Custom",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (useCustom) palette.onAccent else palette.primaryText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    AnimatedVisibility(visible = useCustom) {
                        Column {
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
                                        focusedBorderColor = palette.primaryAccent,
                                        unfocusedBorderColor = palette.divider,
                                        focusedTextColor = palette.primaryText,
                                        unfocusedTextColor = palette.primaryText,
                                        cursorColor = palette.primaryAccent,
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
                                        focusedBorderColor = palette.primaryAccent,
                                        unfocusedBorderColor = palette.divider,
                                        focusedTextColor = palette.primaryText,
                                        unfocusedTextColor = palette.primaryText,
                                        cursorColor = palette.primaryAccent,
                                    ),
                                )
                            }
                            customValidation.exceptionOrNull()?.let { err ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = err.message ?: "Invalid duration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.dangerAccent,
                                )
                            }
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
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Schedule Start Later", style = MaterialTheme.typography.titleSmall, color = palette.primaryText)
                                Text("Optional delay before focus guard activates", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                            }
                        }
                        Switch(
                            checked = scheduleLater,
                            onCheckedChange = { scheduleLater = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.primaryAccent,
                                uncheckedThumbColor = palette.secondaryText,
                                uncheckedTrackColor = palette.elevatedSurface,
                                uncheckedBorderColor = palette.divider,
                            ),
                        )
                    }
                    AnimatedVisibility(visible = scheduleLater) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = startDelayMinutesText,
                                onValueChange = { if (it.length <= 4) startDelayMinutesText = it.filter(Char::isDigit) },
                                label = { Text("Start after (minutes)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.primaryAccent,
                                    unfocusedBorderColor = palette.divider,
                                    focusedTextColor = palette.primaryText,
                                    unfocusedTextColor = palette.primaryText,
                                    cursorColor = palette.primaryAccent,
                                ),
                            )
                        }
                    }
                }

                if (effectiveMinutes != null) {
                    val effectiveStart = scheduledStartMillis ?: nowEpochMillis
                    val previewDeadline = TimerCalculator.calculateDeadline(
                        effectiveStart,
                        effectiveMinutes * 60_000L,
                    )
                    MonochromeCard(
                        elevated = true,
                        accentColor = palette.secondaryAccent,
                    ) {
                        if (scheduledStartMillis != null) {
                            Text(
                                text = "STARTS: ${TimerCalculator.formatDateTime(effectiveStart)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryAccent,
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
                        text = "Focus Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryText,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    EnforcementMode.entries.forEach { mode ->
                        val isSelected = selectedMode == mode
                        val modeAvailable = when (mode) {
                            EnforcementMode.ACCESSIBILITY_BLOCK -> capabilities.accessibilityServiceEnabled
                            EnforcementMode.LAUNCHER_AND_ACCESSIBILITY ->
                                capabilities.accessibilityServiceEnabled && capabilities.customLauncherDefault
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
                                color = if (isSelected) palette.primaryAccent else palette.divider,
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
                                        label = if (modeAvailable) "Ready" else "Setup Needed",
                                        icon = if (modeAvailable) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                        inverted = isSelected && modeAvailable,
                                        tone = if (modeAvailable) ChipTone.SUCCESS else ChipTone.WARNING,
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

                // V3 Pre-Start Strict Permission Gate
                MonochromeCard(
                    elevated = !allPermissionsReady,
                    accentColor = if (allPermissionsReady) palette.successAccent else palette.dangerAccent,
                    modifier = Modifier.testTag("timer_permission_gate_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (allPermissionsReady) Icons.Outlined.VerifiedUser else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = if (allPermissionsReady) palette.successAccent else palette.dangerAccent,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (allPermissionsReady) "Pre-Start Gate Passed" else "Pre-Start Permission Gate",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                        }
                        StatusChip(
                            label = if (allPermissionsReady) "All Ready" else "${missingRequirements.size} Missing",
                            icon = if (allPermissionsReady) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            inverted = true,
                            tone = if (allPermissionsReady) ChipTone.SUCCESS else ChipTone.DANGER,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    gateRequirements.forEach { req ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = req.icon,
                                    contentDescription = null,
                                    tint = when {
                                        req.granted -> palette.successAccent
                                        req.required -> palette.warningAccent
                                        else -> palette.secondaryAccent
                                    },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = req.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primaryText,
                                    )
                                    Text(
                                        text = req.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.secondaryText,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (req.granted) {
                                StatusChip(
                                    label = "OK",
                                    icon = Icons.Outlined.CheckCircle,
                                    inverted = true,
                                    tone = ChipTone.SUCCESS,
                                )
                            } else {
                                MonochromeOutlinedButton(
                                    text = "Grant",
                                    onClick = req.onGrant,
                                    modifier = Modifier.testTag("gate_grant_${req.id}"),
                                )
                            }
                        }
                    }

                    if (!allPermissionsReady) {
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = "Open Full Permission Center",
                            onClick = onOpenPermissionCenter,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                MonochromePrimaryButton(
                    text = if (allPermissionsReady) {
                        "Review & Start Strict Focus Session"
                    } else {
                        "Grant ${missingRequirements.size} Missing Permission(s) Above"
                    },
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
            title = { Text("Confirm Strict Allowlist Session") },
            text = {
                Text(
                    text = "Only \"${vault?.name}\" (${vault?.apps?.size ?: 0} allowed app(s)) + Calls, Wi-Fi, Bluetooth & Data will work until ${TimerCalculator.formatDateTime(confirmDeadline)}. All other apps & Android Settings will stay locked and cannot be stopped early.",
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
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onAccent,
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
