package com.tomasrepcik.shipwing.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.app.ComposeTestActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SharedScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    @Test
    fun givenAnAppErrorWhenRenderedThenTheSharedErrorScreenMapsItAndRetries() {
        // GIVEN
        var retried = false
        val error = AppError(AppErrorCode.STORAGE, "database unavailable")
        val title = compose.activity.getString(R.string.secure_storage_unavailable)
        val retry = compose.activity.getString(R.string.action_retry)

        // WHEN
        compose.setContent {
            ShipWingTheme {
                ErrorScreen(
                    error = error,
                    title = title,
                    actionLabel = retry,
                    onActionClick = { retried = true },
                )
            }
        }

        // THEN
        compose.onNodeWithText(compose.activity.getString(R.string.error_storage)).assertIsDisplayed()
        compose.onNodeWithText(retry).performClick()
        compose.runOnIdle { assertTrue(retried) }
    }

    @Test
    fun givenThePrivacyLockWhenUnlockIsClickedThenTheSharedScreenForwardsTheAction() {
        // GIVEN
        var unlocked = false
        val unlock = compose.activity.getString(R.string.action_unlock)

        // WHEN
        compose.setContent {
            ShipWingTheme {
                PrivacyLockScreen(onUnlock = { unlocked = true })
            }
        }

        // THEN
        compose.onNodeWithText(unlock).performClick()
        compose.runOnIdle { assertTrue(unlocked) }
    }
}
