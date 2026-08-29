package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.settings.ShipWingSettings

data class PrivacySessionState(
    val isReady: Boolean = false,
    val settings: ShipWingSettings = ShipWingSettings(),
    val isLocked: Boolean = false,
    val error: AppError? = null,
)
