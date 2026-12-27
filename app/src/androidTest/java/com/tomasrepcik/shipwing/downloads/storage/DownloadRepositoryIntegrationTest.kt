package com.tomasrepcik.shipwing.downloads.storage

import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.testing.TestClock
import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.DownloadStart
import com.tomasrepcik.shipwing.downloads.canInstall
import com.tomasrepcik.shipwing.downloads.transfer.ActiveDownloadOperation
import com.tomasrepcik.shipwing.downloads.transfer.SaveDownloadedApkSet
import com.tomasrepcik.shipwing.downloads.transfer.DownloadedApkFiles
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.testing.InMemoryEncryptionKeyProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class DownloadQueueIntegrationTest : DownloadRepositoryFixture() {
    @Test
    fun givenThreeRunningDownloadsWhenAFourthStartsThenItWaitsForASlot() = runBlocking {
        // GIVEN
        val firstDownloadIds = (1L..3L).map { versionCode -> start(build(versionCode)) }
        val firstStartedVersions = receiveStartedVersions(3)
        val downloadIds = firstDownloadIds + start(build(4))

        // WHEN
        assertTrue(downloadHarness.started.tryReceive().isFailure)
        downloadHarness.release(firstStartedVersions.first())
        val fourthStartedVersion = withTimeout(TIMEOUT_MILLIS.milliseconds) { downloadHarness.started.receive() }

        // THEN
        assertEquals(4L, fourthStartedVersion)
        assertEquals(4, downloadIds.size)
        sut.eraseAll()
        Unit
    }

    @Test
    fun givenAQueuedDownloadWhenWifiDropsThenTheTransferWaitsForCellularApproval() = runBlocking {
        // GIVEN
        (1L..3L).forEach { start(build(it)) }
        val running = receiveStartedVersions(3)
        val fourth = sut.downloadBuild(build(4), cellularApproved = false) as AppResult.Success
        val id = (fourth.value as DownloadStart.Started).downloadId

        // WHEN
        networkPolicy.cellular = true
        downloadHarness.release(running.first())

        // THEN
        awaitDownloads { rows -> rows.any { it.id == id && it.state == ApkSetDownloadState.NEEDS_CELLULAR_APPROVAL } }
        assertTrue(downloadHarness.started.tryReceive().isFailure)
        assertEquals(AppResult.Success(Unit), sut.eraseAll())
    }

    @Test
    fun givenAQueuedDownloadWhenCancelledThenItNeverStarts() = runBlocking {
        // GIVEN
        val firstDownloadIds = (1L..3L).associateWith { versionCode -> start(build(versionCode)) }
        val firstStartedVersions = receiveStartedVersions(3)
        val downloadIds = firstDownloadIds + (4L to start(build(4)))

        // WHEN
        sut.cancel(downloadIds.getValue(4))
        firstStartedVersions.forEach(downloadHarness::release)

        // THEN
        val downloads = awaitDownloads { currentDownloads ->
            currentDownloads.none { download -> download.id == downloadIds.getValue(4) }
        }
        assertFalse(downloads.any { download -> download.id == downloadIds.getValue(4) })
        assertTrue(downloadHarness.started.tryReceive().isFailure)
        sut.eraseAll()
        Unit
    }

    @Test
    fun givenAnActiveDownloadWhenCancelledThenTransientStateAndItsFileAreRemoved() = runBlocking {
        // GIVEN
        val downloadId = start(build(1))
        withTimeout(TIMEOUT_MILLIS.milliseconds) { downloadHarness.started.receive() }
        val localApkFileKey = downloadHarness.fileKey(1)

        // WHEN
        sut.cancel(downloadId)

        // THEN
        val downloads = awaitDownloads { currentDownloads ->
            currentDownloads.none { download -> download.id == downloadId }
        }
        assertFalse(downloads.any { download -> download.id == downloadId })
        assertTrue(localApkFiles.read(localApkFileKey) { AppResult.Success(Unit) } is AppResult.Failure)
    }

    @Test
    fun givenAnActiveBuildWhenTheSameBuildStartsThenThePreviousOperationIsCancelled() = runBlocking {
        // GIVEN
        val firstDownloadId = start(build(1))
        withTimeout(TIMEOUT_MILLIS.milliseconds) { downloadHarness.started.receive() }
        val firstLocalApkFileKey = downloadHarness.fileKey(1)

        // WHEN
        val secondDownloadId = start(build(1))
        withTimeout(TIMEOUT_MILLIS.milliseconds) { downloadHarness.started.receive() }

        // THEN
        val downloads = awaitDownloads { currentDownloads ->
            currentDownloads.any { download -> download.id == secondDownloadId } &&
                currentDownloads.none { download -> download.id == firstDownloadId }
        }
        assertTrue(downloads.any { download -> download.id == secondDownloadId })
        assertTrue(localApkFiles.read(firstLocalApkFileKey) { AppResult.Success(Unit) } is AppResult.Failure)
        sut.eraseAll()
        Unit
    }

    @Test
    fun givenCellularWithoutApprovalWhenADownloadStartsThenConfirmationIsRequired() = runBlocking {
        // GIVEN
        networkPolicy.cellular = true

        // WHEN
        val downloadResult = sut.downloadBuild(build(1), cellularApproved = false)

        // THEN
        assertEquals(AppResult.Success(DownloadStart.NeedsCellularApproval(build(1).downloadSizeBytes)), downloadResult)
        assertTrue(downloadHarness.started.tryReceive().isFailure)
    }

    @Test
    fun givenUnexpectedDownloadFailureWhenAnotherBuildStartsThenTheQueueStillWorks() = runBlocking {
        // GIVEN
        downloadHarness.failingVersion = 1L
        val failedId = start(build(1))

        // WHEN
        awaitDownloads { downloads -> downloads.any { it.id == failedId && it.state == ApkSetDownloadState.FAILED } }
        val nextId = start(build(2))
        receiveStartedVersions(1)
        downloadHarness.release(2)
        val downloads = awaitDownloads { current ->
            current.any { it.id == nextId && it.state == ApkSetDownloadState.DOWNLOADED }
        }

        // THEN
        assertEquals(ApkSetDownloadState.FAILED, downloads.single { it.id == failedId }.state)
        assertEquals(ApkSetDownloadState.DOWNLOADED, downloads.single { it.id == nextId }.state)
    }
}

