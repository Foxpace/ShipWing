package com.tomasrepcik.shipwing.feature.accounts.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId

interface AccountDataRemover {
    suspend fun removeAccountData(accountId: AccountId): AppResult<Unit>
}
