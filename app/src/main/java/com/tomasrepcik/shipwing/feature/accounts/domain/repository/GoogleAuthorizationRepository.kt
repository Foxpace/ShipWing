package com.tomasrepcik.shipwing.feature.accounts.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult

interface GoogleAuthorizationRepository {
    suspend fun revoke(email: String): AppResult<Unit>
}
