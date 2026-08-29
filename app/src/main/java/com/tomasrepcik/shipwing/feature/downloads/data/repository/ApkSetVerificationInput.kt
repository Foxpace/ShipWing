package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet

internal data class ApkSetVerificationInput(
    val expectedApkSet: DownloadedApkSet,
    val inspectedApks: List<ApkMetadata>,
    val deviceSdkVersion: Int,
    val deviceAbis: Set<String>,
)
