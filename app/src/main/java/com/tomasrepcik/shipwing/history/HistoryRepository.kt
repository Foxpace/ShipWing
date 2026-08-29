package com.tomasrepcik.shipwing.history

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.history.InstallationAttempt
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeHistory(): Flow<AppResult<List<InstallationAttempt>>>
    suspend fun record(attempt: InstallationAttempt): AppResult<Unit>
    suspend fun cleanup(): AppResult<Unit>
}
