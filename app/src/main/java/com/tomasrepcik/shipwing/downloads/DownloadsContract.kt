package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.UiText
import com.tomasrepcik.shipwing.downloads.ApkSetDownload

data class DownloadsUiState(
    val isLoading: Boolean = true,
    val downloads: List<ApkSetDownload> = emptyList(),
    val storageBytes: Long = 0,
    val pendingDowngradeId: String? = null,
    val error: AppError? = null,
    val notice: UiText? = null,
)

sealed interface DownloadsAction {
    data object ScreenOpened : DownloadsAction
    data object RetryClicked : DownloadsAction
    data object NoticeShown : DownloadsAction
    data class CancelClicked(val downloadId: String) : DownloadsAction
    data class DeleteClicked(val downloadId: String) : DownloadsAction
    data class InstallClicked(val downloadId: String) : DownloadsAction
    data object DowngradeConfirmed : DownloadsAction
    data object DowngradeCancelled : DownloadsAction
}
