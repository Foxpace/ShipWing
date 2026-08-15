package com.tomasrepcik.shipwing.feature.applications.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotifier
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository

class SyncCatalogUseCase(
    private val accounts: AccountRepository,
    private val catalog: CatalogRepository,
    private val notifier: NewBuildNotifier,
    private val settings: SettingsRepository,
    private val networkPolicy: NetworkPolicy,
) {
    suspend operator fun invoke(): AppResult<SyncSummary> = when (val policy = enforceNetworkPolicy()) {
        is AppResult.Success -> when (val profiles = accounts.accounts()) {
            is AppResult.Success -> sync(profiles.value.filter { profile -> profile.isConnected })
            is AppResult.Failure -> profiles
        }
        is AppResult.Failure -> policy
    }

    private suspend fun enforceNetworkPolicy(): AppResult<Unit> = when (val result = settings.settings()) {
        is AppResult.Success -> if (!result.value.allowCellularMetadata && networkPolicy.isCellular()) {
            AppResult.Failure(
                AppError(
                    code = AppErrorCode.NETWORK,
                    diagnosticMessage = "Metadata synchronization is disabled on cellular networks",
                    context = mapOf("cellularBlocked" to "true"),
                    isRetryable = false,
                ),
            )
        } else {
            AppResult.Success(Unit)
        }
        is AppResult.Failure -> result
    }

    private suspend fun sync(profiles: List<AccountProfile>): AppResult<SyncSummary> {
        var applications = 0
        var releases = 0
        val failures = mutableListOf<String>()
        profiles.forEach { profile ->
            when (val result = catalog.refresh(profile.id)) {
                is AppResult.Success -> {
                    applications += result.value.applicationCount
                    releases += result.value.releaseCount
                    notifier.notifyNewBuilds(result.value.newReleaseKeys)
                }
                is AppResult.Failure -> failures += profile.label
            }
        }
        return AppResult.Success(SyncSummary(applications, releases, failures))
    }
}

data class SyncSummary(
    val applicationCount: Int,
    val releaseCount: Int,
    val failedAccountLabels: List<String>,
)
