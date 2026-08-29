package com.tomasrepcik.shipwing.settings.storage

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "shipwing_settings")
data class ShipWingSettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)
