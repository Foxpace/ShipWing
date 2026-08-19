package com.tomasrepcik.shipwing.feature.applications.data.local

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ArtifactUrlManifest(
    val urls: List<String>,
) {
    fun encode(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun decode(value: String?): ArtifactUrlManifest = if (value.isNullOrBlank()) {
            ArtifactUrlManifest(emptyList())
        } else {
            Json.decodeFromString(serializer(), value)
        }
    }
}
