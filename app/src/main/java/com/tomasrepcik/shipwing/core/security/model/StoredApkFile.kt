package com.tomasrepcik.shipwing.core.security.model

data class StoredApkFile(
    val key: StoredApkFileKey,
    val sha256Digest: String,
    val plaintextBytes: Long,
)
