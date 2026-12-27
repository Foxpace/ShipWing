package com.tomasrepcik.shipwing.storeapps.icons

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId

interface AppIconRepository {
    suspend fun load(id: StoreAppPackageId): AppResult<ByteArray?>
}
