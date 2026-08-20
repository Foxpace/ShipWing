package com.tomasrepcik.shipwing.feature.applications.presentation.build

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.ReleaseBuild

data class BuildDetailsUiState(
    val isLoading: Boolean = true,
    val isDownloading: Boolean = false,
    val build: ReleaseBuild? = null,
    val showCellularConfirmation: Boolean = false,
    val error: AppError? = null,
    val userMessage: UiText? = null,
)

sealed interface BuildDetailsAction {
    data object Started : BuildDetailsAction
    data object BackClicked : BuildDetailsAction
    data object DownloadClicked : BuildDetailsAction
    data object CellularDownloadConfirmed : BuildDetailsAction
    data object CellularDownloadCancelled : BuildDetailsAction
}

sealed interface BuildDetailsEffect {
    data object NavigateBack : BuildDetailsEffect
    data object NavigateToDownloads : BuildDetailsEffect
    data class ShowMessage(val message: UiText) : BuildDetailsEffect
}
