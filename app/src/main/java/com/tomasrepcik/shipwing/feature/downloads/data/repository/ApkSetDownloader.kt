package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileId
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileMetadata
import com.tomasrepcik.shipwing.feature.applications.data.remote.AuthorizedGooglePlayClient
import com.tomasrepcik.shipwing.feature.downloads.data.remote.ApkDownloadService

internal class ApkSetDownloader(
    private val remoteApkDownloads: ApkDownloadService,
    private val authorizedGooglePlay: AuthorizedGooglePlayClient,
    private val localApkFiles: StoredApkFileStore,
) {
    suspend fun download(
        storeAppBuild: StoreAppBuild,
        onDownloadedBytesChanged: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        val storedApkFileMetadata = StoredApkFileMetadata(
            accountId = storeAppBuild.storeAppPackageId.accountId.value,
            packageName = storeAppBuild.storeAppPackageId.packageName,
            versionCode = storeAppBuild.versionCode,
            expectedDigest = storeAppBuild.expectedCertificateSha256.orEmpty(),
        )
        return downloadApkFiles(storeAppBuild, storedApkFileMetadata, onDownloadedBytesChanged)
    }

    private suspend fun downloadApkFiles(
        storeAppBuild: StoreAppBuild,
        storedApkFileMetadata: StoredApkFileMetadata,
        onDownloadedBytesChanged: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        val downloadedApkFileKeys = mutableListOf<StoredApkFileKey>()
        var completed = false
        return try {
            val downloadResult = downloadApkSet(
                storeAppBuild,
                storedApkFileMetadata,
                downloadedApkFileKeys,
                onDownloadedBytesChanged,
            )
            completed = downloadResult is AppResult.Success
            downloadResult
        } finally {
            if (!completed) deleteApkFiles(downloadedApkFileKeys)
        }
    }

    private suspend fun downloadApkSet(
        storeAppBuild: StoreAppBuild,
        storedApkFileMetadata: StoredApkFileMetadata,
        downloadedApkFileKeys: MutableList<StoredApkFileKey>,
        onDownloadedBytesChanged: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        var totalDownloadedBytes = 0L

        for (remoteApkDownloadUrl in storeAppBuild.apkDownloadUrls) {
            val remoteApkDownloadResult = authorizedGooglePlay.execute(
                accountId = storeAppBuild.storeAppPackageId.accountId,
                operation = "APK download",
            ) { authorization ->
                remoteApkDownloads.download(remoteApkDownloadUrl, authorization)
            }
            if (remoteApkDownloadResult is AppResult.Failure) return remoteApkDownloadResult

            val storedApkFileKeyToWrite = StoredApkFileKey(StoredApkFileId.create(), storedApkFileMetadata)
            val localApkFileWriteResult = (remoteApkDownloadResult as AppResult.Success).value.use { remoteApkBody ->
                localApkFiles.write(storedApkFileKeyToWrite, remoteApkBody.byteStream()) { apkFileBytes ->
                    onDownloadedBytesChanged(totalDownloadedBytes + apkFileBytes)
                }
            }
            if (localApkFileWriteResult is AppResult.Failure) return localApkFileWriteResult

            downloadedApkFileKeys += storedApkFileKeyToWrite
            totalDownloadedBytes += (localApkFileWriteResult as AppResult.Success).value.plaintextBytes
        }

        return AppResult.Success(DownloadedApkFiles(downloadedApkFileKeys, totalDownloadedBytes))
    }

    private fun deleteApkFiles(downloadedApkFileKeys: List<StoredApkFileKey>) =
        downloadedApkFileKeys.forEach(localApkFiles::delete)
}
