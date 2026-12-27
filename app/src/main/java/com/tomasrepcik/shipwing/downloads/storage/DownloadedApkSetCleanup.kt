package com.tomasrepcik.shipwing.downloads.storage

import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import java.time.Clock
import java.time.Duration

internal class DownloadedApkSetCleanup(
    private val localDownloadedApkSets: ApkSetRemovalQueries,
    private val localApkFiles: StoredApkFileStore,
    private val clock: Clock,
) {
    suspend fun delete(downloadId: String): AppResult<Unit> {
        val localDownloadResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.downloadedApkSet(downloadId)
        }
        if (localDownloadResult is AppResult.Failure) return localDownloadResult

        val localDownload = (localDownloadResult as AppResult.Success).value
        val storedApkFileKeysResult = localDownload?.storedApkFileKeys() ?: AppResult.Success(emptyList())
        if (storedApkFileKeysResult is AppResult.Failure) return storedApkFileKeysResult

        val storedApkFileKeysToDelete = (storedApkFileKeysResult as AppResult.Success).value
        val localRemovalResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.delete(downloadId)
            storedApkFileKeysToDelete
        }

        return completeApkFileCleanup(localRemovalResult, "deleteDownloadedApk")
    }

    suspend fun cleanupExpired(): AppResult<Unit> {
        val localRetentionCutoffEpochMillis = clock.instant().minus(Duration.ofDays(RETENTION_DAYS)).toEpochMilli()
        val expiredDownloadsResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.expired(localRetentionCutoffEpochMillis)
        }
        if (expiredDownloadsResult is AppResult.Failure) return expiredDownloadsResult

        for (expiredDownload in (expiredDownloadsResult as AppResult.Success).value) {
            val cleanupResult = deleteIfStillExpired(expiredDownload, localRetentionCutoffEpochMillis)
            if (cleanupResult is AppResult.Failure) return cleanupResult
        }
        return AppResult.Success(Unit)
    }

    private suspend fun deleteIfStillExpired(
        expiredDownload: DownloadedApkSetEntity,
        cutoffEpochMillis: Long,
    ): AppResult<Unit> {
        val keysResult = expiredDownload.storedApkFileKeys()
        if (keysResult is AppResult.Failure) return keysResult

        val localRemovalResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            val deletedRows = localDownloadedApkSets.deleteIfExpired(
                downloadId = expiredDownload.downloadId,
                cutoffEpochMillis = cutoffEpochMillis,
                expectedFileIds = expiredDownload.storedApkFileIdsJson,
            )
            if (deletedRows == 1) (keysResult as AppResult.Success).value else emptyList()
        }
        return completeApkFileCleanup(localRemovalResult, "deleteExpiredApkFile")
    }

    suspend fun eraseAll(): AppResult<Unit> {
        val localRemovalResult = runSuspendAsAppResult(::mapDownloadStorageError) { localDownloadedApkSets.deleteAll() }
        if (localRemovalResult is AppResult.Failure) return localRemovalResult

        return localApkFiles.clear()
    }

    fun discardApkFiles(keys: List<StoredApkFileKey>): AppResult<Unit> {
        keys.forEach { storedApkFileKey ->
            val apkFileDeletionResult = localApkFiles.delete(storedApkFileKey)
            if (apkFileDeletionResult is AppResult.Failure) return apkFileDeletionResult
        }

        return AppResult.Success(Unit)
    }

    suspend fun filesForAccount(accountId: String): AppResult<List<StoredApkFileKey>> {
        val files = mutableListOf<StoredApkFileKey>()
        for (download in localDownloadedApkSets.forAccount(accountId)) {
            when (val keys = download.storedApkFileKeys()) {
                is AppResult.Success -> files += keys.value
                is AppResult.Failure -> return keys
            }
        }
        return AppResult.Success(files)
    }

    fun completeApkFileCleanup(
        localRemovalResult: AppResult<List<StoredApkFileKey>>,
        operation: String,
    ): AppResult<Unit> {
        if (localRemovalResult is AppResult.Failure) return localRemovalResult

        val fileKeysToDelete = (localRemovalResult as AppResult.Success).value
        for (fileKey in fileKeysToDelete) {
            val localFileDeletionResult = localApkFiles.delete(fileKey)
            if (localFileDeletionResult is AppResult.Failure) {
                localFileDeletionResult.error.recordFailure(operation)
            }
        }

        return AppResult.Success(Unit)
    }
}

private const val RETENTION_DAYS = 14L
