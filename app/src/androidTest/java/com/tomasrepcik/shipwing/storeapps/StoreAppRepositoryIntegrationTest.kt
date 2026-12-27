package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.notifications.storage.RoomBuildNotificationDeliveryRepository
import com.tomasrepcik.shipwing.settings.storage.RoomSettingsRepository
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppBuild
import com.tomasrepcik.shipwing.storeapps.storage.DeviceInstalledAppsRepository

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.storage.AccountEntity
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSet
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSetSelector
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSetUnavailableReason
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppPackage
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreApps
import com.tomasrepcik.shipwing.storeapps.googleplay.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.refresh.StoreAppRefreshOperation
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity
import com.tomasrepcik.shipwing.storeapps.storage.toDomain
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class StoreAppBuildLookupIntegrationTest : StoreAppRepositoryFixture() {
    @Test
    fun givenReportedBuildsWhenReopeningThenKnownLanesAndInstallationActionsArePreserved() = runBlocking {
        // GIVEN
        val known = storeAppBuild(42)
        val retired = storeAppBuild(39).copy(track = "closed", lifecycleStatus = "unlisted")
        database.storeAppDao().upsertStoreAppBuilds(listOf(known, retired))
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val saved = sut.rememberEarlierBuilds(STORE_APP_PACKAGE_ID, setOf(42L, 39L, 37L))
        val restored = createRepository()
        val details = restored.observeStoreAppDetails(STORE_APP_PACKAGE_ID).first() as AppResult.Success

        // THEN
        assertEquals(AppResult.Success(Unit), saved)
        assertEquals(3, details.value.builds.size)
        assertEquals("closed", details.value.buildForVersion(39)?.track)
        assertEquals(42L, details.value.latestBuild?.versionCode)
        assertEquals(0, remoteStoreApps.downloadableApkSetCalls)
        val earlier = checkNotNull(details.value.buildForVersion(37))
        assertTrue(earlier.isManualLookup)

        // WHEN
        val result = restored.resolveDownloadableApkSet(earlier) as AppResult.Success

        // THEN
        assertEquals(listOf(DOWNLOAD_URL), result.value.apkDownloadUrls)
        assertEquals(TrackType.CLOSED, remoteStoreApps.requestedTrackType)
    }

    @Test
    fun givenAnExistingLocalBuildWhenLookedUpThenTheRemoteSourceIsNotUsed() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))

        // WHEN
        val lookupResult = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertEquals(42L, (lookupResult as AppResult.Success).value?.versionCode)
        assertEquals(0, remoteStoreApps.downloadableApkSetCalls)
    }

    @Test
    fun givenAMissingLocalBuildWhenLookedUpThenTheRemoteBuildIsPersisted() = runBlocking {
        // GIVEN
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val lookupResult = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42)

        // THEN
        val build = (lookupResult as AppResult.Success).value
        assertEquals(42L, build?.versionCode)
        assertEquals(listOf(DOWNLOAD_URL), build?.apkDownloadUrls)
        assertEquals(1, remoteStoreApps.downloadableApkSetCalls)
        assertEquals("manual", database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, "manual", 42)?.track)
    }

    @Test
    fun givenRemoteNotFoundWhenAMissingBuildIsLookedUpThenSuccessContainsNull() = runBlocking {
        // GIVEN
        remoteStoreApps.downloadableApkSetResult = failure(AppErrorCode.NOT_FOUND)

        // WHEN
        val lookupResult = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertNull((lookupResult as AppResult.Success).value)
        assertNull(database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, "manual", 42))
    }

    @Test
    fun givenInstalledAndDownloadedBuildsWhenLookedUpThenTheirStatesAreInferred() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppPackages(listOf(storeAppPackage(installedVersionCode = 42)))
        database.storeAppDao().upsertStoreAppBuilds(
            listOf(storeAppBuild(versionCode = 42), storeAppBuild(versionCode = 43)),
        )
        database.downloadedApkSetDao().upsert(downloadedApkSet(versionCode = 43))

        // WHEN
        val installedResult = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42)
        val downloadedResult = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 43)

        // THEN
        assertEquals(BuildState.INSTALLED, (installedResult as AppResult.Success).value?.buildState)
        assertEquals(BuildState.DOWNLOADED, (downloadedResult as AppResult.Success).value?.buildState)
    }

    @Test
    fun givenACustomManualLaneWhenAHigherBuildIsLookedUpThenTheLaneKeepsItsPublishedBuild() = runBlocking {
        // GIVEN
        val published = storeAppBuild(42).copy(track = "manual", trackType = TrackType.CLOSED.name)
        database.storeAppDao().upsertStoreAppBuilds(listOf(published))
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val lookup = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 99)

        // THEN
        assertEquals(99L, (lookup as AppResult.Success).value?.versionCode)
        val apps = (sut.observeStoreAppPackages().first() as AppResult.Success).value
        assertEquals(42L, apps.single().latestVersionCode)
    }

    @Test
    fun givenOneVersionOnTwoTracksWhenLookingUpByNumberThenTheSavedLaneWins() = runBlocking {
        // GIVEN
        val internal = storeAppBuild(42)
        val production = internal.copy(track = "production", trackType = TrackType.PRODUCTION.name)
        database.storeAppDao().upsertStoreAppBuilds(listOf(internal, production))
        val settings = RoomSettingsRepository(database.settingsDao(), TEST_DISPATCHERS)
        settings.selectTrack(STORE_APP_PACKAGE_ID, "production")

        // WHEN
        val lookup = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertEquals("production", (lookup as AppResult.Success).value?.track)
        assertEquals(0, remoteStoreApps.downloadableApkSetCalls)
    }
}

