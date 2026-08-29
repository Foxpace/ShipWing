package com.tomasrepcik.shipwing.storeapps.build

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild

data class BuildDetailsUiState(
    val isLoading: Boolean = true,
    val isDownloading: Boolean = false,
    val build: StoreAppBuild? = null,
    val showCellularConfirmation: Boolean = false,
    val error: AppError? = null,
)

sealed interface BuildDetailsAction {
    data object ScreenOpened : BuildDetailsAction
    data object RetryClicked : BuildDetailsAction
    data object BackClicked : BuildDetailsAction
    data object DownloadClicked : BuildDetailsAction
    data object CellularDownloadConfirmed : BuildDetailsAction
    data object CellularDownloadCancelled : BuildDetailsAction
}

sealed interface BuildDetailsEffect {
    data object NavigateBack : BuildDetailsEffect
    data object NavigateToDownloads : BuildDetailsEffect
}
