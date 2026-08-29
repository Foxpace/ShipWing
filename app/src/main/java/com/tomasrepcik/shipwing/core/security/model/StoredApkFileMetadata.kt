package com.tomasrepcik.shipwing.core.security.model

import com.tomasrepcik.shipwing.core.security.DataEncryption

data class StoredApkFileMetadata(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val expectedDigest: String,
) {
    fun encodeAssociatedData(): ByteArray = DataEncryption.encodeAssociatedData(
        "$accountId|$packageName|$versionCode|$expectedDigest",
    )
}
