package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import com.tomasrepcik.shipwing.core.common.AppError

data class OnboardingUiState(
    val serviceAccountJson: String = "",
    val isSaving: Boolean = false,
    val error: AppError? = null,
)

sealed interface OnboardingAction {
    data class ServiceAccountJsonChanged(val serviceAccountJson: String) : OnboardingAction
    data class ServiceAccountFileLoaded(val serviceAccountJson: String) : OnboardingAction
    data object ServiceAccountFilePickerClicked : OnboardingAction
    data object ImportServiceAccountClicked : OnboardingAction
    data object ConnectGoogleAccountClicked : OnboardingAction
    data class GoogleAuthorizationSucceeded(
        val accessToken: String,
    ) : OnboardingAction
    data class GoogleAuthorizationFailed(val error: AppError) : OnboardingAction
    data object BackClicked : OnboardingAction
}

sealed interface OnboardingEffect {
    data object OpenServiceAccountFilePicker : OnboardingEffect
    data object RequestGoogleAuthorization : OnboardingEffect
    data object NavigateBack : OnboardingEffect
}
