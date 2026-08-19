package com.tomasrepcik.shipwing.core.model

import java.time.Instant

data class AppIdentity(
    val accountId: AccountId,
    val packageName: String,
)

data class ApplicationSummary(
    val identity: AppIdentity,
    val name: String,
    val accountLabel: String,
    val isFavorite: Boolean,
    val installedVersionCode: Long?,
    val latestVersionCode: Long?,
    val lastUpdatedAt: Instant?,
)
