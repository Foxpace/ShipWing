package com.tomasrepcik.shipwing.downloads.verification

import com.tomasrepcik.shipwing.downloads.DownloadedApkSet

internal data class ApkSetVerificationInput(
    val expectedApkSet: DownloadedApkSet,
    val inspectedApks: List<ApkMetadata>,
    val deviceSdkVersion: Int,
    val deviceAbis: Set<String>,
)
