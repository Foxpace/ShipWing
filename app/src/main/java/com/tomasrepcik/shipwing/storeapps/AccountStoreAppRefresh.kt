package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId

data class AccountStoreAppRefresh(
    val storeAppPackageCount: Int,
    val storeAppBuildCount: Int,
    val newStoreAppBuildIds: List<StoreAppBuildId>,
    val establishedBaseline: Boolean,
)
