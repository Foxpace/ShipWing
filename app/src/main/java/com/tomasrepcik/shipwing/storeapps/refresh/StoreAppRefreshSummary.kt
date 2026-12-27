package com.tomasrepcik.shipwing.storeapps.refresh

import com.tomasrepcik.shipwing.platform.AppError

data class StoreAppRefreshSummary(
    val storeAppPackageCount: Int,
    val storeAppBuildCount: Int,
    val failedAccountLabels: List<String>,
    val firstAccountError: AppError? = null,
    val notificationError: AppError? = null,
)
