package com.tomasrepcik.shipwing.diagnostics

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.UserNoticeEffect
import com.tomasrepcik.shipwing.platform.toUserNotice
import com.tomasrepcik.shipwing.testing.DiagnosticFixtures
import com.tomasrepcik.shipwing.testing.ScreenFixture
import org.junit.Rule
import org.junit.Test

internal class DiagnosticDetailsUiTest {
    @get:Rule val ui = ScreenFixture()
    private val errorScreen = ui.screens.error

    @Test
    fun givenAnErrorScreenWhenOpenIsClickedThenTheSafeStatusIsDisplayed() {
        // GIVEN
        val error = DiagnosticFixtures.authorizationError()
        ui.render { ErrorScreen(error, "Test") }

        // WHEN
        errorScreen.openDetails()

        // THEN
        errorScreen.assertHttpStatus(401)
    }

    @Test
    fun givenAnErrorSnackbarWhenANewerErrorOccursThenOpenStillShowsTheOriginalError() {
        // GIVEN
        val notice = DiagnosticFixtures.authorizationError().toUserNotice()
        ui.render {
            val host = remember { SnackbarHostState() }
            SnackbarHost(host)
            UserNoticeEffect(notice, host) {}
        }
        ui.onIdle { DiagnosticFixtures.storageError().recordFailure() }

        // WHEN
        errorScreen.openDetails()

        // THEN
        errorScreen.assertHttpStatus(401)
    }

    @Test
    fun givenSavedErrorsWhenRenderedThenCardsAndTheTopBarAreReadable() {
        // GIVEN
        val state = DiagnosticsUiState(false, listOf(DiagnosticFixtures.accessDenied()))

        // WHEN
        ui.render { DiagnosticsScreen(state) {} }

        // THEN
        ui.screens.diagnostics.assertOpen()
        ui.screens.diagnostics.assertAccessDenied()
        ui.screenshots.savePrivate("diagnostics-qa.png")
    }
}
