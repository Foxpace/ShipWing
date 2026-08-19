package com.tomasrepcik.shipwing.feature.settings.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacyLockCoordinator
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PrivacyLockCoordinatorTest {
    private lateinit var settings: FakeSettingsRepository
    private lateinit var sut: PrivacyLockCoordinator

    @Before
    fun setUp() {
        settings = FakeSettingsRepository()
        sut = PrivacyLockCoordinator(settings)
    }

    @Test
    fun `Given privacy timeout elapsed when startup initializes then the app starts locked`() = runTest {
        // GIVEN
        settings.settingsState.value = AppResult.Success(AppSettings(privacyLockEnabled = true))
        settings.backgroundedResult = AppResult.Success(0L)

        // WHEN
        val result = sut.initialize(nowEpochMillis = TEN_MINUTES)

        // THEN
        val state = (result as AppResult.Success).value
        assertTrue(state.shouldLock)
        assertTrue(state.settings.privacyLockEnabled)
    }

    @Test
    fun `Given current settings fail when startup initializes then background state is not consumed`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "settings unavailable"))
        settings.settingsState.value = failure

        // WHEN
        val result = sut.initialize(nowEpochMillis = TEN_MINUTES)

        // THEN
        assertEquals(failure, result)
        assertEquals(0, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given background state fails when startup initializes then that failure is preserved`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "timestamp unavailable"))
        settings.backgroundedResult = failure

        // WHEN
        val result = sut.initialize(nowEpochMillis = TEN_MINUTES)

        // THEN
        assertEquals(failure, result)
        assertEquals(1, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given a background timestamp when recorded and consumed then both operations are delegated`() = runTest {
        // GIVEN
        settings.backgroundedResult = AppResult.Success(123L)

        // WHEN
        val recorded = sut.recordBackgroundedAt(456L)
        val consumed = sut.consumeBackgroundedAt()

        // THEN
        assertEquals(AppResult.Success(Unit), recorded)
        assertEquals(AppResult.Success(123L), consumed)
        assertEquals(456L, settings.recordedBackgroundedAt)
    }

    @Test
    fun `Given privacy is disabled when lock policy is checked then elapsed background time is ignored`() {
        // GIVEN
        val enabled = false

        // WHEN
        val shouldLock = sut.shouldLock(enabled, 0L, TEN_MINUTES)

        // THEN
        assertFalse(shouldLock)
    }

    private companion object {
        const val TEN_MINUTES = 10 * 60 * 1_000L
    }
}
