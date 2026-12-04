package com.example.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.model.CapabilityReport
import com.example.feature.LockerViewModel
import com.example.feature.appselection.AppSelectionScreen
import com.example.feature.dashboard.HomeScreen
import com.example.feature.history.HistoryScreen
import com.example.feature.locked.ActiveLockedScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.settings.CapabilityStatusScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.timer.TimerSetupScreen
import com.example.feature.vaults.VaultDetailScreen
import com.example.feature.vaults.VaultListScreen
import com.example.ui.components.MonochromeDivider
import com.example.ui.theme.LocalMonochromePalette

private data class TopLevelTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(HomeRoute, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelTab(VaultsRoute, "Vaults", Icons.Filled.Folder, Icons.Outlined.Folder, "nav_vaults"),
    TopLevelTab(HistoryRoute, "History", Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    TopLevelTab(SettingsRoute, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@Composable
fun InvisibleLockerAppRoot(
    viewModel: LockerViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val palette = LocalMonochromePalette.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val capabilities = state.capabilityReport ?: CapabilityReport(
        ordinaryLauncherHidingAvailable = true,
        deviceOwnerAvailable = false,
        packageSuspensionAvailable = false,
        applicationHidingAvailable = false,
        exactAlarmAccessAvailable = false,
        bootRecoveryAvailable = true,
        notificationsGranted = false,
        batteryOptimizationIgnored = false,
        unsupportedReasons = emptyList(),
    )

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(state.preferences.onboardingCompleted) {
        if (state.preferences.onboardingCompleted && state.installedApps.isEmpty()) {
            viewModel.loadInstalledApps()
        }
    }

    if (!state.preferences.onboardingCompleted) {
        OnboardingScreen(
            capabilities = capabilities,
            initialMode = state.preferences.preferredEnforcementMode,
            onRefreshCapabilities = viewModel::refreshCapabilities,
            onComplete = { chosenMode ->
                viewModel.completeOnboarding(chosenMode)
            },
        )
        return
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = currentDestination?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<VaultsRoute>() ||
            dest.hasRoute<HistoryRoute>() ||
            dest.hasRoute<SettingsRoute>()
    } ?: true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = isTopLevel && maxWidth >= 600.dp

        Scaffold(
            containerColor = palette.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar(
                        containerColor = palette.surface,
                        contentColor = palette.primaryText,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = when (tab.route) {
                                HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                VaultsRoute -> currentDestination?.hasRoute<VaultsRoute>() == true
                                HistoryRoute -> currentDestination?.hasRoute<HistoryRoute>() == true
                                SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.background,
                                    selectedTextColor = palette.primaryText,
                                    indicatorColor = palette.primaryText,
                                    unselectedIconColor = palette.secondaryText,
                                    unselectedTextColor = palette.secondaryText,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(palette.background),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = palette.surface,
                        contentColor = palette.primaryText,
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = when (tab.route) {
                                HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                VaultsRoute -> currentDestination?.hasRoute<VaultsRoute>() == true
                                HistoryRoute -> currentDestination?.hasRoute<HistoryRoute>() == true
                                SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = palette.background,
                                    selectedTextColor = palette.primaryText,
                                    indicatorColor = palette.primaryText,
                                    unselectedIconColor = palette.secondaryText,
                                    unselectedTextColor = palette.secondaryText,
                                ),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(palette.divider),
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            state = state,
                            onCreateVault = { name ->
                                viewModel.createVault(name) { createdId ->
                                    navController.navigate(VaultDetailRoute(createdId))
                                }
                            },
                            onViewVaults = {
                                navController.navigate(VaultsRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenActiveSession = { sessionId ->
                                navController.navigate(ActiveLockedRoute(sessionId))
                            },
                            onRetryRestoration = viewModel::retryRestoration,
                            onLaunchApp = viewModel::launchAllowedApp,
                        )
                    }

                    composable<VaultsRoute> {
                        VaultListScreen(
                            vaults = state.vaults,
                            nowEpochMillis = state.nowEpochMillis,
                            onCreateVault = { name ->
                                viewModel.createVault(name) { createdId ->
                                    navController.navigate(VaultDetailRoute(createdId))
                                }
                            },
                            onRenameVault = viewModel::renameVault,
                            onDeleteVault = viewModel::deleteEmptyVault,
                            onOpenVault = { vaultId ->
                                navController.navigate(VaultDetailRoute(vaultId))
                            },
                            onOpenLockedSession = { sessionId ->
                                navController.navigate(ActiveLockedRoute(sessionId))
                            },
                        )
                    }

                    composable<VaultDetailRoute> { entry ->
                        val route = entry.toRoute<VaultDetailRoute>()
                        val vault = state.vaults.firstOrNull { it.id == route.vaultId }
                        VaultDetailScreen(
                            vault = vault,
                            capabilities = capabilities,
                            preferredMode = state.preferences.preferredEnforcementMode,
                            onBack = { navController.popBackStack() },
                            onAddApps = {
                                navController.navigate(AppSelectionRoute(route.vaultId))
                            },
                            onRemoveApp = { pkg ->
                                viewModel.removeAppFromVault(route.vaultId, pkg)
                            },
                            onStartTimer = {
                                navController.navigate(TimerSetupRoute(route.vaultId))
                            },
                            onOpenLockedSession = { sessionId ->
                                navController.navigate(ActiveLockedRoute(sessionId))
                            },
                        )
                    }

                    composable<AppSelectionRoute> { entry ->
                        val route = entry.toRoute<AppSelectionRoute>()
                        val vault = state.vaults.firstOrNull { it.id == route.vaultId }
                        AppSelectionScreen(
                            vault = vault,
                            installedApps = state.installedApps,
                            isLoadingApps = state.isLoadingApps,
                            onRefreshApps = viewModel::loadInstalledApps,
                            onBack = { navController.popBackStack() },
                            onSaveSelection = { selected ->
                                viewModel.saveVaultAppSelection(route.vaultId, selected) {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }

                    composable<TimerSetupRoute> { entry ->
                        val route = entry.toRoute<TimerSetupRoute>()
                        val vault = state.vaults.firstOrNull { it.id == route.vaultId }
                        TimerSetupScreen(
                            vault = vault,
                            capabilities = capabilities,
                            defaultTimerMinutes = state.preferences.defaultTimerMinutes,
                            preferredMode = state.preferences.preferredEnforcementMode,
                            nowEpochMillis = state.nowEpochMillis,
                            onBack = { navController.popBackStack() },
                            onStartConfirmed = { durationMinutes, mode ->
                                viewModel.startLockSession(route.vaultId, durationMinutes, mode) { sessionId ->
                                    navController.navigate(ActiveLockedRoute(sessionId)) {
                                        popUpTo(VaultsRoute)
                                    }
                                }
                            },
                        )
                    }

                    composable<ActiveLockedRoute> { entry ->
                        val route = entry.toRoute<ActiveLockedRoute>()
                        val session = state.sessions.firstOrNull { it.id == route.sessionId }
                        ActiveLockedScreen(
                            session = session,
                            nowEpochMillis = state.nowEpochMillis,
                            onBack = { navController.popBackStack() },
                            onRetryRestoration = viewModel::retryRestoration,
                        )
                    }

                    composable<HistoryRoute> {
                        HistoryScreen(
                            sessions = state.sessions,
                            onRetryRestoration = viewModel::retryRestoration,
                            onOpenActiveSession = { sessionId ->
                                navController.navigate(ActiveLockedRoute(sessionId))
                            },
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            preferences = state.preferences,
                            capabilities = capabilities,
                            onSelectTheme = viewModel::setThemePreference,
                            onSelectDefaultMinutes = viewModel::setDefaultTimerMinutes,
                            onToggleNotifications = viewModel::setNotificationsEnabled,
                            onOpenCapabilities = { navController.navigate(CapabilityStatusRoute) },
                            onBuildDiagnosticReport = viewModel::buildDiagnosticReport,
                            onRefreshCapabilities = viewModel::refreshCapabilities,
                        )
                    }

                    composable<CapabilityStatusRoute> {
                        CapabilityStatusScreen(
                            capabilities = capabilities,
                            onRefresh = viewModel::refreshCapabilities,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}
