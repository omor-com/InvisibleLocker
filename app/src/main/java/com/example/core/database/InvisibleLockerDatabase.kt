package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.LockSessionDao
import com.example.data.dao.VaultDao
import com.example.data.entity.LockSessionEntity
import com.example.data.entity.SessionAppResultEntity
import com.example.data.entity.VaultAppEntity
import com.example.data.entity.VaultEntity

@Database(
    entities = [
        VaultEntity::class,
        VaultAppEntity::class,
        LockSessionEntity::class,
        SessionAppResultEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class InvisibleLockerDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao
    abstract fun lockSessionDao(): LockSessionDao

    companion object {
        private const val DATABASE_NAME = "invisible_locker.db"

        @Volatile
        private var INSTANCE: InvisibleLockerDatabase? = null

        // Placeholder baseline migration path for future schema upgrades without destructive fallback.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // No-op baseline anchor for future additive schema changes.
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
