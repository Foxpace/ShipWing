package com.tomasrepcik.shipwing.feature.accounts.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAccounts(): Flow<AppResult<List<AccountProfile>>>
    suspend fun accounts(): AppResult<List<AccountProfile>>
    suspend fun importServiceAccount(json: String): AppResult<AccountId>
    suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId>
    suspend fun credential(accountId: AccountId): AppResult<AccountCredential>
    suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit>
    suspend fun disconnect(accountId: AccountId): AppResult<Unit>
    suspend fun markSynced(accountId: AccountId): AppResult<Unit>
    suspend fun remove(accountId: AccountId): AppResult<Unit>
}
