package com.tomasrepcik.shipwing.feature.history.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import com.tomasrepcik.shipwing.feature.history.data.local.HistoryDao
import com.tomasrepcik.shipwing.feature.history.data.local.HistoryEntity
import com.tomasrepcik.shipwing.feature.history.data.mapper.toDomain
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomHistoryRepository(
    private val dao: HistoryDao,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock = Clock.systemUTC(),
) : HistoryRepository {
    override fun observeHistory(): Flow<AppResult<List<InstallationHistory>>> = dao.observeRecent()
        .map<List<HistoryEntity>, AppResult<List<InstallationHistory>>> { entries ->
            AppResult.Success(entries.map(HistoryEntity::toDomain))
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(storageError(throwable)))
        }

    override suspend fun record(attempt: InstallationAttempt): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            dao.insert(attempt.toEntity(clock.millis()))
            dao.trimToLimit()
            dao.deleteOlderThan(clock.instant().minus(Duration.ofDays(MAX_AGE_DAYS)).toEpochMilli())
        }
    }

    override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) { dao.deleteForAccount(accountId.value) }
    }

    override suspend fun cleanup(): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            dao.trimToLimit()
            dao.deleteOlderThan(clock.instant().minus(Duration.ofDays(MAX_AGE_DAYS)).toEpochMilli())
        }
    }

    private fun InstallationAttempt.toEntity(timestamp: Long) = HistoryEntity(
        accountId = identity.accountId.value,
        packageName = identity.packageName,
        applicationName = applicationName,
        track = track,
        releaseName = releaseName,
        versionCode = versionCode,
        timestampEpochMillis = timestamp,
        action = action.name,
        result = result.name,
        errorCode = error?.code?.name,
        safeDiagnostic = error?.context?.entries?.joinToString { entry -> "${entry.key}=${entry.value}" },
    )

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Installation history storage operation failed",
        cause = throwable,
    )

    companion object {
        private const val MAX_AGE_DAYS = 90L
    }
}
