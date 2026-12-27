package com.tomasrepcik.shipwing.accounts.onboarding

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.accounts.google.GOOGLE_AUTHORIZATION_SCOPE_URIS
import com.tomasrepcik.shipwing.accounts.google.toAccessTokenResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runAsAppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import kotlinx.coroutines.tasks.await

@Composable
internal fun rememberGoogleAuthorization(
    client: AuthorizationClient,
    onAction: (OnboardingAction) -> Unit,
): suspend () -> Unit {
    val consent = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        onAction(readGoogleAuthorization(client, result.data))
    }
    return {
        val authorization = runSuspendAsAppResult(Throwable::toAuthorizationError) {
            client.authorize(createGoogleAuthorizationRequest()).await()
        }
        when (authorization) {
            is AppResult.Failure -> onAction(OnboardingAction.GoogleAuthorizationFailed(authorization.error))
            is AppResult.Success -> {
                val result = authorization.value
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) {
                    consent.launch(IntentSenderRequest.Builder(pending).build())
                } else {
                    onAction(result.toOnboardingAction())
                }
            }
        }
    }
}

private fun readGoogleAuthorization(client: AuthorizationClient, intent: Intent?): OnboardingAction {
    if (intent == null) {
        return OnboardingAction.GoogleAuthorizationFailed(mapGoogleAuthorizationError(CommonStatusCodes.CANCELED))
    }
    val authorization = runAsAppResult(Throwable::toAuthorizationError) {
        client.getAuthorizationResultFromIntent(intent)
    }
    return when (authorization) {
        is AppResult.Failure -> OnboardingAction.GoogleAuthorizationFailed(authorization.error)
        is AppResult.Success -> authorization.value.toOnboardingAction()
    }
}

private fun AuthorizationResult.toOnboardingAction(): OnboardingAction =
    when (val token = toAccessTokenResult()) {
        is AppResult.Success -> OnboardingAction.GoogleAuthorizationSucceeded(token.value)
        is AppResult.Failure -> OnboardingAction.GoogleAuthorizationFailed(token.error)
    }

private fun createGoogleAuthorizationRequest(): AuthorizationRequest = AuthorizationRequest.builder()
    .setRequestedScopes(GOOGLE_AUTHORIZATION_SCOPE_URIS.map(::Scope))
    .setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
    .build()

private fun Throwable.toAuthorizationError(): AppError {
    val statusCode = (this as? ApiException)?.statusCode
    return mapGoogleAuthorizationError(statusCode, this)
}

internal fun mapGoogleAuthorizationError(statusCode: Int?, cause: Throwable? = null): AppError {
    val code = when (statusCode) {
        CommonStatusCodes.DEVELOPER_ERROR -> AppErrorCode.UNAUTHORIZED
        CommonStatusCodes.NETWORK_ERROR -> AppErrorCode.NETWORK
        else -> AppErrorCode.UNKNOWN
    }
    return AppError(
        code = code,
        diagnosticMessage = "Interactive Google authorization failed",
        cause = cause,
        context = mapOf("googleStatusCode" to (statusCode?.toString() ?: "unknown")),
        isRetryable = statusCode == CommonStatusCodes.INTERNAL_ERROR ||
            statusCode == CommonStatusCodes.NETWORK_ERROR,
    )
}
