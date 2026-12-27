package com.tomasrepcik.shipwing.accounts.onboarding

import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.platform.AppError

data class OnboardingUiState(
    val serviceAccountJson: String = "",
    val isSaving: Boolean = false,
    val isReadingFile: Boolean = false,
    val error: AppError? = null,
    val accountType: AccountType = AccountType.GOOGLE,
) {
    val isBusy: Boolean get() = isSaving || isReadingFile
}

sealed interface OnboardingAction {
    data class ServiceAccountJsonChanged(val serviceAccountJson: String) : OnboardingAction
    data class ServiceAccountFileSelected(val fileReference: String) : OnboardingAction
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
    data object AccountConnected : OnboardingEffect
    data object OpenServiceAccountFilePicker : OnboardingEffect
    data object RequestGoogleAuthorization : OnboardingEffect
    data object NavigateBack : OnboardingEffect
}
