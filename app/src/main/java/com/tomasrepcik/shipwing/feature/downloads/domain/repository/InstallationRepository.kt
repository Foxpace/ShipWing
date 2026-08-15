package com.tomasrepcik.shipwing.feature.downloads.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult

interface InstallationRepository {
    suspend fun enqueue(downloadId: String): AppResult<Unit>
    suspend fun enqueueConfirmedDowngrade(downloadId: String): AppResult<Unit>
}
