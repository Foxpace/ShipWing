package com.tomasrepcik.shipwing.introduction

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar

@Composable
fun IntroductionScreen(state: IntroductionUiState, onAction: (IntroductionAction) -> Unit) {
    Scaffold(
        topBar = {
            IntroductionHeader(state, onAction)
        },
        bottomBar = {
            if (state.error == null) IntroductionButtons(state, onAction)
        },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 24.dp)
        if (state.error != null) {
            ErrorScreen(
                error = state.error,
                title = stringResource(R.string.introduction_save_error),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { onAction(IntroductionAction.Close) },
                modifier = modifier,
            )
        } else {
            Column(modifier) {
                IntroductionProgress(state)
                key(state.step) { IntroductionPage(state.step) }
            }
        }
    }
}

@Composable
private fun IntroductionHeader(state: IntroductionUiState, onAction: (IntroductionAction) -> Unit) {
    ShipWingTopBar(
        title = stringResource(R.string.introduction_title),
        leading = {
            Image(painterResource(R.drawable.shipwing_mark), null, Modifier.padding(8.dp).size(32.dp))
        },
        actions = {
            if (!state.isLast && state.error == null) {
                TextButton(onClick = { onAction(IntroductionAction.Close) }, enabled = !state.isSaving) {
                    val label = if (state.isReplay) R.string.action_close else R.string.introduction_skip
                    Text(stringResource(label))
                }
            }
        },
    )
}

@Composable
private fun IntroductionProgress(state: IntroductionUiState) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(state.stepCount) { index ->
            val colors = MaterialTheme.colorScheme
            val color = if (index < state.stepNumber) colors.primary else colors.outlineVariant
            Spacer(Modifier.weight(1f).height(5.dp).background(color, CircleShape))
        }
        Text(
            stringResource(R.string.introduction_progress, state.stepNumber, state.stepCount),
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun IntroductionPage(step: IntroductionStep) {
    val page = step.content()
    val colors = MaterialTheme.colorScheme
    val warning = step == IntroductionStep.OLDER_BUILDS
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(72.dp).background(colors.primaryContainer, MaterialTheme.shapes.extraLarge),
            contentAlignment = Alignment.Center,
        ) {
            Icon(page.icon, null, Modifier.size(36.dp), tint = colors.onPrimaryContainer)
        }
        Text(
            stringResource(page.heading),
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(stringResource(page.body), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (warning) colors.errorContainer else colors.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(page.tip), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun IntroductionButtons(state: IntroductionUiState, onAction: (IntroductionAction) -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.canGoBack) {
            TextButton(onClick = { onAction(IntroductionAction.Back) }, enabled = !state.isSaving) {
                Text(stringResource(R.string.action_back))
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = { onAction(IntroductionAction.Next) }, enabled = !state.isSaving) {
            val label = if (state.isLast) R.string.introduction_done else R.string.introduction_next
            Text(stringResource(label), Modifier.padding(horizontal = 16.dp))
        }
    }
}

private data class Page(
    val icon: ImageVector,
    @StringRes val heading: Int,
    @StringRes val body: Int,
    @StringRes val tip: Int,
)

private fun IntroductionStep.content() = when (this) {
    IntroductionStep.PLAY_ACCESS -> Page(
        Icons.Outlined.AccountCircle,
        R.string.intro_access_title,
        R.string.intro_access_body,
        R.string.intro_access_tip,
    )
    IntroductionStep.ICONS -> Page(
        Icons.Outlined.Widgets, R.string.intro_icons_title, R.string.intro_icons_body, R.string.intro_icons_tip,
    )
    IntroductionStep.LANES -> Page(
        Icons.Outlined.Route, R.string.intro_lanes_title, R.string.intro_lanes_body, R.string.intro_lanes_tip,
    )
    IntroductionStep.OLDER_BUILDS -> Page(
        Icons.Outlined.History, R.string.intro_older_title, R.string.intro_older_body, R.string.intro_older_tip,
    )
}
