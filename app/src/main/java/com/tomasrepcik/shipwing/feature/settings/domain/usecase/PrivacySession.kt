package com.tomasrepcik.shipwing.feature.settings.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import java.time.Clock
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("TooManyFunctions")
class PrivacySession(
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    private val applicationScope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow(PrivacySessionState())
    val state: StateFlow<PrivacySessionState> = mutableState.asStateFlow()

    private val started = AtomicBoolean(false)
    private val events = Channel<PrivacySessionEvent>(Channel.UNLIMITED)
    private var backgroundedAtEpochMillis: Long? = null
    private var startupFailed = false

    fun start() {
        if (!started.compareAndSet(false, true)) return

        events.trySend(PrivacySessionEvent.Started)
        applicationScope.launch { processEvents() }
        applicationScope.launch {
            settingsRepository.observeSettings().collect { settingsResult ->
                events.send(PrivacySessionEvent.SettingsObserved(settingsResult))
            }
        }
    }

    fun applicationEnteredBackground() {
        start()
        events.trySend(PrivacySessionEvent.ApplicationEnteredBackground)
    }

    fun applicationEnteredForeground() {
        start()
        events.trySend(PrivacySessionEvent.ApplicationEnteredForeground)
    }

    fun unlockAfterAuthentication() {
        start()
        events.trySend(PrivacySessionEvent.AuthenticationSucceeded)
    }

    suspend fun changePrivacyLockAfterAuthentication(enabled: Boolean): AppResult<Unit> {
        start()
        val completion = CompletableDeferred<AppResult<Unit>>()
        events.send(PrivacySessionEvent.AuthenticatedPrivacyLockChange(enabled, completion))
        return completion.await()
    }

    private suspend fun processEvents() {
        for (event in events) {
            when (event) {
                PrivacySessionEvent.Started -> initialize()
                is PrivacySessionEvent.SettingsObserved -> applyObservedSettings(event.result)
                PrivacySessionEvent.ApplicationEnteredBackground -> recordApplicationBackgrounded()
                PrivacySessionEvent.ApplicationEnteredForeground -> evaluateApplicationForegrounded()
                PrivacySessionEvent.AuthenticationSucceeded -> unlock()
                is PrivacySessionEvent.AuthenticatedPrivacyLockChange -> changePrivacyLock(event)
            }
        }
    }

    private suspend fun initialize() {
        val localSettingsResult = settingsRepository.settings()
        if (localSettingsResult is AppResult.Failure) {
            failStartup(localSettingsResult)
            return
        }

        val localSettings = (localSettingsResult as AppResult.Success).value
        val localBackgroundedAtResult = settingsRepository.consumePrivacyBackgroundedAt()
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
        backgroundedAtEpochMillis = null
        startupFailed = false
        mutableState.value = PrivacySessionState(
            isReady = true,
            settings = localSettings,
            isLocked = shouldPrivacyLock(localSettings, localBackgroundedAt, clock.millis()),
        )
    }

    private fun failStartup(failure: AppResult.Failure) {
        startupFailed = true
        mutableState.update { currentState ->
            currentState.copy(isReady = true, isLocked = true, error = failure.error)
        }
    }

    private fun applyObservedSettings(settingsResult: AppResult<ShipWingSettings>) {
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

    private suspend fun recordApplicationBackgrounded() {
        val currentSettings = mutableState.value.settings
        if (!mutableState.value.isReady || !currentSettings.privacyLockEnabled) return

        val backgroundedAt = clock.millis()
        backgroundedAtEpochMillis = backgroundedAt
        when (val writeResult = settingsRepository.setPrivacyBackgroundedAt(backgroundedAt)) {
            is AppResult.Success -> Unit
            is AppResult.Failure -> mutableState.update { currentState ->
                currentState.copy(error = writeResult.error)
            }
        }
    }

    private suspend fun evaluateApplicationForegrounded() {
        val currentState = mutableState.value
        if (!currentState.isReady) return

        val shouldLock = shouldPrivacyLock(
            currentState.settings,
            backgroundedAtEpochMillis,
            clock.millis(),
        )
        backgroundedAtEpochMillis = null

        when (val consumeResult = settingsRepository.consumePrivacyBackgroundedAt()) {
            is AppResult.Success -> mutableState.update { stateBeforeForeground ->
                stateBeforeForeground.copy(
                    isLocked = stateBeforeForeground.isLocked || shouldLock,
                    error = if (startupFailed) stateBeforeForeground.error else null,
                )
            }
            is AppResult.Failure -> mutableState.update { stateBeforeForeground ->
                stateBeforeForeground.copy(
                    isLocked = stateBeforeForeground.isLocked || shouldLock,
                    error = consumeResult.error,
                )
            }
        }
    }

    private fun unlock() {
        mutableState.update { currentState -> currentState.copy(isLocked = false) }
    }

    private suspend fun changePrivacyLock(event: PrivacySessionEvent.AuthenticatedPrivacyLockChange) {
        val changeResult = settingsRepository.setPrivacyLock(event.enabled)
        if (changeResult is AppResult.Success) {
            mutableState.update { currentState ->
                currentState.copy(
                    settings = currentState.settings.copy(privacyLockEnabled = event.enabled),
                    isLocked = currentState.isLocked && event.enabled,
                    error = null,
                )
            }
        } else {
            mutableState.update { currentState ->
                currentState.copy(error = (changeResult as AppResult.Failure).error)
            }
        }
        event.completion.complete(changeResult)
    }

    private fun shouldPrivacyLock(
        settings: ShipWingSettings,
        backgroundedAtEpochMillis: Long?,
        nowEpochMillis: Long,
    ): Boolean {
        if (!settings.privacyLockEnabled || backgroundedAtEpochMillis == null) return false
        val elapsed = nowEpochMillis - backgroundedAtEpochMillis
        return elapsed < 0L || elapsed >= PRIVACY_LOCK_TIMEOUT_MILLIS
    }
}

private sealed interface PrivacySessionEvent {
    data object Started : PrivacySessionEvent
    data class SettingsObserved(val result: AppResult<ShipWingSettings>) : PrivacySessionEvent
    data object ApplicationEnteredBackground : PrivacySessionEvent
    data object ApplicationEnteredForeground : PrivacySessionEvent
    data object AuthenticationSucceeded : PrivacySessionEvent
    data class AuthenticatedPrivacyLockChange(
        val enabled: Boolean,
        val completion: CompletableDeferred<AppResult<Unit>>,
    ) : PrivacySessionEvent
}

const val PRIVACY_LOCK_TIMEOUT_MILLIS = 10 * 60 * 1_000L
