package com.tomasrepcik.shipwing.feature.history.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeHistory(): Flow<AppResult<List<InstallationAttempt>>>
    suspend fun record(attempt: InstallationAttempt): AppResult<Unit>
    suspend fun cleanup(): AppResult<Unit>
}
