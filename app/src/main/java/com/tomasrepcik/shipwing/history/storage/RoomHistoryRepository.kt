package com.tomasrepcik.shipwing.history.storage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.asAppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptDao
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptEntity
import com.tomasrepcik.shipwing.history.storage.toDomain
import com.tomasrepcik.shipwing.history.HistoryRepository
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
