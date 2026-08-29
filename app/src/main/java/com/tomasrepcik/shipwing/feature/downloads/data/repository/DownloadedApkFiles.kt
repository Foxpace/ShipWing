package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey

internal data class DownloadedApkFiles(
    val keys: List<StoredApkFileKey>,
    val plaintextBytes: Long,
)
