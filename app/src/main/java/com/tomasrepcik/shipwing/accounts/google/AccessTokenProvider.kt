package com.tomasrepcik.shipwing.accounts.google

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.AppResult

interface AccessTokenProvider {
    suspend fun loadAccessToken(accountId: AccountId): AppResult<String>
    suspend fun clearAccessToken(accountId: AccountId, accessToken: String): AppResult<Unit>
}
