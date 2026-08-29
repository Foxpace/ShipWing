package com.tomasrepcik.shipwing.feature.downloads

import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.ApkSetDownload
import com.tomasrepcik.shipwing.core.model.ApkSetDownloadState
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileId
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileMetadata
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntityFactory
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ActiveDownloadOperation
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadedApkFiles
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadedApkSetCleanup
import com.tomasrepcik.shipwing.feature.downloads.data.repository.RoomDownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.test.TestEncryptionKeyProvider
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
@Suppress("InjectDispatcher", "TooManyFunctions")
class DownloadRepositoryIntegrationTest {
    private lateinit var database: ShipWingDatabase
    private lateinit var testDirectory: File
    private lateinit var localApkFiles: StoredApkFileStore
    private lateinit var downloadHarness: DownloadHarness
    private lateinit var applicationScope: CoroutineScope
    private lateinit var networkPolicy: FakeNetworkPolicy
    private lateinit var sut: DownloadRepository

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
        localApkFiles = StoredApkFileStore(testContext, DataEncryption(TestEncryptionKeyProvider()))
        downloadHarness = DownloadHarness(localApkFiles)
        applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        networkPolicy = FakeNetworkPolicy()
        sut = createRepository()
    }

    @After
    fun cleanUp() {
        applicationScope.cancel()
        database.close()
        testDirectory.deleteRecursively()
    }

    @Test
    fun givenThreeRunningDownloadsWhenAFourthStartsThenItWaitsForASlot() = runBlocking {
        // GIVEN
        val downloadIds = (1L..4L).map { versionCode -> start(build(versionCode)) }
        val firstStartedVersions = receiveStartedVersions(3)

        // WHEN
        assertTrue(downloadHarness.started.tryReceive().isFailure)
        downloadHarness.release(firstStartedVersions.first())
        val fourthStartedVersion = withTimeout(TIMEOUT_MILLIS) { downloadHarness.started.receive() }

        // THEN
        assertEquals(4L, fourthStartedVersion)
        assertEquals(4, downloadIds.size)
        sut.eraseAll()
        Unit
    }

    @Test
    fun givenAQueuedDownloadWhenCancelledThenItNeverStarts() = runBlocking {
        // GIVEN
        val downloadIds = (1L..4L).associateWith { versionCode -> start(build(versionCode)) }
        val firstStartedVersions = receiveStartedVersions(3)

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
        withTimeout(TIMEOUT_MILLIS) { downloadHarness.started.receive() }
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
        withTimeout(TIMEOUT_MILLIS) { downloadHarness.started.receive() }
        val firstLocalApkFileKey = downloadHarness.fileKey(1)

        // WHEN
        val secondDownloadId = start(build(1))
        withTimeout(TIMEOUT_MILLIS) { downloadHarness.started.receive() }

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
        val failure = downloadResult as AppResult.Failure
        assertEquals(AppErrorCode.CONFLICT, failure.error.code)
        assertEquals("true", failure.error.context["cellularApprovalRequired"])
        assertTrue(downloadHarness.started.tryReceive().isFailure)
    }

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
        withTimeout(TIMEOUT_MILLIS) { downloadHarness.started.receive() }

        // WHEN
        downloadHarness.release(1)
        withTimeout(TIMEOUT_MILLIS) { persistenceEntered.await() }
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
        withTimeout(TIMEOUT_MILLIS) { downloadHarness.started.receive() }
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

    private fun createRepository(
        persistDownloadedApkSet: suspend (DownloadedApkSetEntity) -> Unit =
            database.downloadedApkSetDao()::upsert,
    ): DownloadRepository {
        val cleanup = DownloadedApkSetCleanup(database.downloadedApkSetDao(), localApkFiles, CLOCK)
        val activeDownloads = ActiveDownloadOperation(
            downloadApkSet = downloadHarness::download,
            downloadedApkSetCleanup = cleanup,
            downloadedApkSetEntityFactory = DownloadedApkSetEntityFactory(CLOCK),
            persistDownloadedApkSet = persistDownloadedApkSet,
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

    private suspend fun start(storeAppBuild: StoreAppBuild): String =
        (sut.downloadBuild(storeAppBuild, cellularApproved = true) as AppResult.Success).value

    private suspend fun receiveStartedVersions(count: Int): Set<Long> = withTimeout(TIMEOUT_MILLIS) {
        buildSet { repeat(count) { add(downloadHarness.started.receive()) } }
    }

    private suspend fun awaitDownloads(
        condition: (List<ApkSetDownload>) -> Boolean,
    ): List<ApkSetDownload> = withTimeout(TIMEOUT_MILLIS) {
        val result = sut.observeDownloads().first { downloadResult ->
            downloadResult is AppResult.Success && condition(downloadResult.value)
        }
        (result as AppResult.Success).value
    }

    private fun build(versionCode: Long, accountId: AccountId = AccountId("account")) = StoreAppBuild(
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
        releaseNotes = "",
        downloadSizeBytes = 3,
        apkDownloadUrls = listOf("https://example.com/$versionCode.apk"),
        discoveredAt = CLOCK.instant(),
    )

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
        val CLOCK: Clock = Clock.fixed(Instant.parse("2026-08-12T10:00:00Z"), ZoneOffset.UTC)
        val TEST_DISPATCHERS = object : DispatchersProvider {
            override val io = Dispatchers.Default
            override val default = Dispatchers.Default
        }
    }
}

private class DownloadHarness(
    private val localApkFiles: StoredApkFileStore,
) {
    val started = Channel<Long>(Channel.UNLIMITED)
    private val releases = ConcurrentHashMap<Long, CompletableDeferred<Unit>>()
    private val fileKeys = ConcurrentHashMap<Long, StoredApkFileKey>()

    suspend fun download(
        storeAppBuild: StoreAppBuild,
        onDownloadedBytesChanged: (Long) -> Unit,
    ): AppResult<DownloadedApkFiles> {
        val versionCode = storeAppBuild.versionCode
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
            release.await()
            completed = true
            AppResult.Success(DownloadedApkFiles(listOf(localApkFileKey), plaintextBytes = 3))
        } finally {
            if (!completed) localApkFiles.delete(localApkFileKey)
        }
    }

    fun release(versionCode: Long) {
        releases.getValue(versionCode).complete(Unit)
    }

    fun fileKey(versionCode: Long): StoredApkFileKey = fileKeys.getValue(versionCode)
}

private class FakeNetworkPolicy : NetworkPolicy {
    var cellular = false
    override fun isCellular(): Boolean = cellular
}
