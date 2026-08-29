package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey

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
