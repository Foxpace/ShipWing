package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R

internal class ErrorScreenRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertMessage(resource: Int) = assertVisible(text(resource))
    fun assertHttpStatus(status: Int) = assertVisible(hasText("httpStatus: $status"))
    fun retry() = tap(text(R.string.action_retry))
    fun openDetails() = tap(text(R.string.diagnostics_view_error_details))
}
