package com.tomasrepcik.shipwing.feature

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRuleMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.history.data.repository.RoomHistoryRepository
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.feature.settings.data.repository.RoomSettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("InjectDispatcher")
class RepositoryIntegrationTest {
    private val dispatchers = object : DispatchersProvider {
        override val io = Dispatchers.Unconfined
        override val default = Dispatchers.Unconfined
    }
    private val settingsSut by lazy { RoomSettingsRepository(database.settingsDao(), dispatchers) }
    private val historySut by lazy {
        RoomHistoryRepository(
            database.installationAttemptDao(),
            dispatchers,
            Clock.fixed(Instant.parse("2026-08-12T10:00:00Z"), ZoneOffset.UTC),
        )
    }

    @Before
    fun resetFixtures() = runBlocking {
        database.clearAllTables()
    }

    @Test
    fun givenDefaultSettingsWhenPersistedThenRepositoryRoundTripsGlobalSettings() = runBlocking {
        // GIVEN

        // WHEN
        settingsSut.setPrivacyLock(true)
        settingsSut.setAllowCellularMetadata(false)
        settingsSut.setThemeMode(ThemeMode.DARK)
        settingsSut.setTrackNotifications(TrackType.PRODUCTION, NotificationStatus.ENABLED)
        val localSettingsResult = settingsSut.settings()

        // THEN
        val localSettings = (localSettingsResult as AppResult.Success).value
        assertTrue(localSettings.privacyLockEnabled)
        assertFalse(localSettings.allowCellularMetadata)
        assertEquals(ThemeMode.DARK, localSettings.themeMode)
        assertEquals(NotificationStatus.ENABLED, localSettings.trackNotificationRules.production)
    }

    @Test
    fun givenAnApplicationOverrideWhenRemovedThenRepositoryFallsBackToGlobalRules() = runBlocking {
        // GIVEN
        val storeAppPackageId = StoreAppPackageId(AccountId("account"), "com.example.app")
        val customTrackRules = TrackNotificationRules(
            internal = NotificationStatus.DISABLED,
            closed = NotificationStatus.DISABLED,
            open = NotificationStatus.DISABLED,
            production = NotificationStatus.ENABLED,
        )
        settingsSut.setStoreAppNotifications(storeAppPackageId, customTrackRules)
        val overriddenResult = settingsSut.observeStoreAppNotifications(storeAppPackageId).first()
        val overridden = (overriddenResult as AppResult.Success).value

        // WHEN
        settingsSut.setStoreAppNotifications(storeAppPackageId, null)
        val inherited = (settingsSut.observeStoreAppNotifications(storeAppPackageId).first() as AppResult.Success).value

        // THEN
        assertEquals(StoreAppNotificationRuleMode.CUSTOM, overridden.mode)
        assertEquals(customTrackRules, overridden.trackRules)
        assertEquals(StoreAppNotificationRuleMode.INHERIT_GLOBAL, inherited.mode)
        assertEquals(TrackNotificationRules(), inherited.trackRules)
    }

    @Test
    fun givenABackgroundTimestampWhenConsumedTwiceThenTheRepositoryReturnsItOnlyOnce() = runBlocking {
        // GIVEN
        settingsSut.setPrivacyBackgroundedAt(42L)

        // WHEN
        val first = settingsSut.consumePrivacyBackgroundedAt()
        val second = settingsSut.consumePrivacyBackgroundedAt()

        // THEN
        assertEquals(42L, (first as AppResult.Success).value)
        assertNull((second as AppResult.Success).value)
    }

    @Test
    fun givenAnInstallationAttemptWhenRecordedThenRepositoriesStoreMappedHistoryAndSafeDiagnostics() =
        runBlocking {
            // GIVEN
            val storeAppPackageId = StoreAppPackageId(AccountId("account"), "com.example.app")
            val attempt = InstallationAttempt(
                storeAppPackageId = storeAppPackageId,
                storeAppName = "Example",
                track = "internal",
                releaseName = "Version 42",
                versionCode = 42,
                occurredAt = Instant.parse("2026-08-12T10:00:00Z"),
                action = InstallationAction.UPDATE,
                result = InstallationResult.FAILED,
                error = AppError(
                    AppErrorCode.CONFLICT,
                    "certificate mismatch",
                    context = mapOf("reason" to "signer"),
                ),
            )

            // WHEN
            historySut.record(attempt)
            val localHistoryResult = historySut.observeHistory().first()

            // THEN
            val localInstallationAttempt = (localHistoryResult as AppResult.Success).value.single()
            assertEquals(storeAppPackageId, localInstallationAttempt.storeAppPackageId)
            assertEquals(Instant.parse("2026-08-12T10:00:00Z"), localInstallationAttempt.occurredAt)
            assertEquals(AppErrorCode.CONFLICT, localInstallationAttempt.error?.code)
            assertEquals("reason=signer", localInstallationAttempt.error?.diagnosticMessage)
        }

    companion object {
        private lateinit var database: ShipWingDatabase

        @JvmStatic
        @BeforeClass
        fun prepareAll() {
            val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
            database = Room.inMemoryDatabaseBuilder(context, ShipWingDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        }

        @JvmStatic
        @AfterClass
        fun tearDownAll() {
            database.close()
        }
    }
}
