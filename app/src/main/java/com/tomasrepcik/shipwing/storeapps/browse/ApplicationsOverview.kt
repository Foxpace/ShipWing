package com.tomasrepcik.shipwing.storeapps.browse

import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage

data class ApplicationsOverview(
    val apps: List<StoreAppPackage>,
    val accounts: List<Account>,
)
