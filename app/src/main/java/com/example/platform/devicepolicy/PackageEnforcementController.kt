package com.example.platform.devicepolicy

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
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
    fun applyLock(packageName: String, mode: EnforcementMode): PackageStateApplyResult
    fun restoreLock(
        packageName: String,
        mode: EnforcementMode,
        originalState: String,
    ): PackageStateRestoreResult
    fun isAuthorityIntact(mode: EnforcementMode): Boolean
}

class AndroidPackageEnforcementController(
    private val context: Context,
    private val installedAppRepository: InstalledAppRepository,
) : PackageEnforcementController {

    private val dpm: DevicePolicyManager?
        get() = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    private val adminComponent by lazy { LockerDeviceAdminReceiver.componentName(context) }

    override fun isAuthorityIntact(mode: EnforcementMode): Boolean {
        return when (mode) {
            EnforcementMode.LAUNCHER_VAULT -> true
            EnforcementMode.DEVICE_OWNER_SUSPEND,
            EnforcementMode.DEVICE_OWNER_HIDE,
            -> try {
                dpm?.isDeviceOwnerApp(context.packageName) == true
            } catch (_: Exception) {
                false
            }
        }
    }

    override fun applyLock(packageName: String, mode: EnforcementMode): PackageStateApplyResult {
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

        return when (mode) {
            EnforcementMode.LAUNCHER_VAULT -> {
                if (!isPackageInstalled(packageName)) {
                    PackageStateApplyResult(
                        packageName = packageName,
                        originalState = "MISSING",
                        changedState = "NONE",
                        verified = false,
                        status = PackageOperationStatus.MISSING,
                        errorCode = "PACKAGE_NOT_FOUND",
                    )
                } else {
                    PackageStateApplyResult(
                        packageName = packageName,
                        originalState = STATE_IN_APP_VISIBLE,
                        changedState = STATE_IN_APP_HIDDEN,
                        verified = true,
                        status = PackageOperationStatus.LOCKED,
                    )
                }
            }

            EnforcementMode.DEVICE_OWNER_SUSPEND -> applyDeviceOwnerSuspend(packageName)
            EnforcementMode.DEVICE_OWNER_HIDE -> applyDeviceOwnerHide(packageName)
        }
    }

    override fun restoreLock(
        packageName: String,
        mode: EnforcementMode,
        originalState: String,
    ): PackageStateRestoreResult {
        if (originalState == "NONE" || originalState == "PROTECTED" || originalState == "CONFLICT") {
            // Never reverse a state this session did not legitimately modify.
            return PackageStateRestoreResult(
                packageName = packageName,
                verified = true,
                status = PackageOperationStatus.RESTORED,
            )
        }

        return when (mode) {
            EnforcementMode.LAUNCHER_VAULT -> {
                if (!isPackageInstalled(packageName)) {
                    PackageStateRestoreResult(
                        packageName = packageName,
                        verified = true,
                        status = PackageOperationStatus.MISSING,
                        errorCode = "PACKAGE_UNINSTALLED",
                    )
                } else {
                    PackageStateRestoreResult(
                        packageName = packageName,
                        verified = true,
                        status = PackageOperationStatus.RESTORED,
                    )
                }
            }

            EnforcementMode.DEVICE_OWNER_SUSPEND -> restoreDeviceOwnerSuspend(packageName, originalState)
            EnforcementMode.DEVICE_OWNER_HIDE -> restoreDeviceOwnerHide(packageName, originalState)
        }
    }

    private fun applyDeviceOwnerSuspend(packageName: String): PackageStateApplyResult {
        val manager = dpm ?: return failureResult(packageName, "DPM_UNAVAILABLE")
        if (!isAuthorityIntact(EnforcementMode.DEVICE_OWNER_SUSPEND)) {
            return failureResult(packageName, "NOT_DEVICE_OWNER")
        }

        return try {
            val alreadySuspended = manager.isPackageSuspended(adminComponent, packageName)
            if (alreadySuspended) {
                // Critical safety rule: never modify or later unsuspend a package suspended by another policy.
                return PackageStateApplyResult(
                    packageName = packageName,
                    originalState = "CONFLICT",
                    changedState = "NONE",
                    verified = false,
                    status = PackageOperationStatus.CONFLICT,
                    errorCode = "ALREADY_SUSPENDED_EXTERNAL",
                )
            }
            val failed = manager.setPackagesSuspended(adminComponent, arrayOf(packageName), true)
            if (failed.contains(packageName)) {
                return failureResult(packageName, "DPM_SUSPEND_REJECTED")
            }
            val verifiedSuspended = manager.isPackageSuspended(adminComponent, packageName)
            if (!verifiedSuspended) {
                return failureResult(packageName, "SUSPEND_NOT_VERIFIED")
            }
            PackageStateApplyResult(
                packageName = packageName,
                originalState = STATE_NOT_SUSPENDED,
                changedState = STATE_SUSPENDED,
                verified = true,
                status = PackageOperationStatus.LOCKED,
            )
        } catch (_: PackageManager.NameNotFoundException) {
            PackageStateApplyResult(
                packageName = packageName,
                originalState = "MISSING",
                changedState = "NONE",
                verified = false,
                status = PackageOperationStatus.MISSING,
                errorCode = "PACKAGE_NOT_FOUND",
            )
        } catch (se: SecurityException) {
            failureResult(packageName, "SECURITY_EXCEPTION:${se.javaClass.simpleName}")
        } catch (e: Exception) {
            failureResult(packageName, "EXCEPTION:${e.javaClass.simpleName}")
        }
    }

    private fun restoreDeviceOwnerSuspend(
        packageName: String,
        originalState: String,
    ): PackageStateRestoreResult {
        if (originalState != STATE_NOT_SUSPENDED) {
            return PackageStateRestoreResult(
                packageName = packageName,
                verified = true,
                status = PackageOperationStatus.RESTORED,
            )
        }
        val manager = dpm ?: return PackageStateRestoreResult(
            packageName = packageName,
            verified = false,
            status = PackageOperationStatus.NEEDS_ATTENTION,
            errorCode = "DPM_UNAVAILABLE",
        )
        if (!isAuthorityIntact(EnforcementMode.DEVICE_OWNER_SUSPEND)) {
            return PackageStateRestoreResult(
                packageName = packageName,
                verified = false,
                status = PackageOperationStatus.NEEDS_ATTENTION,
                errorCode = "DEVICE_OWNER_LOST",
            )
        }
        return try {
            val failed = manager.setPackagesSuspended(adminComponent, arrayOf(packageName), false)
            val stillSuspended = manager.isPackageSuspended(adminComponent, packageName)
            if (failed.contains(packageName) || stillSuspended) {
                PackageStateRestoreResult(
                    packageName = packageName,
                    verified = false,
                    status = PackageOperationStatus.STILL_SUSPENDED,
                    errorCode = "UNSUSPEND_VERIFY_FAILED",
                )
            } else {
                PackageStateRestoreResult(
                    packageName = packageName,
                    verified = true,
                    status = PackageOperationStatus.RESTORED,
                )
            }
        } catch (_: PackageManager.NameNotFoundException) {
            PackageStateRestoreResult(
                packageName = packageName,
                verified = true,
                status = PackageOperationStatus.MISSING,
                errorCode = "PACKAGE_UNINSTALLED",
            )
        } catch (e: Exception) {
            PackageStateRestoreResult(
                packageName = packageName,
                verified = false,
                status = PackageOperationStatus.NEEDS_ATTENTION,
                errorCode = "RESTORE_ERROR:${e.javaClass.simpleName}",
            )
        }
    }

    private fun applyDeviceOwnerHide(packageName: String): PackageStateApplyResult {
        val manager = dpm ?: return failureResult(packageName, "DPM_UNAVAILABLE")
        if (!isAuthorityIntact(EnforcementMode.DEVICE_OWNER_HIDE)) {
            return failureResult(packageName, "NOT_DEVICE_OWNER")
        }
        return try {
            val alreadyHidden = manager.isApplicationHidden(adminComponent, packageName)
            if (alreadyHidden) {
                return PackageStateApplyResult(
                    packageName = packageName,
                    originalState = "CONFLICT",
                    changedState = "NONE",
                    verified = false,
                    status = PackageOperationStatus.CONFLICT,
                    errorCode = "ALREADY_HIDDEN_EXTERNAL",
                )
            }
            val success = manager.setApplicationHidden(adminComponent, packageName, true)
            val verifiedHidden = manager.isApplicationHidden(adminComponent, packageName)
            if (!success || !verifiedHidden) {
                return failureResult(packageName, "HIDE_NOT_VERIFIED")
            }
            PackageStateApplyResult(
                packageName = packageName,
                originalState = STATE_NOT_HIDDEN,
                changedState = STATE_HIDDEN,
                verified = true,
                status = PackageOperationStatus.LOCKED,
            )
        } catch (_: Exception) {
            failureResult(packageName, "HIDE_EXCEPTION")
        }
    }

    private fun restoreDeviceOwnerHide(
        packageName: String,
        originalState: String,
    ): PackageStateRestoreResult {
        if (originalState != STATE_NOT_HIDDEN) {
            return PackageStateRestoreResult(
                packageName = packageName,
                verified = true,
                status = PackageOperationStatus.RESTORED,
            )
        }
        val manager = dpm ?: return PackageStateRestoreResult(
            packageName = packageName,
            verified = false,
            status = PackageOperationStatus.NEEDS_ATTENTION,
            errorCode = "DPM_UNAVAILABLE",
        )
        if (!isAuthorityIntact(EnforcementMode.DEVICE_OWNER_HIDE)) {
            return PackageStateRestoreResult(
                packageName = packageName,
                verified = false,
                status = PackageOperationStatus.NEEDS_ATTENTION,
                errorCode = "DEVICE_OWNER_LOST",
            )
        }
        return try {
            if (!isPackageInstalledEvenIfHidden(packageName)) {
                return PackageStateRestoreResult(
                    packageName = packageName,
                    verified = true,
                    status = PackageOperationStatus.MISSING,
                    errorCode = "PACKAGE_UNINSTALLED",
                )
            }
            val success = manager.setApplicationHidden(adminComponent, packageName, false)
            val stillHidden = manager.isApplicationHidden(adminComponent, packageName)
            if (!success || stillHidden) {
                PackageStateRestoreResult(
                    packageName = packageName,
                    verified = false,
                    status = PackageOperationStatus.NEEDS_ATTENTION,
                    errorCode = "UNHIDE_VERIFY_FAILED",
                )
            } else {
                PackageStateRestoreResult(
                    packageName = packageName,
                    verified = true,
                    status = PackageOperationStatus.RESTORED,
                )
            }
        } catch (_: Exception) {
            PackageStateRestoreResult(
                packageName = packageName,
                verified = false,
                status = PackageOperationStatus.NEEDS_ATTENTION,
                errorCode = "UNHIDE_EXCEPTION",
            )
        }
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            packageManagerGetAppInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isPackageInstalledEvenIfHidden(packageName: String): Boolean {
        return try {
            @Suppress("DEPRECATION")
            val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES
            packageManagerGetAppInfo(packageName, flags)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun packageManagerGetAppInfo(packageName: String, flags: Int) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(flags.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getApplicationInfo(packageName, flags)
        }
    }

    private fun failureResult(packageName: String, errorCode: String): PackageStateApplyResult {
        return PackageStateApplyResult(
            packageName = packageName,
            originalState = "NONE",
            changedState = "NONE",
            verified = false,
            status = PackageOperationStatus.FAILED,
            errorCode = errorCode,
        )
    }

    companion object {
        const val STATE_IN_APP_VISIBLE = "IN_APP_VISIBLE"
        const val STATE_IN_APP_HIDDEN = "IN_APP_HIDDEN"
        const val STATE_NOT_SUSPENDED = "NOT_SUSPENDED"
        const val STATE_SUSPENDED = "SUSPENDED"
        const val STATE_NOT_HIDDEN = "NOT_HIDDEN"
        const val STATE_HIDDEN = "HIDDEN"
    }
}
