package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider

class AuthorizedGooglePlayClient(
    private val remoteAccessTokens: AccessTokenProvider,
) {
    suspend fun <T> execute(
        accountId: AccountId,
        operation: String,
        call: suspend (authorization: String) -> T,
    ): AppResult<T> {
        val remoteAccessTokenResult = remoteAccessTokens.loadAccessToken(accountId)
        if (remoteAccessTokenResult is AppResult.Failure) return remoteAccessTokenResult
        val remoteAuthorizationHeader = "Bearer ${(remoteAccessTokenResult as AppResult.Success).value}"
        return runSuspendAsAppResult({ throwable -> throwable.toNetworkError(operation) }) {
            call(remoteAuthorizationHeader)
        }
    }
}
