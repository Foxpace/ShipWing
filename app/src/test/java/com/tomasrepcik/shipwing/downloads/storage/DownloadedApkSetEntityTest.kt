package com.tomasrepcik.shipwing.downloads.storage

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.testing.DataFixtures
import com.tomasrepcik.shipwing.testing.TestFixtures
import java.time.Clock
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadedApkSetEntityTest {
    @Test
    fun `Given a complete encrypted APK set when stored then only complete download data is persisted`() {
        // GIVEN
        val factory = DownloadedApkSetEntityFactory(fixedClock())
        val files = listOf(DataFixtures.storedApkFileKey())

        // WHEN
        val storedDownloadedApkSet = factory.create(
            downloadId = "download",
            storeAppBuild = TestFixtures.build(),
            localApkFileKeys = files,
            storedBytes = 150,
        )

        // THEN
        assertEquals(TestFixtures.accountId.value, storedDownloadedApkSet.accountId)
        assertEquals(TestFixtures.storeAppPackageId.packageName, storedDownloadedApkSet.packageName)
        assertEquals(150L, storedDownloadedApkSet.storedBytes)
        assertEquals(1_234L, storedDownloadedApkSet.lastUsedAtEpochMillis)
    }

    @Test
    fun `Given stored APK file IDs when APK file keys are requested then order and metadata are preserved`() {
        // GIVEN
        val factory = DownloadedApkSetEntityFactory(fixedClock())
        val files = listOf(
            DataFixtures.storedApkFileKey(),
            DataFixtures.storedApkFileKey(SECOND_ID),
        )
        val storedDownloadedApkSet = factory.create(
            downloadId = "download",
            storeAppBuild = TestFixtures.build(),
            localApkFileKeys = files,
            storedBytes = 150,
        )

        // WHEN
        val storedApkFileKeysResult = storedDownloadedApkSet.storedApkFileKeys()
        val storedApkFileKeys = (storedApkFileKeysResult as AppResult.Success).value

        // THEN
        assertEquals(
            listOf(
                (StoredApkFileId.parse(DataFixtures.storedApkFileId) as AppResult.Success).value,
                (StoredApkFileId.parse(SECOND_ID) as AppResult.Success).value,
            ),
            storedApkFileKeys.map { storedApkFileKey -> storedApkFileKey.id },
        )
        assertEquals(
            listOf(storedDownloadedApkSet.storedApkFileMetadata()),
            storedApkFileKeys.map { storedApkFileKey -> storedApkFileKey.metadata }.distinct(),
        )
    }

    @Test
    fun `Given an invalid stored APK file ID when read then a validation AppError is returned`() {
        // GIVEN
        val storedDownloadedApkSet = DataFixtures.downloadedApkSetEntity(storedApkFileIdsJson = "[\"invalid\"]")

        // WHEN
        val storedApkFileKeysResult = storedDownloadedApkSet.storedApkFileKeys()

        // THEN
        assertTrue(storedApkFileKeysResult is AppResult.Failure)
        assertEquals(AppErrorCode.VALIDATION, (storedApkFileKeysResult as AppResult.Failure).error.code)
    }

    private fun fixedClock(): Clock = TestClock(Instant.ofEpochMilli(1_234))

    private companion object {
        const val SECOND_ID = "00000000-0000-0000-0000-000000000002"
    }
}
