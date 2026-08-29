package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.common.resolve
import org.koin.androidx.compose.koinViewModel

@Composable
fun DownloadsRoute(snackbarHostState: SnackbarHostState) {
    val resources = LocalResources.current
    val viewModel: DownloadsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(DownloadsAction.ScreenOpened)
    }
    LaunchedEffect(uiState.notice) {
        uiState.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice.resolve(resources))
            viewModel.onAction(DownloadsAction.NoticeShown)
        }
    }
    DownloadsScreen(uiState, viewModel::onAction)
}