@RunWith(AndroidJUnit4::class)
internal class ApkResolutionIntegrationTest : StoreAppRepositoryFixture() {
    @Test
    fun givenAnExistingBuildWhenApksResolveThenUrlsAndCertificateArePersisted() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(storeAppBuild(42).toDomain("QA", "Example"))

        // THEN
        val resolvedBuild = (resolutionResult as AppResult.Success).value
        assertEquals(listOf(DOWNLOAD_URL), resolvedBuild.apkDownloadUrls)
        assertEquals(CERTIFICATE, resolvedBuild.expectedCertificateSha256)
        val localBuild = database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, "internal", 42)
        assertTrue(localBuild?.apkDownloadUrlsJson?.contains(DOWNLOAD_URL) == true)
        assertEquals(CERTIFICATE, localBuild?.expectedCertificateSha256)
    }

    @Test
    fun givenOneVersionOnTwoTracksWhenInternalApksResolveThenProductionIsUnchanged() = runBlocking {
        // GIVEN
        val internal = storeAppBuild(42)
        val production = internal.copy(track = "production", trackType = TrackType.PRODUCTION.name)
        database.storeAppDao().upsertStoreAppBuilds(listOf(production, internal))
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val result = sut.resolveDownloadableApkSet(internal.toDomain("QA", "Example"))

        // THEN
        assertEquals(TrackType.INTERNAL, remoteStoreApps.requestedTrackType)
        assertEquals("internal", (result as AppResult.Success).value.track)
        assertEquals(production, database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, "production", 42))
    }

    @Test
    fun givenKnownUnavailableReasonsWhenApkResolutionFailsThenTheirBuildStatesArePersisted() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(
            listOf(storeAppBuild(versionCode = 42), storeAppBuild(versionCode = 43)),
        )
        val cases = listOf(
            42L to (DownloadableApkSetUnavailableReason.NO_APKS to ApkAvailability.UNAVAILABLE),
            43L to (DownloadableApkSetUnavailableReason.ASSET_DELIVERY to ApkAvailability.INCOMPATIBLE),
        )

        // WHEN
        cases.forEach { (versionCode, reasonAndState) ->
            remoteStoreApps.downloadableApkSetResult = failureFor(reasonAndState.first)
            sut.resolveDownloadableApkSet(storeAppBuild(versionCode).toDomain("QA", "Example"))
        }

        // THEN
        cases.forEach { (versionCode, reasonAndState) ->
            val localBuild = database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, "internal", versionCode)
            assertEquals(reasonAndState.second, localBuild?.apkAvailability)
            assertEquals(reasonAndState.first.name, localBuild?.stateExplanation)
        }
    }

    @Test
    fun givenPlayReturnsNotFoundWhenResolvingASavedBuildThenItRemainsVisibleAsUnavailable() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(42)))
        val build = (sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42) as AppResult.Success).value
        remoteStoreApps.downloadableApkSetResult = failure(AppErrorCode.NOT_FOUND)

        // WHEN
        val resolution = sut.resolveDownloadableApkSet(checkNotNull(build))

        // THEN
        val saved = sut.observeStoreAppDetails(STORE_APP_PACKAGE_ID).first() as AppResult.Success
        val retained = saved.value.builds.single()
        assertEquals(AppErrorCode.NOT_FOUND, (resolution as AppResult.Failure).error.code)
        assertEquals(BuildState.UNAVAILABLE, retained.buildState)
    }

    @Test
    fun givenATransientRemoteFailureWhenApksResolveThenFailedIsPersistedAndTheFailureIsReturned() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))
        val remoteFailure = failure(AppErrorCode.NETWORK)
        remoteStoreApps.downloadableApkSetResult = remoteFailure

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(storeAppBuild(42).toDomain("QA", "Example"))

        // THEN
        assertEquals(remoteFailure, resolutionResult)
        val saved = database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, "internal", 42)
        assertEquals(ApkAvailability.FAILED, saved?.apkAvailability)
    }

    @Test
    fun givenFailureStateCannotBePersistedWhenApkResolutionFailsThenStorageFailureTakesPrecedence() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))
        remoteStoreApps.downloadableApkSetResult = failure(AppErrorCode.NETWORK)
        database.close()

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(storeAppBuild(42).toDomain("QA", "Example"))

        // THEN
        assertEquals(AppErrorCode.STORAGE, (resolutionResult as AppResult.Failure).error.code)
    }

    @Test
    fun givenAResolvedBuildDisappearsWhenApksArePersistedThenStorageFailureIsReturned() = runBlocking {
        // GIVEN
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(storeAppBuild(42).toDomain("QA", "Example"))

        // THEN
        assertEquals(AppErrorCode.STORAGE, (resolutionResult as AppResult.Failure).error.code)
    }
}

