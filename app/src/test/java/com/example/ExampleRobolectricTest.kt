package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.InvisibleLockerDatabase
import com.example.core.model.EnforcementMode
import com.example.core.model.SessionStatus
import com.example.core.time.SystemClockImpl
import com.example.data.repository.RoomSessionRepository
import com.example.data.repository.RoomVaultRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: InvisibleLockerDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, InvisibleLockerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Invisible Locker", appName)
    }

    @Test
    fun `vault repository supports multi-vault assignment and non-empty deletion when unlocked`() = runTest {
        val repo = RoomVaultRepository(
            vaultDao = database.vaultDao(),
            sessionDao = database.lockSessionDao(),
            clock = SystemClockImpl(),
        )
        val v1 = repo.createVault("Focus A").getOrThrow()
        val v2 = repo.createVault("Focus B").getOrThrow()

        assertTrue(repo.setVaultApps(v1.id, listOf("com.example.social" to "Social")).isSuccess)
        // V2 allows the same package across distinct vaults (overlap checked at session start)
        assertTrue(repo.setVaultApps(v2.id, listOf("com.example.social" to "Social")).isSuccess)
        // Both vaults can be deleted when unlocked (whether empty or populated)
        assertTrue(repo.deleteVault(v1.id).isSuccess)
        assertTrue(repo.deleteVault(v2.id).isSuccess)
    }

    @Test
    fun `migration 1 to 2 preserves V1 vaults apps and sessions`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `vaults` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `vault_apps` (`id` TEXT NOT NULL, `vaultId` TEXT NOT NULL, `packageName` TEXT NOT NULL, `appLabelSnapshot` TEXT NOT NULL, `originalState` TEXT NOT NULL, `lockerChangedState` TEXT NOT NULL, `operationStatus` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`vaultId`) REFERENCES `vaults`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_vault_apps_packageName` ON `vault_apps` (`packageName`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `lock_sessions` (`id` TEXT NOT NULL, `vaultId` TEXT NOT NULL, `vaultNameSnapshot` TEXT NOT NULL, `startedAtEpochMillis` INTEGER NOT NULL, `deadlineEpochMillis` INTEGER NOT NULL, `completedAtEpochMillis` INTEGER, `status` TEXT NOT NULL, `enforcementMode` TEXT NOT NULL, `appCount` INTEGER NOT NULL, `errorSummary` TEXT, `lastObservedClockMillis` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `session_app_results` (`id` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `packageName` TEXT NOT NULL, `appLabelSnapshot` TEXT NOT NULL, `originalState` TEXT NOT NULL, `suspendAttempted` INTEGER NOT NULL, `suspendVerified` INTEGER NOT NULL, `restoreAttempted` INTEGER NOT NULL, `restoreVerified` INTEGER NOT NULL, `finalStatus` TEXT NOT NULL, `lastErrorCode` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`sessionId`) REFERENCES `lock_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")

                db.execSQL("INSERT INTO vaults VALUES ('v1', 'Legacy Vault', 100, 100)")
                db.execSQL("INSERT INTO vault_apps VALUES ('va1', 'v1', 'com.example.video', 'Video', 'VISIBLE', 'NONE', 'READY')")
                db.execSQL("INSERT INTO lock_sessions VALUES ('s1', 'v1', 'Legacy Vault', 100, 9999999999999, NULL, 'RECOVERY_REQUIRED', 'LAUNCHER_VAULT', 1, 'old note', 100, 100, 100)")
                db.execSQL("INSERT INTO session_app_results VALUES ('sr1', 's1', 'com.example.video', 'Video', 'VISIBLE', 1, 1, 0, 0, 'LOCKED', NULL, 100)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build(),
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, InvisibleLockerDatabase::class.java, dbName)
            .addMigrations(InvisibleLockerDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        val vaultRepo = RoomVaultRepository(migratedDb.vaultDao(), migratedDb.lockSessionDao(), SystemClockImpl())
        val sessionRepo = RoomSessionRepository(migratedDb.lockSessionDao())

        val vault = vaultRepo.getVault("v1")
        assertNotNull(vault)
        assertEquals("Legacy Vault", vault?.name)
        assertEquals(1, vault?.apps?.size)

        val session = sessionRepo.getSession("s1")
        assertNotNull(session)
        assertEquals(SessionStatus.RECOVERING, session?.status)
        assertEquals(EnforcementMode.ACCESSIBILITY_BLOCK, session?.enforcementMode)

        migratedDb.close()
        context.deleteDatabase(dbName)
    }
}
