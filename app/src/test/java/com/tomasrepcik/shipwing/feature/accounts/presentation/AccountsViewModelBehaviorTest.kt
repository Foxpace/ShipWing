package com.tomasrepcik.shipwing.feature.accounts.presentation

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.RemoveAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsAction
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsEffect
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsViewModel
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeDownloadRepository
import com.tomasrepcik.shipwing.test.FakeHistoryRepository
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountsViewModelBehaviorTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val accounts = FakeAccountRepository()
    private val sut = AccountsViewModel(
        accounts,
        RemoveAccountUseCase(
            accounts,
            FakeDownloadRepository(),
            FakeHistoryRepository(),
            FakeSettingsRepository(),
            object : GoogleAuthorizationRepository {
                override suspend fun revoke(email: String) = AppResult.Success(Unit)
            },
        ),
    )

    @Test
    fun `given an account stream when started twice then the SUT observes it once and renders content`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given

            // When
            sut.onAction(AccountsAction.Started)
            sut.onAction(AccountsAction.Started)
            advanceUntilIdle()

            // Then
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.account()), sut.state.value.accounts)
        }

    @Test
    fun `given a selected account when removal is cancelled then the SUT clears confirmation state`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            sut.onAction(AccountsAction.RemoveClicked(TestFixtures.accountId))

            // When
            sut.onAction(AccountsAction.RemoveCancelled)

            // Then
            assertNull(sut.state.value.pendingRemovalId)
        }

    @Test
    fun `given a failed rename when submitted then the SUT emits a stable user message`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            accounts.updateLabelResult = AppResult.Failure(AppError(AppErrorCode.STORAGE, "disk"))
            val effect = async { sut.effects.first() }

            // When
            sut.onAction(AccountsAction.RenameSubmitted(TestFixtures.accountId, "Mobile QA"))
            advanceUntilIdle()

            // Then
            assertEquals(TestFixtures.accountId to "Mobile QA", accounts.renamed.single())
            assertEquals(AccountsEffect.ShowMessage("The account could not be updated."), effect.await())
        }
}
