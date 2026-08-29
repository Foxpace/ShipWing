package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.time.Instant

enum class ApkSetDownloadState { QUEUED, DOWNLOADING, DOWNLOADED, FAILED }

data class ApkSetDownload(
    val id: String,
    val storeAppPackageId: StoreAppPackageId,
    val storeAppName: String,
    val track: String,
    val versionCode: Long,
    val state: ApkSetDownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val expiresAt: Instant?,
    val failureMessage: String?,
)
