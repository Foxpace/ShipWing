package com.tomasrepcik.shipwing.feature.settings.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.model.ShipWingSettings

data class PrivacySessionState(
    val isReady: Boolean = false,
    val settings: ShipWingSettings = ShipWingSettings(),
    val isLocked: Boolean = false,
    val error: AppError? = null,
)
