package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.LocalActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.common.resolve
import com.tomasrepcik.shipwing.core.common.uiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.koin.androidx.compose.koinViewModel

@Composable
fun OnboardingRoute(
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
) {
    val resources = LocalResources.current
    val viewModel: OnboardingViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val systemCallbacks = OnboardingSystemCallbacks(
        openServiceAccountFilePicker = rememberServiceAccountPicker(viewModel),
        requestGoogleAuthorization = rememberGoogleAuthorization(viewModel),
        navigateBack = rememberOnboardingNavigation(onBack),
        showMessage = { message -> snackbarHostState.showSnackbar(message.resolve(resources)) },
    )
    LaunchedEffect(viewModel) {
        viewModel.effects.collect(systemCallbacks::handle)
    }
    OnboardingScreen(state, viewModel::onAction)
}

@Composable
private fun rememberGoogleAuthorization(viewModel: OnboardingViewModel): suspend () -> Unit {
    val activity = checkNotNull(LocalActivity.current)
    val authorizationClient = remember(activity) { Identity.getAuthorizationClient(activity) }
    val authorizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        handleAuthorizationIntent(activityResult.data, authorizationClient, viewModel)
    }
    return {
        requestGoogleAuthorization(authorizationClient, authorizationLauncher::launch, viewModel)
    }
}

private fun handleAuthorizationIntent(
    data: Intent?,
    client: AuthorizationClient,
    viewModel: OnboardingViewModel,
) {
    if (data == null) {
        viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(uiText(R.string.google_auth_cancelled)))
        return
    }
    runCatching { client.getAuthorizationResultFromIntent(data) }
        .onSuccess(viewModel::submitAuthorization)
        .onFailure { throwable ->
            viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(throwable.authorizationMessage()))
        }
}

private suspend fun requestGoogleAuthorization(
    client: AuthorizationClient,
    launchResolution: (IntentSenderRequest) -> Unit,
    viewModel: OnboardingViewModel,
) {
    try {
        val result = client.authorize(googleAuthorizationRequest()).await()
        val resolution = result.pendingIntent
        if (result.hasResolution() && resolution != null) {
            launchResolution(IntentSenderRequest.Builder(resolution).build())
        } else {
            viewModel.submitAuthorization(result)
        }
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: ApiException) {
        viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(exception.authorizationMessage()))
    }
}

private fun OnboardingViewModel.submitAuthorization(result: AuthorizationResult) {
    val accessToken = result.accessToken
    val action = if (accessToken.isNullOrBlank()) {
        OnboardingAction.GoogleAuthorizationFailed(uiText(R.string.google_auth_missing_token))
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

@Composable
private fun rememberOnboardingNavigation(onBack: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onBack() }
    return {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onBack()
        }
    }
}

private data class OnboardingSystemCallbacks(
    val openServiceAccountFilePicker: () -> Unit,
    val requestGoogleAuthorization: suspend () -> Unit,
    val navigateBack: () -> Unit,
    val showMessage: suspend (UiText) -> Unit,
) {
    suspend fun handle(effect: OnboardingEffect) {
        when (effect) {
            OnboardingEffect.OpenServiceAccountFilePicker -> openServiceAccountFilePicker()
            OnboardingEffect.RequestGoogleAuthorization -> requestGoogleAuthorization()
            OnboardingEffect.NavigateBack -> navigateBack()
            is OnboardingEffect.ShowMessage -> showMessage(effect.message)
        }
    }
}

private fun googleAuthorizationRequest(): AuthorizationRequest = AuthorizationRequest.builder()
    .setRequestedScopes(
        listOf(
            Scope(ANDROID_PUBLISHER_SCOPE),
            Scope(PLAY_REPORTING_SCOPE),
            Scope(Scopes.EMAIL),
            Scope(Scopes.PROFILE),
            Scope(Scopes.OPEN_ID),
        ),
    )
    .setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
    .build()

private fun Throwable.authorizationMessage(): UiText {
    val statusCode = (this as? ApiException)?.statusCode
    val failure = googleAuthorizationFailure(statusCode)
    AppDiagnostics.error(
        AppError(
            code = failure.code,
            diagnosticMessage = "Interactive Google authorization failed",
            cause = this,
            context = mapOf("googleStatusCode" to (statusCode?.toString() ?: "unknown")),
            isRetryable = failure.isRetryable,
        ),
        operation = "googleAuthorization",
    )
    return failure.message
}

internal fun googleAuthorizationFailure(statusCode: Int?): GoogleAuthorizationFailure = when (statusCode) {
    CommonStatusCodes.INTERNAL_ERROR -> GoogleAuthorizationFailure(
        message = uiText(R.string.google_auth_internal_error),
        code = AppErrorCode.UNKNOWN,
        isRetryable = true,
    )
    CommonStatusCodes.DEVELOPER_ERROR -> GoogleAuthorizationFailure(uiText(R.string.google_auth_configuration))
    CommonStatusCodes.NETWORK_ERROR -> GoogleAuthorizationFailure(uiText(R.string.google_auth_network_error))
    CommonStatusCodes.CANCELED -> GoogleAuthorizationFailure(uiText(R.string.google_auth_cancelled))
    else -> GoogleAuthorizationFailure(uiText(R.string.google_auth_failed))
}

internal data class GoogleAuthorizationFailure(
    val message: UiText,
    val code: AppErrorCode = AppErrorCode.UNAUTHORIZED,
    val isRetryable: Boolean = false,
)

private const val ANDROID_PUBLISHER_SCOPE = "https://www.googleapis.com/auth/androidpublisher"
private const val PLAY_REPORTING_SCOPE = "https://www.googleapis.com/auth/playdeveloperreporting"
