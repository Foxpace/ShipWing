package com.tomasrepcik.shipwing.introduction

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun IntroductionRoute(onClose: () -> Unit = {}) {
    val viewModel: IntroductionViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler { viewModel.onAction(IntroductionAction.Back) }
    LaunchedEffect(state.isClosed) {
        if (state.isClosed) onClose()
    }
    IntroductionScreen(state, viewModel::onAction)
}
