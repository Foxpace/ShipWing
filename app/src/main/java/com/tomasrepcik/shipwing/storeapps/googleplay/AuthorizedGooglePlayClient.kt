package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.network.toNetworkError
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider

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
