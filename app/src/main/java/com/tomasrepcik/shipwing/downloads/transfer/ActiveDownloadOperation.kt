package com.tomasrepcik.shipwing.downloads.transfer

import com.tomasrepcik.shipwing.platform.AppLogger as l
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.downloads.DownloadStart
import com.tomasrepcik.shipwing.downloads.buildId
import com.tomasrepcik.shipwing.downloads.newDownloadId
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal class ActiveDownloadOperation(
    private val downloadApkSet: suspend (StoreAppBuild, (Long) -> Unit) -> AppResult<DownloadedApkFiles>,
    private val saveDownload: SaveDownloadedApkSet,
    private val networkPolicy: NetworkPolicy,
    private val applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
) {
    private val mutableActiveDownloads = MutableStateFlow<Map<String, ApkSetDownload>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, ApkSetDownload>> = mutableActiveDownloads.asStateFlow()
    private val downloadJobs = ConcurrentHashMap<String, Job>()
    private val downloadSlots = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    suspend fun start(storeAppBuild: StoreAppBuild, cellularApproved: Boolean): AppResult<DownloadStart> =
        withContext(dispatchers.io) {
            if (storeAppBuild.apkDownloadUrls.isEmpty()) return@withContext createUnavailableBuildFailure()
            if (networkPolicy.isCellular() && !cellularApproved) {
                val approval = DownloadStart.NeedsCellularApproval(storeAppBuild.downloadSizeBytes)
                return@withContext AppResult.Success(approval)
            }

            cancelActiveDownloadForBuild(storeAppBuild)

            val downloadId = storeAppBuild.newDownloadId()
            mutableActiveDownloads.update { currentActiveDownloads ->
                currentActiveDownloads + (downloadId to storeAppBuild.toActiveDownload(downloadId))
            }

            l.v("Queued an APK set for download.")
            val downloadJob = applicationScope.launch(dispatchers.io) {
                downloadSlots.withPermit { downloadAndStoreApkSet(downloadId, storeAppBuild, cellularApproved) }
            }
            downloadJobs[downloadId] = downloadJob
            downloadJob.invokeOnCompletion { downloadJobs.remove(downloadId) }

            AppResult.Success(DownloadStart.Started(downloadId))
        }

    suspend fun cancel(downloadId: String) = withContext(dispatchers.io) {
        cancelDownloads(listOf(downloadId))
    }

    suspend fun cancelForAccount(accountId: AccountId) = withContext(dispatchers.io) {
        val downloadIdsToCancel = mutableActiveDownloads.value.values
            .filter { activeDownload -> activeDownload.storeAppPackageId.accountId == accountId }
            .map(ApkSetDownload::id)

        cancelDownloads(downloadIdsToCancel)
    }

    suspend fun cancelAll() = withContext(dispatchers.io) {
        cancelDownloads(mutableActiveDownloads.value.keys)
    }

    private suspend fun downloadAndStoreApkSet(id: String, build: StoreAppBuild, cellularApproved: Boolean) {
        val transfer = runSuspendAsAppResult(::unexpectedDownloadError) {
            downloadWhenApproved(id, build, cellularApproved)
        }
        if (transfer is AppResult.Failure) showDownloadFailure(id, transfer.error)
    }

    private suspend fun downloadWhenApproved(id: String, build: StoreAppBuild, cellularApproved: Boolean) {
        // Wi-Fi can disappear while all three slots are occupied.
        if (!cellularApproved && networkPolicy.isCellular()) {
            updateActiveDownload(id) { it.copy(state = ApkSetDownloadState.NEEDS_CELLULAR_APPROVAL) }
            return
        }

        updateActiveDownload(id) { it.copy(state = ApkSetDownloadState.DOWNLOADING) }
        l.d("Downloading the APK set.")
        val download = downloadApkSet(build) { bytes ->
            updateActiveDownload(id) { it.copy(bytesDownloaded = bytes) }
        }
        when (download) {
            is AppResult.Failure -> showDownloadFailure(id, download.error)
            is AppResult.Success -> finishDownload(id, build, download.value)
        }
    }

    private suspend fun finishDownload(id: String, build: StoreAppBuild, files: DownloadedApkFiles) {
        when (val write = saveDownload(id, build, files)) {
            is AppResult.Success -> {
                l.i("Saved the encrypted APK set.")
                mutableActiveDownloads.update { it - id }
            }
            is AppResult.Failure -> showDownloadFailure(id, write.error)
        }
    }

    private fun showDownloadFailure(downloadId: String, error: AppError) {
        updateActiveDownload(downloadId) { currentDownload ->
            currentDownload.copy(
                state = ApkSetDownloadState.FAILED,
                failureMessage = error.toUserSafeMessage(),
                failureError = error,
            )
        }
    }

    private suspend fun cancelActiveDownloadForBuild(storeAppBuild: StoreAppBuild) {
        val matchingDownloadIds = mutableActiveDownloads.value.values
            .filter { activeDownload ->
                activeDownload.buildId == storeAppBuild.id
            }
            .map(ApkSetDownload::id)

        cancelDownloads(matchingDownloadIds)
    }

    private suspend fun cancelDownloads(downloadIds: Collection<String>) {
        downloadIds.forEach { downloadId -> downloadJobs.remove(downloadId)?.cancelAndJoin() }
        mutableActiveDownloads.update { activeDownloads -> activeDownloads - downloadIds.toSet() }
    }

    private fun updateActiveDownload(downloadId: String, updateDownload: (ApkSetDownload) -> ApkSetDownload) {
        mutableActiveDownloads.update { activeDownloads ->
            val currentDownload = activeDownloads[downloadId] ?: return@update activeDownloads
            activeDownloads + (downloadId to updateDownload(currentDownload))
        }
    }
}

private fun StoreAppBuild.toActiveDownload(downloadId: String) = ApkSetDownload(
    id = downloadId,
    storeAppPackageId = storeAppPackageId,
    storeAppName = storeAppName,
    track = track,
    versionCode = versionCode,
    state = ApkSetDownloadState.QUEUED,
    bytesDownloaded = 0,
    totalBytes = downloadSizeBytes,
    expiresAt = null,
    failureMessage = null,
)

private fun unexpectedDownloadError(cause: Throwable) = AppError(
    AppErrorCode.UNKNOWN,
    "APK download failed",
    cause,
    context = mapOf("operation" to "APK download"),
)

private fun createUnavailableBuildFailure() = AppResult.Failure(
    AppError(AppErrorCode.NOT_FOUND, "This build has no downloadable APK files"),
)

private fun AppError.toUserSafeMessage(): String = when (code) {
    AppErrorCode.NETWORK, AppErrorCode.TIMEOUT -> "Download failed because the network was interrupted."
    AppErrorCode.UNAUTHORIZED, AppErrorCode.FORBIDDEN -> "Download authorization failed."
    AppErrorCode.STORAGE -> "The encrypted download could not be saved."
    AppErrorCode.NOT_FOUND,
    AppErrorCode.VALIDATION,
    AppErrorCode.CONFLICT,
    AppErrorCode.UNKNOWN,
    -> "Download failed. Please try again."
}

private const val MAX_CONCURRENT_DOWNLOADS = 3
