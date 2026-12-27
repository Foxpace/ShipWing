package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import kotlinx.coroutines.flow.first

internal suspend fun DownloadRepository.removeSavedBuild(id: StoreAppBuildId): AppResult<Unit> =
    observeDownloads().first().then { downloads ->
        val saved = downloads.filter { it.buildId == id && it.state == ApkSetDownloadState.DOWNLOADED }
        for (download in saved) {
            val deletion = delete(download.id)
            if (deletion is AppResult.Failure) return@then deletion
        }
        AppResult.Success(Unit)
    }

internal suspend fun DownloadRepository.awaitDownload(
    downloadId: String,
    onProgress: (ApkSetDownload) -> Unit,
): AppResult<ApkSetDownload?> {
    val completion = observeDownloads().first { observation ->
        if (observation is AppResult.Failure) return@first true
        val download = (observation as AppResult.Success).value.find { it.id == downloadId }
        when (download?.state) {
            ApkSetDownloadState.QUEUED, ApkSetDownloadState.DOWNLOADING -> {
                onProgress(download)
                false
            }
            ApkSetDownloadState.NEEDS_CELLULAR_APPROVAL,
            ApkSetDownloadState.DOWNLOADED,
            ApkSetDownloadState.FAILED,
            null -> true
        }
    }
    return completion.then { downloads ->
        val transfer = downloads.find { it.id == downloadId }
        if (transfer?.state == ApkSetDownloadState.NEEDS_CELLULAR_APPROVAL) {
            // Release the queued request before asking. Declining must leave no active transfer.
            cancel(downloadId).map { transfer }
        } else AppResult.Success(transfer)
    }
}

internal suspend fun DownloadRepository.savedBuildId(
    downloadId: String,
    completed: ApkSetDownload?,
): AppResult<String> = when {
    completed == null -> resolveMissingDownload(downloadId)
    completed.state == ApkSetDownloadState.DOWNLOADED -> AppResult.Success(downloadId)
    else -> AppResult.Failure(completed.failureError ?: AppError(AppErrorCode.NETWORK, "APK download failed"))
}

private suspend fun DownloadRepository.resolveMissingDownload(downloadId: String): AppResult<String> =
    // Room and the active transfer can emit separately after a successful commit.
    downloadedApkSet(downloadId).then { saved ->
        if (saved != null) AppResult.Success(downloadId) else AppResult.Failure(
            AppError(
                AppErrorCode.CONFLICT,
                "Download was cancelled or removed",
                context = mapOf("operation" to "APK download"),
                isRetryable = true,
            ),
        )
    }
