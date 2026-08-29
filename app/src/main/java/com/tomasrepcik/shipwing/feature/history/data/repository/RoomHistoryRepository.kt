package com.tomasrepcik.shipwing.feature.history.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.asAppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptDao
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptEntity
import com.tomasrepcik.shipwing.feature.history.data.local.toDomain
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomHistoryRepository(
    private val localInstallationAttempts: InstallationAttemptDao,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock,
) : HistoryRepository {
    override fun observeHistory(): Flow<AppResult<List<InstallationAttempt>>> =
        localInstallationAttempts.observeRecent()
            .map { localHistoryEntries -> localHistoryEntries.map(InstallationAttemptEntity::toDomain) }
            .asAppResult(HISTORY_STORAGE_ERROR)

    override suspend fun record(attempt: InstallationAttempt): AppResult<Unit> = withContext(dispatchers.io) {
        val installationAttemptToWrite = attempt.toEntity()
        val historyCutoffEpochMillis = calculateHistoryCutoffEpochMillis()
        runSuspendAsAppResult(HISTORY_STORAGE_ERROR) {
            localInstallationAttempts.recordAndPrune(installationAttemptToWrite, historyCutoffEpochMillis)
        }
    }

    override suspend fun cleanup(): AppResult<Unit> = withContext(dispatchers.io) {
        val historyCutoffEpochMillis = calculateHistoryCutoffEpochMillis()
        runSuspendAsAppResult(HISTORY_STORAGE_ERROR) {
            localInstallationAttempts.prune(historyCutoffEpochMillis)
        }
    }

    private fun calculateHistoryCutoffEpochMillis(): Long =
        clock.instant().minus(Duration.ofDays(MAX_AGE_DAYS)).toEpochMilli()

    private fun InstallationAttempt.toEntity() = InstallationAttemptEntity(
        accountId = storeAppPackageId.accountId.value,
        packageName = storeAppPackageId.packageName,
        storeAppName = storeAppName,
        track = track,
        releaseName = releaseName,
        versionCode = versionCode,
        timestampEpochMillis = occurredAt.toEpochMilli(),
        action = action.name,
        result = result.name,
        errorCode = error?.code?.name,
        errorDiagnosticMessage = error?.context?.entries?.joinToString { errorContext ->
            "${errorContext.key}=${errorContext.value}"
        } ?: error?.diagnosticMessage,
    )

    companion object {
        private const val MAX_AGE_DAYS = 90L
        private val HISTORY_STORAGE_ERROR = AppError(
            code = AppErrorCode.STORAGE,
            diagnosticMessage = "Installation history storage operation failed",
        )
    }
}
