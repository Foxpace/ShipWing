package com.tomasrepcik.shipwing.feature.history.domain.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeHistory(): Flow<AppResult<List<InstallationHistory>>>
    suspend fun record(attempt: InstallationAttempt): AppResult<Unit>
    suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit>
    suspend fun cleanup(): AppResult<Unit>
}

data class InstallationAttempt(
    val identity: AppIdentity,
    val applicationName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val action: InstallAction,
    val result: InstallResult,
    val error: AppError? = null,
)
