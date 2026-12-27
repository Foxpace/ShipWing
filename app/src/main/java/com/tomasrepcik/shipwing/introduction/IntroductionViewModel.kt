package com.tomasrepcik.shipwing.introduction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class IntroductionViewModel(
    private val settings: SettingsRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        IntroductionUiState(
            step = savedState[CURRENT_STEP] ?: IntroductionStep.PLAY_ACCESS,
            isReplay = savedState[REPLAY_INTRODUCTION] ?: false,
        ),
    )
    val state = mutableState.asStateFlow()

    fun onAction(action: IntroductionAction) {
        val current = state.value
        if (current.isSaving || current.isClosed) return
        when (action) {
            IntroductionAction.Back -> if (current.canGoBack) show(current.step.ordinal - 1) else close()
            IntroductionAction.Next -> if (current.isLast) close() else show(current.step.ordinal + 1)
            IntroductionAction.Close -> close()
        }
    }

    private fun show(index: Int) {
        val step = IntroductionStep.entries[index]
        savedState[CURRENT_STEP] = step
        mutableState.update { it.copy(step = step) }
    }

    private fun close() {
        if (state.value.isReplay) {
            mutableState.update { it.copy(isClosed = true) }
            return
        }
        mutableState.update { it.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val result = settings.markIntroductionSeen().recordFailure("saveSettings")
            mutableState.update { current ->
                when (result) {
                    is AppResult.Success -> current.copy(isSaving = false, isClosed = true)
                    is AppResult.Failure -> current.copy(isSaving = false, error = result.error)
                }
            }
        }
    }

    private companion object {
        const val CURRENT_STEP = "introductionStep"
    }
}
