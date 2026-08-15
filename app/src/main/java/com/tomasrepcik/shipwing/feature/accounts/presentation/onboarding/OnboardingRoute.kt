package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import android.Manifest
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.koin.androidx.compose.koinViewModel

@Suppress("CognitiveComplexMethod", "CyclomaticComplexMethod")
@Composable
fun OnboardingRoute(
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = checkNotNull(LocalActivity.current)
    val viewModel: OnboardingViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val authorizationClient = remember(activity) { Identity.getAuthorizationClient(activity) }

    fun submitAuthorization(result: AuthorizationResult) {
        val accessToken = result.accessToken
        if (accessToken.isNullOrBlank()) {
            viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(MISSING_TOKEN_MESSAGE))
        } else {
            viewModel.onAction(OnboardingAction.GoogleAuthorizationSucceeded(accessToken))
        }
    }

    val authorizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        val data = activityResult.data
        if (data == null) {
            viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(CANCELLED_MESSAGE))
        } else {
            runCatching { authorizationClient.getAuthorizationResultFromIntent(data) }
                .onSuccess(::submitAuthorization)
                .onFailure { throwable ->
                    viewModel.onAction(OnboardingAction.GoogleAuthorizationFailed(throwable.authorizationMessage()))
                }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { onBack() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val stream = context.contentResolver.openInputStream(uri)
        val json = stream?.bufferedReader()?.use { reader -> reader.readText() }
        if (json != null) viewModel.onAction(OnboardingAction.JsonLoaded(json))
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.PickJsonFile -> picker.launch("application/json")
                OnboardingEffect.StartGoogleOAuth -> try {
                    val result = authorizationClient.authorize(googleAuthorizationRequest()).await()
                    val resolution = result.pendingIntent
                    if (result.hasResolution() && resolution != null) {
                        authorizationLauncher.launch(IntentSenderRequest.Builder(resolution).build())
                    } else {
                        submitAuthorization(result)
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: ApiException) {
                    viewModel.onAction(
                        OnboardingAction.GoogleAuthorizationFailed(exception.authorizationMessage()),
                    )
                }
                OnboardingEffect.NavigateBack -> {
                    val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    if (needsPermission) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onBack()
                    }
                }
                is OnboardingEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }
    OnboardingScreen(state, viewModel::onAction)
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

private fun Throwable.authorizationMessage(): String {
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
        message = INTERNAL_ERROR_MESSAGE,
        code = AppErrorCode.UNKNOWN,
        isRetryable = true,
    )
    CommonStatusCodes.DEVELOPER_ERROR -> GoogleAuthorizationFailure(OAUTH_CONFIGURATION_MESSAGE)
    CommonStatusCodes.NETWORK_ERROR -> GoogleAuthorizationFailure(NETWORK_ERROR_MESSAGE)
    CommonStatusCodes.CANCELED -> GoogleAuthorizationFailure(CANCELLED_MESSAGE)
    else -> GoogleAuthorizationFailure(GENERIC_AUTHORIZATION_MESSAGE)
}

internal data class GoogleAuthorizationFailure(
    val message: String,
    val code: AppErrorCode = AppErrorCode.UNAUTHORIZED,
    val isRetryable: Boolean = false,
)

private const val ANDROID_PUBLISHER_SCOPE = "https://www.googleapis.com/auth/androidpublisher"
private const val PLAY_REPORTING_SCOPE = "https://www.googleapis.com/auth/playdeveloperreporting"
private const val MISSING_TOKEN_MESSAGE = "Google did not return an access token. Please try again."
private const val OAUTH_CONFIGURATION_MESSAGE =
    "Google authorization is not configured for this app build. Register its package name and SHA-1 in Google Cloud."
private const val INTERNAL_ERROR_MESSAGE = "Google authorization is temporarily unavailable. Please try again."
private const val NETWORK_ERROR_MESSAGE = "Google authorization needs a network connection. Please try again."
private const val CANCELLED_MESSAGE = "Google authorization was cancelled."
private const val GENERIC_AUTHORIZATION_MESSAGE = "Google authorization failed. Please try again."
