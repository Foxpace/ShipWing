package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.DownloadRecord

data class DownloadsUiState(
    val isLoading: Boolean = true,
    val downloads: List<DownloadRecord> = emptyList(),
    val storageBytes: Long = 0,
    val pendingDowngradeId: String? = null,
    val error: AppError? = null,
    val userMessage: UiText? = null,
)

sealed interface DownloadsAction {
    data object Started : DownloadsAction
    data class DeleteClicked(val id: String) : DownloadsAction
    data class InstallClicked(val id: String) : DownloadsAction
    data object DowngradeConfirmed : DownloadsAction
    data object DowngradeCancelled : DownloadsAction
}

sealed interface DownloadsEffect {
    data class ShowMessage(val message: UiText) : DownloadsEffect
}
