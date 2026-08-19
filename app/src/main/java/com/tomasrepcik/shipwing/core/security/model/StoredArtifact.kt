package com.tomasrepcik.shipwing.core.security.model

data class StoredArtifact(
    val key: ArtifactKey,
    val sha256Digest: String,
    val plaintextBytes: Long,
)
