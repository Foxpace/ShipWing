package com.tomasrepcik.shipwing.downloads.transfer

import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntityFactory
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetCleanup
import com.tomasrepcik.shipwing.downloads.storage.mapDownloadStorageError
import java.util.UUID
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

@Suppress("LongParameterList")
internal class ActiveDownloadOperation(
    private val downloadApkSet: suspend (StoreAppBuild, (Long) -> Unit) -> AppResult<DownloadedApkFiles>,
    private val downloadedApkSetCleanup: DownloadedApkSetCleanup,
    private val downloadedApkSetEntityFactory: DownloadedApkSetEntityFactory,
    private val persistDownloadedApkSet: suspend (DownloadedApkSetEntity) -> Unit,
    private val networkPolicy: NetworkPolicy,
    private val applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
) {
    private val mutableActiveDownloads = MutableStateFlow<Map<String, ApkSetDownload>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, ApkSetDownload>> = mutableActiveDownloads.asStateFlow()
    private val downloadJobs = ConcurrentHashMap<String, Job>()
    private val downloadSlots = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    suspend fun start(storeAppBuild: StoreAppBuild, cellularApproved: Boolean): AppResult<String> =
        withContext(dispatchers.io) {
            if (storeAppBuild.apkDownloadUrls.isEmpty()) return@withContext createUnavailableBuildFailure()
            if (networkPolicy.isCellular() && !cellularApproved) {
                return@withContext createCellularConfirmationFailure(storeAppBuild)
            }

            cancelActiveDownloadForBuild(storeAppBuild)

            val downloadId = UUID.randomUUID().toString()
            mutableActiveDownloads.update { currentActiveDownloads ->
                currentActiveDownloads + (downloadId to storeAppBuild.toActiveDownload(downloadId))
            }

            val downloadJob = applicationScope.launch(dispatchers.io) {
                downloadSlots.withPermit { downloadAndStoreApkSet(downloadId, storeAppBuild) }
            }
            downloadJobs[downloadId] = downloadJob
            downloadJob.invokeOnCompletion { downloadJobs.remove(downloadId) }

            AppResult.Success(downloadId)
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

    private suspend fun downloadAndStoreApkSet(downloadId: String, storeAppBuild: StoreAppBuild) {
        updateActiveDownload(downloadId) { currentDownload ->
            currentDownload.copy(state = ApkSetDownloadState.DOWNLOADING)
        }
        var downloadedApkFilesToDiscardOnCancellation: DownloadedApkFiles? = null
        var operationCompleted = false
        try {
            when (val remoteDownloadResult = downloadApkSet(storeAppBuild) { downloadedBytes ->
                updateActiveDownload(downloadId) { currentDownload ->
                    currentDownload.copy(bytesDownloaded = downloadedBytes)
                }
            }) {
                is AppResult.Success -> {
                    downloadedApkFilesToDiscardOnCancellation = remoteDownloadResult.value
                    writeDownloadedApkSetOrReportFailure(
                        downloadId,
                        storeAppBuild,
                        remoteDownloadResult.value,
                    )
                }
                is AppResult.Failure -> updateActiveDownload(downloadId) { currentDownload ->
                    currentDownload.copy(
                        state = ApkSetDownloadState.FAILED,
                        failureMessage = remoteDownloadResult.error.toUserSafeMessage(),
                    )
                }
            }
            operationCompleted = true
        } finally {
            if (!operationCompleted) {
                downloadedApkFilesToDiscardOnCancellation?.let { downloadedApkFiles ->
                    val cleanupResult = downloadedApkSetCleanup.discardApkFiles(downloadedApkFiles.keys)
                    if (cleanupResult is AppResult.Failure) {
                        AppDiagnostics.recordError(cleanupResult.error, operation = "discardCancelledApkFiles")
                    }
                }
            }
        }
    }

    private suspend fun writeDownloadedApkSetOrReportFailure(
        downloadId: String,
        storeAppBuild: StoreAppBuild,
        downloadedApkFiles: DownloadedApkFiles,
    ) {
        val downloadedApkSetToWrite = downloadedApkSetEntityFactory.create(
            downloadId = downloadId,
            storeAppBuild = storeAppBuild,
            localApkFileKeys = downloadedApkFiles.keys,
            storedBytes = downloadedApkFiles.plaintextBytes,
        )
        val localDownloadWriteResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            persistDownloadedApkSet(downloadedApkSetToWrite)
        }

        if (localDownloadWriteResult is AppResult.Success) {
            mutableActiveDownloads.update { activeDownloads -> activeDownloads - downloadId }
            return
        }

        val apkFileCleanupResult = downloadedApkSetCleanup.discardApkFiles(downloadedApkFiles.keys)
        if (apkFileCleanupResult is AppResult.Failure) {
            AppDiagnostics.recordError(apkFileCleanupResult.error, operation = "discardUnstoredApkFiles")
        }

        updateActiveDownload(downloadId) { currentDownload ->
            currentDownload.copy(
                state = ApkSetDownloadState.FAILED,
                failureMessage = (localDownloadWriteResult as AppResult.Failure).error.toUserSafeMessage(),
            )
        }
    }

    private suspend fun cancelActiveDownloadForBuild(storeAppBuild: StoreAppBuild) {
        val matchingDownloadIds = mutableActiveDownloads.value.values
            .filter { activeDownload ->
                activeDownload.storeAppPackageId == storeAppBuild.storeAppPackageId &&
                    activeDownload.versionCode == storeAppBuild.versionCode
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
}

private fun createUnavailableBuildFailure() = AppResult.Failure(
    AppError(AppErrorCode.NOT_FOUND, "This build has no downloadable APK files"),
)

private fun createCellularConfirmationFailure(storeAppBuild: StoreAppBuild) = AppResult.Failure(
    AppError(
        AppErrorCode.CONFLICT,
        "APK download requires one-time cellular approval",
        context = mapOf(
            "cellularApprovalRequired" to "true",
            "downloadBytes" to (storeAppBuild.downloadSizeBytes ?: 0).toString(),
        ),
    ),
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
