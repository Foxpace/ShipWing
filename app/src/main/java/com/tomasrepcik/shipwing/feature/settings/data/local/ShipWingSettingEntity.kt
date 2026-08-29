package com.tomasrepcik.shipwing.feature.settings.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shipwing_settings")
data class ShipWingSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
