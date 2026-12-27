package com.tomasrepcik.shipwing.accounts.onboarding

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.accounts.ConnectAccountUseCase
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.TestDispatchers
import com.tomasrepcik.shipwing.testing.FakeAccountRepository
import com.tomasrepcik.shipwing.testing.FakeGoogleAuthorizationRepository
import com.tomasrepcik.shipwing.testing.FakeStoreAppRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import com.tomasrepcik.shipwing.testing.TestFixtures
import com.tomasrepcik.shipwing.testing.refreshAppsFixture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val accounts = FakeAccountRepository()
    private val apps = FakeStoreAppRepository()
    private val sut by lazy { onboarding() }

    private fun onboarding(
        profiles: FakeAccountRepository = accounts,
        openFile: (String) -> java.io.InputStream = { "{valid}".byteInputStream() },
    ): OnboardingViewModel {
        val connect = ConnectAccountUseCase(
            FakeGoogleAuthorizationRepository(), profiles, refreshAppsFixture(profiles, apps),
        )
        val files = ServiceAccountFileReader(openFile, TestDispatchers(mainDispatcherRule.dispatcher))
        return OnboardingViewModel(connect, files)
    }

    @Test
    fun `Given an unreadable file when selected then the error is shown and selection can be retried`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val sut = onboarding { reference ->
                if (reference == "content://test/file") throw java.io.IOException("provider failed")
                "{valid}".byteInputStream()
            }
            sut.onAction(OnboardingAction.ServiceAccountJsonChanged("previous JSON"))
            // WHEN
            sut.onAction(OnboardingAction.ServiceAccountFileSelected("content://test/file"))
            assertTrue(sut.state.value.isReadingFile)
            advanceUntilIdle()
            // THEN
            assertFalse(sut.state.value.isReadingFile)
            assertEquals("previous JSON", sut.state.value.serviceAccountJson)
            val error = sut.state.value.error
            assertEquals(AppErrorCode.STORAGE, error?.code)
            // WHEN
            sut.onAction(OnboardingAction.ServiceAccountFileSelected("content://test/retry"))
            advanceUntilIdle()
            // THEN
            assertEquals("{valid}", sut.state.value.serviceAccountJson)
            assertEquals(null, sut.state.value.error)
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
            assertEquals(listOf("qa@example.com"), accounts.savedGoogleAccounts)
            assertEquals(OnboardingEffect.AccountConnected, effect.await())
            assertEquals(listOf(TestFixtures.accountId), apps.refreshedAccounts)
        }

    @Test
    fun `Given another account cannot refresh when connecting Google then only the saved profile refreshes`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val other = TestFixtures.account(AccountId("other"))
            accounts.observed.value = AppResult.Success(listOf(other, TestFixtures.account()))
            apps.refreshResults[other.id] = AppResult.Failure(AppError(AppErrorCode.FORBIDDEN, "Other profile"))
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(OnboardingAction.GoogleAuthorizationSucceeded("token"))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(TestFixtures.accountId), apps.refreshedAccounts)
            assertEquals(OnboardingEffect.AccountConnected, effect.await())
        }

    @Test
    fun `Given an imported account cannot refresh when saved then setup shows that account error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val imported = AccountId("imported")
            val error = AppError(AppErrorCode.FORBIDDEN, "No access")
            val sut = onboarding(FakeAccountRepository(importResult = AppResult.Success(imported)))
            apps.refreshResults[imported] = AppResult.Failure(error)

            // WHEN
            sut.onAction(OnboardingAction.ServiceAccountJsonChanged(TestFixtures.serviceAccountJson))
            sut.onAction(OnboardingAction.ImportServiceAccountClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(imported), apps.refreshedAccounts)
            assertEquals(error, sut.state.value.error)
            assertFalse(sut.state.value.isSaving)
        }

    @Test
    fun `Given invalid service account JSON when imported then recoverable validation remains`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val failure = AppResult.Failure(AppError(AppErrorCode.VALIDATION, "invalid JSON"))
            val sut = onboarding(FakeAccountRepository(importResult = failure))

            // WHEN
            sut.onAction(OnboardingAction.ServiceAccountJsonChanged("{}"))
            sut.onAction(OnboardingAction.ImportServiceAccountClicked)
            advanceUntilIdle()

            // THEN
            val currentOnboardingState = sut.state.value
            assertFalse(currentOnboardingState.isSaving)
            assertEquals(AppErrorCode.VALIDATION, currentOnboardingState.error?.code)
        }

    @Test
    fun `Given a previous import when Google sign in fails then the error belongs to Google`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val failure = AppResult.Failure(AppError(AppErrorCode.VALIDATION, "invalid JSON"))
            val sut = onboarding(FakeAccountRepository(importResult = failure))
            sut.onAction(OnboardingAction.ServiceAccountJsonChanged("{}"))
            sut.onAction(OnboardingAction.ImportServiceAccountClicked)
            advanceUntilIdle()
            assertEquals(AccountType.SERVICE_ACCOUNT, sut.state.value.accountType)

            // WHEN
            val denied = AppError(AppErrorCode.FORBIDDEN, "denied")
            sut.onAction(OnboardingAction.ConnectGoogleAccountClicked)
            sut.onAction(OnboardingAction.GoogleAuthorizationFailed(denied))

            // THEN
            assertEquals(AccountType.GOOGLE, sut.state.value.accountType)
            assertEquals(denied, sut.state.value.error)
            assertEquals("{}", sut.state.value.serviceAccountJson)
            assertFalse(sut.state.value.isBusy)
        }
}
