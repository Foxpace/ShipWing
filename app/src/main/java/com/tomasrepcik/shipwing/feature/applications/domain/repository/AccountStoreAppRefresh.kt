package com.tomasrepcik.shipwing.feature.applications.domain.repository

import com.tomasrepcik.shipwing.core.model.StoreAppBuildId

data class AccountStoreAppRefresh(
    val storeAppPackageCount: Int,
    val storeAppBuildCount: Int,
    val newStoreAppBuildIds: List<StoreAppBuildId>,
    val establishedBaseline: Boolean,
)
