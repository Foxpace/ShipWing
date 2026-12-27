package com.tomasrepcik.shipwing.storeapps.browse

import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ObserveApplicationsUseCase(
    private val storeApps: StoreAppRepository,
    private val accounts: AccountRepository,
) {
    operator fun invoke(): Flow<AppResult<ApplicationsOverview>> = combine(
        storeApps.observeStoreAppPackages(),
        accounts.observeAccounts(),
    ) { packages, profiles ->
        packages.then { apps ->
            profiles.map { accounts -> ApplicationsOverview(apps, accounts) }
        }
    }
}
