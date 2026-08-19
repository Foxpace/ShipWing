package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAccountRepository(
    initial: AppResult<List<AccountProfile>> = AppResult.Success(listOf(TestFixtures.account())),
) : AccountRepository {
    val observed = MutableStateFlow(initial)
    var importResult: AppResult<AccountId> = AppResult.Success(TestFixtures.accountId)
    var updateLabelResult: AppResult<Unit> = AppResult.Success(Unit)
    var saveGoogleResult: AppResult<AccountId> = AppResult.Success(TestFixtures.accountId)
    var credentialResult: AppResult<AccountCredential> = AppResult.Success(TestFixtures.serviceAccountCredential())
    val importedServiceAccounts = mutableListOf<String>()
    val renamed = mutableListOf<Pair<AccountId, String>>()
    val savedGoogleAccounts = mutableListOf<Pair<String, String>>()

    override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = observed
    override suspend fun accounts(): AppResult<List<AccountProfile>> = observed.value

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
    override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun remove(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
}

class FakeGoogleProfileRepository(
    var result: AppResult<String> = AppResult.Success("qa@example.com"),
) : GoogleProfileRepository {
    val accessTokens = mutableListOf<String>()

    override suspend fun email(accessToken: String): AppResult<String> {
        accessTokens += accessToken
        return result
    }
}
