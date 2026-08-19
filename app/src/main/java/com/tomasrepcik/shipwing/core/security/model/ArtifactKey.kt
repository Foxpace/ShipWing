package com.tomasrepcik.shipwing.core.security.model

import java.util.UUID

@JvmInline
value class ArtifactId(val value: String) {
    init {
        require(runCatching { UUID.fromString(value) }.isSuccess) { "Artifact ID must be a UUID" }
    }

    companion object {
        fun create(): ArtifactId = ArtifactId(UUID.randomUUID().toString())
    }
}

data class ArtifactKey(
    val id: ArtifactId,
    val metadata: ArtifactMetadata,
)
