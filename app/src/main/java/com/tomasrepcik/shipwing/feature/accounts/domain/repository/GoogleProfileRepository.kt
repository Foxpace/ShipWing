package com.tomasrepcik.shipwing.feature.accounts.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult

interface GoogleProfileRepository {
    suspend fun email(accessToken: String): AppResult<String>
}
