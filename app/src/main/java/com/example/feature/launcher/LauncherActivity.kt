package com.example.feature.launcher

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.InvisibleLockerApplication
import com.example.MainActivity
import com.example.core.datastore.UserPreferences
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.LockSession
import com.example.domain.model.VaultSummary
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.AppPackageIcon
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.InvisibleLockerTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette
import kotlinx.coroutines.delay

/**
 * Mode B Dedicated Focus Home Launcher.
 *
 * - While ANY focus session timer is active: switches into Dedicated Focus Mode showing ONLY the
 *   session's Allowlisted apps + always-allowed Phone/Wi-Fi/Bluetooth shortcuts and live countdown.
 *   Switching launchers is hidden & locked until the timer completes.
 * - When idle: displays a clean, searchable app drawer for all installed launchable apps.
 */
class LauncherActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as InvisibleLockerApplication

        setContent {
            val prefs by app.container.preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences(),
            )
            val vaults by app.container.vaultRepository.observeVaults()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val activeSessions by app.container.sessionRepository.observeActiveOrPendingSessions()
                .collectAsStateWithLifecycle(initialValue = emptyList())

            var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
            var nowMillis by remember { mutableLongStateOf(app.container.clock.nowMillis()) }

            LaunchedEffect(vaults) {
                installedApps = app.container.installedAppRepository.getLaunchableApps(vaults)
            }

            LaunchedEffect(Unit) {
                app.container.sessionCoordinator.reconcileActiveSessions()
                while (true) {
                    nowMillis = app.container.clock.nowMillis()
                    val expired = activeSessions.any {
                        it.status == SessionStatus.ACTIVE_LOCK && nowMillis >= it.deadlineEpochMillis
                    }
                    if (expired) {
                        app.container.sessionCoordinator.reconcileActiveSessions()
                    }
                    delay(1000L)
                }
            }

            // Home launcher absorbs Back press safely instead of exiting
            BackHandler(enabled = true) {}

            InvisibleLockerTheme(themePreference = prefs.themePreference) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(prefs.language)) {
                    LauncherHomeScreen(
                        installedApps = installedApps,
                        vaults = vaults,
                        activeSessions = activeSessions,
                        nowMillis = nowMillis,
                        onLaunchApp = { pkg ->
                            app.container.installedAppRepository.launchApp(pkg)
                        },
                        onOpenWifiData = {
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                            } else {
                                Intent(Settings.ACTION_WIFI_SETTINGS)
                            }
                            runCatching { startActivity(intent) }
                        },
                        onOpenBluetooth = {
                            runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                        },
                        onOpenDialer = {
                            runCatching { startActivity(Intent(Intent.ACTION_DIAL)) }
                        },
                        onOpenInvisibleLocker = {
                            startActivity(
                                Intent(this, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                },
                            )
                        },
                        onSwitchLauncherSettings = {
                            runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                        },
                    )
                }
            }
        }
    }
}

private data class AllowedFocusAppEntry(
    val packageName: String,
    val appLabel: String,
)

