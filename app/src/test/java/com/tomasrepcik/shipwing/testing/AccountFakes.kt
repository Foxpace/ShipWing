package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAccountRepository(
    initial: AppResult<List<Account>> = AppResult.Success(listOf(TestFixtures.account())),
    private val importResult: AppResult<AccountId> = AppResult.Success(TestFixtures.accountId),
    private val saveGoogleResult: AppResult<AccountId> = AppResult.Success(TestFixtures.accountId),
    private val credentialResult: AppResult<AccountCredential> =
        AppResult.Success(TestFixtures.serviceAccountCredential()),
) : AccountRepository {
    val observed = MutableStateFlow(initial)
    val importedServiceAccounts = mutableListOf<String>()
    val savedGoogleAccounts = mutableListOf<String>()

    override fun observeAccounts(): Flow<AppResult<List<Account>>> = observed
    override suspend fun accounts(): AppResult<List<Account>> = observed.value

    override suspend fun importServiceAccount(json: String): AppResult<AccountId> {
        importedServiceAccounts += json
        return importResult
    }

    override suspend fun saveGoogleAccount(email: String): AppResult<AccountId> {
        savedGoogleAccounts += email
        return saveGoogleResult
    }

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> = credentialResult

}

class FakeGoogleAuthorizationRepository(
    private val emailResult: AppResult<String> = AppResult.Success("qa@example.com"),
) : GoogleAuthorizationRepository {
    val accessTokens = mutableListOf<String>()
    val refreshedEmails = mutableListOf<String>()

    override suspend fun loadEmailAddress(accessToken: String): AppResult<String> {
        accessTokens += accessToken
        return emailResult
    }

    val clearedTokens = mutableListOf<String>()

    override suspend fun clearAccessToken(accessToken: String): AppResult<Unit> {
        clearedTokens += accessToken
        return AppResult.Success(Unit)
    }
    override suspend fun refreshAccessToken(email: String): AppResult<String> {
        refreshedEmails += email
        return AppResult.Success("refreshed-access-token")
    }

    override suspend fun revoke(email: String): AppResult<Unit> = AppResult.Success(Unit)
}
