package com.tomasrepcik.shipwing.app.di

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase

data class DatabaseInitialization(val databaseResult: AppResult<ShipWingDatabase>) {
    fun databaseOrNull(): ShipWingDatabase? = (databaseResult as? AppResult.Success)?.value
}
