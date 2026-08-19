package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDownloadRepository : DownloadRepository {
    val downloads = MutableStateFlow<AppResult<List<DownloadRecord>>>(
        AppResult.Success(listOf(TestFixtures.download())),
    )
    val storageBytes = MutableStateFlow(1_024L)
    var enqueueBuildDownloadResult: AppResult<String> = AppResult.Success("download-id")
    var deleteResult: AppResult<Unit> = AppResult.Success(Unit)
    val requests = mutableListOf<Pair<ReleaseBuild, Boolean>>()

    override fun observeDownloads(): Flow<AppResult<List<DownloadRecord>>> = downloads
    override fun observeStorageBytes(): Flow<Long> = storageBytes

    override suspend fun enqueueBuildDownload(build: ReleaseBuild, cellularApproved: Boolean): AppResult<String> {
        requests += build to cellularApproved
        return enqueueBuildDownloadResult
    }

    override suspend fun delete(downloadId: String) = deleteResult
    override suspend fun deleteForAccount(accountId: AccountId) = AppResult.Success(Unit)
    override suspend fun cleanupExpired() = AppResult.Success(Unit)
    override suspend fun eraseAll() = AppResult.Success(Unit)
}

class FakeInstallationRepository : InstallationRepository {
    var enqueueResult: AppResult<Unit> = AppResult.Success(Unit)
    var confirmedResult: AppResult<Unit> = AppResult.Success(Unit)
    val enqueued = mutableListOf<String>()
    val confirmed = mutableListOf<String>()

    override suspend fun enqueue(downloadId: String): AppResult<Unit> {
        enqueued += downloadId
        return enqueueResult
    }

    override suspend fun enqueueConfirmedDowngrade(downloadId: String): AppResult<Unit> {
        confirmed += downloadId
        return confirmedResult
    }
}
