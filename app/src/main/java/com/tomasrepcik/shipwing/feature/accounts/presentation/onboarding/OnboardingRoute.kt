package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.feature.accounts.domain.model.GOOGLE_AUTHORIZATION_SCOPE_URIS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.koin.compose.koinInject
import org.koin.androidx.compose.koinViewModel

@Composable
fun OnboardingRoute(
    onBack: () -> Unit,
) {
    val viewModel: OnboardingViewModel = koinViewModel()
    val googleAuthorizationClient: AuthorizationClient = koinInject()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val systemCallbacks = OnboardingSystemCallbacks(
        openServiceAccountFilePicker = rememberServiceAccountPicker(viewModel),
        requestGoogleAuthorization = rememberGoogleAuthorization(viewModel, googleAuthorizationClient),
        navigateBack = onBack,
    )
    LaunchedEffect(viewModel) {
        viewModel.effects.collect(systemCallbacks::handle)
    }
    OnboardingScreen(uiState, viewModel::onAction)
}

@Composable
private fun rememberGoogleAuthorization(
    viewModel: OnboardingViewModel,
    remoteAuthorizationClient: AuthorizationClient,
): suspend () -> Unit {
    val authorizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        handleAuthorizationIntent(activityResult.data, remoteAuthorizationClient, viewModel)
    }
    return {
        requestGoogleAuthorization(remoteAuthorizationClient, authorizationLauncher::launch, viewModel)
    }
}

private fun handleAuthorizationIntent(
    authorizationIntent: Intent?,
    authorizationClient: AuthorizationClient,
    viewModel: OnboardingViewModel,
) {
    if (authorizationIntent == null) {
        viewModel.onAction(
            OnboardingAction.GoogleAuthorizationFailed(
                mapGoogleAuthorizationError(CommonStatusCodes.CANCELED),
            ),
        )
        return
    }
    runCatching { authorizationClient.getAuthorizationResultFromIntent(authorizationIntent) }
        .onSuccess(viewModel::submitAuthorization)
        .onFailure { throwable ->
            viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(throwable.toAuthorizationError()))
        }
}

private suspend fun requestGoogleAuthorization(
    authorizationClient: AuthorizationClient,
    launchResolution: (IntentSenderRequest) -> Unit,
    viewModel: OnboardingViewModel,
) {
    val authorizationResult = try {
        authorizationClient.authorize(createGoogleAuthorizationRequest()).await()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: ApiException) {
        return viewModel.submitAuthorizationFailure(exception)
    }
    val authorizationResolution = authorizationResult.pendingIntent
    if (authorizationResult.hasResolution() && authorizationResolution != null) {
        launchResolution(IntentSenderRequest.Builder(authorizationResolution).build())
    } else {
        viewModel.submitAuthorization(authorizationResult)
    }
}

private fun OnboardingViewModel.submitAuthorizationFailure(exception: ApiException) {
    onAction(OnboardingAction.GoogleAuthorizationFailed(exception.toAuthorizationError()))
}

private fun OnboardingViewModel.submitAuthorization(authorizationResult: AuthorizationResult) {
    val accessToken = authorizationResult.accessToken
    val action = if (accessToken.isNullOrBlank()) {
        OnboardingAction.GoogleAuthorizationFailed(
            AppError(
                code = AppErrorCode.UNAUTHORIZED,
                diagnosticMessage = "Google authorization returned no access token",
            ),
        )
    } else {
        OnboardingAction.GoogleAuthorizationSucceeded(accessToken)
    }
    onAction(action)
}

@Composable
private fun rememberServiceAccountPicker(viewModel: OnboardingViewModel): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val stream = context.contentResolver.openInputStream(uri)
        val json = stream?.bufferedReader()?.use { reader -> reader.readText() }
        if (json != null) viewModel.onAction(OnboardingAction.ServiceAccountFileLoaded(json))
    }
    return { launcher.launch("application/json") }
}

private data class OnboardingSystemCallbacks(
    val openServiceAccountFilePicker: () -> Unit,
    val requestGoogleAuthorization: suspend () -> Unit,
    val navigateBack: () -> Unit,
) {
    suspend fun handle(effect: OnboardingEffect) {
        when (effect) {
            OnboardingEffect.OpenServiceAccountFilePicker -> openServiceAccountFilePicker()
            OnboardingEffect.RequestGoogleAuthorization -> requestGoogleAuthorization()
            OnboardingEffect.NavigateBack -> navigateBack()
        }
    }
}

private fun createGoogleAuthorizationRequest(): AuthorizationRequest = AuthorizationRequest.builder()
    .setRequestedScopes(GOOGLE_AUTHORIZATION_SCOPE_URIS.map(::Scope))
    .setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
    .build()

private fun Throwable.toAuthorizationError(): AppError {
    val statusCode = (this as? ApiException)?.statusCode
    val error = mapGoogleAuthorizationError(statusCode, this)
    AppDiagnostics.recordError(error, operation = "googleAuthorization")
    return error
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
