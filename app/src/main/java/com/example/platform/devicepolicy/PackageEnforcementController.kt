package com.example.platform.devicepolicy

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.platform.packages.InstalledAppRepository

data class PackageStateApplyResult(
    val packageName: String,
    val originalState: String,
    val changedState: String,
    val verified: Boolean,
    val status: PackageOperationStatus,
    val errorCode: String? = null,
)

data class PackageStateRestoreResult(
    val packageName: String,
    val verified: Boolean,
    val status: PackageOperationStatus,
    val errorCode: String? = null,
)

interface PackageEnforcementController {
    fun applyBlock(packageName: String, mode: EnforcementMode): PackageStateApplyResult
    fun restoreBlock(
        packageName: String,
        mode: EnforcementMode,
        originalState: String,
    ): PackageStateRestoreResult
    fun isProtectionHealthy(mode: EnforcementMode): Boolean
}

/**
 * V2 enforcement controller using legitimate AccessibilityService app-launch blocking
 * and optional Invisible Locker Home launcher visibility — without Device Owner or Device Admin.
 */
class AndroidPackageEnforcementController(
    private val context: Context,
    private val installedAppRepository: InstalledAppRepository,
    private val capabilityChecker: CapabilityChecker,
) : PackageEnforcementController {

    override fun isProtectionHealthy(mode: EnforcementMode): Boolean {
        val capabilities = capabilityChecker.inspectCapabilities()
        return when (mode) {
            EnforcementMode.ACCESSIBILITY_BLOCK -> capabilities.accessibilityServiceEnabled
            EnforcementMode.LAUNCHER_AND_ACCESSIBILITY ->
                capabilities.accessibilityServiceEnabled || capabilities.customLauncherDefault
        }
    }

    override fun applyBlock(packageName: String, mode: EnforcementMode): PackageStateApplyResult {
        val protectedReason = installedAppRepository.getProtectedPackageReason(packageName)
        if (protectedReason != null) {
            return PackageStateApplyResult(
                packageName = packageName,
                originalState = "PROTECTED",
                changedState = "NONE",
                verified = false,
                status = PackageOperationStatus.FAILED,
                errorCode = "PROTECTED_PACKAGE",
            )
        }

        if (!isPackageInstalled(packageName)) {
            return PackageStateApplyResult(
                packageName = packageName,
                originalState = "MISSING",
                changedState = "NONE",
                verified = false,
                status = PackageOperationStatus.MISSING,
                errorCode = "PACKAGE_NOT_FOUND",
            )
        }

        val changedState = when (mode) {
            EnforcementMode.ACCESSIBILITY_BLOCK -> STATE_ACCESSIBILITY_BLOCKED
            EnforcementMode.LAUNCHER_AND_ACCESSIBILITY -> STATE_LAUNCHER_AND_ACCESSIBILITY_BLOCKED
        }

        return PackageStateApplyResult(
            packageName = packageName,
            originalState = STATE_VISIBLE_UNBLOCKED,
            changedState = changedState,
            verified = true,
            status = PackageOperationStatus.BLOCKED_IN_SESSION,
        )
    }

    override fun restoreBlock(
        packageName: String,
        mode: EnforcementMode,
        originalState: String,
    ): PackageStateRestoreResult {
        if (!isPackageInstalled(packageName)) {
            return PackageStateRestoreResult(
                packageName = packageName,
                verified = true,
                status = PackageOperationStatus.MISSING,
                errorCode = "PACKAGE_UNINSTALLED",
            )
        }
        return PackageStateRestoreResult(
            packageName = packageName,
            verified = true,
            status = PackageOperationStatus.RESTORED,
        )
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val STATE_VISIBLE_UNBLOCKED = "VISIBLE_UNBLOCKED"
        const val STATE_ACCESSIBILITY_BLOCKED = "ACCESSIBILITY_BLOCKED"
        const val STATE_LAUNCHER_AND_ACCESSIBILITY_BLOCKED = "LAUNCHER_AND_ACCESSIBILITY_BLOCKED"
    }
}
