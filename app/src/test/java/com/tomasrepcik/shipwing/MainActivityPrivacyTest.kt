package com.tomasrepcik.shipwing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityPrivacyTest {
    @Test
    fun privacyLockActivatesAtTenMinutes() {
        val backgroundedAt = 1_000L

        assertFalse(
            shouldPrivacyLock(
                enabled = true,
                backgroundedAtEpochMillis = backgroundedAt,
                nowEpochMillis = backgroundedAt + PRIVACY_LOCK_TIMEOUT_MILLIS - 1L,
            ),
        )
        assertTrue(
            shouldPrivacyLock(
                enabled = true,
                backgroundedAtEpochMillis = backgroundedAt,
                nowEpochMillis = backgroundedAt + PRIVACY_LOCK_TIMEOUT_MILLIS,
            ),
        )
    }

    @Test
    fun privacyLockStaysOpenWhenDisabledOrNeverBackgrounded() {
        assertFalse(
            shouldPrivacyLock(
                enabled = false,
                backgroundedAtEpochMillis = 1_000L,
                nowEpochMillis = Long.MAX_VALUE,
            ),
        )
        assertFalse(
            shouldPrivacyLock(
                enabled = true,
                backgroundedAtEpochMillis = null,
                nowEpochMillis = Long.MAX_VALUE,
            ),
        )
    }

    @Test
    fun privacyLockFailsClosedWhenWallClockMovesBackwards() {
        assertTrue(
            shouldPrivacyLock(
                enabled = true,
                backgroundedAtEpochMillis = 2_000L,
                nowEpochMillis = 1_000L,
            ),
        )
    }
}
