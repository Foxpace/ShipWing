package com.tomasrepcik.shipwing.feature

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.Modifier
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.debug.ComposeTestActivity
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsScreen
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsScreen
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class UiHierarchyTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    @Test
    fun `Given the settings screen when rendered then screen section and item levels are distinct`() {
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
    fun `Given the applications screen when rendered then package and account actions are distinct`() {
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
        val accountAction = compose.onNodeWithContentDescription("Add account")

        // THEN
        packageAction.assertIsDisplayed()
        accountAction.assertIsDisplayed()
    }

    @Test
    fun `Given light and dark themes when rendered together then light has greater surface luminance`() {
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