@RunWith(AndroidJUnit4::class)
internal class DownloadRepositoryIntegrationTest : DownloadRepositoryFixture() {
    @Test
    fun givenRoomHasNotCommittedWhenAFileFinishesThenTransientStateRemainsUntilTheCommit() = runBlocking {
        // GIVEN
        val persistenceEntered = CompletableDeferred<Unit>()
        val allowPersistence = CompletableDeferred<Unit>()
        sut = createRepository { downloadedApkSetToWrite ->
            persistenceEntered.complete(Unit)
            allowPersistence.await()
            database.downloadedApkSetDao().upsert(downloadedApkSetToWrite)
        }
        val downloadId = start(build(1))
        withTimeout(TIMEOUT_MILLIS.milliseconds) { downloadHarness.started.receive() }

        // WHEN
        downloadHarness.release(1)
        withTimeout(TIMEOUT_MILLIS.milliseconds) { persistenceEntered.await() }
        val beforeCommit = awaitDownloads { downloads ->
            downloads.any { download -> download.id == downloadId }
        }
        allowPersistence.complete(Unit)
        val afterCommit = awaitDownloads { downloads ->
            downloads.singleOrNull { download -> download.id == downloadId }?.state == ApkSetDownloadState.DOWNLOADED
        }

        // THEN
        assertEquals(ApkSetDownloadState.DOWNLOADING, beforeCommit.single { it.id == downloadId }.state)
        assertEquals(ApkSetDownloadState.DOWNLOADED, afterCommit.single { it.id == downloadId }.state)
    }

    @Test
    fun givenPersistenceFailsWhenAFileFinishesThenTheFileIsRemovedAndFailureStaysVisible() = runBlocking {
        // GIVEN
        sut = createRepository { throw IllegalStateException("write failed") }
        val downloadId = start(build(1))
        withTimeout(TIMEOUT_MILLIS.milliseconds) { downloadHarness.started.receive() }
        val localApkFileKey = downloadHarness.fileKey(1)

        // WHEN
        downloadHarness.release(1)
        val downloads = awaitDownloads { currentDownloads ->
            currentDownloads.singleOrNull { download -> download.id == downloadId }?.state ==
                ApkSetDownloadState.FAILED
        }

        // THEN
        assertEquals(ApkSetDownloadState.FAILED, downloads.single { it.id == downloadId }.state)
        assertTrue(localApkFiles.read(localApkFileKey) { AppResult.Success(Unit) } is AppResult.Failure)
    }

