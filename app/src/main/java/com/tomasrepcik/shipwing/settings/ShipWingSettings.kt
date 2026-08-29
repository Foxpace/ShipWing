package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.storeapps.TrackType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class ShipWingSettings(
    val privacyLockEnabled: Boolean = false,
    val allowCellularMetadata: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val trackNotificationRules: TrackNotificationRules = TrackNotificationRules(),
)

@Serializable
enum class NotificationStatus {
    ENABLED,
    DISABLED,
    ;

    val isEnabled: Boolean get() = this == ENABLED

    companion object {
        fun createFrom(enabled: Boolean): NotificationStatus = if (enabled) ENABLED else DISABLED
    }
}

enum class StoreAppNotificationRuleMode { INHERIT_GLOBAL, CUSTOM }

@Serializable
data class TrackNotificationRules(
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

    fun copyWithStatus(trackType: TrackType, status: NotificationStatus): TrackNotificationRules = when (trackType) {
        TrackType.INTERNAL -> copy(internal = status)
        TrackType.CLOSED -> copy(closed = status)
        TrackType.OPEN -> copy(open = status)
        TrackType.PRODUCTION -> copy(production = status)
    }

    companion object {
        fun decode(value: String): TrackNotificationRules = Json.decodeFromString(serializer(), value)
    }
}

data class StoreAppNotificationRules(
    val mode: StoreAppNotificationRuleMode = StoreAppNotificationRuleMode.INHERIT_GLOBAL,
    val trackRules: TrackNotificationRules = TrackNotificationRules(),
)
