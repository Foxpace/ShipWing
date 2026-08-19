package com.tomasrepcik.shipwing.feature.downloads.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.InstallAction

data class InstallationRequest(
    val downloadId: String,
    val packageName: String,
    val action: InstallAction,
)

interface InstallationWorkflow {
    suspend fun verify(request: InstallationRequest): AppResult<Unit>
    suspend fun uninstall(packageName: String): AppResult<Unit>
    suspend fun install(downloadId: String): AppResult<Unit>
    suspend fun complete(request: InstallationRequest): AppResult<Unit>
    suspend fun record(request: InstallationRequest, result: AppResult<Unit>): AppResult<Unit>
}