@RunWith(AndroidJUnit4::class)
internal class StoreAppRepositoryIntegrationTest : StoreAppRepositoryFixture() {
    @Test
    fun givenTwoTracksWhenSelectionIsSavedThenOverviewUsesThatTrackAfterRepositoryRecreation() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(
            storeAppBuild(42),
            storeAppBuild(40).copy(track = "production", trackType = TrackType.PRODUCTION.name),
        ))
        val initial = (sut.observeStoreAppPackages().first() as AppResult.Success).value.single()
        assertEquals(40L, initial.latestBuild?.versionCode)
        val settings = RoomSettingsRepository(database.settingsDao(), TEST_DISPATCHERS)
        // WHEN
        assertEquals(AppResult.Success(Unit), settings.selectTrack(STORE_APP_PACKAGE_ID, "internal"))
        val restored = createRepository()
        // THEN
        val app = (restored.observeStoreAppPackages().first() as AppResult.Success).value.single()
        assertEquals(42L, app.latestVersionCode)
        assertEquals("internal", app.latestBuild?.track)
    }

    @Test
    fun givenAnEmptyFirstRefreshWhenAnAppAppearsThenItsBuildIsNew() = runBlocking {
        // GIVEN
        val accountId = STORE_APP_PACKAGE_ID.accountId
        database.storeAppDao().deleteAll()
        val initial = sut.refresh(accountId) as AppResult.Success
        assertTrue(initial.value.establishedBaseline)

        // WHEN
        val app = RemoteStoreAppPackage(PACKAGE_NAME, "Example")
        val build = RemoteStoreAppBuild(PACKAGE_NAME, "internal", TrackType.INTERNAL, "New", 43, "serving")
        remoteStoreApps.apps = RemoteStoreApps(listOf(app), listOf(build))
        val next = sut.refresh(accountId) as AppResult.Success

        // THEN
        val newBuilds = next.value.newStoreAppBuildIds
        val pending = database.buildNotificationDeliveryDao().pending(ACCOUNT_ID)
        assertEquals(43L, newBuilds.single().versionCode)
        assertEquals(43L, pending.single().versionCode)
    }

    @Test
    fun givenTheTimestampWriteFailsWhenRefreshingThenRetryDiscoversTheBuildExactlyOnce() = runBlocking {
        // GIVEN
        val accountId = STORE_APP_PACKAGE_ID.accountId
        val packages = listOf(RemoteStoreAppPackage(PACKAGE_NAME, "Example"))
        remoteStoreApps.apps = RemoteStoreApps(packages, emptyList())
        assertTrue(sut.refresh(accountId) is AppResult.Success)
        val build = RemoteStoreAppBuild(PACKAGE_NAME, "internal", TrackType.INTERNAL, "New", 43, "completed")
        remoteStoreApps.apps = RemoteStoreApps(packages, listOf(build))
        val room = database.openHelper.writableDatabase
        room.execSQL(
            "CREATE TRIGGER reject_refresh BEFORE UPDATE OF lastRefreshedAtEpochMillis ON accounts " +
                "BEGIN SELECT RAISE(ABORT, 'fixture'); END",
        )

        // WHEN
        val failed = sut.refresh(accountId)

        // THEN
        assertEquals(AppErrorCode.STORAGE, (failed as AppResult.Failure).error.code)
        assertTrue(database.storeAppDao().storeAppBuilds(ACCOUNT_ID).isEmpty())
        assertTrue(database.buildNotificationDeliveryDao().pending(ACCOUNT_ID).isEmpty())

        // WHEN
        room.execSQL("DROP TRIGGER reject_refresh")
        val retried = sut.refresh(accountId) as AppResult.Success
        val repeated = sut.refresh(accountId) as AppResult.Success

        // THEN
        val discovered = retried.value.newStoreAppBuildIds.single()
        assertEquals(43L, discovered.versionCode)
        assertTrue(repeated.value.newStoreAppBuildIds.isEmpty())
        val deliveries = RoomBuildNotificationDeliveryRepository(database.buildNotificationDeliveryDao())
        assertEquals(AppResult.Success(listOf(discovered)), deliveries.pending(accountId))

        // WHEN
        deliveries.markHandled(discovered)
        sut.refresh(accountId)

        // THEN
        assertEquals(AppResult.Success(emptyList<StoreAppBuildId>()), deliveries.pending(accountId))
    }

    @Test
    fun givenAPreviousBuildWhenPlayStopsServingItThenTheBuildIsRetained() = runBlocking {
        // GIVEN
        val previous = storeAppBuild(42).copy(lifecycleStatus = "serving", discoveredAtEpochMillis = 123L)
        database.storeAppDao().upsertStoreAppBuilds(listOf(previous))
        remoteStoreApps.apps = RemoteStoreApps(listOf(RemoteStoreAppPackage(PACKAGE_NAME, "Example")), emptyList())

        // WHEN
        assertTrue(sut.refresh(STORE_APP_PACKAGE_ID.accountId) is AppResult.Success)

        // THEN
        val observed = createRepository().observeStoreAppDetails(STORE_APP_PACKAGE_ID).first()
        val details = (observed as AppResult.Success).value
        val retained = details.builds.single()
        assertEquals(42L, retained.versionCode)
        assertEquals(previous.discoveredAtEpochMillis, retained.discoveredAt.toEpochMilli())
        assertTrue(retained.isUnlisted)
        assertNull(details.latestBuild)
    }

    @Test
    fun givenASavedAppWhenTheAccountReconnectsThenItsBuildsArePreserved() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(42)))

        // WHEN
        database.accountDao().reconnect(account().copy(id = "new", encryptedCredential = "updated"))

        // THEN
        val apps = (sut.observeStoreAppPackages().first() as AppResult.Success).value
        assertEquals(STORE_APP_PACKAGE_ID, apps.single().storeAppPackageId)
        assertEquals(42L, apps.single().latestVersionCode)
    }

    @Test
    fun givenTwoAccountsWhenOnePackageChangesThenBothAccountsReflectTheDevice() = runBlocking {
        // GIVEN
        val apps = database.storeAppDao()
        database.accountDao().upsert(account().copy(id = "other", email = "other@example.com"))
        apps.upsertStoreAppPackages(listOf(storeAppPackage().copy(accountId = "other")))
        val installed = DeviceInstalledAppsRepository(apps, localInstalledPackages, TEST_DISPATCHERS)
        localInstalledPackages.installedVersions = mapOf(PACKAGE_NAME to 44L)
        localInstalledPackages.versionName = "1.4.0"

        // WHEN
        val refreshed = installed.refreshPackage(PACKAGE_NAME)

        // THEN
        assertEquals(AppResult.Success(InstalledVersion(44L, "1.4.0")), refreshed)
        assertEquals(44L, apps.storeAppPackage(ACCOUNT_ID, PACKAGE_NAME)?.installedVersionCode)
        assertEquals(44L, apps.storeAppPackage("other", PACKAGE_NAME)?.installedVersionCode)
    }
}

