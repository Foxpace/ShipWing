package com.tomasrepcik.shipwing.app.navigation

import android.content.Intent
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.app.navigation.BuildNavigationTarget

fun Intent.parseNotificationTarget(): BuildNavigationTarget? {
    val accountId = getStringExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA)
    val packageName = getStringExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA)
    val versionCode = getLongExtra(BuildNavigationTarget.VERSION_CODE_EXTRA, -1L)
    return if (accountId != null && packageName != null && versionCode >= 0L) {
        BuildNavigationTarget(AccountId(accountId), packageName, versionCode)
    } else {
        null
    }
}
