package com.tomasrepcik.shipwing.storeapps.refresh

data class StoreAppRefreshSummary(
    val storeAppPackageCount: Int,
    val storeAppBuildCount: Int,
    val failedAccountLabels: List<String>,
)
