package com.tomasrepcik.shipwing

import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PRIVACY_LOCK_TIMEOUT_MILLIS
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.shouldPrivacyLock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityPrivacyTest {
    @Test
    fun `Given an enabled privacy lock when ten minutes elapse then it activates at the boundary`() {
        // GIVEN
        val backgroundedAt = 1_000L

        // WHEN
        val beforeBoundary = shouldPrivacyLock(
            enabled = true,
            backgroundedAtEpochMillis = backgroundedAt,
            nowEpochMillis = backgroundedAt + PRIVACY_LOCK_TIMEOUT_MILLIS - 1L,
        )
        val atBoundary = shouldPrivacyLock(
            enabled = true,
            backgroundedAtEpochMillis = backgroundedAt,
            nowEpochMillis = backgroundedAt + PRIVACY_LOCK_TIMEOUT_MILLIS,
        )

        // THEN
        assertFalse(beforeBoundary)
        assertTrue(atBoundary)
    }

    @Test
    fun `Given a disabled or never backgrounded privacy lock when evaluated then it stays open`() {
        // GIVEN
        val backgroundedAt = 1_000L

        // WHEN
        val disabled = shouldPrivacyLock(
            enabled = false,
            backgroundedAtEpochMillis = backgroundedAt,
            nowEpochMillis = Long.MAX_VALUE,
        )
        val neverBackgrounded = shouldPrivacyLock(
            enabled = true,
            backgroundedAtEpochMillis = null,
            nowEpochMillis = Long.MAX_VALUE,
        )

        // THEN
        assertFalse(disabled)
        assertFalse(neverBackgrounded)
    }

    @Test
    fun `Given the wall clock moved backwards when privacy is evaluated then the lock fails closed`() {
        // GIVEN
        val backgroundedAt = 2_000L

        // WHEN
        val shouldLock = shouldPrivacyLock(
            enabled = true,
            backgroundedAtEpochMillis = backgroundedAt,
            nowEpochMillis = 1_000L,
        )

        // THEN
        assertTrue(shouldLock)
    }
}
