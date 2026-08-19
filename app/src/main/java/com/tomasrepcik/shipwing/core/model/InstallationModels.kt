package com.tomasrepcik.shipwing.core.model

import java.time.Instant

enum class InstallAction { INSTALL, UPDATE, REINSTALL, DOWNGRADE }

enum class InstallResult { COMPLETED, CANCELLED, FAILED }

data class InstallationHistory(
    val id: Long,
    val identity: AppIdentity,
    val applicationName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val timestamp: Instant,
    val action: InstallAction,
    val result: InstallResult,
    val errorCode: String?,
    val safeDiagnostic: String?,
)
