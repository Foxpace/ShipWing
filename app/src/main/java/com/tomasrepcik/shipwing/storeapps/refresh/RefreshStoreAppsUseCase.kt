package com.tomasrepcik.shipwing.storeapps.refresh

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.notifications.NotifyAboutStoreAppBuildsUseCase
import com.tomasrepcik.shipwing.settings.SettingsRepository

class RefreshStoreAppsUseCase(
    private val accountRepository: AccountRepository,
    private val storeAppRepository: StoreAppRepository,
    private val notifyAboutStoreAppBuilds: NotifyAboutStoreAppBuildsUseCase,
    private val settingsRepository: SettingsRepository,
    private val metadataNetworkPolicy: NetworkPolicy,
) {
    suspend operator fun invoke(): AppResult<StoreAppRefreshSummary> = when (
        val networkPolicyResult = enforceNetworkPolicy()
    ) {
        is AppResult.Success -> when (val accountsResult = accountRepository.accounts()) {
            is AppResult.Success -> refreshConnectedAccounts(
                accountsResult.value.filter { account -> account.isConnected },
            )
            is AppResult.Failure -> accountsResult
        }
        is AppResult.Failure -> networkPolicyResult
    }

    private suspend fun enforceNetworkPolicy(): AppResult<Unit> =
        when (val settingsResult = settingsRepository.settings()) {
        is AppResult.Success -> if (!settingsResult.value.allowCellularMetadata && metadataNetworkPolicy.isCellular()) {
            AppResult.Failure(
                AppError(
                    code = AppErrorCode.NETWORK,
                    diagnosticMessage = "Metadata refresh is disabled on cellular networks",
                    context = mapOf("cellularBlocked" to "true"),
                    isRetryable = false,
                ),
            )
        } else {
            AppResult.Success(Unit)
        }
        is AppResult.Failure -> settingsResult
    }

    private suspend fun refreshConnectedAccounts(connectedAccounts: List<Account>): AppResult<StoreAppRefreshSummary> {
        var refreshedStoreAppPackageCount = 0
        var refreshedStoreAppBuildCount = 0
        val failedAccountLabels = mutableListOf<String>()

        connectedAccounts.forEach { connectedAccount ->
            when (val accountRefreshResult = storeAppRepository.refresh(connectedAccount.id)) {
                is AppResult.Success -> {
                    refreshedStoreAppPackageCount += accountRefreshResult.value.storeAppPackageCount
                    refreshedStoreAppBuildCount += accountRefreshResult.value.storeAppBuildCount

                    if (!notifyNewBuilds(accountRefreshResult.value.newStoreAppBuildIds)) {
                        failedAccountLabels += connectedAccount.label
                    }
                }
                is AppResult.Failure -> failedAccountLabels += connectedAccount.label
            }
        }

        return AppResult.Success(
            StoreAppRefreshSummary(refreshedStoreAppPackageCount, refreshedStoreAppBuildCount, failedAccountLabels),
        )
    }

    private suspend fun notifyNewBuilds(newStoreAppBuildKeys: List<StoreAppBuildId>): Boolean {
        val notificationResult = notifyAboutStoreAppBuilds(newStoreAppBuildKeys)
        if (notificationResult is AppResult.Failure) {
            AppDiagnostics.recordError(notificationResult.error, operation = "publishStoreAppBuildNotification")
            return false
        }

        return true
    }
}
