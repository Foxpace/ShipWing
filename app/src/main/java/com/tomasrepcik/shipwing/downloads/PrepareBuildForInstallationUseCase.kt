package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import kotlinx.coroutines.flow.first

class PrepareBuildForInstallationUseCase(
    private val storeApps: StoreAppRepository,
    private val downloads: DownloadRepository,
) {
    suspend operator fun invoke(
        build: StoreAppBuild,
        approveCellular: suspend (Long?) -> Unit,
        onProgress: (ApkSetDownload) -> Unit,
    ): AppResult<String> = downloads.observeDownloads().first().then { available ->
        val saved = available.firstOrNull { it.canInstall(build) }
        if (saved != null) return@then AppResult.Success(saved.id)

        storeApps.resolveDownloadableApkSet(build).then { resolved ->
            startDownload(resolved, approveCellular, onProgress)
        }
    }

    private suspend fun startDownload(
        build: StoreAppBuild,
        approveCellular: suspend (Long?) -> Unit,
        onProgress: (ApkSetDownload) -> Unit,
    ): AppResult<String> {
        var approved = false
        while (true) {
            val result = downloads.downloadBuild(build, cellularApproved = approved)
            if (result is AppResult.Failure) return result
            val start = (result as AppResult.Success).value
            if (start is DownloadStart.NeedsCellularApproval) {
                approveCellular(start.sizeBytes)
                approved = true
                continue
            }

            val id = (start as DownloadStart.Started).downloadId
            val transfer = downloads.awaitDownload(id, onProgress)
            if (transfer is AppResult.Failure) return transfer
            val completed = (transfer as AppResult.Success).value
            if (completed?.state != ApkSetDownloadState.NEEDS_CELLULAR_APPROVAL) {
                return downloads.savedBuildId(id, completed)
            }
            approveCellular(completed.totalBytes)
            approved = true
        }
    }
}
