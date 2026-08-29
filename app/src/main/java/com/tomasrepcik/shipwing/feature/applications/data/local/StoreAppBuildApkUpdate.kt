package com.tomasrepcik.shipwing.feature.applications.data.local

data class StoreAppBuildApkUpdate(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val apkDownloadUrlsJson: String?,
    val buildState: String,
    val stateExplanation: String?,
    val expectedCertificateSha256: String?,
)
