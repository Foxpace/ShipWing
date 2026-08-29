package com.tomasrepcik.shipwing.feature

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.debug.ComposeTestActivity
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsScreen
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsScreen
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test

class UiHierarchyTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    @Test
    fun givenTheSettingsScreenWhenRenderedThenScreenSectionAndItemLevelsAreDistinct() {
        // GIVEN
        compose.setContent {
            ShipWingTheme {
                SettingsScreen(
                    state = SettingsUiState(isLoading = false),
                    onAction = {},
                    showEraseConfirmation = false,
                )
            }
        }

        // WHEN
        val screenTitle = compose
            .onNodeWithText("Settings")
            .fetchSemanticsNode()
            .boundsInRoot
            .height
        val sectionTitle = compose
            .onNodeWithText("Privacy")
            .fetchSemanticsNode()
            .boundsInRoot
            .height
        val itemTitle = compose
            .onNodeWithText("Biometric privacy lock")
            .fetchSemanticsNode()
            .boundsInRoot
            .height

        // THEN
        assertTrue(screenTitle > sectionTitle)
        assertTrue(sectionTitle > itemTitle)
    }

    @Test
    fun givenTheApplicationsScreenWhenRenderedThenOnlyThePackageActionIsAvailable() {
        // GIVEN
        compose.setContent {
            ShipWingTheme {
                ApplicationsScreen(
                    state = ApplicationsUiState(isLoading = false),
                    onAction = {},
                )
            }
        }

        // WHEN
        val packageAction = compose.onNodeWithContentDescription("Enter package name")
        val accountActions = compose.onAllNodesWithContentDescription("Add account")

        // THEN
        packageAction.assertIsDisplayed()
        accountActions.assertCountEquals(0)
    }

    @Test
    fun givenTheApplicationsScreenWhenPulledDownThenRefreshIsRequested() {
        // GIVEN
        assumeFalse(compose.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH))
        var refreshRequests = 0
        compose.setContent {
            ShipWingTheme {
                ApplicationsScreen(
                    state = ApplicationsUiState(isLoading = false),
                    onAction = { action ->
                        if (action == ApplicationsAction.RefreshClicked) {
                            refreshRequests += 1
                        }
                    },
                )
            }
        }

        // WHEN
        compose.onNodeWithTag("applications-refresh-content").performTouchInput {
            swipeDown(durationMillis = 1_000)
        }

        // THEN
        compose.runOnIdle {
            assertEquals(1, refreshRequests)
        }
    }

    @Test
    fun givenNoApplicationsWhenRenderedThenTheEmptyStateFillsTheRefreshArea() {
        // GIVEN
        assumeFalse(compose.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH))
        compose.setContent {
            ShipWingTheme {
                ApplicationsScreen(
                    state = ApplicationsUiState(isLoading = false),
                    onAction = {},
                )
            }
        }

        // WHEN
        val refreshBounds = compose
            .onNodeWithTag("applications-refresh-content")
            .fetchSemanticsNode()
            .boundsInRoot
        val emptyStateBounds = compose
            .onNodeWithTag("applications-empty-state")
            .fetchSemanticsNode()
            .boundsInRoot

        // THEN
        assertEquals(refreshBounds.top, emptyStateBounds.top, 1f)
        assertEquals(refreshBounds.bottom, emptyStateBounds.bottom, 1f)
    }

    @Test
    fun givenLightAndDarkThemesWhenRenderedTogetherThenLightHasGreaterSurfaceLuminance() {
        // GIVEN
        compose.setContent {
            Row(Modifier.fillMaxSize()) {
                ShipWingTheme(darkTheme = false) {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}
                }
                ShipWingTheme(darkTheme = true) {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}
                }
            }
        }

        // WHEN
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val light = pixels[pixels.width / 4, pixels.height / 2].luminance()
        val dark = pixels[pixels.width * 3 / 4, pixels.height / 2].luminance()

        // THEN
        assertTrue(light > dark)
    }
}