internal open class StoreAppRepositoryFixture {
    protected lateinit var database: ShipWingDatabase
    protected lateinit var remoteStoreApps: FakeStoreAppRemoteDataSource
    protected lateinit var localInstalledPackages: FakeInstalledPackageProvider
    protected lateinit var sut: StoreAppRepository

    @Before
    fun prepare() = runBlocking {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, ShipWingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        remoteStoreApps = FakeStoreAppRemoteDataSource()
        localInstalledPackages = FakeInstalledPackageProvider()
        sut = createRepository()

        database.accountDao().upsert(account())
        database.storeAppDao().upsertStoreAppPackages(listOf(storeAppPackage()))
    }

    @After
    fun closeDatabase() {
        if (database.isOpen) database.close()
    }

    protected fun createRepository(): StoreAppRepository {
        val lookup = StoreAppBuildLookup(
            localStoreApps = database.storeAppDao(),
            localAccounts = database.accountDao(),
            remoteStoreAppSource = remoteStoreApps,
            clock = CLOCK,
        )
        val refreshOperation = StoreAppRefreshOperation(
            database = database,
            remoteStoreAppSource = remoteStoreApps,
            localInstalledPackages = DeviceInstalledAppsRepository(
                database.storeAppDao(), localInstalledPackages, TEST_DISPATCHERS,
            ),
            clock = CLOCK,
        )

        return OfflineFirstStoreAppRepository(
            database = database,
            dispatchers = TEST_DISPATCHERS,
            refreshOperation = refreshOperation,
            versionLookup = lookup,
            settingsRepository = RoomSettingsRepository(database.settingsDao(), TEST_DISPATCHERS),
        )
    }
}

