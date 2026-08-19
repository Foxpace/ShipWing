package com.tomasrepcik.shipwing.core.security.model

import com.tomasrepcik.shipwing.core.security.KeystoreCipher

data class ArtifactMetadata(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val expectedDigest: String,
) {
    fun associatedData(): ByteArray = KeystoreCipher.aad(
        "$accountId|$packageName|$versionCode|$expectedDigest",
    )
}