    @Test
    fun givenDownloadsForTwoAccountsWhenOneAccountIsCancelledThenOnlyItsDownloadsStop() = runBlocking {
        // GIVEN
        val firstAccountId = AccountId("first")
        val secondAccountId = AccountId("second")
        val firstDownloadId = start(build(1, firstAccountId))
        val secondDownloadId = start(build(2, secondAccountId))
        receiveStartedVersions(2)

        // WHEN
        sut.cancelDownloadsForAccount(firstAccountId)

        // THEN
        val downloads = awaitDownloads { currentDownloads ->
            currentDownloads.none { download -> download.id == firstDownloadId } &&
                currentDownloads.any { download -> download.id == secondDownloadId }
        }
        assertFalse(downloads.any { download -> download.id == firstDownloadId })
        assertTrue(downloads.any { download -> download.id == secondDownloadId })
        sut.eraseAll()
        Unit
    }

    @Test
    fun givenActiveDownloadsWhenEraseAllRunsThenEveryOperationAndFileIsRemoved() = runBlocking {
        // GIVEN
        start(build(1))
        start(build(2))
        receiveStartedVersions(2)

        // WHEN
        val eraseResult = sut.eraseAll()

        // THEN
        assertTrue(eraseResult is AppResult.Success)
        assertTrue(awaitDownloads(List<ApkSetDownload>::isEmpty).isEmpty())
        val remainingApkFiles = testDirectory.resolve("encrypted-apks").listFiles().orEmpty()
        assertTrue(remainingApkFiles.isEmpty())
    }

    @Test
    fun givenRejectedApksWhenDownloadsAreReloadedThenTheFilesAreRemovableButNeverReused() = runBlocking {
        // GIVEN
        val selected = build(42)
        val id = start(selected)
        receiveStartedVersions(1)
        downloadHarness.release(42)
        awaitDownloads { rows -> rows.any { it.state == ApkSetDownloadState.DOWNLOADED } }

        // WHEN
        val failure = AppError(AppErrorCode.VALIDATION, "Invalid APK")
        assertEquals(AppResult.Success(Unit), sut.markNotInstallable(id, failure))
        val restored = createRepository()
        val saved = (restored.observeDownloads().first() as AppResult.Success).value.single()

        // THEN
        assertFalse(saved.canInstall(selected))
        assertEquals(AppResult.Success(null), restored.downloadedApkSet(id))
        assertEquals(AppResult.Success(Unit), restored.delete(saved.id))
        assertTrue(database.downloadedApkSetDao().forAccount("account").isEmpty())
    }
}

internal open class DownloadRepositoryFixture {
    protected lateinit var database: ShipWingDatabase
    protected lateinit var testDirectory: File
    protected lateinit var localApkFiles: StoredApkFileStore
    protected lateinit var downloadHarness: DownloadHarness
    private lateinit var applicationScope: CoroutineScope
    protected lateinit var networkPolicy: FakeNetworkPolicy
    protected lateinit var sut: DownloadRepository

    @Before
    fun prepare() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        testDirectory = File(context.cacheDir, "download-test-${UUID.randomUUID()}").apply { mkdirs() }
        val testContext = object : ContextWrapper(context) {
            override fun getFilesDir(): File = testDirectory
        }
        database = Room.inMemoryDatabaseBuilder(context, ShipWingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localApkFiles = StoredApkFileStore(testContext, DataEncryption(InMemoryEncryptionKeyProvider()))
        downloadHarness = DownloadHarness(localApkFiles)
        applicationScope = CoroutineScope(SupervisorJob() + TEST_DISPATCHERS.default)
        networkPolicy = FakeNetworkPolicy()
        sut = createRepository()
    }

    @After
    fun cleanUp() {
        applicationScope.cancel()
        database.close()
        testDirectory.deleteRecursively()
    }

    protected fun createRepository(
        persistDownloadedApkSet: suspend (DownloadedApkSetEntity) -> Unit =
            database.downloadedApkSetDao()::upsert,
    ): DownloadRepository {
        val cleanup = DownloadedApkSetCleanup(database.downloadedApkSetDao(), localApkFiles, CLOCK)
        val activeDownloads = ActiveDownloadOperation(
            downloadApkSet = downloadHarness::download,
            saveDownload = SaveDownloadedApkSet(cleanup, DownloadedApkSetEntityFactory(CLOCK), persistDownloadedApkSet),
            networkPolicy = networkPolicy,
            applicationScope = applicationScope,
            dispatchers = TEST_DISPATCHERS,
        )

        return RoomDownloadRepository(
            localDatabase = database,
            activeDownloadOperation = activeDownloads,
            downloadedApkSetCleanup = cleanup,
            dispatchers = TEST_DISPATCHERS,
            clock = CLOCK,
        )
    }

