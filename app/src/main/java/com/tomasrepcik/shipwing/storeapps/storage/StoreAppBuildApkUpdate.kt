package com.tomasrepcik.shipwing.storeapps.storage

data class StoreAppBuildApkUpdate(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val apkDownloadUrlsJson: String?,
    val buildState: String,
    val stateExplanation: String?,
    val expectedCertificateSha256: String?,
)
