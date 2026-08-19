package com.tomasrepcik.shipwing.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val privacyLockEnabled: Boolean = false,
    val allowCellularMetadata: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notifications: NotificationPreferences = NotificationPreferences(),
)

@Serializable
data class NotificationPreferences(
    val internal: Boolean = true,
    val closed: Boolean = true,
    val open: Boolean = true,
    val production: Boolean = false,
) {
    fun encode(): String = Json.encodeToString(serializer(), this)

    fun enabledFor(trackType: TrackType): Boolean = when (trackType) {
        TrackType.INTERNAL -> internal
        TrackType.CLOSED -> closed
        TrackType.OPEN -> open
        TrackType.PRODUCTION -> production
    }

    companion object {
        fun decode(value: String): NotificationPreferences = Json.decodeFromString(serializer(), value)
    }
}

data class ApplicationNotificationPreferences(
    val usesOverride: Boolean = false,
    val rules: NotificationPreferences = NotificationPreferences(),
)
