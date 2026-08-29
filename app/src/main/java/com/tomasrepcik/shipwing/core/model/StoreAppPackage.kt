package com.tomasrepcik.shipwing.core.model

import java.time.Instant

data class StoreAppPackageId(
    val accountId: AccountId,
    val packageName: String,
)

data class StoreAppPackage(
    val storeAppPackageId: StoreAppPackageId,
    val displayName: String,
    val accountLabel: String,
    val isFavorite: Boolean,
    val installedVersionCode: Long?,
    val latestVersionCode: Long?,
    val lastUpdatedAt: Instant?,
)
