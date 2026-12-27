package com.tomasrepcik.shipwing.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.settings.PrivacySession
import com.tomasrepcik.shipwing.settings.PrivacySessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val privacySession: PrivacySession,
) : ViewModel() {
    private val mutableState = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            privacySession.state.collect(::applyPrivacySession)
        }
    }

    fun onAction(action: MainAction) {
        when (action) {
            MainAction.ApplicationCreated -> privacySession.start()
            MainAction.ApplicationEnteredForeground -> privacySession.applicationEnteredForeground()
            MainAction.ApplicationEnteredBackground -> privacySession.applicationEnteredBackground()
            is MainAction.PrivacyAuthenticationFailed ->
                action.error.recordFailure("privacyAuthentication")
            MainAction.PrivacyAuthenticationSucceeded -> privacySession.unlockAfterAuthentication()
        }
    }

    private fun applyPrivacySession(privacyState: PrivacySessionState) {
        mutableState.update { currentState ->
            currentState.copy(
                isReady = privacyState.isReady,
                showIntroduction = privacyState.isReady && !privacyState.settings.introductionSeen,
                isPrivacyLockEnabled = privacyState.settings.privacyLockEnabled,
                isLocked = privacyState.isLocked,
                themeMode = privacyState.settings.themeMode,
                error = privacyState.error,
            )
        }
    }
}
