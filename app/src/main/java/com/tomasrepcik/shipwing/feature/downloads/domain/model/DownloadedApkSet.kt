package com.tomasrepcik.shipwing.feature.downloads.domain.model

import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey

data class DownloadedApkSet(
    val id: String,
    val storeAppPackageId: StoreAppPackageId,
    val storeAppName: String,
    val track: String,
    val versionCode: Long,
    val storedApkFileKeys: List<StoredApkFileKey>,
    val expectedCertificateSha256: String?,
    val installedVersionCode: Long?,
)
