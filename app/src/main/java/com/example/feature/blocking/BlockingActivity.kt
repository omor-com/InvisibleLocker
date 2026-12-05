package com.example.feature.blocking

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.InvisibleLockerApplication
import com.example.MainActivity
import com.example.core.datastore.UserPreferences
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.LockSession
import com.example.domain.model.VaultSummary
import com.example.ui.components.AppBrandLogo
import com.example.ui.components.AppPackageIcon
import com.example.ui.components.ChipTone
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.InvisibleLockerTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMonochromePalette
import kotlinx.coroutines.delay

class BlockingActivity : ComponentActivity() {

    private var blockedPkgState by mutableStateOf("")
    private var sessionIdState by mutableStateOf("")
    private var isSettingsLockState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readExtras(intent)

        val app = application as InvisibleLockerApplication

        setContent {
            val prefs by app.container.preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences(),
            )
            val session by app.container.sessionRepository.observeSession(sessionIdState)
                .collectAsStateWithLifecycle(initialValue = null)
            val vaults by app.container.vaultRepository.observeVaults()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val appLabel = remember(blockedPkgState) {
                app.container.installedAppRepository.resolveAppLabel(blockedPkgState)
            }

            var nowMillis by remember { mutableLongStateOf(app.container.clock.nowMillis()) }
            LaunchedEffect(sessionIdState) {
                while (true) {
                    nowMillis = app.container.clock.nowMillis()
                    val current = session
                    if (current != null && (current.status != SessionStatus.ACTIVE_LOCK || nowMillis >= current.deadlineEpochMillis)) {
                        app.container.sessionCoordinator.reconcileActiveSessions()
                        finish()
                        break
                    }
                    delay(1000L)
                }
            }

            BackHandler {
                navigateHomeSafely()
            }

            InvisibleLockerTheme(themePreference = prefs.themePreference) {
                CompositionLocalProvider(LocalAppStrings provides stringsFor(prefs.language)) {
                    BlockingScreenContent(
                        packageName = blockedPkgState,
                        appLabel = appLabel,
                        isSettingsLock = isSettingsLockState,
                        session = session,
                        vaults = vaults,
                        nowMillis = nowMillis,
                        onOpenAllowedApp = { pkg ->
                            app.container.installedAppRepository.launchApp(pkg)
                            finish()
                        },
                        onOpenWifiData = { openWifiConnectivityPanel() },
                        onOpenBluetooth = { openBluetoothSettings() },
                        onOpenDialer = { openDefaultDialer() },
                        onReturnHome = { navigateHomeSafely() },
                        onOpenInvisibleLocker = {
                            startActivity(
                                Intent(this, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                },
                            )
                            finish()
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    private fun readExtras(intent: Intent?) {
        blockedPkgState = intent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        sessionIdState = intent?.getStringExtra(EXTRA_SESSION_ID).orEmpty()
        isSettingsLockState = intent?.getBooleanExtra(EXTRA_REASON_SETTINGS_LOCK, false) ?: false
    }

    private fun openWifiConnectivityPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching { startActivity(intent) }
    }

    private fun openBluetoothSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }

    private fun openDefaultDialer() {
        runCatching { startActivity(Intent(Intent.ACTION_DIAL)) }
    }

    private fun navigateHomeSafely() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_blocked_package"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_REASON_SETTINGS_LOCK = "extra_reason_settings_lock"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockingScreenContent(
    packageName: String,
    appLabel: String,
    isSettingsLock: Boolean,
    session: LockSession?,
    vaults: List<VaultSummary>,
    nowMillis: Long,
    onOpenAllowedApp: (String) -> Unit,
    onOpenWifiData: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenDialer: () -> Unit,
    onReturnHome: () -> Unit,
    onOpenInvisibleLocker: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val remaining = session?.let { TimerCalculator.remainingMillis(it.deadlineEpochMillis, nowMillis) } ?: 0L
    val quote = remember(packageName) {
        val idx = (packageName.hashCode().let { if (it < 0) -it else it }) % strings.motivationalQuotes.size
        strings.motivationalQuotes[idx]
    }
    val allowedApps = remember(session, vaults) {
        val results = session?.appResults.orEmpty()
        if (results.isNotEmpty()) {
            results.map { it.packageName to it.appLabel }
        } else {
            val v = session?.let { s -> vaults.firstOrNull { it.id == s.vaultId } }
            v?.apps.orEmpty().map { it.packageName to it.appLabel }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AppBrandLogo(size = 54.dp)
            Spacer(modifier = Modifier.height(14.dp))
            StatusChip(
                label = strings.statusActiveSession,
                icon = Icons.Outlined.Lock,
                inverted = true,
                tone = ChipTone.DANGER,
            )

            Spacer(modifier = Modifier.height(20.dp))

            MonochromeCard(
                elevated = true,
                accentColor = palette.dangerAccent,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppPackageIcon(
                        packageName = packageName,
                        appLabel = appLabel,
                        size = 48.dp,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSettingsLock) strings.blockingSettingsTitle else appLabel,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.primaryText,
                        )
                        Text(
                            text = if (isSettingsLock) appLabel else strings.blockingTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.dangerAccent,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = TimerCalculator.formatCountdown(remaining),
                style = MaterialTheme.typography.displayLarge,
                color = palette.primaryAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("blocking_countdown_text"),
            )

            Spacer(modifier = Modifier.height(8.dp))
            session?.let {
                Text(
                    text = "${it.vaultNameSnapshot} • Ends ${TimerCalculator.formatDateTime(it.deadlineEpochMillis)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = palette.secondaryText,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = quote,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.primaryText,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isSettingsLock) strings.blockingSettingsSubtitle else strings.blockingSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondaryText,
                textAlign = TextAlign.Center,
            )

            if (allowedApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                MonochromeCard(accentColor = palette.successAccent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(
                            label = "Allowed Now (${allowedApps.size})",
                            icon = Icons.Outlined.CheckCircle,
                            inverted = true,
                            tone = ChipTone.SUCCESS,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allowedApps.forEach { (pkgName, label) ->
                            Surface(
                                onClick = { onOpenAllowedApp(pkgName) },
                                shape = MaterialTheme.shapes.small,
                                color = palette.elevatedSurface,
                                border = BorderStroke(1.dp, palette.successAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("blocking_open_allowed_$pkgName"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppPackageIcon(
                                        packageName = pkgName,
                                        appLabel = label,
                                        size = 24.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primaryText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Quick always-allowed Essential Shortcuts (Wi-Fi / Mobile Data, Bluetooth, Phone Calls)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MonochromeOutlinedButton(
                    text = strings.quickWifiData,
                    onClick = onOpenWifiData,
                    icon = Icons.Outlined.Wifi,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blocking_wifi_data_button"),
                )
                MonochromeOutlinedButton(
                    text = strings.quickBluetooth,
                    onClick = onOpenBluetooth,
                    icon = Icons.Outlined.Bluetooth,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blocking_bluetooth_button"),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            MonochromeOutlinedButton(
                text = strings.quickPhoneCall,
                onClick = onOpenDialer,
                icon = Icons.Outlined.Call,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blocking_phone_call_button"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            MonochromePrimaryButton(
                text = strings.returnHome,
                onClick = onReturnHome,
                icon = Icons.Outlined.Home,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blocking_return_home_button"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            MonochromeOutlinedButton(
                text = strings.openInvisibleLocker,
                onClick = onOpenInvisibleLocker,
                icon = Icons.Outlined.OpenInNew,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blocking_open_locker_button"),
            )
        }
    }
}
