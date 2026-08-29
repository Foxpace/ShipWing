package com.tomasrepcik.shipwing.feature.accounts.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeGoogleAuthorizationRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ConnectGoogleAccountUseCaseTest {
    private lateinit var accounts: FakeAccountRepository
    private lateinit var googleAuthorization: FakeGoogleAuthorizationRepository
    private lateinit var sut: ConnectGoogleAccountUseCase

    @Before
    fun setUp() {
        accounts = FakeAccountRepository()
        googleAuthorization = FakeGoogleAuthorizationRepository()
        sut = ConnectGoogleAccountUseCase(googleAuthorization, accounts)
    }

    @Test
    fun `Given a valid Google token when connecting then its email and token are persisted`() = runTest {
        // GIVEN
        val accessToken = "access-token"

        // WHEN
        val accountConnectionResult = sut(accessToken)

        // THEN
        assertEquals(AppResult.Success(TestFixtures.accountId), accountConnectionResult)
        assertEquals(listOf("qa@example.com" to "access-token"), accounts.savedGoogleAccounts)
    }

    @Test
    fun `Given Google profile loading fails when the account connects then persistence is skipped`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.UNAUTHORIZED, "token rejected"))
        googleAuthorization.emailResult = failure

        // WHEN
        val accountConnectionResult = sut("access-token")

        // THEN
        assertEquals(failure, accountConnectionResult)
        assertTrue(accounts.savedGoogleAccounts.isEmpty())
    }

    @Test
    fun `Given local account persistence fails when Google profile loads then that failure is returned`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "save failed"))
        accounts.saveGoogleResult = failure

        // WHEN
        val accountConnectionResult = sut("access-token")

        // THEN
        assertEquals(failure, accountConnectionResult)
    }

}
