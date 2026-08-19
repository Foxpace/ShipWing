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
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationOverride
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.history.data.repository.RoomHistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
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
    private val settingsSut by lazy { RoomSettingsRepository(database.preferenceDao(), dispatchers) }
    private val historySut by lazy {
        RoomHistoryRepository(
            database.historyDao(),
            dispatchers,
            Clock.fixed(Instant.parse("2026-08-12T10:00:00Z"), ZoneOffset.UTC),
        )
    }

    @Before
    fun resetFixtures() = runBlocking {
        database.clearAllTables()
    }

    @Test
    fun `Given default settings when persisted then repository round trips global preferences`() = runBlocking {
        // GIVEN

        // WHEN
        settingsSut.setPrivacyLock(true)
        settingsSut.setAllowCellularMetadata(false)
        settingsSut.setThemeMode(ThemeMode.DARK)
        settingsSut.setTrackNotifications(TrackType.PRODUCTION, NotificationStatus.ENABLED)
        val result = settingsSut.settings()

        // THEN
        val settings = (result as AppResult.Success).value
        assertTrue(settings.privacyLockEnabled)
        assertFalse(settings.allowCellularMetadata)
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(NotificationStatus.ENABLED, settings.notifications.production)
    }

    @Test
    fun `Given an application override when removed then repository falls back to global rules`() = runBlocking {
        // GIVEN
        val identity = AppIdentity(AccountId("account"), "com.example.app")
        val override = NotificationPreferences(
            internal = NotificationStatus.DISABLED,
            closed = NotificationStatus.DISABLED,
            open = NotificationStatus.DISABLED,
            production = NotificationStatus.ENABLED,
        )
        settingsSut.setApplicationNotifications(identity, override)
        val overridden = (settingsSut.observeApplicationNotifications(identity).first() as AppResult.Success).value

        // WHEN
        settingsSut.setApplicationNotifications(identity, null)
        val inherited = (settingsSut.observeApplicationNotifications(identity).first() as AppResult.Success).value

        // THEN
        assertEquals(NotificationOverride.CUSTOM, overridden.override)
        assertEquals(override, overridden.rules)
        assertEquals(NotificationOverride.INHERIT_GLOBAL, inherited.override)
        assertEquals(NotificationPreferences(), inherited.rules)
    }

    @Test
    fun `Given a background timestamp when consumed twice then the repository returns it only once`() = runBlocking {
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
    fun `Given an installation attempt when recorded then repositories store mapped history and safe diagnostics`() =
        runBlocking {
            // GIVEN
            val identity = AppIdentity(AccountId("account"), "com.example.app")
            val attempt = InstallationAttempt(
                identity = identity,
                applicationName = "Example",
                track = "internal",
                releaseName = "Version 42",
                versionCode = 42,
                action = InstallAction.UPDATE,
                result = InstallResult.FAILED,
                error = AppError(
                    AppErrorCode.CONFLICT,
                    "certificate mismatch",
                    context = mapOf("reason" to "signer"),
                ),
            )

            // WHEN
            historySut.record(attempt)
            val result = historySut.observeHistory().first()

            // THEN
            val entry = (result as AppResult.Success).value.single()
            assertEquals(identity, entry.identity)
            assertEquals(Instant.parse("2026-08-12T10:00:00Z"), entry.timestamp)
            assertEquals(AppErrorCode.CONFLICT.name, entry.errorCode)
            assertEquals("reason=signer", entry.safeDiagnostic)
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
