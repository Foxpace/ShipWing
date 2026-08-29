package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.model.ApkSetDownload
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDownloadRepository : DownloadRepository {
    val downloads = MutableStateFlow<AppResult<List<ApkSetDownload>>>(
        AppResult.Success(listOf(TestFixtures.download())),
    )
    val storageBytes = MutableStateFlow(1_024L)
    var downloadBuildResult: AppResult<String> = AppResult.Success("download-id")
    var downloadedApkSetResult: AppResult<DownloadedApkSet?> = AppResult.Success(TestFixtures.downloadedApkSet())
    var cancelResult: AppResult<Unit> = AppResult.Success(Unit)
    var deleteResult: AppResult<Unit> = AppResult.Success(Unit)
    var markInstalledResult: AppResult<Unit> = AppResult.Success(Unit)
    val requests = mutableListOf<Pair<StoreAppBuild, Boolean>>()
    val installed = mutableListOf<String>()
    val notInstallable = mutableListOf<Pair<String, AppError>>()
    val cancelled = mutableListOf<String>()
    val cancelledAccountDownloads = mutableListOf<AccountId>()

    override fun observeDownloads(): Flow<AppResult<List<ApkSetDownload>>> = downloads
    override fun observeStorageBytes(): Flow<Long> = storageBytes

    override suspend fun downloadBuild(build: StoreAppBuild, cellularApproved: Boolean): AppResult<String> {
        requests += build to cellularApproved
        return downloadBuildResult
    }

    override suspend fun downloadedApkSet(downloadId: String): AppResult<DownloadedApkSet?> = downloadedApkSetResult

    override suspend fun markInstalled(downloadId: String): AppResult<Unit> {
        installed += downloadId
        return markInstalledResult
    }

    override suspend fun markNotInstallable(downloadId: String, error: AppError): AppResult<Unit> {
        notInstallable += downloadId to error
        return AppResult.Success(Unit)
    }

    override suspend fun cancel(downloadId: String): AppResult<Unit> {
        cancelled += downloadId
        return cancelResult
    }

    override suspend fun delete(downloadId: String) = deleteResult
    override suspend fun cancelDownloadsForAccount(accountId: AccountId): AppResult<Unit> {
        cancelledAccountDownloads += accountId
        return AppResult.Success(Unit)
    }
    override suspend fun cleanupExpired() = AppResult.Success(Unit)
    override suspend fun eraseAll() = AppResult.Success(Unit)
}
