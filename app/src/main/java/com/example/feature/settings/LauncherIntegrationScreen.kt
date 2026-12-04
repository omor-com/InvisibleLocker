package com.example.feature.settings

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.core.model.LauncherMode
import com.example.ui.components.MonochromeCard
import com.example.ui.components.MonochromeOutlinedButton
import com.example.ui.components.MonochromePrimaryButton
import com.example.ui.components.StatusChip
import com.example.ui.theme.LocalMonochromePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherIntegrationScreen(
    currentMode: LauncherMode,
    capabilities: CapabilityReport,
    language: AppLanguage,
    onSelectLauncherMode: (LauncherMode) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalMonochromePalette.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBn = language == AppLanguage.BENGALI

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { _ ->
        onRefresh()
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(strings.launcherIntegration) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("launcher_integration_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    MonochromeCard(elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Home, contentDescription = null, tint = palette.primaryText)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isBn) "হোম লঞ্চার অবস্থা" else "Default Home Status",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText,
                                )
                            }
                            StatusChip(
                                label = if (capabilities.customLauncherDefault) "Invisible Home Active" else "System Launcher",
                                icon = if (capabilities.customLauncherDefault) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                inverted = capabilities.customLauncherDefault,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isBn) {
                                "অ্যাক্সেসিবিলিটি সার্ভিস আপনার বর্তমান ফোনের লঞ্চার থেকে অ্যাপের আইকন মুছে ফেলতে পারে না। আইকন লুকাতে চাইলে ইনভিজিবল লকারের ঐচ্ছিক মোড B হোম লঞ্চার ব্যবহার করতে পারেন।"
                            } else {
                                "AccessibilityService cannot remove icons from third-party launchers. Choose Mode A to keep your current launcher with launch blocking, or optionally adopt Mode B's lightweight monochrome Home launcher to hide active vault apps from your Home drawer."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                    }
                }

                LauncherMode.entries.forEach { mode ->
                    item(key = mode.name) {
                        val selected = currentMode == mode
                        Surface(
                            onClick = { onSelectLauncherMode(mode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("launcher_mode_${mode.name.lowercase()}"),
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) palette.elevatedSurface else palette.surface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) palette.primaryText else palette.divider,
                            ),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isBn) mode.titleBn else mode.titleEn,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.primaryText,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatusChip(
                                        label = if (selected) "Selected" else "Available",
                                        icon = Icons.Outlined.CheckCircle,
                                        inverted = selected,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isBn) mode.descriptionBn else mode.descriptionEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryText,
                                )
                            }
                        }
                    }
                }

                item {
                    MonochromeCard {
                        Text(
                            text = if (isBn) "ডিফল্ট হোম পরিবর্তন করুন" else "Set or Switch Default Home Launcher",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primaryText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBn) {
                                "আপনি যেকোনো সময় Android Home Settings থেকে আপনার আগের ডিফল্ট লঞ্চারে ফিরে যেতে পারবেন।"
                            } else {
                                "You can switch freely between Invisible Locker Home and your original launcher at any time via Android Home Settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        MonochromePrimaryButton(
                            text = if (isBn) "হোম লঞ্চার নির্বাচন করুন" else "Open Default Home Chooser",
                            icon = Icons.Outlined.Home,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val rm = context.getSystemService(RoleManager::class.java)
                                    if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                                        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                                        return@MonochromePrimaryButton
                                    }
                                }
                                runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("choose_default_home_button"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "সিস্টেম হোম সেটিংস খুলুন" else "Open System Home Settings",
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeOutlinedButton(
                            text = if (isBn) "অবস্থা যাচাই করুন" else "Refresh Status",
                            icon = Icons.Outlined.Refresh,
                            onClick = onRefresh,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
