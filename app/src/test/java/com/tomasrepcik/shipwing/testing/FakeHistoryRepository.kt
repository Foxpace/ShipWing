package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.history.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHistoryRepository(
    initial: AppResult<List<InstallationAttempt>> = AppResult.Success(listOf(TestFixtures.history())),
) : HistoryRepository {
    val history = MutableStateFlow(initial)

    override fun observeHistory(): Flow<AppResult<List<InstallationAttempt>>> = history
    override suspend fun record(attempt: InstallationAttempt) = AppResult.Success(Unit)
    override suspend fun cleanup() = AppResult.Success(Unit)
}
