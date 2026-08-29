package com.tomasrepcik.shipwing.feature.applications.domain.usecase

data class StoreAppRefreshSummary(
    val storeAppPackageCount: Int,
    val storeAppBuildCount: Int,
    val failedAccountLabels: List<String>,
)
