package com.tomasrepcik.shipwing.introduction

import com.tomasrepcik.shipwing.platform.AppError

internal const val REPLAY_INTRODUCTION = "replayIntroduction"

enum class IntroductionStep { PLAY_ACCESS, ICONS, LANES, OLDER_BUILDS }

data class IntroductionUiState(
    val step: IntroductionStep = IntroductionStep.PLAY_ACCESS,
    val isReplay: Boolean = false,
    val isSaving: Boolean = false,
    val isClosed: Boolean = false,
    val error: AppError? = null,
) {
    val stepNumber: Int get() = step.ordinal + 1
    val stepCount: Int get() = IntroductionStep.entries.size
    val canGoBack: Boolean get() = stepNumber > 1
    val isLast: Boolean get() = stepNumber == stepCount
}

sealed interface IntroductionAction {
    data object Next : IntroductionAction
    data object Back : IntroductionAction
    data object Close : IntroductionAction
}
