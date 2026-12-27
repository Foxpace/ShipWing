package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.history.storage.RoomHistoryRepository
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.settings.ThemeMode
import com.tomasrepcik.shipwing.settings.storage.RoomSettingsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.time.Instant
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
class RepositoryIntegrationTest {
    private val dispatchers = DefaultDispatchersProvider()
    private val settingsSut by lazy { RoomSettingsRepository(database.settingsDao(), dispatchers) }
    private val historySut by lazy {
        RoomHistoryRepository(
            database.installationAttemptDao(),
            dispatchers,
            TestClock(Instant.parse("2026-08-12T10:00:00Z")),
        )
    }

    @Before
    fun resetFixtures() = runBlocking {
        database.clearAllTables()
        database.accountDao().upsert(AndroidTestFixtures.connectedAccount())
    }

    @Test
    fun givenDefaultSettingsWhenPersistedThenRepositoryRoundTripsGlobalSettings() = runBlocking {
        // GIVEN

        // WHEN
        settingsSut.markIntroductionSeen()
        settingsSut.setPrivacyLock(true)
        settingsSut.setAllowCellularMetadata(false)
        settingsSut.setThemeMode(ThemeMode.DARK)
        val localSettingsResult = settingsSut.settings()

        // THEN
        val localSettings = (localSettingsResult as AppResult.Success).value
        assertTrue(localSettings.introductionSeen)
        assertTrue(localSettings.privacyLockEnabled)
        assertFalse(localSettings.allowCellularMetadata)
        assertEquals(ThemeMode.DARK, localSettings.themeMode)
    }

    @Test
    fun givenAnAppWhenItsLaneChangesThenTheRepositoryPersistsTheSelectedLane() = runBlocking {
        // GIVEN
        val storeAppPackageId = StoreAppPackageId(AccountId("account"), "com.example.app")
        settingsSut.selectTrack(storeAppPackageId, "production")

        // WHEN
        settingsSut.selectTrack(storeAppPackageId, "internal")
        val selected = (settingsSut.observeSelectedTracks().first() as AppResult.Success).value

        // THEN
        assertEquals(mapOf(storeAppPackageId to "internal"), selected)
    }

    @Test
    fun givenASelectedLaneWhenAnInstallationRemembersADefaultThenTheSelectedLaneSurvives() = runBlocking {
        // GIVEN
        val id = StoreAppPackageId(AccountId("account"), "com.example.app")
        settingsSut.selectTrack(id, "production")
        // WHEN
        settingsSut.rememberDefaultTrack(id, "internal")
        // THEN
        val tracks = (settingsSut.observeSelectedTracks().first() as AppResult.Success).value
        assertEquals("production", tracks[id])
    }

    @Test
    fun givenNoSelectedLaneWhenAnInstallationRemembersADefaultThenTheLaneIsPersisted() = runBlocking {
        // GIVEN
        val id = StoreAppPackageId(AccountId("account"), "com.example.app")
        // WHEN
        settingsSut.rememberDefaultTrack(id, "internal")
        // THEN
        val tracks = (settingsSut.observeSelectedTracks().first() as AppResult.Success).value
        assertEquals("internal", tracks[id])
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
    fun givenAnAccountWasRemovedWhenAnInstallFinishesThenOnlyTheOtherAccountHasHistory() = runBlocking {
        // GIVEN
        val removed = AndroidTestFixtures.accountId
        val other = AccountId("other")
        database.accountDao().upsert(AndroidTestFixtures.connectedAccount(other).copy(email = "other@example.com"))
        val attempt = installationAttempt()
        historySut.record(attempt.copy(storeAppPackageId = attempt.storeAppPackageId.copy(accountId = other)))
        database.accountDao().delete(removed.value)

        // WHEN
        val lateWrite = historySut.record(attempt)

        // THEN
        assertEquals(AppResult.Success(Unit), lateWrite)
        val history = (historySut.observeHistory().first() as AppResult.Success).value
        assertEquals(other, history.single().storeAppPackageId.accountId)
    }

    @Test
    fun givenAnInstallationAttemptWhenRecordedThenRepositoriesStoreMappedHistoryAndSafeDiagnostics() =
        runBlocking {
            // GIVEN
            val storeAppPackageId = StoreAppPackageId(AccountId("account"), "com.example.app")
            val attempt = installationAttempt()

            // WHEN
            historySut.record(attempt)
            val localHistoryResult = historySut.observeHistory().first()

            // THEN
            val localInstallationAttempt = (localHistoryResult as AppResult.Success).value.single()
            assertEquals(storeAppPackageId, localInstallationAttempt.storeAppPackageId)
            assertEquals(Instant.parse("2026-08-12T10:00:00Z"), localInstallationAttempt.occurredAt)
            assertEquals(AppErrorCode.CONFLICT, localInstallationAttempt.error?.code)
            val diagnostic = localInstallationAttempt.error?.diagnosticMessage
            assertEquals("apkVerificationReason=INSTALLED_CERTIFICATE", diagnostic)
        }

    private fun installationAttempt() = InstallationAttempt(
        storeAppPackageId = AndroidTestFixtures.storeAppPackageId(),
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
            context = mapOf("apkVerificationReason" to "INSTALLED_CERTIFICATE", "body" to "private"),
        ),
    )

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
