package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PrivacySession(
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    private val applicationScope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(PrivacySessionState())
    val state: StateFlow<PrivacySessionState> = mutableState.asStateFlow()

    // Take the lock in callback order, even while restoring the previous session from Room.
    private val transitions = Mutex()
    private var backgroundedAtEpochMillis: Long? = null
    private var startupFailed = false

    fun start() = transition { }

    fun applicationEnteredBackground() {
        val backgroundedAt = clock.millis()
        transition { recordApplicationBackgrounded(backgroundedAt) }
    }

    fun applicationEnteredForeground() = transition { evaluateApplicationForegrounded() }

    fun unlockAfterAuthentication() = transition {
        mutableState.update { it.copy(isLocked = false) }
    }

    private fun transition(change: suspend () -> Unit) {
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            transitions.withLock {
                restoreIfNeeded()
                change()
            }
        }
    }

    private suspend fun restoreIfNeeded() {
        if (state.value.isReady) return
        initialize()
        applicationScope.launch {
            settingsRepository.observeSettings().collect { settings ->
                transitions.withLock { applyObservedSettings(settings) }
            }
        }
    }

    private suspend fun initialize() {
        val localSettingsResult = settingsRepository.settings().recordFailure("restorePrivacySettings")
        if (localSettingsResult is AppResult.Failure) {
            startupFailed = true
            mutableState.value = PrivacySessionState(isReady = true, isLocked = true, error = localSettingsResult.error)
            return
        }

        val localSettings = (localSettingsResult as AppResult.Success).value
        val localBackgroundedAtResult = settingsRepository.consumePrivacyBackgroundedAt()
            .recordFailure("restorePrivacySession")
        if (localBackgroundedAtResult is AppResult.Failure) {
            mutableState.value = PrivacySessionState(
                isReady = true,
                settings = localSettings,
                isLocked = localSettings.privacyLockEnabled,
                error = localBackgroundedAtResult.error,
            )
            startupFailed = true
            return
        }

        val localBackgroundedAt = (localBackgroundedAtResult as AppResult.Success).value
        val needsAuthentication = localBackgroundedAt == null || clock.hasTimedOut(localBackgroundedAt)
        mutableState.value = PrivacySessionState(
            isReady = true,
            settings = localSettings,
            isLocked = localSettings.privacyLockEnabled && needsAuthentication,
        )
    }

    private fun applyObservedSettings(settingsResult: AppResult<ShipWingSettings>) {
        settingsResult.recordFailure("observePrivacySettings")
        when (settingsResult) {
            is AppResult.Success -> mutableState.update { currentState ->
                currentState.copy(
                    settings = settingsResult.value,
                    isLocked = currentState.isLocked && settingsResult.value.privacyLockEnabled,
                    error = if (startupFailed) currentState.error else null,
                )
            }
            is AppResult.Failure -> mutableState.update { currentState ->
                currentState.copy(error = settingsResult.error)
            }
        }
    }

    private suspend fun recordApplicationBackgrounded(backgroundedAt: Long) {
        val current = mutableState.value
        if (current.isLocked || !current.settings.privacyLockEnabled) return

        backgroundedAtEpochMillis = backgroundedAt
        when (val writeResult = settingsRepository.setPrivacyBackgroundedAt(backgroundedAt)
            .recordFailure("savePrivacySession")) {
            is AppResult.Success -> Unit
            is AppResult.Failure -> mutableState.update { currentState ->
                currentState.copy(error = writeResult.error)
            }
        }
    }

    private suspend fun evaluateApplicationForegrounded() {
        val currentState = mutableState.value

        val backgroundedAt = backgroundedAtEpochMillis ?: return
        backgroundedAtEpochMillis = null
        if (currentState.settings.privacyLockEnabled && clock.hasTimedOut(backgroundedAt)) {
            mutableState.update { it.copy(isLocked = true) }
        }

        val result = settingsRepository.consumePrivacyBackgroundedAt().recordFailure("restorePrivacySession")
        if (result is AppResult.Failure) mutableState.update { it.copy(error = result.error) }
    }

    suspend fun changePrivacyLockAfterAuthentication(enabled: Boolean): AppResult<Unit> = transitions.withLock {
        restoreIfNeeded()
        val change = settingsRepository.setPrivacyLock(enabled)
        mutableState.update { current ->
            when (change) {
                is AppResult.Success -> current.copy(
                    settings = current.settings.copy(privacyLockEnabled = enabled),
                    isLocked = current.isLocked && enabled,
                    error = null,
                )
                is AppResult.Failure -> current.copy(error = change.error)
            }
        }
        change
    }

}

private fun Clock.hasTimedOut(backgroundedAt: Long): Boolean {
    val elapsed = millis() - backgroundedAt
    return elapsed !in 0L..<PRIVACY_LOCK_TIMEOUT_MILLIS
}

const val PRIVACY_LOCK_TIMEOUT_MILLIS = 10 * 60 * 1_000L