private const val ACCOUNT_ID = "account"
private const val PACKAGE_NAME = "com.example.app"
private const val DOWNLOAD_URL = "https://example.com/base.apk"
private const val CERTIFICATE = "certificate"
private val STORE_APP_PACKAGE_ID = StoreAppPackageId(AccountId(ACCOUNT_ID), PACKAGE_NAME)
private val CLOCK: Clock = TestClock(Instant.parse("2026-08-12T10:00:00Z"))
private val TEST_DISPATCHERS = DefaultDispatchersProvider()

private fun account() = AccountEntity(
    id = ACCOUNT_ID,
    label = "QA",
    type = "SERVICE_ACCOUNT",
    email = "qa@example.com",
    encryptedCredential = "encrypted",
    isConnected = true,
    lastRefreshedAtEpochMillis = null,
)

private fun storeAppPackage(installedVersionCode: Long? = null) = StoreAppPackageEntity(
    accountId = ACCOUNT_ID,
    packageName = PACKAGE_NAME,
    storeAppName = "Example",
    isFavorite = false,
    installedVersionCode = installedVersionCode,
    latestVersionCode = 43,
    lastUpdatedAtEpochMillis = CLOCK.millis(),
    hasNotificationBaseline = true,
)

private fun storeAppBuild(versionCode: Long) = StoreAppBuildEntity(
    accountId = ACCOUNT_ID,
    packageName = PACKAGE_NAME,
    track = "internal",
    trackType = TrackType.INTERNAL.name,
    releaseName = "Version $versionCode",
    versionCode = versionCode,
    lifecycleStatus = "completed",
    apkAvailability = ApkAvailability.AVAILABLE,
    stateExplanation = null,
    downloadSizeBytes = 12,
    apkDownloadUrlsJson = null,
    discoveredAtEpochMillis = CLOCK.millis(),
    expectedCertificateSha256 = null,
)

