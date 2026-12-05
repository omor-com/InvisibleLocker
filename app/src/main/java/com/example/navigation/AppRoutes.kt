package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
object OnboardingRoute

@Serializable
object HomeRoute

@Serializable
object VaultsRoute

@Serializable
data class VaultDetailRoute(val vaultId: String)

@Serializable
data class AppSelectionRoute(val vaultId: String)

@Serializable
data class TimerSetupRoute(val vaultId: String)

@Serializable
data class ActiveLockedRoute(val sessionId: String)

@Serializable
object HistoryRoute

@Serializable
object SettingsRoute

@Serializable
object PermissionCenterRoute

@Serializable
object BackgroundReliabilityRoute

@Serializable
object LauncherIntegrationRoute

@Serializable
object UninstallProtectionRoute

@Serializable
object PrivacyPolicyRoute

@Serializable
object TermsRoute

@Serializable
object DeveloperSupportRoute
