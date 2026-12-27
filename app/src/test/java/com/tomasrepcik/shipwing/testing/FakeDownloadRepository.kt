package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.DownloadStart
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class FakeDownloadRepository : DownloadRepository {
    val downloads = MutableStateFlow<AppResult<List<ApkSetDownload>>>(
        AppResult.Success(listOf(TestFixtures.download())),
    )
    val storageBytes = MutableStateFlow(1_024L)
    var cellular = false
    var downloadedApkSetResult: AppResult<DownloadedApkSet?> = AppResult.Success(TestFixtures.downloadedApkSet())
    var deleteResult: AppResult<Unit> = AppResult.Success(Unit)
    var markInstalledResult: AppResult<Unit> = AppResult.Success(Unit)
    val requests = mutableListOf<Pair<StoreAppBuild, Boolean>>()
    val deleted = mutableListOf<String>()
    val installed = mutableListOf<String>()
    val notInstallable = mutableListOf<Pair<String, AppError>>()
    val cancelled = mutableListOf<String>()
    val cancelledAccountDownloads = mutableListOf<AccountId>()

    var failNextObservation = false
    override fun observeDownloads(): Flow<AppResult<List<ApkSetDownload>>> {
        if (!failNextObservation) return downloads
        failNextObservation = false
        return flowOf(AppResult.Failure(AppError(AppErrorCode.STORAGE, "Download observation failed")))
    }
    override fun observeStorageBytes(): Flow<Long> = storageBytes

    override suspend fun downloadBuild(build: StoreAppBuild, cellularApproved: Boolean): AppResult<DownloadStart> {
        requests += build to cellularApproved
        if (cellular && !cellularApproved) {
            return AppResult.Success(DownloadStart.NeedsCellularApproval(build.downloadSizeBytes))
        }
        val download = TestFixtures.download(state = ApkSetDownloadState.QUEUED).copy(
            storeAppPackageId = build.storeAppPackageId, track = build.track, versionCode = build.versionCode,
        )
        downloads.value = AppResult.Success(listOf(download))
        return AppResult.Success(DownloadStart.Started(download.id))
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
        return AppResult.Success(Unit)
    }

    override suspend fun delete(downloadId: String): AppResult<Unit> {
        deleted += downloadId
        if (deleteResult is AppResult.Success) {
            val saved = downloads.value as? AppResult.Success
            if (saved != null) downloads.value = AppResult.Success(saved.value.filterNot { it.id == downloadId })
        }
        return deleteResult
    }
    override suspend fun cancelDownloadsForAccount(accountId: AccountId): AppResult<Unit> {
        cancelledAccountDownloads += accountId
        return AppResult.Success(Unit)
    }
    override suspend fun cleanupExpired() = AppResult.Success(Unit)
    override suspend fun eraseAll() = AppResult.Success(Unit)
}
