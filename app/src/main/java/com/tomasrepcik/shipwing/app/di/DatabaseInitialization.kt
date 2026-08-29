package com.tomasrepcik.shipwing.app.di

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase

data class DatabaseInitialization(val databaseResult: AppResult<ShipWingDatabase>) {
    fun databaseOrNull(): ShipWingDatabase? = (databaseResult as? AppResult.Success)?.value
}
