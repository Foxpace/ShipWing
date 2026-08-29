package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.Account
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAccountRepository(
    initial: AppResult<List<Account>> = AppResult.Success(listOf(TestFixtures.account())),
) : AccountRepository {
    val observed = MutableStateFlow(initial)
    var importResult: AppResult<AccountId> = AppResult.Success(TestFixtures.accountId)
    var updateLabelResult: AppResult<Unit> = AppResult.Success(Unit)
    var saveGoogleResult: AppResult<AccountId> = AppResult.Success(TestFixtures.accountId)
    var credentialResult: AppResult<AccountCredential> = AppResult.Success(TestFixtures.serviceAccountCredential())
    val importedServiceAccounts = mutableListOf<String>()
    val renamed = mutableListOf<Pair<AccountId, String>>()
    val savedGoogleAccounts = mutableListOf<Pair<String, String>>()

    override fun observeAccounts(): Flow<AppResult<List<Account>>> = observed
    override suspend fun accounts(): AppResult<List<Account>> = observed.value

    override suspend fun importServiceAccount(json: String): AppResult<AccountId> {
        importedServiceAccounts += json
        return importResult
    }

    override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> {
        savedGoogleAccounts += email to accessToken
        return saveGoogleResult
    }

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> = credentialResult

    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> {
        renamed += accountId to label
        return updateLabelResult
    }

    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun markRefreshed(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
}

class FakeGoogleAuthorizationRepository(
    var emailResult: AppResult<String> = AppResult.Success("qa@example.com"),
) : GoogleAuthorizationRepository {
    var refreshedAccessTokenResult: AppResult<String> = AppResult.Success("refreshed-access-token")
    val accessTokens = mutableListOf<String>()
    val refreshedEmails = mutableListOf<String>()

    override suspend fun loadEmailAddress(accessToken: String): AppResult<String> {
        accessTokens += accessToken
        return emailResult
    }

    override suspend fun refreshAccessToken(email: String): AppResult<String> {
        refreshedEmails += email
        return refreshedAccessTokenResult
    }

    override suspend fun revoke(email: String): AppResult<Unit> = AppResult.Success(Unit)
}
