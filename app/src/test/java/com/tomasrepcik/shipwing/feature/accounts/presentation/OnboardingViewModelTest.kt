package com.tomasrepcik.shipwing.feature.accounts.presentation

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleProfileRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingAction
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingEffect
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun googleAccountActionStartsAuthorizationOnce() = runTest(dispatcher) {
        val accounts = FakeAccounts()
        val viewModel = OnboardingViewModel(accounts, connectGoogleAccount(accounts))
        val effect = async { viewModel.effects.first() }

        viewModel.onAction(OnboardingAction.GoogleAccountClicked)
        viewModel.onAction(OnboardingAction.GoogleAccountClicked)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isSaving)
        assertEquals(OnboardingEffect.StartGoogleOAuth, effect.await())
    }

    @Test
    fun successfulGoogleAuthorizationPersistsAccountAndNavigatesBack() = runTest(dispatcher) {
        val accounts = FakeAccounts()
        val viewModel = OnboardingViewModel(accounts, connectGoogleAccount(accounts))
        val effect = async { viewModel.effects.first() }

        viewModel.onAction(OnboardingAction.GoogleAuthorizationSucceeded("token"))
        advanceUntilIdle()

        assertEquals("qa@example.com" to "token", accounts.savedGoogle)
        assertEquals(OnboardingEffect.NavigateBack, effect.await())
    }

    @Test
    fun serviceAccountValidationFailureLeavesRecoverableErrorState() = runTest(dispatcher) {
        val failure = AppResult.Failure(AppError(AppErrorCode.VALIDATION, "invalid JSON"))
        val accounts = FakeAccounts(importResult = failure)
        val viewModel = OnboardingViewModel(accounts, connectGoogleAccount(accounts))

        viewModel.onAction(OnboardingAction.JsonChanged("{}"))
        viewModel.onAction(OnboardingAction.ImportClicked)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isSaving)
        assertEquals(AppErrorCode.VALIDATION, state.error?.code)
        assertEquals("The supplied information is not valid.", state.userMessage)
    }

    private class FakeAccounts(
        private val importResult: AppResult<AccountId> = AppResult.Success(ACCOUNT_ID),
    ) : AccountRepository {
        var savedGoogle: Pair<String, String>? = null

        override suspend fun importServiceAccount(json: String): AppResult<AccountId> = importResult
        override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> {
            savedGoogle = email to accessToken
            return AppResult.Success(ACCOUNT_ID)
        }

        override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = emptyFlow()
        override suspend fun accounts(): AppResult<List<AccountProfile>> = AppResult.Success(emptyList())
        override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> = error("Not used")
        override suspend fun updateLabel(accountId: AccountId, label: String) = AppResult.Success(Unit)
        override suspend fun disconnect(accountId: AccountId) = AppResult.Success(Unit)
        override suspend fun markSynced(accountId: AccountId) = AppResult.Success(Unit)
        override suspend fun remove(accountId: AccountId) = AppResult.Success(Unit)
    }

    private fun connectGoogleAccount(accounts: AccountRepository) = ConnectGoogleAccountUseCase(
        profiles = object : GoogleProfileRepository {
            override suspend fun email(accessToken: String): AppResult<String> =
                AppResult.Success("qa@example.com")
        },
        accounts = accounts,
    )

    private companion object {
        val ACCOUNT_ID = AccountId("account")
    }
}
