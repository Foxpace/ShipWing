package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.accounts.AccountDataRemover
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.accounts.RemoveAccountUseCase
import com.tomasrepcik.shipwing.testing.TestFixtures
import com.tomasrepcik.shipwing.testing.FakeDownloadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoveAccountUseCaseTest {
    @Test
    fun `Given a Google account when removed then authorization and all local data are removed`() = runTest {
        // GIVEN
        val recordedCalls = mutableListOf<String>()
        val localAccountDataRemover = RecordingLocalData(recordedCalls)
        val googleAuthorizationRepository = RecordingAuthorization(recordedCalls)
        val fakeDownloadRepository = FakeDownloadRepository()
        val useCase = RemoveAccountUseCase(
            FakeAccounts(),
            googleAuthorizationRepository,
            fakeDownloadRepository,
            localAccountDataRemover,
        )

        // WHEN
        val accountRemovalResult = useCase(TestFixtures.accountId)

        // THEN
        assertEquals(AppResult.Success(Unit), accountRemovalResult)
        assertEquals(listOf("revoke", "localData"), recordedCalls)
        assertEquals(listOf(TestFixtures.accountId), fakeDownloadRepository.cancelledAccountDownloads)
        assertEquals(listOf(TestFixtures.accountId), localAccountDataRemover.removedAccounts)
    }

    @Test
    fun `Given atomic local removal fails when a Google account is removed then the failure is returned`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "transaction failed"))
        val localAccountDataRemover = RecordingLocalData(removalResult = failure)
        val useCase = RemoveAccountUseCase(
            FakeAccounts(),
            RecordingAuthorization(),
            FakeDownloadRepository(),
            localAccountDataRemover,
        )

        // WHEN
        val accountRemovalResult = useCase(TestFixtures.accountId)

        // THEN
        assertEquals(failure, accountRemovalResult)
        assertEquals(listOf(TestFixtures.accountId), localAccountDataRemover.removedAccounts)
    }

    private class RecordingAuthorization(
        private val calls: MutableList<String> = mutableListOf(),
    ) : GoogleAuthorizationRepository {
        override suspend fun loadEmailAddress(accessToken: String): AppResult<String> = error("Not used")

        override suspend fun refreshAccessToken(email: String): AppResult<String> = error("Not used")

        override suspend fun revoke(email: String): AppResult<Unit> {
            calls += "revoke"
            return AppResult.Success(Unit)
        }
    }

    private class RecordingLocalData(
        private val calls: MutableList<String> = mutableListOf(),
        private val removalResult: AppResult<Unit> = AppResult.Success(Unit),
    ) : AccountDataRemover {
        val removedAccounts = mutableListOf<AccountId>()

        override suspend fun removeAccountData(accountId: AccountId): AppResult<Unit> {
            calls += "localData"
            removedAccounts += accountId
            return removalResult
        }
    }

    private class FakeAccounts : AccountRepository {
        override fun observeAccounts(): Flow<AppResult<List<Account>>> = emptyFlow()
        override suspend fun accounts(): AppResult<List<Account>> = AppResult.Success(emptyList())
        override suspend fun importServiceAccount(json: String): AppResult<AccountId> = error("Not used")
        override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
            error("Not used")

        override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> = AppResult.Success(
            AccountCredential.GoogleOAuth("qa@example.com", "token"),
        )

        override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> = error("Not used")
        override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = error("Not used")
        override suspend fun markRefreshed(accountId: AccountId): AppResult<Unit> = error("Not used")
    }
}
