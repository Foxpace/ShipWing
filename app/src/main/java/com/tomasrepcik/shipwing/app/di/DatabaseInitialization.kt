package com.tomasrepcik.shipwing.app.di

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase

data class DatabaseInitialization(val result: AppResult<ShipWingDatabase>) {
    fun databaseOrNull(): ShipWingDatabase? = (result as? AppResult.Success)?.value
}
