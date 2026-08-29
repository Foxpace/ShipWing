package com.tomasrepcik.shipwing.feature.history.data

import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptDao
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptEntity
import com.tomasrepcik.shipwing.feature.history.data.repository.RoomHistoryRepository
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.test.TestFixtures
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RoomHistoryRepositoryTest {
    @Test
    fun `Given Room observation fails when history is observed then an AppResult failure is emitted`() = runTest {
        // GIVEN
        val databaseFailure = IllegalStateException("database unavailable")
        val localInstallationAttempts = FakeInstallationAttemptDao(flow { throw databaseFailure })
        val repository = RoomHistoryRepository(
            localInstallationAttempts,
            TestDispatchers(StandardTestDispatcher(testScheduler)),
            clock(),
        )

        // WHEN
        val historyResult = repository.observeHistory().single()

        // THEN
        val failure = historyResult as AppResult.Failure
        assertEquals(AppErrorCode.STORAGE, failure.error.code)
        assertSame(databaseFailure, failure.error.cause)
    }

    @Test
    fun `Given Room write fails when an installation is recorded then an AppResult failure is returned`() = runTest {
        // GIVEN
        val databaseFailure = IllegalStateException("database unavailable")
        val localInstallationAttempts = FakeInstallationAttemptDao().apply { insertFailure = databaseFailure }
        val repository = RoomHistoryRepository(
            localInstallationAttempts,
            TestDispatchers(StandardTestDispatcher(testScheduler)),
            clock(),
        )

        // WHEN
        val recordResult = repository.record(installationAttempt())

        // THEN
        val failure = recordResult as AppResult.Failure
        assertEquals(AppErrorCode.STORAGE, failure.error.code)
        assertSame(databaseFailure, failure.error.cause)
    }

    private fun installationAttempt() = InstallationAttempt(
        storeAppPackageId = TestFixtures.storeAppPackageId,
        storeAppName = "Example",
        track = "internal",
        releaseName = "Version 42",
        versionCode = 42,
        occurredAt = Instant.EPOCH,
        action = InstallationAction.INSTALL,
        result = InstallationResult.COMPLETED,
    )

    private fun clock(): Clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)

    private class FakeInstallationAttemptDao(
        private val observedHistory: Flow<List<InstallationAttemptEntity>> = flowOf(emptyList()),
    ) : InstallationAttemptDao {
        var insertFailure: RuntimeException? = null

        override fun observeRecent(): Flow<List<InstallationAttemptEntity>> = observedHistory

        override suspend fun insert(entry: InstallationAttemptEntity) {
            insertFailure?.let { failure -> throw failure }
        }

        override suspend fun deleteOlderThan(cutoffEpochMillis: Long) = Unit
        override suspend fun trimToLimit() = Unit
        override suspend fun deleteForAccount(accountId: String) = Unit
        override suspend fun deleteAll() = Unit
    }

    private class TestDispatchers(
        override val io: CoroutineDispatcher,
    ) : DispatchersProvider {
        override val default: CoroutineDispatcher = io
    }
}