private fun downloadedApkSet(versionCode: Long) = DownloadedApkSetEntity(
    downloadId = "download-$versionCode",
    accountId = ACCOUNT_ID,
    packageName = PACKAGE_NAME,
    storeAppName = "Example",
    track = "internal",
    versionCode = versionCode,
    storedBytes = 12,
    storedApkFileIdsJson = "[]",
    expectedCertificateSha256 = null,
    lastUsedAtEpochMillis = CLOCK.millis(),
)

private fun downloadableApkSetSuccess(): AppResult<DownloadableApkSet> = AppResult.Success(
    DownloadableApkSet(listOf(DOWNLOAD_URL), CERTIFICATE),
)

private fun failure(code: AppErrorCode): AppResult.Failure = AppResult.Failure(
    AppError(code, "Remote APK lookup failed"),
)

private fun failureFor(reason: DownloadableApkSetUnavailableReason): AppResult.Failure = AppResult.Failure(
    AppError(
        code = reason.errorCode,
        diagnosticMessage = "Remote APK lookup failed",
        context = mapOf(DownloadableApkSetSelector.APK_SET_UNAVAILABLE_REASON_CONTEXT to reason.name),
    ),
)

internal class FakeStoreAppRemoteDataSource : StoreAppRemoteDataSource {
    var downloadableApkSetResult: AppResult<DownloadableApkSet> = AppResult.Failure(
        AppError(AppErrorCode.UNKNOWN, "Downloadable APK set result was not configured"),
    )
    var requestedTrackType: TrackType? = null
    var downloadableApkSetCalls = 0
    var apps = RemoteStoreApps(emptyList(), emptyList())

    override suspend fun fetchStoreApps(accountId: AccountId): AppResult<RemoteStoreApps> =
        AppResult.Success(apps)

    override suspend fun fetchDownloadableApkSet(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
        trackType: TrackType,
    ): AppResult<DownloadableApkSet> {
        requestedTrackType = trackType
        downloadableApkSetCalls += 1
        return downloadableApkSetResult
    }
}

internal class FakeInstalledPackageProvider : InstalledPackageProvider {
    var installedVersions = emptyMap<String, Long>()

    var versionName: String? = null

    override fun installedVersion(packageName: String) =
        installedVersions[packageName]?.let { InstalledVersion(it, versionName) }
}
