package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.Account

data class ApplicationsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val applications: List<StoreAppPackage> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val accountFilter: AccountId? = null,
    val installedFilter: InstalledFilter = InstalledFilter.ALL,
    val newBuildsOnly: Boolean = false,
    val sort: ApplicationSort = ApplicationSort.NAME,
    val group: ApplicationGroup = ApplicationGroup.NONE,
    val showManualPackageDialog: Boolean = false,
    val manualPackageName: String = "",
    val manualAccountId: AccountId? = null,
    val error: AppError? = null,
    val notice: UiText? = null,
) {
    val visibleApplications: List<StoreAppPackage>
        get() = applications.filter { storeAppPackage ->
            val matchesFavoriteFilter = !favoritesOnly || storeAppPackage.isFavorite
            val matchesAccountFilter = accountFilter == null ||
                storeAppPackage.storeAppPackageId.accountId == accountFilter
            val matchesInstalledFilter = installedFilter.matches(storeAppPackage)
            val matchesBuildFilter = !newBuildsOnly || storeAppPackage.hasUpdate()
            val matchesSearch = query.isBlank() ||
                storeAppPackage.displayName.contains(query, ignoreCase = true) ||
                storeAppPackage.storeAppPackageId.packageName.contains(query, ignoreCase = true)
            matchesFavoriteFilter &&
                matchesAccountFilter &&
                matchesInstalledFilter &&
                matchesBuildFilter &&
                matchesSearch
        }.sortedWith(sort.comparator)

    val availableAccounts: List<Pair<AccountId, String>>
        get() = accounts.map { account -> account.id to account.label }
            .sortedBy { (_, label) -> label.lowercase() }

    fun calculateGroupKey(storeAppPackage: StoreAppPackage): ApplicationGroupKey? = when (group) {
        ApplicationGroup.NONE -> null
        ApplicationGroup.NAME -> ApplicationGroupKey.Dynamic(
            storeAppPackage.displayName.firstOrNull()?.uppercase() ?: "#",
        )
        ApplicationGroup.PACKAGE -> ApplicationGroupKey.Dynamic(
            storeAppPackage.storeAppPackageId.packageName.substringBefore('.'),
        )
        ApplicationGroup.ACCOUNT -> ApplicationGroupKey.Dynamic(storeAppPackage.accountLabel)
        ApplicationGroup.INSTALLED -> if (storeAppPackage.installedVersionCode == null) {
            ApplicationGroupKey.NotInstalled
        } else {
            ApplicationGroupKey.Installed
        }
        ApplicationGroup.UPDATE -> if (storeAppPackage.hasUpdate()) {
            ApplicationGroupKey.UpdateAvailable
        } else {
            ApplicationGroupKey.UpToDate
        }
        ApplicationGroup.RECENT -> storeAppPackage.lastUpdatedAt?.toString()?.substringBefore('T')
            ?.let(ApplicationGroupKey::Dynamic) ?: ApplicationGroupKey.UnknownDate
    }
}

sealed interface ApplicationGroupKey {
    data class Dynamic(val label: String) : ApplicationGroupKey
    data object Installed : ApplicationGroupKey
    data object NotInstalled : ApplicationGroupKey
    data object UpdateAvailable : ApplicationGroupKey
    data object UpToDate : ApplicationGroupKey
    data object UnknownDate : ApplicationGroupKey
}

enum class InstalledFilter {
    ALL,
    INSTALLED,
    NOT_INSTALLED;

    fun matches(storeAppPackage: StoreAppPackage): Boolean = when (this) {
        ALL -> true
        INSTALLED -> storeAppPackage.installedVersionCode != null
        NOT_INSTALLED -> storeAppPackage.installedVersionCode == null
    }
}

enum class ApplicationSort(val comparator: Comparator<StoreAppPackage>) {
    NAME(compareBy(String.CASE_INSENSITIVE_ORDER) { storeAppPackage -> storeAppPackage.displayName }),
    PACKAGE(
        compareBy(String.CASE_INSENSITIVE_ORDER) { storeAppPackage ->
            storeAppPackage.storeAppPackageId.packageName
        },
    ),
    ACCOUNT(compareBy(String.CASE_INSENSITIVE_ORDER) { storeAppPackage -> storeAppPackage.accountLabel }),
    INSTALLED(compareBy<StoreAppPackage> { storeAppPackage -> storeAppPackage.installedVersionCode == null }
        .thenByDescending { storeAppPackage -> storeAppPackage.installedVersionCode }),
    UPDATE(compareByDescending<StoreAppPackage> { storeAppPackage -> storeAppPackage.hasUpdate() }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { storeAppPackage -> storeAppPackage.displayName }),
    RECENT(compareByDescending { storeAppPackage -> storeAppPackage.lastUpdatedAt }),
}

enum class ApplicationGroup { NONE, NAME, PACKAGE, ACCOUNT, INSTALLED, UPDATE, RECENT }

private fun StoreAppPackage.hasUpdate(): Boolean = latestVersionCode != null &&
    (installedVersionCode == null || latestVersionCode > installedVersionCode)

sealed interface ApplicationsAction {
    data object ScreenOpened : ApplicationsAction
    data object RetryClicked : ApplicationsAction
    data object NoticeShown : ApplicationsAction
    data object RefreshClicked : ApplicationsAction
    data object AddManualPackageClicked : ApplicationsAction
    data class ManualPackageChanged(val packageName: String) : ApplicationsAction
    data class ManualAccountChanged(val accountId: AccountId) : ApplicationsAction
    data object ManualPackageConfirmed : ApplicationsAction
    data object ManualPackageCancelled : ApplicationsAction
    data class QueryChanged(val query: String) : ApplicationsAction
    data class FavoritesOnlyChanged(val isEnabled: Boolean) : ApplicationsAction
    data class AccountFilterChanged(val accountId: AccountId?) : ApplicationsAction
    data class InstalledFilterChanged(val installedFilter: InstalledFilter) : ApplicationsAction
    data class NewBuildsOnlyChanged(val isEnabled: Boolean) : ApplicationsAction
    data class SortChanged(val applicationSort: ApplicationSort) : ApplicationsAction
    data class GroupChanged(val applicationGroup: ApplicationGroup) : ApplicationsAction
    data class FavoriteClicked(val storeAppPackageId: StoreAppPackageId) : ApplicationsAction
    data class ApplicationClicked(val storeAppPackageId: StoreAppPackageId) : ApplicationsAction
}

sealed interface ApplicationsEffect {
    data class NavigateToDetails(val storeAppPackageId: StoreAppPackageId) : ApplicationsEffect
}
