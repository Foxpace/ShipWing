package com.tomasrepcik.shipwing.core.model

data class BuildNavigationTarget(
    val accountId: AccountId,
    val packageName: String,
    val versionCode: Long,
) {
    companion object {
        const val ACCOUNT_ID_EXTRA = "notificationAccountId"
        const val PACKAGE_NAME_EXTRA = "notificationPackageName"
        const val VERSION_CODE_EXTRA = "notificationVersionCode"
    }
}
