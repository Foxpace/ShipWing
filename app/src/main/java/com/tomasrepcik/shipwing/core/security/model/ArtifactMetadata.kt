package com.tomasrepcik.shipwing.core.security.model

import com.tomasrepcik.shipwing.core.security.DataEncryption

data class ArtifactMetadata(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val expectedDigest: String,
) {
    fun associatedData(): ByteArray = DataEncryption.associatedData(
        "$accountId|$packageName|$versionCode|$expectedDigest",
    )
}
