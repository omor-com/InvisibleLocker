package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.LockSessionDao
import com.example.data.dao.PermissionStatusDao
import com.example.data.dao.VaultDao
import com.example.data.entity.LockSessionEntity
import com.example.data.entity.PermissionStatusEntity
import com.example.data.entity.SessionAppResultEntity
import com.example.data.entity.VaultAppEntity
import com.example.data.entity.VaultEntity

@Database(
    entities = [
        VaultEntity::class,
        VaultAppEntity::class,
        LockSessionEntity::class,
        SessionAppResultEntity::class,
        PermissionStatusEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class InvisibleLockerDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao
    abstract fun lockSessionDao(): LockSessionDao
    abstract fun permissionStatusDao(): PermissionStatusDao

    companion object {
        private const val DATABASE_NAME = "invisible_locker.db"

        @Volatile
        private var INSTANCE: InvisibleLockerDatabase? = null

        /**
         * Preserves all V1 vaults, vault apps, sessions, and session results when upgrading from V1 -> V2.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vault_apps ADD COLUMN addedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("DROP INDEX IF EXISTS index_vault_apps_packageName")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vault_apps_vaultId ON vault_apps(vaultId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vault_apps_packageName ON vault_apps(packageName)")

                db.execSQL("ALTER TABLE lock_sessions ADD COLUMN scheduledStartEpochMillis INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lock_sessions_vaultId ON lock_sessions(vaultId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lock_sessions_status ON lock_sessions(status)")

                db.execSQL("ALTER TABLE session_app_results ADD COLUMN blockingStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE session_app_results ADD COLUMN restorationStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE session_app_results ADD COLUMN lastCheckedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_session_app_results_sessionId ON session_app_results(sessionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_session_app_results_packageName ON session_app_results(packageName)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS permission_statuses (
                        id TEXT NOT NULL PRIMARY KEY,
                        permissionName TEXT NOT NULL,
                        currentStatus TEXT NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): InvisibleLockerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InvisibleLockerDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
