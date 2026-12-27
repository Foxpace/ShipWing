package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R

internal class AccountsRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertEmpty() = assertVisible(text(R.string.accounts_empty_title))
    fun addAccount() = tap(icon(R.string.action_add_account))
}
