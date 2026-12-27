package com.tomasrepcik.shipwing.accounts.google

import android.accounts.Account
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.network.toNetworkError
import kotlinx.coroutines.tasks.await

class GoogleAccountAuthorizationRepository(
    private val remoteAuthorizationClient: () -> AuthorizationClient,
    private val remoteUserInfoService: GoogleUserInfoService,
) : GoogleAuthorizationRepository {
    override suspend fun loadEmailAddress(accessToken: String): AppResult<String> {
        val remoteUserInfoResult = runSuspendAsAppResult(
            { failure -> failure.toNetworkError("Google account profile lookup") },
        ) {
            remoteUserInfoService.fetchUserInfo("Bearer $accessToken")
        }

        return when (remoteUserInfoResult) {
            is AppResult.Failure -> remoteUserInfoResult
            is AppResult.Success -> remoteUserInfoResult.value.toEmailResult()
        }
    }

    override suspend fun refreshAccessToken(email: String): AppResult<String> {
        val remoteAuthorizationRequest = AuthorizationRequest.builder()
            .setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
            .setRequestedScopes(requestedScopes())
            .build()
        val remoteAuthorizationResult = runSuspendAsAppResult(
            { failure -> failure.toNetworkError("Google account authorization") },
        ) {
            remoteAuthorizationClient().authorize(remoteAuthorizationRequest).await()
        }

        return when (remoteAuthorizationResult) {
            is AppResult.Failure -> remoteAuthorizationResult
            is AppResult.Success -> remoteAuthorizationResult.value.toAccessTokenResult()
        }
    }

    override suspend fun clearAccessToken(accessToken: String): AppResult<Unit> =
        runSuspendAsAppResult({ failure -> failure.toNetworkError("Google access token invalidation") }) {
            remoteAuthorizationClient().clearToken(
                ClearTokenRequest.builder().setToken(accessToken).build(),
            ).await()
        }

    override suspend fun revoke(email: String): AppResult<Unit> {
        val remoteRevocationRequest = RevokeAccessRequest.builder()
            .setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
            .setScopes(requestedScopes())
            .build()

        return runSuspendAsAppResult(
            { failure -> failure.toNetworkError("Google authorization revocation") },
        ) {
            remoteAuthorizationClient().revokeAccess(remoteRevocationRequest).await()
        }
    }

    private fun requestedScopes(): List<Scope> = GOOGLE_AUTHORIZATION_SCOPE_URIS.map(::Scope)

    private companion object {
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
    }
}
