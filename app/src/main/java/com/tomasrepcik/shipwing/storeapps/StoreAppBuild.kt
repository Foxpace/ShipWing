package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.accounts.AccountId
import java.time.Instant

enum class TrackType { INTERNAL, CLOSED, OPEN, PRODUCTION }

// Only APK resolution and verification own this decision. Device and download state are observed separately.
enum class ApkAvailability { AVAILABLE, INCOMPATIBLE, UNAVAILABLE, FAILED }

data class StoreAppBuild(
    val storeAppPackageId: StoreAppPackageId,
    val accountLabel: String,
    val storeAppName: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val buildState: BuildState,
    val compatibilityExplanation: String?,
    val downloadSizeBytes: Long?,
    val apkDownloadUrls: List<String>,
    val discoveredAt: Instant,
    val expectedCertificateSha256: String? = null,
) {
    val id: StoreAppBuildId
        get() = StoreAppBuildId(storeAppPackageId.accountId, storeAppPackageId.packageName, track, versionCode)

    // A real custom Play lane can also be named "manual".
    val isManualLookup: Boolean get() = isManualLookup(track, lifecycleStatus)
    val isUnlisted: Boolean get() = lifecycleStatus == UNLISTED
}

internal const val UNLISTED = "unlisted"

internal fun isManualLookup(track: String, lifecycleStatus: String) =
    track == MANUAL_TRACK && lifecycleStatus == "available"

data class StoreAppBuildId(
    val accountId: AccountId,
    val packageName: String,
    val track: String,
    val versionCode: Long,
) {
    val storeAppPackageId get() = StoreAppPackageId(accountId, packageName)
}

fun latestBuildForTrack(builds: List<StoreAppBuild>, selectedTrack: String?): StoreAppBuild? {
    val current = builds.filterNot { it.isManualLookup || it.isUnlisted }
    val track = selectedTrack ?: current.defaultTrack()
    return current.filter { it.track == track }.maxByOrNull(StoreAppBuild::versionCode)
}

internal fun List<StoreAppBuild>.defaultTrack(): String? =
    firstOrNull { it.trackType == TrackType.PRODUCTION }?.track
        ?: maxWithOrNull(compareBy(StoreAppBuild::versionCode, StoreAppBuild::track))?.track
