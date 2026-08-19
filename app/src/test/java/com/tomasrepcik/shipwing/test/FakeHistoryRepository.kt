package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHistoryRepository(
    initial: AppResult<List<InstallationHistory>> = AppResult.Success(listOf(TestFixtures.history())),
) : HistoryRepository {
    val history = MutableStateFlow(initial)

    override fun observeHistory(): Flow<AppResult<List<InstallationHistory>>> = history
    override suspend fun record(attempt: InstallationAttempt) = AppResult.Success(Unit)
    override suspend fun deleteForAccount(accountId: AccountId) = AppResult.Success(Unit)
    override suspend fun cleanup() = AppResult.Success(Unit)
}