@Composable
private fun LauncherHomeScreen(
    installedApps: List<InstalledAppInfo>,
    vaults: List<VaultSummary>,
    activeSessions: List<LockSession>,
    nowMillis: Long,
    onLaunchApp: (String) -> Unit,
    onOpenWifiData: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenDialer: () -> Unit,
    onOpenInvisibleLocker: () -> Unit,
    onSwitchLauncherSettings: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }

    val activeRunning = remember(activeSessions, nowMillis) {
        activeSessions.filter { session ->
            session.status == SessionStatus.ACTIVE_LOCK &&
                (session.scheduledStartEpochMillis == null || nowMillis >= session.scheduledStartEpochMillis) &&
                nowMillis < session.deadlineEpochMillis
        }
    }

    val isFocusModeActive = activeRunning.isNotEmpty()
    val allowedEntries = remember(activeRunning, vaults) {
        val vaultById = vaults.associateBy { it.id }
        activeRunning
            .flatMap { session ->
                if (session.appResults.isNotEmpty()) {
                    session.appResults.map { AllowedFocusAppEntry(it.packageName, it.appLabel) }
                } else {
                    vaultById[session.vaultId]?.apps.orEmpty()
                        .map { AllowedFocusAppEntry(it.packageName, it.appLabel) }
                }
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appLabel.lowercase() }
    }
    val allowedPkgSet = remember(allowedEntries) {
        allowedEntries.map { it.packageName }.toSet()
    }

    val idleVisibleApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { q.isEmpty() || it.label.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onOpenInvisibleLocker() },
                    ) {
                        AppBrandLogo(size = 42.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (isFocusModeActive) "Focus Home Mode" else "Invisible Locker Home",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            Text(
                                text = TimerCalculator.formatShortDateTime(nowMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryText,
                            )
                        }
                    }
                    if (!isFocusModeActive) {
                        IconButton(
                            onClick = onSwitchLauncherSettings,
                            modifier = Modifier.testTag("launcher_home_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Default Home settings",
                                tint = palette.primaryText,
                            )
                        }
                    } else {
                        StatusChip(
                            label = "Locked",
                            icon = Icons.Outlined.Lock,
                            inverted = true,
                            tone = ChipTone.PRIMARY,
                        )
                    }
                }
            }

            if (isFocusModeActive) {
                item {
                    val primary = activeRunning.minByOrNull { it.deadlineEpochMillis } ?: activeRunning.first()
                    val rem = TimerCalculator.remainingMillis(primary.deadlineEpochMillis, nowMillis)
                    MonochromeCard(
                        elevated = true,
                        accentColor = palette.primaryAccent,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = primary.vaultNameSnapshot,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryText,
                            )
                            StatusChip(
                                label = "${allowedPkgSet.size} Allowed",
                                icon = Icons.Outlined.CheckCircle,
                                inverted = true,
                                tone = ChipTone.SUCCESS,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = TimerCalculator.formatCountdown(rem),
                            style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = palette.primaryAccent,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Only selected apps below + Calls, Wi-Fi, Bluetooth & Data are open until ${TimerCalculator.formatDateTime(primary.deadlineEpochMillis)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MonochromeOutlinedButton(
                                text = strings.quickPhoneCall,
                                onClick = onOpenDialer,
                                icon = Icons.Outlined.Call,
                                modifier = Modifier.weight(1f),
                            )
                            MonochromeOutlinedButton(
                                text = strings.quickWifiData,
                                onClick = onOpenWifiData,
                                icon = Icons.Outlined.Wifi,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MonochromeOutlinedButton(
                                text = strings.quickBluetooth,
                                onClick = onOpenBluetooth,
                                icon = Icons.Outlined.Bluetooth,
                                modifier = Modifier.weight(1f),
                            )
                            MonochromeOutlinedButton(
                                text = "Session Status",
                                onClick = onOpenInvisibleLocker,
                                icon = Icons.Outlined.Home,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Allowed Focus Apps",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                items(allowedEntries, key = { it.packageName }) { allowed ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLaunchApp(allowed.packageName) }
                            .testTag("launcher_allowed_app_${allowed.packageName}"),
                        shape = MaterialTheme.shapes.small,
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.successAccent.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppPackageIcon(
                                packageName = allowed.packageName,
                                appLabel = allowed.appLabel,
                                size = 42.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = allowed.appLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "Launch ${allowed.appLabel}",
                                tint = palette.successAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                item {
                    MonochromeOutlinedButton(
                        text = "Manage Focus Profiles & Timers",
                        onClick = onOpenInvisibleLocker,
                        icon = Icons.Outlined.Home,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    AnimatedVisibility(visible = true) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            placeholder = { Text("Search apps...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("launcher_search_input"),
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

                items(idleVisibleApps, key = { it.packageName }) { app ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLaunchApp(app.packageName) }
                            .testTag("launcher_app_${app.packageName}"),
                        shape = MaterialTheme.shapes.small,
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.divider),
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
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "Launch ${app.label}",
                                tint = palette.secondaryText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
