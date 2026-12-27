package com.tomasrepcik.shipwing.history

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.time.Instant

enum class InstallationResult { COMPLETED, CANCELLED, FAILED }

data class InstallationAttempt(
    val id: Long = 0,
    val storeAppPackageId: StoreAppPackageId,
    val storeAppName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val occurredAt: Instant,
    val action: InstallationAction,
    val result: InstallationResult,
    val error: AppError? = null,
)
