package com.tomasrepcik.shipwing.feature.accounts.data.repository

import android.accounts.Account
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoService
import com.tomasrepcik.shipwing.feature.accounts.data.remote.toEmailResult
import com.tomasrepcik.shipwing.feature.accounts.domain.model.GOOGLE_AUTHORIZATION_SCOPE_URIS
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import kotlinx.coroutines.tasks.await

class GoogleAccountAuthorizationRepository(
    private val remoteAuthorizationClient: AuthorizationClient,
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
            remoteAuthorizationClient.authorize(remoteAuthorizationRequest).await()
        }

        return when (remoteAuthorizationResult) {
            is AppResult.Failure -> remoteAuthorizationResult
            is AppResult.Success -> remoteAuthorizationResult.value.toAccessTokenResult()
        }
    }

    private fun AuthorizationResult.toAccessTokenResult(): AppResult<String> {
        val authorizedAccessToken = accessToken

        return when {
            hasResolution() -> AppResult.Failure(
                AppError(
                    code = AppErrorCode.UNAUTHORIZED,
                    diagnosticMessage = "Google authorization requires foreground user consent",
                    context = mapOf("reauthorizationRequired" to "true"),
                ),
            )
            authorizedAccessToken.isNullOrBlank() -> AppResult.Failure(
                AppError(
                    code = AppErrorCode.UNAUTHORIZED,
                    diagnosticMessage = "Google authorization returned no access token",
                ),
            )
            else -> AppResult.Success(authorizedAccessToken)
        }
    }

    override suspend fun revoke(email: String): AppResult<Unit> {
        val remoteRevocationRequest = RevokeAccessRequest.builder()
            .setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
            .setScopes(requestedScopes())
            .build()

        return runSuspendAsAppResult(
            { failure -> failure.toNetworkError("Google authorization revocation") },
        ) {
            remoteAuthorizationClient.revokeAccess(remoteRevocationRequest).await()
        }
    }

    private fun requestedScopes(): List<Scope> = GOOGLE_AUTHORIZATION_SCOPE_URIS.map(::Scope)

    private companion object {
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
    }
}
