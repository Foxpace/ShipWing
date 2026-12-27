package com.tomasrepcik.shipwing.platform.database

import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.withDatabase
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseStartupTest {
    @Test
    fun givenChangedSchemaWhenOpenedThenStorageIsRecreatedAndUsable() {
        // GIVEN
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val passphrase = ByteArray(32) { it.toByte() }
        for (change in listOf("PRAGMA user_version = 8", "PRAGMA user_version = 10",
            "UPDATE room_master_table SET identity_hash = 'old-schema'")) {
            val name = "startup-${UUID.randomUUID()}.db"
            try {
                verifyChangedSchemaIsRecreated(context, name, passphrase, change)
            } finally {
                context.deleteDatabase(name)
            }
        }
    }

    @Test
    fun givenOpenWriterWhenAnotherConnectionReadsThenBothPassphrasesAreCleared() {
        // GIVEN
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "readers-${UUID.randomUUID()}.db"
        val reader = Executors.newSingleThreadExecutor()
        val passphrases = mutableListOf<ByteArray>()
        val opened = openCompatibleDatabase(context, name) {
            val passphrase = ByteArray(32) { it.toByte() }
            passphrases.add(passphrase)
            AppResult.Success(passphrase)
        }

        // WHEN
        val count = try {
            readDuringTransaction(opened.requireDatabase(), reader)
        } finally {
            reader.shutdownNow()
            context.deleteDatabase(name)
        }

        // THEN
        assertEquals(0, count)
        assertTrue(passphrases.size >= 2)
        assertTrue(passphrases.all { it.contentEquals(ByteArray(32)) })
    }

    private fun readDuringTransaction(database: ShipWingDatabase, reader: java.util.concurrent.ExecutorService): Int {
        return database.withDatabase { opened ->
            val writer = opened.openHelper.writableDatabase
            if (!writer.isWriteAheadLoggingEnabled) writer.enableWriteAheadLogging()
            writer.beginTransactionNonExclusive()
            try {
                countAccounts(reader, writer)
            } finally {
                writer.endTransaction()
            }
        }
    }

    private fun countAccounts(
        reader: java.util.concurrent.ExecutorService,
        database: androidx.sqlite.db.SupportSQLiteDatabase,
    ): Int {
        val count = reader.submit<Int> {
            database.query("SELECT COUNT(*) FROM accounts").use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
        }
        return count.get(30, TimeUnit.SECONDS)
    }

    @Test
    fun givenWrongEncryptionKeyWhenOpenedThenExistingDatabaseIsPreserved() {
        // GIVEN
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "startup-${UUID.randomUUID()}.db"
        val passphrase = ByteArray(32) { it.toByte() }
        try {
            verifyWrongEncryptionKeyPreservesDatabase(context, name, passphrase)
        } finally {
            context.deleteDatabase(name)
        }
    }
}

private fun verifyChangedSchemaIsRecreated(
    context: android.content.Context,
    name: String,
    passphrase: ByteArray,
    schemaChange: String,
) {
    openTestDatabase(context, name, passphrase).requireDatabase().withDatabase { database ->
        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO shipwing_settings (`key`, value) VALUES ('theme_mode', 'DARK')",
        )
        database.openHelper.writableDatabase.execSQL(schemaChange)
    }

    // WHEN
    openTestDatabase(context, name, passphrase).requireDatabase().withDatabase { database ->
        // THEN
        val opened = database.openHelper.writableDatabase
        opened.query("SELECT count(*) FROM shipwing_settings").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }
}

private fun verifyWrongEncryptionKeyPreservesDatabase(
    context: android.content.Context,
    name: String,
    passphrase: ByteArray,
) {
    openTestDatabase(context, name, passphrase).requireDatabase().close()

    // WHEN
    val result = openTestDatabase(context, name, ByteArray(32) { 99 })

    // THEN
    assertTrue(result is AppResult.Failure)
    assertTrue(context.getDatabasePath(name).exists())
    openTestDatabase(context, name, passphrase).requireDatabase().close()
}

private fun openTestDatabase(context: android.content.Context, name: String, passphrase: ByteArray) =
    openCompatibleDatabase(context, name) { AppResult.Success(passphrase.copyOf()) }

private fun AppResult<ShipWingDatabase>.requireDatabase(): ShipWingDatabase =
    (this as AppResult.Success).value
