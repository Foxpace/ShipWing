package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import com.tomasrepcik.shipwing.core.common.AppError

data class OnboardingUiState(
    val serviceAccountJson: String = "",
    val isSaving: Boolean = false,
    val error: AppError? = null,
    val userMessage: String? = null,
)

sealed interface OnboardingAction {
    data class ServiceAccountJsonChanged(val value: String) : OnboardingAction
    data class ServiceAccountFileLoaded(val value: String) : OnboardingAction
    data object ServiceAccountFilePickerClicked : OnboardingAction
    data object ImportServiceAccountClicked : OnboardingAction
    data object ConnectGoogleAccountClicked : OnboardingAction
    data class GoogleAuthorizationSucceeded(
        val accessToken: String,
    ) : OnboardingAction
    data class GoogleAuthorizationFailed(val message: String) : OnboardingAction
    data object BackClicked : OnboardingAction
}

sealed interface OnboardingEffect {
    data object OpenServiceAccountFilePicker : OnboardingEffect
    data object RequestGoogleAuthorization : OnboardingEffect
    data object NavigateBack : OnboardingEffect
    data class ShowMessage(val message: String) : OnboardingEffect
}
