package com.tomasrepcik.shipwing.storeapps

data class StoreAppRefreshSummary(
    val storeAppPackageCount: Int,
    val storeAppBuildCount: Int,
    val failedAccountLabels: List<String>,
)
