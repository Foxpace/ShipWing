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
enum class NotificationStatus {
    ENABLED,
    DISABLED,
    ;

    val isEnabled: Boolean get() = this == ENABLED

    companion object {
        fun from(enabled: Boolean): NotificationStatus = if (enabled) ENABLED else DISABLED
    }
}

enum class NotificationOverride { INHERIT_GLOBAL, CUSTOM }

@Serializable
data class NotificationPreferences(
    val internal: NotificationStatus = NotificationStatus.ENABLED,
    val closed: NotificationStatus = NotificationStatus.ENABLED,
    val open: NotificationStatus = NotificationStatus.ENABLED,
    val production: NotificationStatus = NotificationStatus.DISABLED,
) {
    fun encode(): String = Json.encodeToString(serializer(), this)

    fun statusFor(trackType: TrackType): NotificationStatus = when (trackType) {
        TrackType.INTERNAL -> internal
        TrackType.CLOSED -> closed
        TrackType.OPEN -> open
        TrackType.PRODUCTION -> production
    }

    fun withStatus(trackType: TrackType, status: NotificationStatus): NotificationPreferences = when (trackType) {
        TrackType.INTERNAL -> copy(internal = status)
        TrackType.CLOSED -> copy(closed = status)
        TrackType.OPEN -> copy(open = status)
        TrackType.PRODUCTION -> copy(production = status)
    }

    companion object {
        fun decode(value: String): NotificationPreferences = Json.decodeFromString(serializer(), value)
    }
}

data class ApplicationNotificationPreferences(
    val override: NotificationOverride = NotificationOverride.INHERIT_GLOBAL,
    val rules: NotificationPreferences = NotificationPreferences(),
)
