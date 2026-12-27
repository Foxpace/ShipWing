package com.tomasrepcik.shipwing.downloads.storage

import com.tomasrepcik.shipwing.testing.TestClock
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.testing.InMemoryEncryptionKeyProvider
import com.tomasrepcik.shipwing.testing.AndroidTestFixtures
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.Duration
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpiredApkCleanupTest {
    @Test
    fun givenExpiredApkWhenInstallationRenewsItDuringCleanupThenTheFileSurvives() = runBlocking {
        // GIVEN
        createFixture().use { fixture ->
            val dao = fixture.database.downloadedApkSetDao()
            val interleavedDao = object : DownloadedApkSetDao by dao {
                override suspend fun expired(cutoffEpochMillis: Long): List<DownloadedApkSetEntity> {
                    val snapshot = dao.expired(cutoffEpochMillis)
                    // Insert a successful-use update between the expiry query and deletion.
                    dao.markUsed(DOWNLOAD_ID, CLOCK.millis())
                    return snapshot
                }
            }
            // WHEN
            val result = DownloadedApkSetCleanup(interleavedDao, fixture.files, CLOCK).cleanupExpired()
            // THEN
            assertEquals(AppResult.Success(Unit), result)
            assertEquals(CLOCK.millis(), dao.downloadedApkSet(DOWNLOAD_ID)?.lastUsedAtEpochMillis)
            assertTrue(fixture.files.read(fixture.key) { AppResult.Success(it.readBytes()) } is AppResult.Success)
        }
    }

    @Test
    fun givenExpiredApkWhenCleanupRunsThenItsRowAndFileAreRemoved() = runBlocking {
        // GIVEN
        createFixture().use { fixture ->
            val dao = fixture.database.downloadedApkSetDao()
            // WHEN
            val result = DownloadedApkSetCleanup(dao, fixture.files, CLOCK).cleanupExpired()
            // THEN
            assertEquals(AppResult.Success(Unit), result)
            assertEquals(null, dao.downloadedApkSet(DOWNLOAD_ID))
            assertTrue(fixture.files.read(fixture.key) { AppResult.Success(it.readBytes()) } is AppResult.Failure)
        }
    }

    private suspend fun createFixture(): CleanupFixture {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "expiry-test-${UUID.randomUUID()}").apply { mkdirs() }
        val fileContext = object : ContextWrapper(context) {
            override fun getFilesDir() = directory
        }
        val database = Room.inMemoryDatabaseBuilder(context, ShipWingDatabase::class.java).build()
        val files = StoredApkFileStore(fileContext, DataEncryption(InMemoryEncryptionKeyProvider()))
        val build = AndroidTestFixtures.storeAppBuild()
        val key = StoredApkFileKey(StoredApkFileId.create(), StoredApkFileMetadata(
            build.storeAppPackageId.accountId.value, build.storeAppPackageId.packageName,
            build.versionCode, "",
        ))
        assertTrue(files.write(key, byteArrayOf(1, 2, 3).inputStream()) {} is AppResult.Success)
        val expiredClock = TestClock(CLOCK.instant().minus(Duration.ofDays(15)))
        val row = DownloadedApkSetEntityFactory(expiredClock).create(DOWNLOAD_ID, build, listOf(key), 3)
        database.downloadedApkSetDao().upsert(row)
        return CleanupFixture(database, directory, files, key)
    }

    private class CleanupFixture(
        val database: ShipWingDatabase,
        val directory: File,
        val files: StoredApkFileStore,
        val key: StoredApkFileKey,
    ) : java.io.Closeable {
        override fun close() {
            database.close()
            directory.deleteRecursively()
        }
    }

    private companion object {
        const val DOWNLOAD_ID = "expiry-test"
        val CLOCK: Clock = TestClock(Instant.parse("2026-09-22T00:00:00Z"))
    }
}
