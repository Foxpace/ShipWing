package com.tomasrepcik.shipwing.feature.accounts.presentation

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountDataRemover
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.RemoveAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsAction
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsViewModel
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeDownloadRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
            object : GoogleAuthorizationRepository {
                override suspend fun loadEmailAddress(accessToken: String): AppResult<String> = error("Not used")
                override suspend fun refreshAccessToken(email: String): AppResult<String> = error("Not used")
                override suspend fun revoke(email: String) = AppResult.Success(Unit)
            },
            FakeDownloadRepository(),
            object : AccountDataRemover {
                override suspend fun removeAccountData(accountId: com.tomasrepcik.shipwing.core.model.AccountId) =
                    AppResult.Success(Unit)
            },
        ),
    )

    @Test
    fun `Given an account stream when started twice then the SUT observes it once and renders content`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN

            // WHEN
            sut.onAction(AccountsAction.ScreenOpened)
            sut.onAction(AccountsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.account()), sut.state.value.accounts)
        }

    @Test
    fun `Given a selected account when removal is cancelled then the SUT clears confirmation state`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(AccountsAction.RemoveClicked(TestFixtures.accountId))

            // WHEN
            sut.onAction(AccountsAction.RemoveCancelled)

            // THEN
            assertNull(sut.state.value.pendingRemovalId)
        }

}
