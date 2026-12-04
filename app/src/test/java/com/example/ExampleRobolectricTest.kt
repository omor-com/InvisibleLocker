package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.InvisibleLockerDatabase
import com.example.core.time.SystemClockImpl
import com.example.data.repository.RoomVaultRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun `vault repository enforces single vault membership per package`() = runTest {
        val repo = RoomVaultRepository(
            vaultDao = database.vaultDao(),
            sessionDao = database.lockSessionDao(),
            clock = SystemClockImpl(),
        )
        val v1 = repo.createVault("Focus A").getOrThrow()
        val v2 = repo.createVault("Focus B").getOrThrow()

        assertTrue(repo.setVaultApps(v1.id, listOf("com.example.social" to "Social")).isSuccess)
        val conflict = repo.setVaultApps(v2.id, listOf("com.example.social" to "Social"))
        assertTrue(conflict.isFailure)

        // Cannot delete non-empty vault
        assertTrue(repo.deleteEmptyVault(v1.id).isFailure)
        // Can delete empty vault
        assertTrue(repo.deleteEmptyVault(v2.id).isSuccess)
    }
}
