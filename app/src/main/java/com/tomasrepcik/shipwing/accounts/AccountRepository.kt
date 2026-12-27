package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppResult
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAccounts(): Flow<AppResult<List<Account>>>
    suspend fun accounts(): AppResult<List<Account>>
    suspend fun importServiceAccount(json: String): AppResult<AccountId>
    suspend fun saveGoogleAccount(email: String): AppResult<AccountId>
    suspend fun credential(accountId: AccountId): AppResult<AccountCredential>
}
