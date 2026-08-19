package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider

class AuthorizedGooglePlayClient(
    private val tokens: AccessTokenProvider,
) {
    suspend fun <T> execute(
        accountId: AccountId,
        operation: String,
        call: suspend (authorization: String) -> T,
    ): AppResult<T> {
        val token = tokens.token(accountId)
        if (token is AppResult.Failure) return token
        val authorization = "Bearer ${(token as AppResult.Success).value}"
        return suspendAppResultOf({ throwable -> throwable.toNetworkError(operation) }) {
            call(authorization)
        }
    }
}
