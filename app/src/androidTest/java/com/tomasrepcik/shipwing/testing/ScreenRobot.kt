package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.R

internal open class ScreenRobot(protected val compose: ComposeTestRule) {
    protected val context = InstrumentationRegistry.getInstrumentation().targetContext

    protected fun text(resource: Int) = hasText(context.getString(resource))
    protected fun icon(resource: Int) = hasContentDescription(context.getString(resource))

    protected fun await(matcher: SemanticsMatcher, timeout: Long = 15_000) {
        compose.waitUntil(timeout) {
            compose.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    protected fun assertVisible(matcher: SemanticsMatcher, timeout: Long = 15_000) {
        await(matcher, timeout)
        compose.onNode(matcher).assertIsDisplayed()
    }

    protected fun tap(matcher: SemanticsMatcher) {
        await(matcher)
        compose.onNode(matcher).performClick()
    }

    protected fun scrollAndTap(matcher: SemanticsMatcher) {
        await(matcher)
        compose.onNode(matcher).performScrollTo().performClick()
    }

    fun goBack() = tap(icon(R.string.action_back))
}
