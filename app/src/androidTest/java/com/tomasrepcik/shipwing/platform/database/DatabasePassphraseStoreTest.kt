package com.tomasrepcik.shipwing.platform.database

import android.content.ContextWrapper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.EncryptionKey
import com.tomasrepcik.shipwing.testing.InMemoryEncryptionKeyProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabasePassphraseStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "test-${UUID.randomUUID()}.db"
    private val context = object : ContextWrapper(app) {
        override fun getDatabasePath(name: String): File = app.getDatabasePath(this@DatabasePassphraseStoreTest.name)
    }
    private val file = File(app.cacheDir, "$name.preferences_pb")
    private val dispatchers = DefaultDispatchersProvider()
    private val job = Job()
    private val records = PreferenceDataStoreFactory.create(scope = CoroutineScope(job + dispatchers.io)) { file }
    private val keys = InMemoryEncryptionKeyProvider()
    private val store = DatabasePassphraseStore(context, DataEncryption(keys), dispatchers, records)
    private val factory = ShipWingDatabaseFactory(context, store)

    @After
    fun cleanUp() {
        runBlocking { job.cancelAndJoin() }
        app.deleteDatabase(name)
        file.delete()
    }

    @Test
    fun givenExistingDatabaseWhenPassphraseRecordIsLostThenNothingIsReplaced() = runBlocking {
        // GIVEN
        val database = (factory.create() as AppResult.Success).value
        database.close()
        val databaseFile = app.getDatabasePath(name)
        val original = databaseFile.readBytes()
        records.edit { it.clear() }
        keys.delete(EncryptionKey.DATABASE_PASSPHRASE)

        // WHEN
        val opened = factory.create()

        // THEN
        assertEquals(AppErrorCode.STORAGE, (opened as AppResult.Failure).error.code)
        val remaining = records.data.first().asMap()
        assertTrue(remaining.isEmpty())
        assertFalse(keys.contains(EncryptionKey.DATABASE_PASSPHRASE))
        assertTrue(original.contentEquals(databaseFile.readBytes()))
    }

    @Test
    fun givenNewStorageWhenTheDatabaseClosesThenTheFileHasNoPlaintextHeaderOrSchema() {
        // GIVEN
        val database = (factory.create() as AppResult.Success).value

        // WHEN
        database.close()
        val contents = app.getDatabasePath(name).readBytes().decodeToString()

        // THEN
        assertTrue(contents.isNotEmpty())
        assertFalse(contents.startsWith("SQLite format 3"))
        assertFalse(contents.contains("shipwing_settings"))
    }

    @Test
    fun givenEncryptedDatabaseWhenReopenedThenItKeepsItsDataAndRejectsAMissingKey() {
        // GIVEN
        val database = (factory.create() as AppResult.Success).value
        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO shipwing_settings (`key`, value) VALUES ('theme_mode', 'DARK')",
        )
        database.close()

        // WHEN
        val reopened = (factory.create() as AppResult.Success).value

        // THEN
        try {
            assertThemeRestored(reopened)
        } finally {
            reopened.close()
        }
        keys.delete(EncryptionKey.DATABASE_PASSPHRASE)
        assertTrue(factory.create() is AppResult.Failure)
        assertFalse(keys.contains(EncryptionKey.DATABASE_PASSPHRASE))
    }

    private fun assertThemeRestored(database: ShipWingDatabase) {
        val reader = database.openHelper.readableDatabase
        reader.query("SELECT value FROM shipwing_settings").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("DARK", cursor.getString(0))
        }
    }
}
