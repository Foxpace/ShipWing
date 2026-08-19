package com.tomasrepcik.shipwing.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShipWingMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ShipWingDatabase::class.java,
    )

    @Test
    fun `Given a version one database when migrated to version two then validation preserves existing rows`() {
        // GIVEN
        seedVersionOneDatabase()

        // WHEN
        val migrated = helper.runMigrationsAndValidate(
            DATABASE_NAME,
            2,
            true,
            ShipWingDatabaseFactory.MIGRATION_1_2,
        )

        // THEN
        migrated.close()
    }

    private fun seedVersionOneDatabase() {
        helper.createDatabase(DATABASE_NAME, 1).use { database ->
            database.execSQL(
                """
                INSERT INTO accounts(id, label, type, email, credentialEnvelope, isConnected, lastSyncedAtEpochMillis)
                VALUES ('account', 'QA', 'SERVICE_ACCOUNT', 'qa@example.com', 'ciphertext', 1, NULL)
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO applications(
                    accountId, packageName, displayName, isFavorite, installedVersionCode,
                    latestVersionCode, lastUpdatedAtEpochMillis, baselineEstablished
                ) VALUES ('account', 'com.example.app', 'Example', 0, NULL, 42, NULL, 1)
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO releases(
                    accountId, packageName, track, trackType, releaseName, versionCode,
                    lifecycleStatus, compatibilityState, compatibilityExplanation, releaseNotes,
                    downloadSizeBytes, artifactManifest, discoveredAtEpochMillis
                ) VALUES (
                    'account', 'com.example.app', 'internal', 'INTERNAL', 'Version 42', 42,
                    'completed', 'AVAILABLE', NULL, 'Notes', NULL, NULL, 1
                )
                """.trimIndent(),
            )
        }
    }

    private companion object {
        const val DATABASE_NAME = "migration-test.db"
    }
}
