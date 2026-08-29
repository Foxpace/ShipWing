package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.storedApkFileKeys
import java.time.Clock
import java.time.Duration

internal class DownloadedApkSetCleanup(
    private val localDownloadedApkSets: DownloadedApkSetDao,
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

        val expiredDownloads = (expiredDownloadsResult as AppResult.Success).value
        val storedApkFileKeysResult = storedApkFileKeys(expiredDownloads)
        if (storedApkFileKeysResult is AppResult.Failure) return storedApkFileKeysResult

        val storedApkFileKeysToDelete = (storedApkFileKeysResult as AppResult.Success).value
        val localRemovalResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.deleteExpired(localRetentionCutoffEpochMillis)
            storedApkFileKeysToDelete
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

    private fun storedApkFileKeys(downloadedApkSets: List<DownloadedApkSetEntity>): AppResult<List<StoredApkFileKey>> {
        val storedApkFileKeys = mutableListOf<StoredApkFileKey>()
        downloadedApkSets.forEach { localDownloadedApkSet ->
            when (val storedApkFileKeysResult = localDownloadedApkSet.storedApkFileKeys()) {
                is AppResult.Success -> storedApkFileKeys += storedApkFileKeysResult.value
                is AppResult.Failure -> return storedApkFileKeysResult
            }
        }

        return AppResult.Success(storedApkFileKeys)
    }

    private fun completeApkFileCleanup(
        localRemovalResult: AppResult<List<StoredApkFileKey>>,
        operation: String,
    ): AppResult<Unit> = when (localRemovalResult) {
        is AppResult.Failure -> localRemovalResult
        is AppResult.Success -> {
            localRemovalResult.value.forEach { storedApkFileKeyToDelete ->
                val localApkFileDeletionResult = localApkFiles.delete(storedApkFileKeyToDelete)
                if (localApkFileDeletionResult is AppResult.Failure) {
                    AppDiagnostics.recordError(localApkFileDeletionResult.error, operation)
                }
            }

            AppResult.Success(Unit)
        }
    }
}

private const val RETENTION_DAYS = 14L
