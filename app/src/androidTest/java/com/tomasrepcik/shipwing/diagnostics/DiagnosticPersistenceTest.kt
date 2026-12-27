package com.tomasrepcik.shipwing.diagnostics

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.diagnostics.storage.toEntity
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.testing.withDatabase
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticPersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "diagnostics-test-${UUID.randomUUID()}.db"

    @After
    fun removeDatabase() {
        context.deleteDatabase(name)
    }

    @Test
    fun givenEncryptedDiagnosticsWhenReopenedThenRecordsPersistAndExpiredRecordsAreDeleted() = runBlocking {
        // GIVEN
        val passphrase = ByteArray(32) { it.toByte() }
        System.loadLibrary("sqlcipher")
        fun openDatabase() = Room.databaseBuilder(context, ShipWingDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(passphrase.copyOf()))
            .build()
        val snapshot = AppError(AppErrorCode.FORBIDDEN, "secret token").toDiagnosticIssue("openDatabase")
        val expired = SavedDiagnosticIssue("expired", 1L, snapshot)
        val recent = SavedDiagnosticIssue("recent", 2L, snapshot)

        // WHEN
        openDatabase().withDatabase { database ->
            database.diagnosticIssueDao().insert(expired.toEntity())
            database.diagnosticIssueDao().saveAndPrune(recent.toEntity(), 1L)
        }
        openDatabase().withDatabase { database ->
            verifyRetention(database, recent, context.getDatabasePath(name))
        }
    }

    private suspend fun verifyRetention(database: ShipWingDatabase, recent: SavedDiagnosticIssue, file: java.io.File) {
        val rows = database.diagnosticIssueDao().observeIssues().first()

        // THEN
        assertEquals(listOf("recent"), rows.map { it.id })
        assertEquals(recent.issue, rows.single().toSavedIssue().issue)
        val databaseText = file.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse(databaseText.contains("openDatabase"))
        assertFalse(databaseText.startsWith("SQLite format"))

        // WHEN
        database.clearAllTables()

        // THEN
        val remaining = database.diagnosticIssueDao().observeIssues().first()
        assertTrue(remaining.isEmpty())
    }
}
