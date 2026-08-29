package com.tomasrepcik.shipwing.platform.security

data class StoredApkFile(
    val key: StoredApkFileKey,
    val sha256Digest: String,
    val plaintextBytes: Long,
)
