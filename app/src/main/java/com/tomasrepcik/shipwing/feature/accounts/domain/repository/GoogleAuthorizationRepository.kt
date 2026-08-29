package com.tomasrepcik.shipwing.feature.accounts.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult

interface GoogleAuthorizationRepository {
    suspend fun loadEmailAddress(accessToken: String): AppResult<String>
    suspend fun refreshAccessToken(email: String): AppResult<String>
    suspend fun revoke(email: String): AppResult<Unit>
}
