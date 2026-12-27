package com.tomasrepcik.shipwing.history.storage

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.TestDispatchers
import com.tomasrepcik.shipwing.testing.TestFixtures
import java.time.Clock
import java.time.Instant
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
        val localInstallationAttempts = FakeInstallationAttemptDao(insertFailure = databaseFailure)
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

    @Test
    fun `Given an installation error when saving history then only safe context reaches storage`() = runTest {
        // GIVEN
        val dao = FakeInstallationAttemptDao()
        val repository = RoomHistoryRepository(dao, TestDispatchers(StandardTestDispatcher(testScheduler)), clock())
        val context = mapOf("httpStatus" to "403", "body" to "private response", "operation" to "user@example.com")
        val error = AppError(AppErrorCode.FORBIDDEN, "private message", context = context)
        val failed = installationAttempt().copy(result = InstallationResult.FAILED, error = error)

        // WHEN
        val result = repository.record(failed)

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertEquals("httpStatus=403", dao.saved?.errorDiagnosticMessage)
    }

    @Test
    fun `Given a removed account when Android reports completion then no history is recreated`() = runTest {
        // GIVEN
        val dao = FakeInstallationAttemptDao(accountPresent = false)
        val repository = RoomHistoryRepository(dao, TestDispatchers(StandardTestDispatcher(testScheduler)), clock())

        // WHEN
        val result = repository.record(installationAttempt())

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertEquals(null, dao.saved)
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

    private fun clock(): Clock = TestClock(Instant.EPOCH)

    private class FakeInstallationAttemptDao(
        private val observedHistory: Flow<List<InstallationAttemptEntity>> = flowOf(emptyList()),
        private val insertFailure: RuntimeException? = null,
        private val accountPresent: Boolean = true,
    ) : InstallationAttemptDao {
        var saved: InstallationAttemptEntity? = null
            private set

        override fun observeRecent(): Flow<List<InstallationAttemptEntity>> = observedHistory

        override suspend fun accountExists(accountId: String) = accountPresent

        override suspend fun insert(entry: InstallationAttemptEntity) {
            insertFailure?.let { failure -> throw failure }
            saved = entry
        }

        override suspend fun deleteOlderThan(cutoffEpochMillis: Long) = Unit
        override suspend fun trimToLimit() = Unit
        override suspend fun deleteForAccount(accountId: String) = Unit
    }
}
