package com.tomasrepcik.shipwing.accounts.google

import com.tomasrepcik.shipwing.platform.AppResult

interface GoogleAuthorizationRepository {
    suspend fun loadEmailAddress(accessToken: String): AppResult<String>
    suspend fun refreshAccessToken(email: String): AppResult<String>
    suspend fun clearAccessToken(accessToken: String): AppResult<Unit>
    suspend fun revoke(email: String): AppResult<Unit>
}
