package com.tomasrepcik.shipwing.core.model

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

data class ReleaseBuild(
    val identity: AppIdentity,
    val accountLabel: String,
    val applicationName: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val state: BuildState,
    val compatibilityExplanation: String?,
    val releaseNotes: String,
    val downloadSizeBytes: Long?,
    val artifactUrls: List<String>,
    val discoveredAt: Instant,
    val expectedCertificateSha256: String? = null,
)

data class ReleaseKey(
    val accountId: AccountId,
    val packageName: String,
    val track: String,
    val versionCode: Long,
)
