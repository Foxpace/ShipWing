package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.accounts.AccountId
import java.time.Instant

enum class TrackType { INTERNAL, CLOSED, OPEN, PRODUCTION }

enum class BuildState {
    AVAILABLE,
    DOWNLOADING,
    DOWNLOADED,
    INSTALLED,
    UPDATE,
    REINSTALL,
    DOWNGRADE,
    INCOMPATIBLE,
    UNAVAILABLE,
    FAILED,
}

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
    val releaseNotes: String,
    val downloadSizeBytes: Long?,
    val apkDownloadUrls: List<String>,
    val discoveredAt: Instant,
    val expectedCertificateSha256: String? = null,
)

data class StoreAppBuildId(
    val accountId: AccountId,
    val packageName: String,
    val track: String,
    val versionCode: Long,
)
