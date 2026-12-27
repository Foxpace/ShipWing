package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppResult

interface AccountDataRemover {
    suspend fun removeAccountData(accountId: AccountId): AppResult<Unit>
}
