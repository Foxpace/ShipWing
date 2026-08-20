package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.AccountProfile

data class ApplicationsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val applications: List<ApplicationSummary> = emptyList(),
    val accounts: List<AccountProfile> = emptyList(),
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
    val userMessage: UiText? = null,
) {
    val visibleApplications: List<ApplicationSummary>
        get() = applications.filter { application ->
            val matchesFavoriteFilter = !favoritesOnly || application.isFavorite
            val matchesAccountFilter = accountFilter == null || application.identity.accountId == accountFilter
            val matchesInstalledFilter = installedFilter.matches(application)
            val matchesBuildFilter = !newBuildsOnly || application.hasUpdate()
            val matchesSearch = query.isBlank() ||
                application.name.contains(query, ignoreCase = true) ||
                application.identity.packageName.contains(query, ignoreCase = true)
            matchesFavoriteFilter &&
                matchesAccountFilter &&
                matchesInstalledFilter &&
                matchesBuildFilter &&
                matchesSearch
        }.sortedWith(sort.comparator)

    val availableAccounts: List<Pair<AccountId, String>>
        get() = accounts.map { account -> account.id to account.label }
            .sortedBy { (_, label) -> label.lowercase() }

    fun groupKey(application: ApplicationSummary): ApplicationGroupKey? = when (group) {
        ApplicationGroup.NONE -> null
        ApplicationGroup.NAME -> ApplicationGroupKey.Dynamic(application.name.firstOrNull()?.uppercase() ?: "#")
        ApplicationGroup.PACKAGE -> ApplicationGroupKey.Dynamic(application.identity.packageName.substringBefore('.'))
        ApplicationGroup.ACCOUNT -> ApplicationGroupKey.Dynamic(application.accountLabel)
        ApplicationGroup.INSTALLED -> if (application.installedVersionCode == null) {
            ApplicationGroupKey.NotInstalled
        } else {
            ApplicationGroupKey.Installed
        }
        ApplicationGroup.UPDATE -> if (application.hasUpdate()) {
            ApplicationGroupKey.UpdateAvailable
        } else {
            ApplicationGroupKey.UpToDate
        }
        ApplicationGroup.RECENT -> application.lastUpdatedAt?.toString()?.substringBefore('T')
            ?.let(ApplicationGroupKey::Dynamic) ?: ApplicationGroupKey.UnknownDate
    }
}

sealed interface ApplicationGroupKey {
    data class Dynamic(val value: String) : ApplicationGroupKey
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

    fun matches(application: ApplicationSummary): Boolean = when (this) {
        ALL -> true
        INSTALLED -> application.installedVersionCode != null
        NOT_INSTALLED -> application.installedVersionCode == null
    }
}

enum class ApplicationSort(val comparator: Comparator<ApplicationSummary>) {
    NAME(compareBy(String.CASE_INSENSITIVE_ORDER) { application -> application.name }),
    PACKAGE(compareBy(String.CASE_INSENSITIVE_ORDER) { application -> application.identity.packageName }),
    ACCOUNT(compareBy(String.CASE_INSENSITIVE_ORDER) { application -> application.accountLabel }),
    INSTALLED(compareBy<ApplicationSummary> { application -> application.installedVersionCode == null }
        .thenByDescending { application -> application.installedVersionCode }),
    UPDATE(compareByDescending<ApplicationSummary> { application -> application.hasUpdate() }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { application -> application.name }),
    RECENT(compareByDescending { application -> application.lastUpdatedAt }),
}

enum class ApplicationGroup { NONE, NAME, PACKAGE, ACCOUNT, INSTALLED, UPDATE, RECENT }

private fun ApplicationSummary.hasUpdate(): Boolean = latestVersionCode != null &&
    (installedVersionCode == null || latestVersionCode > installedVersionCode)

sealed interface ApplicationsAction {
    data object Started : ApplicationsCommandAction
    data object RefreshClicked : ApplicationsCommandAction
    data object AddAccountClicked : ApplicationsCommandAction
    data object AddManualPackageClicked : ApplicationsCommandAction
    data class ManualPackageChanged(val value: String) : ApplicationsCommandAction
    data class ManualAccountChanged(val value: AccountId) : ApplicationsCommandAction
    data object ManualPackageConfirmed : ApplicationsCommandAction
    data object ManualPackageCancelled : ApplicationsCommandAction
    data class QueryChanged(val value: String) : ApplicationsDisplayAction
    data class FavoritesOnlyChanged(val value: Boolean) : ApplicationsDisplayAction
    data class AccountFilterChanged(val value: AccountId?) : ApplicationsDisplayAction
    data class InstalledFilterChanged(val value: InstalledFilter) : ApplicationsDisplayAction
    data class NewBuildsOnlyChanged(val value: Boolean) : ApplicationsDisplayAction
    data class SortChanged(val value: ApplicationSort) : ApplicationsDisplayAction
    data class GroupChanged(val value: ApplicationGroup) : ApplicationsDisplayAction
    data class FavoriteClicked(val identity: AppIdentity) : ApplicationsCommandAction
    data class ApplicationClicked(val identity: AppIdentity) : ApplicationsCommandAction
}

sealed interface ApplicationsDisplayAction : ApplicationsAction

sealed interface ApplicationsCommandAction : ApplicationsAction

sealed interface ApplicationsEffect {
    data class NavigateToDetails(val identity: AppIdentity) : ApplicationsEffect
    data object NavigateToOnboarding : ApplicationsEffect
    data class ShowMessage(val message: UiText) : ApplicationsEffect
}
