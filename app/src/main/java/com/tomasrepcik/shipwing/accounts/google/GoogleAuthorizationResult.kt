package com.tomasrepcik.shipwing.accounts.google

import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult

fun AuthorizationResult.toAccessTokenResult(): AppResult<String> {
    if (hasResolution()) return authorizationFailure("Google authorization requires foreground user consent")
    val token = accessToken
    if (token.isNullOrBlank()) return authorizationFailure("Google authorization returned no access token")
    return if (grantedScopes.containsAll(GOOGLE_PLAY_SCOPE_URIS)) {
        AppResult.Success(token)
    } else {
        authorizationFailure("Google authorization is missing required Play scopes")
    }
}

private fun authorizationFailure(message: String) = AppResult.Failure(
    AppError(
        code = AppErrorCode.UNAUTHORIZED,
        diagnosticMessage = message,
        context = mapOf("reauthorizationRequired" to "true"),
    ),
)
