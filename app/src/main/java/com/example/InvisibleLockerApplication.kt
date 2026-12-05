package com.example

import android.app.Application
import com.example.core.database.InvisibleLockerDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.example.core.datastore.UserPreferencesRepository
import com.example.core.time.Clock
import com.example.core.time.SystemClockImpl
import com.example.data.repository.RoomPermissionStatusRepository
import com.example.data.repository.RoomSessionRepository
import com.example.data.repository.RoomVaultRepository
import com.example.domain.repository.PermissionStatusRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.VaultRepository
import com.example.platform.alarms.AndroidTimerScheduler
import com.example.platform.alarms.TimerScheduler
import com.example.platform.devicepolicy.AndroidCapabilityChecker
import com.example.platform.devicepolicy.AndroidPackageEnforcementController
import com.example.platform.devicepolicy.CapabilityChecker
import com.example.platform.devicepolicy.PackageEnforcementController
import com.example.platform.notifications.AndroidNotificationController
import com.example.platform.notifications.NotificationController
import com.example.platform.packages.AndroidInstalledAppRepository
import com.example.platform.packages.InstalledAppRepository
import com.example.platform.restoration.AndroidSessionKeepAliveController
import com.example.platform.restoration.SessionCoordinator
import com.example.platform.restoration.SessionKeepAliveController

class AppContainer(application: Application) {
    val clock: Clock = SystemClockImpl()
    val database: InvisibleLockerDatabase = InvisibleLockerDatabase.getInstance(application)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)
    val vaultRepository: VaultRepository = RoomVaultRepository(
        vaultDao = database.vaultDao(),
        sessionDao = database.lockSessionDao(),
        clock = clock,
    )
    val sessionRepository: SessionRepository = RoomSessionRepository(
        sessionDao = database.lockSessionDao(),
    )
    val permissionStatusRepository: PermissionStatusRepository = RoomPermissionStatusRepository(
        dao = database.permissionStatusDao(),
    )
    val installedAppRepository: InstalledAppRepository = AndroidInstalledAppRepository(application)
    val capabilityChecker: CapabilityChecker = AndroidCapabilityChecker(
        context = application,
        clock = clock,
    )
    val enforcementController: PackageEnforcementController = AndroidPackageEnforcementController(
        context = application,
        installedAppRepository = installedAppRepository,
        capabilityChecker = capabilityChecker,
    )
    val timerScheduler: TimerScheduler = AndroidTimerScheduler(application)
    val notificationController: NotificationController = AndroidNotificationController(application)
    val keepAliveController: SessionKeepAliveController = AndroidSessionKeepAliveController(application)
    val sessionCoordinator: SessionCoordinator = SessionCoordinator(
        vaultRepository = vaultRepository,
        sessionRepository = sessionRepository,
        capabilityChecker = capabilityChecker,
        enforcementController = enforcementController,
        timerScheduler = timerScheduler,
        notificationController = notificationController,
        permissionStatusRepository = permissionStatusRepository,
        preferencesRepository = preferencesRepository,
        keepAliveController = keepAliveController,
        clock = clock,
    )
}

class InvisibleLockerApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationController.ensureChannel()
        appScope.launch {
            runCatching {
                container.sessionCoordinator.reconcileActiveSessions()
            }
        }
    }
}
