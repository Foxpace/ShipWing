package com.tomasrepcik.shipwing.settings


enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class ShipWingSettings(
    val privacyLockEnabled: Boolean = false,
    val allowCellularMetadata: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val introductionSeen: Boolean = false,
)
