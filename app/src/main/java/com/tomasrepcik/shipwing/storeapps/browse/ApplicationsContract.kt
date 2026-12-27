package com.tomasrepcik.shipwing.storeapps.browse

import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.UserNotice
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.icons.AppIconBytes
import com.tomasrepcik.shipwing.storeapps.manage.AppInstallationState
import com.tomasrepcik.shipwing.storeapps.manage.InstallationAnswer
import com.tomasrepcik.shipwing.storeapps.manage.InstallationPrompt
import com.tomasrepcik.shipwing.storeapps.manage.installButton
import java.time.Instant

data class ApplicationsUiState(
    val icons: Map<StoreAppPackageId, AppIconBytes> = emptyMap(),
    val installations: Map<StoreAppPackageId, AppInstallationState> = emptyMap(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val applications: List<StoreAppPackage> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val query: String = "",
    val error: AppError? = null,
    val notice: UserNotice? = null,
) {
    val installationPrompt: InstallationPrompt?
        get() = installations.values.firstNotNullOfOrNull { it as? InstallationPrompt }

    private val nameCounts by lazy {
        applications.groupingBy { app ->
            app.storeAppPackageId.accountId to app.displayName.lowercase()
        }.eachCount()
    }

    fun cardFor(app: StoreAppPackage): ApplicationCardState {
        val id = app.storeAppPackageId
        val sharedName = nameCounts.getOrDefault(id.accountId to app.displayName.lowercase(), 0) > 1
        val packageMatch = query.isNotBlank() && id.packageName.contains(query.trim(), ignoreCase = true)
        val showPackage = sharedName || packageMatch
        return ApplicationCardState(
            app = app,
            icon = icons[id],
            installation = installations[id],
            showPackageName = showPackage && app.displayName != id.packageName,
        )
    }

    val needsAccount: Boolean
        get() {
            val loaded = !isLoading && error == null
            val noProfiles = accounts.isEmpty() && applications.isEmpty()
            return loaded && noProfiles
        }

    val visibleApplications: List<StoreAppPackage> by lazy {
        val search = query.trim()
        applications.filter { app ->
            app.displayName.contains(search, ignoreCase = true) ||
                app.storeAppPackageId.packageName.contains(search, ignoreCase = true)
        }.sortedBy { app -> app.displayName.lowercase() }
    }

    val accountGroups: List<AppAccountGroup> by lazy {
        val refreshTimes = accounts.associate { it.id to it.lastRefreshedAt }
        visibleApplications.groupBy { it.storeAppPackageId.accountId }
            .map { (id, apps) -> AppAccountGroup(id, apps.first().accountLabel, apps, refreshTimes[id]) }
            .sortedBy { it.label.lowercase() }
    }
}

data class AppAccountGroup(
    val id: AccountId,
    val label: String,
    val apps: List<StoreAppPackage>,
    val lastRefreshedAt: Instant?,
)

data class ApplicationCardState(
    val app: StoreAppPackage,
    val icon: AppIconBytes?,
    val installation: AppInstallationState?,
    val showPackageName: Boolean,
) {
    val installButton = app.latestBuild?.installButton(app.installedVersionCode, installation)
}

sealed interface ApplicationsAction {
    data object AddAccountClicked : ApplicationsAction
    data object OpenIntroduction : ApplicationsAction
    data object OpenSettings : ApplicationsAction
    data class InstallClicked(val build: StoreAppBuild) : ApplicationsAction
    data class InstallationAnswered(val answer: InstallationAnswer) : ApplicationsAction
    data object ScreenOpened : ApplicationsAction
    data object RetryClicked : ApplicationsAction
    data object NoticeShown : ApplicationsAction
    data object RefreshClicked : ApplicationsAction
    data class QueryChanged(val query: String) : ApplicationsAction
    data class ApplicationClicked(val storeAppPackageId: StoreAppPackageId) : ApplicationsAction
}

sealed interface ApplicationsEffect {
    data object NavigateToOnboarding : ApplicationsEffect
    data object NavigateToIntroduction : ApplicationsEffect
    data object NavigateToSettings : ApplicationsEffect
    data class NavigateToDetails(val storeAppPackageId: StoreAppPackageId) : ApplicationsEffect
}
