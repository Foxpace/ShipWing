package com.tomasrepcik.shipwing.downloads.transfer

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.network.googleBodyResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.googleplay.AuthorizedGooglePlayClient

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
        build: StoreAppBuild,
        metadata: StoredApkFileMetadata,
        onProgress: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        val files = mutableListOf<StoredApkFileKey>()
        var result: AppResult<DownloadedApkFiles>? = null
        try {
            result = downloadApkSet(build, metadata, files, onProgress)
        } finally {
            if (result !is AppResult.Success) deleteApkFiles(files)
        }
        return result
    }

    private suspend fun downloadApkSet(
        storeAppBuild: StoreAppBuild,
        storedApkFileMetadata: StoredApkFileMetadata,
        downloadedApkFileKeys: MutableList<StoredApkFileKey>,
        onDownloadedBytesChanged: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        var totalDownloadedBytes = 0L

        for (remoteApkDownloadUrl in storeAppBuild.apkDownloadUrls) {
            val remoteApkDownloadResult = authorizedGooglePlay.executeResult(
                accountId = storeAppBuild.storeAppPackageId.accountId,
                operation = "APK download",
            ) { authorization ->
                remoteApkDownloads.download(remoteApkDownloadUrl, authorization).googleBodyResult("APK download")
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
