package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppErrorCode

enum class DownloadableApkSetUnavailableReason(
    val errorCode: AppErrorCode,
    val explanation: String,
) {
    NO_APKS(AppErrorCode.NOT_FOUND, "Google Play no longer provides an APK for this version."),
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
