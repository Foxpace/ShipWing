package com.tomasrepcik.shipwing.feature

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.debug.ComposeTestActivity
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsScreen
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsAction
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsScreen
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsUiState
import com.tomasrepcik.shipwing.test.robot.ApplicationsRobot
import com.tomasrepcik.shipwing.test.robot.DownloadsRobot
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ShipWingEndToEndTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    private val applicationsRobot by lazy { ApplicationsRobot(compose) }
    private val downloadsRobot by lazy { DownloadsRobot(compose) }

    @Test
    fun givenAPopulatedCatalogWhenAUserSearchesAndOpensAResultThenTheSelectedIdentityIsEmitted() {
        // Given
        var selected: AppIdentity? = null
        compose.setContent {
            var state by remember {
                mutableStateOf(
                    ApplicationsUiState(
                        isLoading = false,
                        applications = listOf(
                            application("Example", "com.example.app"),
                            application("Other", "dev.other.app"),
                        ),
                    ),
                )
            }
            ShipWingTheme {
                ApplicationsScreen(
                    state = state,
                    onAction = { action ->
                        when (action) {
                            is ApplicationsAction.QueryChanged -> state = state.copy(query = action.value)
                            is ApplicationsAction.ApplicationClicked -> selected = action.identity
                            ApplicationsAction.Started,
                            ApplicationsAction.RefreshClicked,
                            ApplicationsAction.AddAccountClicked,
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
                    },
                )
            }
        }

        // When
        applicationsRobot
            .assertTopBarActionsVisible()
            .searchFor("example")
            .assertApplicationVisible("Example")
            .assertApplicationHidden("Other")
            .openApplication("Example")

        // Then
        compose.runOnIdle { assertEquals(AppIdentity(ACCOUNT_ID, "com.example.app"), selected) }
    }

    @Test
    fun givenADownloadedDowngradeWhenAUserConfirmsInstallationThenTheReusableRobotCompletesTheFlow() {
        // Given
        var confirmedCount = 0
        var finalPendingId: String? = null
        compose.setContent {
            var pendingId by remember { mutableStateOf<String?>(null) }
            var confirmations by remember { mutableIntStateOf(0) }
            finalPendingId = pendingId
            confirmedCount = confirmations
            ShipWingTheme {
                DownloadsScreen(
                    state = DownloadsUiState(
                        isLoading = false,
                        downloads = listOf(download()),
                        pendingDowngradeId = pendingId,
                    ),
                    onAction = { action ->
                        when (action) {
                            is DownloadsAction.InstallClicked -> pendingId = action.id
                            DownloadsAction.DowngradeConfirmed -> {
                                pendingId = null
                                confirmations += 1
                            }
                            DownloadsAction.DowngradeCancelled -> pendingId = null
                            DownloadsAction.Started,
                            is DownloadsAction.DeleteClicked,
                            -> Unit
                        }
                    },
                )
            }
        }

        // When
        downloadsRobot
            .installDownloadedBuild()
            .assertDowngradeWarningVisible()
            .confirmDowngrade()
            .assertDowngradeWarningHidden()

        // Then
        compose.runOnIdle {
            assertNull(finalPendingId)
            assertEquals(1, confirmedCount)
        }
    }

    private fun application(name: String, packageName: String) = ApplicationSummary(
        identity = AppIdentity(ACCOUNT_ID, packageName),
        name = name,
        accountLabel = "QA",
        isFavorite = false,
        installedVersionCode = 40,
        latestVersionCode = 42,
        lastUpdatedAt = Instant.EPOCH,
    )

    private fun download() = DownloadRecord(
        id = "download-id",
        identity = AppIdentity(ACCOUNT_ID, "com.example.app"),
        applicationName = "Example",
        track = "internal",
        versionCode = 42,
        state = DownloadState.DOWNLOADED,
        bytesDownloaded = 1_024,
        totalBytes = 1_024,
        expiresAt = null,
        failureMessage = null,
    )

    private companion object {
        val ACCOUNT_ID = AccountId("account")
    }
}
