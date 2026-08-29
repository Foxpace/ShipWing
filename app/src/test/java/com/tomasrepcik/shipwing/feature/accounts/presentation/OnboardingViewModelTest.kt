package com.tomasrepcik.shipwing.feature.accounts.presentation

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingAction
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingEffect
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingViewModel
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeGoogleAuthorizationRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var accounts: FakeAccountRepository
    private lateinit var googleAuthorization: FakeGoogleAuthorizationRepository
    private lateinit var sut: OnboardingViewModel

    @Before
    fun setUp() {
        accounts = FakeAccountRepository()
        googleAuthorization = FakeGoogleAuthorizationRepository()
        sut = OnboardingViewModel(accounts, ConnectGoogleAccountUseCase(googleAuthorization, accounts))
    }

    @Test
    fun `Given idle authorization when connect is clicked twice then one request is emitted`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(OnboardingAction.ConnectGoogleAccountClicked)
            sut.onAction(OnboardingAction.ConnectGoogleAccountClicked)
            advanceUntilIdle()

            // THEN
            assertTrue(sut.state.value.isSaving)
            assertEquals(OnboardingEffect.RequestGoogleAuthorization, effect.await())
        }

    @Test
    fun `Given authorization when successful then account is saved and navigation returns`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(OnboardingAction.GoogleAuthorizationSucceeded("token"))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf("qa@example.com" to "token"), accounts.savedGoogleAccounts)
            assertEquals(OnboardingEffect.NavigateBack, effect.await())
        }

    @Test
    fun `Given invalid service account JSON when imported then recoverable validation remains`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            accounts.importResult = AppResult.Failure(AppError(AppErrorCode.VALIDATION, "invalid JSON"))

            // WHEN
            sut.onAction(OnboardingAction.ServiceAccountJsonChanged("{}"))
            sut.onAction(OnboardingAction.ImportServiceAccountClicked)
            advanceUntilIdle()

            // THEN
            val currentOnboardingState = sut.state.value
            assertFalse(currentOnboardingState.isSaving)
            assertEquals(AppErrorCode.VALIDATION, currentOnboardingState.error?.code)
        }
}
