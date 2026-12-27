package com.tomasrepcik.shipwing.storeapps.refresh

import com.tomasrepcik.shipwing.platform.AppLogger as l
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.notifications.NotifyAboutStoreAppBuildsUseCase
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository

class RefreshStoreAppsUseCase(
    private val accountRepository: AccountRepository,
    private val storeAppRepository: StoreAppRepository,
    private val notifyAboutStoreAppBuilds: NotifyAboutStoreAppBuildsUseCase,
    private val settingsRepository: SettingsRepository,
    private val metadataNetworkPolicy: NetworkPolicy,
) {
    suspend operator fun invoke(): AppResult<StoreAppRefreshSummary> {
        l.d("Starting metadata refresh.")
        val networkPolicyResult = enforceNetworkPolicy().recordFailure("metadataNetworkPolicy")
        if (networkPolicyResult is AppResult.Failure) return networkPolicyResult

        val localAccountsResult = accountRepository.accounts().recordFailure("loadAccounts")
        if (localAccountsResult is AppResult.Failure) return localAccountsResult

        val localAccounts = (localAccountsResult as AppResult.Success).value
        val connectedAccounts = localAccounts.filter { account -> account.isConnected }
        if (connectedAccounts.isEmpty()) l.v("No connected accounts to refresh.")
        return refreshConnectedAccounts(connectedAccounts)
    }

    suspend fun refreshConnectedAccount(accountId: AccountId): AppResult<Unit> =
        enforceNetworkPolicy().then { storeAppRepository.refresh(accountId) }.map {
            notifyAboutStoreAppBuilds(accountId)
            Unit
        }.recordFailure("refreshAccount")

    private suspend fun enforceNetworkPolicy(): AppResult<Unit> {
        val localSettingsResult = settingsRepository.settings()
        if (localSettingsResult is AppResult.Failure) return localSettingsResult

        val localSettings = (localSettingsResult as AppResult.Success).value
        val cellularRefreshBlocked = !localSettings.allowCellularMetadata && metadataNetworkPolicy.isCellular()
        if (!cellularRefreshBlocked) return AppResult.Success(Unit)

        return AppResult.Failure(
            AppError(
                code = AppErrorCode.NETWORK,
                diagnosticMessage = "Metadata refresh is disabled on cellular networks",
                context = mapOf("cellularBlocked" to "true"),
                isRetryable = false,
            ),
        )
    }

    private suspend fun refreshConnectedAccounts(connectedAccounts: List<Account>): AppResult<StoreAppRefreshSummary> {
        var refreshedStoreAppPackageCount = 0
        var refreshedStoreAppBuildCount = 0
        val failedAccountLabels = mutableListOf<String>()
        var firstAccountError: AppError? = null
        var notificationError: AppError? = null

        for (account in connectedAccounts) {
            val refresh = storeAppRepository.refresh(account.id).recordFailure("refreshAccount")
            if (refresh is AppResult.Failure) {
                failedAccountLabels += account.label
                firstAccountError = firstAccountError ?: refresh.error
                continue
            }

            val summary = (refresh as AppResult.Success).value
            refreshedStoreAppPackageCount += summary.storeAppPackageCount
            refreshedStoreAppBuildCount += summary.storeAppBuildCount

            val delivery = notifyAboutStoreAppBuilds(account.id)
            if (delivery is AppResult.Failure) {
                notificationError = notificationError ?: delivery.error
                failedAccountLabels += account.label
            }
        }

        return AppResult.Success(
            StoreAppRefreshSummary(
                refreshedStoreAppPackageCount,
                refreshedStoreAppBuildCount,
                failedAccountLabels,
                firstAccountError,
                notificationError,
            ),
        )
    }
}
