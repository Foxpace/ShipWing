package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase

internal inline fun <T> ShipWingDatabase.withDatabase(block: (ShipWingDatabase) -> T): T {
    return try {
        block(this)
    } finally {
        close()
    }
}
