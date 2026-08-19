package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.model.TrackType

data class RemoteCatalog(
    val applications: List<RemoteApplication>,
    val releases: List<RemoteRelease>,
)

data class RemoteApplication(
    val packageName: String,
    val displayName: String,
)

data class RemoteRelease(
    val packageName: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val releaseNotes: String,
)

data class RemoteArtifactSet(
    val urls: List<String>,
    val certificateSha256Hash: String?,
)

enum class ArtifactAvailabilityReason(
    val errorCode: AppErrorCode,
    val explanation: String,
) {
    NO_ARTIFACTS(AppErrorCode.NOT_FOUND, "Google Play no longer provides an APK for this version."),
    ASSET_DELIVERY(
        AppErrorCode.VALIDATION,
        "This build requires Play Asset Delivery, which ShipWing does not support.",
    ),
    NO_COMPATIBLE_VARIANT(
        AppErrorCode.VALIDATION,
        "No APK variant matches this device's Android version, ABI, or screen density.",
    ),
    DYNAMIC_FEATURE(
        AppErrorCode.VALIDATION,
        "This build requires dynamic feature delivery, which ShipWing does not support.",
    ),
}
