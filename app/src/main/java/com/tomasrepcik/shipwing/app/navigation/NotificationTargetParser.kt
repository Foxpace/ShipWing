package com.tomasrepcik.shipwing.app.navigation

import android.content.Intent
import com.tomasrepcik.shipwing.accounts.AccountId

fun Intent.parseNotificationTarget(): BuildNavigationTarget? {
    val accountId = getStringExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA)
    val packageName = getStringExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA)
    val versionCode = getLongExtra(BuildNavigationTarget.VERSION_CODE_EXTRA, -1L)
    if (accountId.isNullOrBlank() || packageName.isNullOrBlank()) return null
    if (versionCode <= 0L) return null
    return BuildNavigationTarget(AccountId(accountId), packageName, versionCode)
}
