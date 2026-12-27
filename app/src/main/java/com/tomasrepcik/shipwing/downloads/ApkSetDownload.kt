package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.platform.AppError

import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.TrackType
import java.time.Instant
import java.util.UUID

sealed interface DownloadStart {
    data class Started(val downloadId: String) : DownloadStart
    data class NeedsCellularApproval(val sizeBytes: Long?) : DownloadStart
}

enum class ApkSetDownloadState { QUEUED, NEEDS_CELLULAR_APPROVAL, DOWNLOADING, DOWNLOADED, FAILED }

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
    val failureError: AppError? = null,
    val rejected: Boolean = false,
)

val ApkSetDownload.buildId: StoreAppBuildId
    get() = StoreAppBuildId(storeAppPackageId.accountId, storeAppPackageId.packageName, track, versionCode)

// An older internal download may contain the Play-only APKs for the very same track and version.
private const val INTERNAL_DOWNLOAD_PREFIX = "internal:"

internal fun StoreAppBuild.newDownloadId(): String {
    val id = UUID.randomUUID().toString()
    return if (trackType == TrackType.INTERNAL) INTERNAL_DOWNLOAD_PREFIX + id else id
}

internal fun ApkSetDownload.canInstall(build: StoreAppBuild): Boolean =
    !rejected && state == ApkSetDownloadState.DOWNLOADED && buildId == build.id &&
        id.startsWith(INTERNAL_DOWNLOAD_PREFIX) == (build.trackType == TrackType.INTERNAL)
