package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.FakeAccountRepository
import com.tomasrepcik.shipwing.testing.FakeGoogleAuthorizationRepository
import com.tomasrepcik.shipwing.testing.FakeStoreAppRepository
import com.tomasrepcik.shipwing.testing.TestFixtures
import com.tomasrepcik.shipwing.testing.refreshAppsFixture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectAccountUseCaseTest {
    private val apps = FakeStoreAppRepository()
    private val accounts = FakeAccountRepository()
    private val googleAuthorization = FakeGoogleAuthorizationRepository()

    private fun connection(
        profiles: FakeAccountRepository = accounts,
        google: FakeGoogleAuthorizationRepository = googleAuthorization,
    ) = ConnectAccountUseCase(google, profiles, refreshAppsFixture(profiles, apps))

    @Test
    fun `Given a valid Google token when connecting then only the email is persisted`() = runTest {
        // GIVEN
        val sut = connection()
        val accessToken = "access-token"

        // WHEN
        val accountConnectionResult = sut.connectGoogle(accessToken)

        // THEN
        assertEquals(AppResult.Success(TestFixtures.accountId), accountConnectionResult)
        assertEquals(listOf(TestFixtures.accountId), apps.refreshedAccounts)
        assertEquals(listOf(accessToken), googleAuthorization.accessTokens)
        assertEquals(listOf("qa@example.com"), accounts.savedGoogleAccounts)
    }

    @Test
    fun `Given Google profile loading fails when the account connects then persistence is skipped`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.UNAUTHORIZED, "token rejected"))
        val sut = connection(google = FakeGoogleAuthorizationRepository(emailResult = failure))

        // WHEN
        val accountConnectionResult = sut.connectGoogle("access-token")

        // THEN
        assertEquals(failure, accountConnectionResult)
        assertTrue(apps.refreshedAccounts.isEmpty())
        assertTrue(accounts.savedGoogleAccounts.isEmpty())
    }

    @Test
    fun `Given local account persistence fails when Google profile loads then that failure is returned`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "save failed"))
        val sut = connection(FakeAccountRepository(saveGoogleResult = failure))

        // WHEN
        val accountConnectionResult = sut.connectGoogle("access-token")

        // THEN
        assertEquals(failure, accountConnectionResult)
        assertTrue(apps.refreshedAccounts.isEmpty())
    }

    @Test
    fun `Given a service account when imported then only the saved profile refreshes`() = runTest {
        // GIVEN
        val imported = AccountId("imported")
        val sut = connection(FakeAccountRepository(importResult = AppResult.Success(imported)))

        // WHEN
        val connection = sut.importServiceAccount(TestFixtures.serviceAccountJson)

        // THEN
        assertEquals(AppResult.Success(imported), connection)
        assertEquals(listOf(imported), apps.refreshedAccounts)
    }
}
