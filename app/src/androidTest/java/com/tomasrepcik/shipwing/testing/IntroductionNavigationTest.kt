package com.tomasrepcik.shipwing.testing

import androidx.test.core.app.ActivityScenario
import com.tomasrepcik.shipwing.app.MainActivity
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.settings.PrivacySession
import com.tomasrepcik.shipwing.settings.storage.INTRODUCTION_SEEN
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.koin.core.context.GlobalContext

internal class IntroductionNavigationTest {
    @get:Rule val screens = ShipWingScreens()

    @Test
    fun givenFirstLaunchWhenTheIntroductionIsCompletedThenItOnlyReopensOnRequest() {
        // GIVEN
        val graph = GlobalContext.get()
        runBlocking {
            graph.get<ShipWingDatabase>().settingsDao().delete(INTRODUCTION_SEEN)
            withTimeout(5_000) { graph.get<PrivacySession>().state.first { !it.settings.introductionSeen } }
        }

        // WHEN
        ActivityScenario.launch(MainActivity::class.java).use {
            with(screens.introduction) {
                assertPlayAccess()
                next()
                assertIcons()
                next()
                assertLanes()
                previous()
                assertIcons()
                next()
                next()
                assertDataLossWarning()
                done()
            }
            screens.apps.assertWelcome()
        }

        // THEN
        ActivityScenario.launch(MainActivity::class.java).use {
            screens.apps.assertWelcome()
            screens.apps.openIntroduction()
            screens.introduction.assertPlayAccess()
            screens.introduction.close()
            screens.apps.assertWelcome()
        }
    }
}
