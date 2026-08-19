package com.tomasrepcik.shipwing.feature.downloads.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRequest
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationWorkflow
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.ProcessInstallationRequestUseCase
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ProcessInstallationRequestUseCaseTest {
    private lateinit var workflow: RecordingWorkflow
    private lateinit var sut: ProcessInstallationRequestUseCase

    @Before
    fun setUp() {
        workflow = RecordingWorkflow()
        sut = ProcessInstallationRequestUseCase(workflow)
    }

    @Test
    fun `Given a valid downgrade when processed then every installation stage runs in order`() = runTest {
        // GIVEN
        val request = TestFixtures.installationRequest()

        // WHEN
        sut(request)

        // THEN
        assertEquals(
            listOf("verify", "uninstall", "install", "complete", "record:success"),
            workflow.calls,
        )
    }

    @Test
    fun `Given APK verification fails when processed then platform mutation is skipped and recorded`() =
        runTest {
        // GIVEN
        workflow.verification = AppResult.Failure(AppError(AppErrorCode.VALIDATION, "invalid APK"))

        // WHEN
        sut(TestFixtures.installationRequest())

        // THEN
        assertEquals(listOf("verify", "record:failure"), workflow.calls)
    }

    private class RecordingWorkflow(
        var verification: AppResult<Unit> = AppResult.Success(Unit),
    ) : InstallationWorkflow {
        val calls = mutableListOf<String>()

        override suspend fun verify(request: InstallationRequest): AppResult<Unit> {
            calls += "verify"
            return verification
        }

        override suspend fun uninstall(packageName: String): AppResult<Unit> {
            calls += "uninstall"
            return AppResult.Success(Unit)
        }

        override suspend fun install(downloadId: String): AppResult<Unit> {
            calls += "install"
            return AppResult.Success(Unit)
        }

        override suspend fun complete(request: InstallationRequest): AppResult<Unit> {
            calls += "complete"
            return AppResult.Success(Unit)
        }

        override suspend fun record(
            request: InstallationRequest,
            result: AppResult<Unit>,
        ): AppResult<Unit> {
            calls += if (result is AppResult.Success) "record:success" else "record:failure"
            return AppResult.Success(Unit)
        }
    }
}
