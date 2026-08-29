package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountCredential
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAccounts(): Flow<AppResult<List<Account>>>
    suspend fun accounts(): AppResult<List<Account>>
    suspend fun importServiceAccount(json: String): AppResult<AccountId>
    suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId>
    suspend fun credential(accountId: AccountId): AppResult<AccountCredential>
    suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit>
    suspend fun disconnect(accountId: AccountId): AppResult<Unit>
    suspend fun markRefreshed(accountId: AccountId): AppResult<Unit>
}
