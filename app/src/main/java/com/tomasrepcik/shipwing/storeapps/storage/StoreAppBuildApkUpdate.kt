package com.tomasrepcik.shipwing.storeapps.storage

import com.tomasrepcik.shipwing.storeapps.ApkAvailability

data class StoreAppBuildApkUpdate(
    val accountId: String,
    val packageName: String,
    val track: String,
    val versionCode: Long,
    val apkDownloadUrlsJson: String?,
    val apkAvailability: ApkAvailability,
    val stateExplanation: String?,
    val expectedCertificateSha256: String?,
)

data class StoreAppBuildStateUpdate(
    val accountId: String,
    val packageName: String,
    val track: String,
    val versionCode: Long,
    val apkAvailability: ApkAvailability,
    val stateExplanation: String?,
)
