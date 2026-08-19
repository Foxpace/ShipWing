package com.tomasrepcik.shipwing.feature.accounts.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeGoogleProfileRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ConnectGoogleAccountUseCaseTest {
    private lateinit var accounts: FakeAccountRepository
    private lateinit var profiles: FakeGoogleProfileRepository
    private lateinit var sut: ConnectGoogleAccountUseCase

    @Before
    fun setUp() {
        accounts = FakeAccountRepository()
        profiles = FakeGoogleProfileRepository()
        sut = ConnectGoogleAccountUseCase(profiles, accounts)
    }

    @Test
    fun `Given a valid Google token when connecting then its email and token are persisted`() = runTest {
        // GIVEN
        val token = "access-token"

        // WHEN
        val result = sut(token)

        // THEN
        assertEquals(AppResult.Success(TestFixtures.accountId), result)
        assertEquals(listOf("qa@example.com" to "access-token"), accounts.savedGoogleAccounts)
    }

    @Test
    fun `Given Google profile loading fails when the account connects then persistence is skipped`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.UNAUTHORIZED, "token rejected"))
        profiles.result = failure

        // WHEN
        val result = sut("access-token")

        // THEN
        assertEquals(failure, result)
        assertTrue(accounts.savedGoogleAccounts.isEmpty())
    }

    @Test
    fun `Given local account persistence fails when Google profile loads then that failure is returned`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "save failed"))
        accounts.saveGoogleResult = failure

        // WHEN
        val result = sut("access-token")

        // THEN
        assertEquals(failure, result)
    }

}
