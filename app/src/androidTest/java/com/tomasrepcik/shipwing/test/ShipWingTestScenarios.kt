package com.tomasrepcik.shipwing.test

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsScreen
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsAction
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsScreen
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsUiState

class ApplicationsScenarioState(applications: List<StoreAppPackage>) {
    var uiState by mutableStateOf(
        ApplicationsUiState(
            isLoading = false,
            applications = applications,
        ),
    )
        private set
    var selected: StoreAppPackageId? = null
        private set

    fun onAction(action: ApplicationsAction) {
        when (action) {
            is ApplicationsAction.QueryChanged -> uiState = uiState.copy(query = action.query)
            is ApplicationsAction.ApplicationClicked -> selected = action.storeAppPackageId
            ApplicationsAction.ScreenOpened,
            ApplicationsAction.RetryClicked,
            ApplicationsAction.NoticeShown,
            ApplicationsAction.RefreshClicked,
            ApplicationsAction.AddManualPackageClicked,
            ApplicationsAction.ManualPackageConfirmed,
            ApplicationsAction.ManualPackageCancelled,
            is ApplicationsAction.ManualPackageChanged,
            is ApplicationsAction.ManualAccountChanged,
            is ApplicationsAction.FavoritesOnlyChanged,
            is ApplicationsAction.AccountFilterChanged,
            is ApplicationsAction.InstalledFilterChanged,
            is ApplicationsAction.NewBuildsOnlyChanged,
            is ApplicationsAction.SortChanged,
            is ApplicationsAction.GroupChanged,
            is ApplicationsAction.FavoriteClicked,
            -> Unit
        }
    }
}

@Composable
fun ApplicationsScenario(state: ApplicationsScenarioState) {
    ShipWingTheme {
        ApplicationsScreen(state = state.uiState, onAction = state::onAction)
    }
}

class DownloadsScenarioState {
    var pendingId by mutableStateOf<String?>(null)
        private set
    var confirmations by mutableIntStateOf(0)
        private set

    fun onAction(action: DownloadsAction) {
        when (action) {
            is DownloadsAction.InstallClicked -> pendingId = action.downloadId
            DownloadsAction.DowngradeConfirmed -> {
                pendingId = null
                confirmations += 1
            }
            DownloadsAction.DowngradeCancelled -> pendingId = null
            DownloadsAction.ScreenOpened,
            DownloadsAction.RetryClicked,
            DownloadsAction.NoticeShown,
            is DownloadsAction.CancelClicked,
            is DownloadsAction.DeleteClicked,
            -> Unit
        }
    }
}

@Composable
fun DownloadsScenario(state: DownloadsScenarioState) {
    ShipWingTheme {
        DownloadsScreen(
            state = DownloadsUiState(
                isLoading = false,
                downloads = listOf(AndroidTestFixtures.download()),
                pendingDowngradeId = state.pendingId,
            ),
            onAction = state::onAction,
        )
    }
}
