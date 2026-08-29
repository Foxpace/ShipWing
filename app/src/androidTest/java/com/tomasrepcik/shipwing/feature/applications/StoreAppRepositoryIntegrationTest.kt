package com.tomasrepcik.shipwing.feature.applications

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
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppPackageEntity
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSet
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSetSelector
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSetUnavailableReason
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreApps
import com.tomasrepcik.shipwing.feature.applications.data.remote.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.repository.InstalledPackageProvider
import com.tomasrepcik.shipwing.feature.applications.data.repository.OfflineFirstStoreAppRepository
import com.tomasrepcik.shipwing.feature.applications.data.repository.StoreAppBuildLookup
import com.tomasrepcik.shipwing.feature.applications.data.repository.StoreAppRefreshOperation
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntity
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@Suppress("InjectDispatcher", "TooManyFunctions")
class StoreAppRepositoryIntegrationTest {
    private lateinit var database: ShipWingDatabase
    private lateinit var remoteStoreApps: FakeStoreAppRemoteDataSource
    private lateinit var localInstalledPackages: FakeInstalledPackageProvider
    private lateinit var sut: StoreAppRepository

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
        assertEquals("manual", database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, 42)?.track)
    }

    @Test
    fun givenRemoteNotFoundWhenAMissingBuildIsLookedUpThenSuccessContainsNull() = runBlocking {
        // GIVEN
        remoteStoreApps.downloadableApkSetResult = failure(AppErrorCode.NOT_FOUND)

        // WHEN
        val lookupResult = sut.lookupStoreAppBuild(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertNull((lookupResult as AppResult.Success).value)
        assertNull(database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, 42))
    }

    @Test
    fun givenAnExistingBuildWhenApksResolveThenUrlsAndCertificateArePersisted() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(STORE_APP_PACKAGE_ID, 42)

        // THEN
        val resolvedBuild = (resolutionResult as AppResult.Success).value
        assertEquals(listOf(DOWNLOAD_URL), resolvedBuild.apkDownloadUrls)
        assertEquals(CERTIFICATE, resolvedBuild.expectedCertificateSha256)
        val localBuild = database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, 42)
        assertTrue(localBuild?.apkDownloadUrlsJson?.contains(DOWNLOAD_URL) == true)
        assertEquals(CERTIFICATE, localBuild?.expectedCertificateSha256)
    }

    @Test
    fun givenKnownUnavailableReasonsWhenApkResolutionFailsThenTheirBuildStatesArePersisted() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(
            listOf(storeAppBuild(versionCode = 42), storeAppBuild(versionCode = 43)),
        )
        val cases = listOf(
            42L to (DownloadableApkSetUnavailableReason.NO_APKS to BuildState.UNAVAILABLE),
            43L to (DownloadableApkSetUnavailableReason.ASSET_DELIVERY to BuildState.INCOMPATIBLE),
        )

        // WHEN
        cases.forEach { (versionCode, reasonAndState) ->
            remoteStoreApps.downloadableApkSetResult = failureFor(reasonAndState.first)
            sut.resolveDownloadableApkSet(STORE_APP_PACKAGE_ID, versionCode)
        }

        // THEN
        cases.forEach { (versionCode, reasonAndState) ->
            val localBuild = database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, versionCode)
            assertEquals(reasonAndState.second.name, localBuild?.buildState)
            assertEquals(reasonAndState.first.explanation, localBuild?.stateExplanation)
        }
    }

    @Test
    fun givenATransientRemoteFailureWhenApksResolveThenFailedIsPersistedAndTheFailureIsReturned() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))
        val remoteFailure = failure(AppErrorCode.NETWORK)
        remoteStoreApps.downloadableApkSetResult = remoteFailure

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertEquals(remoteFailure, resolutionResult)
        assertEquals(
            BuildState.FAILED.name,
            database.storeAppDao().storeAppBuild(ACCOUNT_ID, PACKAGE_NAME, 42)?.buildState,
        )
    }

    @Test
    fun givenFailureStateCannotBePersistedWhenApkResolutionFailsThenStorageFailureTakesPrecedence() = runBlocking {
        // GIVEN
        database.storeAppDao().upsertStoreAppBuilds(listOf(storeAppBuild(versionCode = 42)))
        remoteStoreApps.downloadableApkSetResult = failure(AppErrorCode.NETWORK)
        database.close()

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertEquals(AppErrorCode.STORAGE, (resolutionResult as AppResult.Failure).error.code)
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
    fun givenAResolvedBuildDisappearsWhenApksArePersistedThenStorageFailureIsReturned() = runBlocking {
        // GIVEN
        remoteStoreApps.downloadableApkSetResult = downloadableApkSetSuccess()

        // WHEN
        val resolutionResult = sut.resolveDownloadableApkSet(STORE_APP_PACKAGE_ID, 42)

        // THEN
        assertEquals(AppErrorCode.STORAGE, (resolutionResult as AppResult.Failure).error.code)
    }

    private fun createRepository(): StoreAppRepository {
        val lookup = StoreAppBuildLookup(
            localStoreApps = database.storeAppDao(),
            localAccounts = database.accountDao(),
            localDownloadedApkSets = database.downloadedApkSetDao(),
            remoteStoreAppSource = remoteStoreApps,
            localInstalledPackages = localInstalledPackages,
            clock = CLOCK,
        )
        val refreshOperation = StoreAppRefreshOperation(
            localStoreApps = database.storeAppDao(),
            localAccounts = database.accountDao(),
            remoteStoreAppSource = remoteStoreApps,
            localInstalledPackages = localInstalledPackages,
            clock = CLOCK,
        )

        return OfflineFirstStoreAppRepository(
            localStoreApps = database.storeAppDao(),
            localAccounts = database.accountDao(),
            localDownloadedApkSets = database.downloadedApkSetDao(),
            dispatchers = TEST_DISPATCHERS,
            refreshOperation = refreshOperation,
            versionLookup = lookup,
        )
    }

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
        buildState = BuildState.AVAILABLE.name,
        stateExplanation = null,
        releaseNotes = "",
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

    private companion object {
        const val ACCOUNT_ID = "account"
        const val PACKAGE_NAME = "com.example.app"
        const val DOWNLOAD_URL = "https://example.com/base.apk"
        const val CERTIFICATE = "certificate"
        val STORE_APP_PACKAGE_ID = StoreAppPackageId(AccountId(ACCOUNT_ID), PACKAGE_NAME)
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-08-12T10:00:00Z"), ZoneOffset.UTC)
        val TEST_DISPATCHERS = object : DispatchersProvider {
            override val io = Dispatchers.Unconfined
            override val default = Dispatchers.Unconfined
        }
    }
}

private class FakeStoreAppRemoteDataSource : StoreAppRemoteDataSource {
    var downloadableApkSetResult: AppResult<DownloadableApkSet> = AppResult.Failure(
        AppError(AppErrorCode.UNKNOWN, "Downloadable APK set result was not configured"),
    )
    var downloadableApkSetCalls = 0

    override suspend fun fetchStoreApps(accountId: AccountId): AppResult<RemoteStoreApps> =
        AppResult.Success(RemoteStoreApps(emptyList(), emptyList()))

    override suspend fun fetchDownloadableApkSet(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
    ): AppResult<DownloadableApkSet> {
        downloadableApkSetCalls += 1
        return downloadableApkSetResult
    }
}

private class FakeInstalledPackageProvider : InstalledPackageProvider {
    var installedVersions = emptyMap<String, Long>()

    override fun versionCode(packageName: String): Long? = installedVersions[packageName]
}
