package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.repository.buildState
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.artifactKeys
import java.time.Clock
import java.time.Duration

internal class DownloadRetentionStore(
    private val downloads: DownloadDao,
    private val catalog: CatalogDao,
    private val artifacts: EncryptedArtifactStore,
    private val clock: Clock = Clock.systemUTC(),
) {
    suspend fun delete(downloadId: String): AppResult<Unit> = suspendAppResultOf(::downloadStorageError) {
        val download = downloads.download(downloadId)
        download?.artifactKeys().orEmpty().forEach(::deleteArtifact)
        download?.let { restoreCatalogState(it) }
        downloads.delete(downloadId)
    }

    suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = suspendAppResultOf(::downloadStorageError) {
        downloads.forAccount(accountId.value).flatMap(DownloadEntity::artifactKeys).forEach(::deleteArtifact)
        downloads.deleteForAccount(accountId.value)
    }

    suspend fun cleanupExpired(): AppResult<Unit> = suspendAppResultOf(::downloadStorageError) {
        val cutoff = clock.instant().minus(Duration.ofDays(RETENTION_DAYS)).toEpochMilli()
        val expired = downloads.expired(cutoff)
        expired.flatMap(DownloadEntity::artifactKeys).forEach(::deleteArtifact)
        expired.forEach { download -> restoreCatalogState(download) }
        downloads.deleteExpired(cutoff)
    }

    suspend fun eraseAll(): AppResult<Unit> = suspendAppResultOf(::downloadStorageError) {
        check(artifacts.clear() is AppResult.Success) { "Artifact storage erase failed" }
        downloads.deleteAll()
    }

    private fun deleteArtifact(key: com.tomasrepcik.shipwing.core.security.model.ArtifactKey) {
        check(artifacts.delete(key) is AppResult.Success) { "Artifact deletion failed" }
    }

    private suspend fun restoreCatalogState(download: DownloadEntity) {
        val installed = catalog.application(download.accountId, download.packageName)?.installedVersionCode
        catalog.updateBuildState(
            download.accountId,
            download.packageName,
            download.versionCode,
            buildState(download.versionCode, installed).name,
            null,
        )
    }
}

private const val RETENTION_DAYS = 14L
