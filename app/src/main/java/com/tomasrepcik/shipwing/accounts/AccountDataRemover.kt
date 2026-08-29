package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId

interface AccountDataRemover {
    suspend fun removeAccountData(accountId: AccountId): AppResult<Unit>
}
