package com.tomasrepcik.shipwing.app

import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.testing.DiagnosticFixtures
import com.tomasrepcik.shipwing.testing.ScreenFixture
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

internal class SharedScreensTest {
    @get:Rule val ui = ScreenFixture()

    @Test
    fun givenAnAppErrorWhenRenderedThenTheSharedErrorScreenMapsItAndRetries() {
        // GIVEN
        var retried = false
        val error = DiagnosticFixtures.storageError()
        ui.render {
            ErrorScreen(
                error = error,
                title = stringResource(R.string.secure_storage_unavailable),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { retried = true },
            )
        }

        // WHEN
        ui.screens.error.assertMessage(R.string.error_storage)
        ui.screens.error.retry()

        // THEN
        ui.onIdle { assertTrue(retried) }
    }

    @Test
    fun givenThePrivacyLockWhenUnlockIsClickedThenTheSharedScreenForwardsTheAction() {
        // GIVEN
        var unlocked = false
        ui.render { PrivacyLockScreen(onUnlock = { unlocked = true }) }

        // WHEN
        ui.screens.privacyLock.assertLocked()
        ui.screens.privacyLock.unlock()

        // THEN
        ui.onIdle { assertTrue(unlocked) }
    }
}
