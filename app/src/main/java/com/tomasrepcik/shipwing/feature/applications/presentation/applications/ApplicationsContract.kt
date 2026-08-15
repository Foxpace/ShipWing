package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import com.tomasrepcik.shipwing.core.common.AppError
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
    val userMessage: String? = null,
) {
    val visibleApplications: List<ApplicationSummary>
        get() = applications.filter { application ->
            (!favoritesOnly || application.isFavorite) &&
                (accountFilter == null || application.identity.accountId == accountFilter) &&
                installedFilter.matches(application) &&
                (!newBuildsOnly || application.hasUpdate()) &&
                (query.isBlank() || application.name.contains(query, true) ||
                    application.identity.packageName.contains(query, true))
        }.sortedWith(sort.comparator)

    val availableAccounts: List<Pair<AccountId, String>>
        get() = accounts.map { account -> account.id to account.label }
            .sortedBy { (_, label) -> label.lowercase() }

    fun groupLabel(application: ApplicationSummary): String? = when (group) {
        ApplicationGroup.NONE -> null
        ApplicationGroup.NAME -> application.name.firstOrNull()?.uppercase() ?: "#"
        ApplicationGroup.PACKAGE -> application.identity.packageName.substringBefore('.')
        ApplicationGroup.ACCOUNT -> application.accountLabel
        ApplicationGroup.INSTALLED -> if (application.installedVersionCode == null) "Not installed" else "Installed"
        ApplicationGroup.UPDATE -> if (application.hasUpdate()) "Update available" else "Up to date"
        ApplicationGroup.RECENT -> application.lastUpdatedAt?.toString()?.substringBefore('T') ?: "Unknown date"
    }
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
    data object Started : ApplicationsAction
    data object RefreshClicked : ApplicationsAction
    data object AddAccountClicked : ApplicationsAction
    data object AddManualPackageClicked : ApplicationsAction
    data class ManualPackageChanged(val value: String) : ApplicationsAction
    data class ManualAccountChanged(val value: AccountId) : ApplicationsAction
    data object ManualPackageConfirmed : ApplicationsAction
    data object ManualPackageCancelled : ApplicationsAction
    data class QueryChanged(val value: String) : ApplicationsAction
    data class FavoritesOnlyChanged(val value: Boolean) : ApplicationsAction
    data class AccountFilterChanged(val value: AccountId?) : ApplicationsAction
    data class InstalledFilterChanged(val value: InstalledFilter) : ApplicationsAction
    data class NewBuildsOnlyChanged(val value: Boolean) : ApplicationsAction
    data class SortChanged(val value: ApplicationSort) : ApplicationsAction
    data class GroupChanged(val value: ApplicationGroup) : ApplicationsAction
    data class FavoriteClicked(val identity: AppIdentity) : ApplicationsAction
    data class ApplicationClicked(val identity: AppIdentity) : ApplicationsAction
}

sealed interface ApplicationsEffect {
    data class NavigateToDetails(val identity: AppIdentity) : ApplicationsEffect
    data object NavigateToOnboarding : ApplicationsEffect
    data class ShowMessage(val message: String) : ApplicationsEffect
}
