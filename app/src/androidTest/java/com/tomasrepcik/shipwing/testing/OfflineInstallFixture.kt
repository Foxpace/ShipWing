package com.tomasrepcik.shipwing.testing

import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.transfer.ApkDownloadService
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.ReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSet
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppBuild
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppPackage
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreApps
import com.tomasrepcik.shipwing.storeapps.googleplay.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertTrue
import org.koin.core.context.GlobalContext
import org.koin.dsl.module
import retrofit2.Response

internal val offlinePlayModule = module {
    single<ReportedBuildsRepository> {
        object : ReportedBuildsRepository {
            override suspend fun versionCodes(id: StoreAppPackageId) = AppResult.Success(emptySet<Long>())
            override suspend fun hasGeneratedApks(id: StoreAppPackageId, versionCode: Long) = AppResult.Success(false)
        }
    }
    single { FixturePlayStore() }
    single<StoreAppRemoteDataSource> { get<FixturePlayStore>() }
    single<AccessTokenProvider> { get<FixturePlayStore>() }
    single<ApkDownloadService> { get<FixturePlayStore>() }
    single<NetworkPolicy> { object : NetworkPolicy { override fun isCellular() = false } }
}

internal class OfflineInstallFixture : AutoCloseable {
    private val device = FixtureDevice()
    private val database = GlobalContext.get().get<ShipWingDatabase>()
    private val accountId = AccountId("install-test")
    private val play = GlobalContext.get().get<FixturePlayStore>()

    fun prepare(build: FixtureBuild = FixtureBuild.FIRST, allowInstalls: Boolean = true) {
        device.prepare(allowInstalls)
        play.reset()
        runBlocking {
            database.accountDao().upsert(
                AndroidTestFixtures.connectedAccount(accountId, FIXTURE_ACCOUNT),
            )
        }
        publish(build)
    }

    fun publish(build: FixtureBuild) {
        play.latest = build
        val storeApps = GlobalContext.get().get<StoreAppRepository>()
        runBlocking { assertTrue(storeApps.refresh(accountId) is AppResult.Success) }
    }

    fun goOffline() { play.online = false }
    fun reconnect() { play.online = true }
    fun downloadCount() = play.downloads

    override fun close() {
        device.close()
        runBlocking {
            GlobalContext.get().get<ManageStoreAppUseCase>().stopManaging(accountId)
            val downloads = GlobalContext.get().get<DownloadRepository>()
            val observed = downloads.observeDownloads().first()
            if (observed is AppResult.Success) {
                observed.value.filter { it.storeAppPackageId.accountId == accountId }
                    .forEach { downloads.delete(it.id) }
            }
            database.accountDao().delete(accountId.value)
        }
    }

}

private class FixturePlayStore : StoreAppRemoteDataSource, AccessTokenProvider, ApkDownloadService {
    var latest = FixtureBuild.FIRST
    var online = true
    var downloads = 0
        private set

    fun reset() {
        online = true
        downloads = 0
    }

    override suspend fun fetchStoreApps(accountId: AccountId) = AppResult.Success(
        RemoteStoreApps(
            listOf(RemoteStoreAppPackage(FIXTURE_PACKAGE, FIXTURE_NAME)),
            FixtureBuild.entries.filter { it.code <= latest.code }.map { build ->
                RemoteStoreAppBuild(
                    FIXTURE_PACKAGE, "internal", TrackType.INTERNAL, "${build.code}.0", build.code, "serving",
                )
            },
        ),
    )

    override suspend fun fetchDownloadableApkSet(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
        trackType: TrackType,
    ): AppResult<DownloadableApkSet> {
        if (!online) return AppResult.Failure(AppError(AppErrorCode.NETWORK, "Offline fixture"))
        val build = FixtureBuild.entries.single { it.code == versionCode }
        return AppResult.Success(DownloadableApkSet(listOf(build.asset), null))
    }

    override suspend fun loadAccessToken(accountId: AccountId) = AppResult.Success("fixture")

    override suspend fun clearAccessToken(accountId: AccountId, accessToken: String) = AppResult.Success(Unit)

    override suspend fun download(url: String, authorization: String, responseFormat: String): Response<ResponseBody> =
        InstrumentationRegistry.getInstrumentation().context.assets
            .open(url).use { input ->
                downloads++
                Response.success(input.readBytes().toResponseBody())
            }
}
