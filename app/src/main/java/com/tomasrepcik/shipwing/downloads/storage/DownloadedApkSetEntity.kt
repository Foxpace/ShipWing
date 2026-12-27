package com.tomasrepcik.shipwing.downloads.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runAsAppResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.Json

@Entity(tableName = "downloaded_apk_sets")
data class DownloadedApkSetEntity(
    @PrimaryKey val downloadId: String,
    val accountId: String,
    val packageName: String,
    val storeAppName: String,
    val track: String,
    val versionCode: Long,
    val storedBytes: Long,
    val storedApkFileIdsJson: String,
    val expectedCertificateSha256: String?,
    val lastUsedAtEpochMillis: Long,
    val rejected: Boolean = false,
)

internal class DownloadedApkSetEntityFactory(
    private val clock: Clock,
) {
    fun create(
        downloadId: String,
        storeAppBuild: StoreAppBuild,
        localApkFileKeys: List<StoredApkFileKey>,
        storedBytes: Long,
    ) = DownloadedApkSetEntity(
        downloadId = downloadId,
        accountId = storeAppBuild.storeAppPackageId.accountId.value,
        packageName = storeAppBuild.storeAppPackageId.packageName,
        storeAppName = storeAppBuild.storeAppName,
        track = storeAppBuild.track,
        versionCode = storeAppBuild.versionCode,
        storedBytes = storedBytes,
        storedApkFileIdsJson = JSON.encodeToString(
            localApkFileKeys.map { localApkFileKey -> localApkFileKey.id.value },
        ),
        expectedCertificateSha256 = storeAppBuild.expectedCertificateSha256,
        lastUsedAtEpochMillis = clock.millis(),
    )
}

fun DownloadedApkSetEntity.toDomain() = ApkSetDownload(
    id = downloadId,
    storeAppPackageId = StoreAppPackageId(AccountId(accountId), packageName),
    storeAppName = storeAppName,
    track = track,
    versionCode = versionCode,
    state = ApkSetDownloadState.DOWNLOADED,
    bytesDownloaded = storedBytes,
    totalBytes = storedBytes,
    expiresAt = Instant.ofEpochMilli(lastUsedAtEpochMillis).plus(Duration.ofDays(DOWNLOAD_RETENTION_DAYS)),
    failureMessage = null,
    rejected = rejected,
)

fun DownloadedApkSetEntity.storedApkFileMetadata(): StoredApkFileMetadata = StoredApkFileMetadata(
    accountId = accountId,
    packageName = packageName,
    versionCode = versionCode,
    expectedDigest = expectedCertificateSha256.orEmpty(),
)

fun DownloadedApkSetEntity.storedApkFileKeys(): AppResult<List<StoredApkFileKey>> {
    val storedApkFileIdsResult = runAsAppResult(::mapStoredApkFileIdError) {
        JSON.decodeFromString<List<String>>(storedApkFileIdsJson)
    }
    if (storedApkFileIdsResult is AppResult.Failure) return storedApkFileIdsResult
    val storedApkFileIds = (storedApkFileIdsResult as AppResult.Success).value
    val metadata = storedApkFileMetadata()
    val storedApkFileKeys = mutableListOf<StoredApkFileKey>()
    storedApkFileIds.forEach { storedApkFileId ->
        when (val storedApkFileIdResult = StoredApkFileId.parse(storedApkFileId)) {
            is AppResult.Success -> storedApkFileKeys += StoredApkFileKey(storedApkFileIdResult.value, metadata)
            is AppResult.Failure -> return storedApkFileIdResult
        }
    }
    return AppResult.Success(storedApkFileKeys)
}

private fun mapStoredApkFileIdError(cause: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Stored APK file IDs could not be read",
    cause = cause,
)

private val JSON = Json
private const val DOWNLOAD_RETENTION_DAYS = 14L
