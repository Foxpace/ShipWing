package com.tomasrepcik.shipwing.downloads.transfer

import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey

internal data class DownloadedApkFiles(
    val keys: List<StoredApkFileKey>,
    val plaintextBytes: Long,
)