    protected suspend fun start(storeAppBuild: StoreAppBuild): String =
        ((sut.downloadBuild(storeAppBuild, cellularApproved = true) as AppResult.Success).value
            as DownloadStart.Started).downloadId

    protected suspend fun receiveStartedVersions(count: Int): Set<Long> = withTimeout(TIMEOUT_MILLIS.milliseconds) {
        buildSet { repeat(count) { add(downloadHarness.started.receive()) } }
    }

    protected suspend fun awaitDownloads(
        condition: (List<ApkSetDownload>) -> Boolean,
    ): List<ApkSetDownload> = withTimeout(TIMEOUT_MILLIS.milliseconds) {
        val result = sut.observeDownloads().first { downloadResult ->
            downloadResult is AppResult.Success && condition(downloadResult.value)
        }
        (result as AppResult.Success).value
    }

    protected fun build(versionCode: Long, accountId: AccountId = AccountId("account")) = StoreAppBuild(
        storeAppPackageId = StoreAppPackageId(accountId, "com.example.$versionCode"),
        accountLabel = accountId.value,
        storeAppName = "Example $versionCode",
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "Version $versionCode",
        versionCode = versionCode,
        lifecycleStatus = "completed",
        buildState = BuildState.AVAILABLE,
        compatibilityExplanation = null,
        downloadSizeBytes = 3,
        apkDownloadUrls = listOf("https://example.com/$versionCode.apk"),
        discoveredAt = CLOCK.instant(),
    )
}

private const val TIMEOUT_MILLIS = 5_000L
private val CLOCK: Clock = TestClock(Instant.parse("2026-08-12T10:00:00Z"))
private val TEST_DISPATCHERS = DefaultDispatchersProvider()

internal class DownloadHarness(
    private val localApkFiles: StoredApkFileStore,
) {
    var failingVersion: Long? = null
    val started = Channel<Long>(Channel.UNLIMITED)
    private val releases = ConcurrentHashMap<Long, CompletableDeferred<Unit>>()
    private val fileKeys = ConcurrentHashMap<Long, StoredApkFileKey>()

    suspend fun download(
        storeAppBuild: StoreAppBuild,
        onDownloadedBytesChanged: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        val versionCode = storeAppBuild.versionCode
        if (versionCode == failingVersion) throw KotlinNullPointerException()
        val localApkFileKey = StoredApkFileKey(
            StoredApkFileId.create(),
            StoredApkFileMetadata(
                accountId = storeAppBuild.storeAppPackageId.accountId.value,
                packageName = storeAppBuild.storeAppPackageId.packageName,
                versionCode = versionCode,
                expectedDigest = "",
            ),
        )
        val localWriteResult = localApkFiles.write(
            localApkFileKey,
            ByteArrayInputStream(byteArrayOf(1, 2, 3)),
        ) { downloadedBytes -> onDownloadedBytesChanged(downloadedBytes) }
        if (localWriteResult is AppResult.Failure) return localWriteResult

        fileKeys[versionCode] = localApkFileKey
        val release = CompletableDeferred<Unit>()
        releases[versionCode] = release
        started.send(versionCode)

        var completed = false
        return try {
            awaitDownloadRelease(release, localApkFileKey).also { completed = true }
        } finally {
            if (!completed) localApkFiles.delete(localApkFileKey)
        }
    }

    private suspend fun awaitDownloadRelease(
        release: CompletableDeferred<Unit>,
        localApkFileKey: StoredApkFileKey,
    ): AppResult<DownloadedApkFiles> {
        release.await()
        return AppResult.Success(DownloadedApkFiles(listOf(localApkFileKey), plaintextBytes = 3))
    }

    fun release(versionCode: Long) {
        releases.getValue(versionCode).complete(Unit)
    }

    fun fileKey(versionCode: Long): StoredApkFileKey = fileKeys.getValue(versionCode)
}

internal class FakeNetworkPolicy : NetworkPolicy {
    var cellular = false
    override fun isCellular(): Boolean = cellular
}
