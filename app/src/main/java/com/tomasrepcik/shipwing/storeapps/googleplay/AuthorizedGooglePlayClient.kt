package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.then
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
    ): AppResult<T> = executeResult(accountId, operation) { authorization ->
        runSuspendAsAppResult({ throwable -> throwable.toNetworkError(operation) }) {
            call(authorization)
        }
    }

    suspend fun <T> executeResult(
        accountId: AccountId,
        operation: String,
        call: suspend (authorization: String) -> AppResult<T>,
    ): AppResult<T> {
        val remoteAccessTokenResult = remoteAccessTokens.loadAccessToken(accountId)
        if (remoteAccessTokenResult is AppResult.Failure) return remoteAccessTokenResult
        val remoteAuthorizationHeader = "Bearer ${(remoteAccessTokenResult as AppResult.Success).value}"
        val remoteCallResult = runSuspendAsAppResult({ throwable -> throwable.toNetworkError(operation) }) {
            call(remoteAuthorizationHeader)
        }.then { result -> result }
        if (remoteCallResult is AppResult.Failure && remoteCallResult.error.code == AppErrorCode.UNAUTHORIZED) {
            val tokenClearResult = remoteAccessTokens.clearAccessToken(accountId, remoteAccessTokenResult.value)
            if (tokenClearResult is AppResult.Failure) {
                tokenClearResult.error.recordFailure(operation = "clearRejectedGoogleToken")
            }
        }
        return remoteCallResult
    }
}
