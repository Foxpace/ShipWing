package com.tomasrepcik.shipwing.app.di

import android.content.Context
import android.content.res.Resources
import android.os.Build
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.Identity
import com.tomasrepcik.shipwing.core.common.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.database.ShipWingDatabaseFactory
import com.tomasrepcik.shipwing.core.network.AndroidNetworkPolicy
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.core.security.AndroidEncryptionKeyProvider
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.core.security.EncryptionKeyProvider
import com.tomasrepcik.shipwing.core.work.LocalCleanupWorker
import com.tomasrepcik.shipwing.core.work.MetadataRefreshWorker
import com.tomasrepcik.shipwing.app.MainViewModel
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleAccessTokenProvider
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleTokenService
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoService
import com.tomasrepcik.shipwing.feature.accounts.data.repository.RoomAccountRepository
import com.tomasrepcik.shipwing.feature.accounts.data.repository.LocalAccountDataRemover
import com.tomasrepcik.shipwing.feature.accounts.data.repository.GoogleAccountAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountDataRemover
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.RemoveAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsViewModel
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingViewModel
import com.tomasrepcik.shipwing.feature.applications.data.remote.AndroidPublisherService
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppDao
import com.tomasrepcik.shipwing.feature.applications.data.remote.AuthorizedGooglePlayClient
import com.tomasrepcik.shipwing.feature.applications.data.remote.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.DeviceProfile
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSetSelector
import com.tomasrepcik.shipwing.feature.applications.data.remote.GooglePlayStoreAppRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.PlayReportingService
import com.tomasrepcik.shipwing.feature.applications.data.repository.OfflineFirstStoreAppRepository
import com.tomasrepcik.shipwing.feature.applications.data.repository.AndroidInstalledPackageProvider
import com.tomasrepcik.shipwing.feature.applications.data.repository.StoreAppRefreshOperation
import com.tomasrepcik.shipwing.feature.applications.data.repository.StoreAppBuildLookup
import com.tomasrepcik.shipwing.feature.applications.data.repository.InstalledPackageProvider
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.RefreshStoreAppsUseCase
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsViewModel
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsViewModel
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsViewModel
import com.tomasrepcik.shipwing.feature.downloads.data.remote.ApkDownloadService
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntityFactory
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ApkSetDownloader
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ActiveDownloadOperation
import com.tomasrepcik.shipwing.feature.downloads.data.repository.RoomDownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadedApkSetCleanup
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadedApkSetVerifier
import com.tomasrepcik.shipwing.feature.downloads.data.repository.AndroidPackageInstaller
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstaller
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstallation
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildVerifier
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.InstallDownloadedBuildUseCase
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsViewModel
import com.tomasrepcik.shipwing.feature.history.data.repository.RoomHistoryRepository
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptDao
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryViewModel
import com.tomasrepcik.shipwing.feature.notifications.data.repository.AndroidStoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.data.repository.RoomPublishedBuildNotificationRepository
import com.tomasrepcik.shipwing.feature.notifications.data.repository.RoomStoreAppBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.PublishedBuildNotificationRepository
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.StoreAppBuildNotificationPolicy
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.NotifyAboutStoreAppBuildsUseCase
import com.tomasrepcik.shipwing.feature.settings.data.repository.LocalSecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.data.local.ShipWingSettingsDao
import com.tomasrepcik.shipwing.feature.settings.data.repository.RoomSettingsRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsViewModel
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacySession
import java.util.concurrent.TimeUnit
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.worker
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private val coreModule = module {
    single { Clock.systemUTC() }
    single<DispatchersProvider> { DefaultDispatchersProvider() }
    single<EncryptionKeyProvider> { AndroidEncryptionKeyProvider() }
    single { DataEncryption(get()) }
    single { DatabasePassphraseStore(androidContext(), get(), get()) }
    single {
        DatabaseInitialization(
            ShipWingDatabaseFactory(androidContext(), get()).create(),
        )
    }
    single<ShipWingDatabase> {
        get<DatabaseInitialization>().databaseOrNull()
            ?: error("Encrypted database initialization failed closed")
    }
    single<AccountDao> { get<ShipWingDatabase>().accountDao() }
    single<StoreAppDao> { get<ShipWingDatabase>().storeAppDao() }
    single<DownloadedApkSetDao> { get<ShipWingDatabase>().downloadedApkSetDao() }
    single<InstallationAttemptDao> { get<ShipWingDatabase>().installationAttemptDao() }
    single<ShipWingSettingsDao> { get<ShipWingDatabase>().settingsDao() }
    single(named(APPLICATION_SCOPE)) {
        val dispatchers = get<DispatchersProvider>()
        CoroutineScope(SupervisorJob() + dispatchers.default)
    }
    single { StoredApkFileStore(androidContext(), get()) }
    single<NetworkPolicy> { AndroidNetworkPolicy(androidContext()) }
}

private val networkModule = module {
    single<AuthorizationClient> { Identity.getAuthorizationClient(androidContext()) }
    single {
        OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .connectTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
    single(named(TOKEN_RETROFIT)) { createRetrofit(TOKEN_BASE_URL, get()) }
    single(named(USER_INFO_RETROFIT)) { createRetrofit(USER_INFO_BASE_URL, get()) }
    single(named(REPORTING_RETROFIT)) { createRetrofit(REPORTING_BASE_URL, get()) }
    single(named(PUBLISHER_RETROFIT)) { createRetrofit(PUBLISHER_BASE_URL, get()) }
    single {
        get<Retrofit>(named(TOKEN_RETROFIT)).create(GoogleTokenService::class.java)
    }
    single {
        get<Retrofit>(named(USER_INFO_RETROFIT)).create(GoogleUserInfoService::class.java)
    }
    single {
        get<Retrofit>(named(REPORTING_RETROFIT)).create(PlayReportingService::class.java)
    }
    single {
        get<Retrofit>(named(PUBLISHER_RETROFIT)).create(AndroidPublisherService::class.java)
    }
    single {
        get<Retrofit>(named(PUBLISHER_RETROFIT)).create(ApkDownloadService::class.java)
    }
}

private val repositoryModule = module {
    single<AccountRepository> { RoomAccountRepository(get<ShipWingDatabase>().accountDao(), get(), get(), get()) }
    single<AccountDataRemover> { LocalAccountDataRemover(get(), get(), get()) }
    single<GoogleAuthorizationRepository> { GoogleAccountAuthorizationRepository(get(), get()) }
    single<AccessTokenProvider> { GoogleAccessTokenProvider(get(), get(), get(), get()) }
    single { AuthorizedGooglePlayClient(get()) }
    single {
        DeviceProfile(
            sdkVersion = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            densityDpi = Resources.getSystem().displayMetrics.densityDpi,
        )
    }
    single { DownloadableApkSetSelector(get()) }
    single<StoreAppRemoteDataSource> { GooglePlayStoreAppRemoteDataSource(get(), get(), get(), get()) }
    single<InstalledPackageProvider> { AndroidInstalledPackageProvider(androidContext()) }
    single {
        val localDatabase = get<ShipWingDatabase>()
        StoreAppRefreshOperation(
            localStoreApps = localDatabase.storeAppDao(),
            localAccounts = localDatabase.accountDao(),
            remoteStoreAppSource = get(),
            localInstalledPackages = get(),
            clock = get(),
        )
    }
    single {
        val localDatabase = get<ShipWingDatabase>()
        StoreAppBuildLookup(
            localStoreApps = localDatabase.storeAppDao(),
            localAccounts = localDatabase.accountDao(),
            localDownloadedApkSets = localDatabase.downloadedApkSetDao(),
            remoteStoreAppSource = get(),
            localInstalledPackages = get(),
            clock = get(),
        )
    }
    single<StoreAppRepository> {
        val localDatabase = get<ShipWingDatabase>()
        OfflineFirstStoreAppRepository(
            localDatabase.storeAppDao(),
            localDatabase.accountDao(),
            localDatabase.downloadedApkSetDao(),
            get(),
            get<StoreAppRefreshOperation>(),
            get<StoreAppBuildLookup>(),
        )
    }
    single<DownloadRepository> {
        RoomDownloadRepository(
            localDatabase = get(),
            activeDownloadOperation = get(),
            downloadedApkSetCleanup = get(),
            dispatchers = get(),
            clock = get(),
        )
    }
    single {
        ApkSetDownloader(
            remoteApkDownloads = get(),
            authorizedGooglePlay = get(),
            localApkFiles = get(),
        )
    }
    single { DownloadedApkSetEntityFactory(get()) }
    single {
        val localDatabase = get<ShipWingDatabase>()
        DownloadedApkSetCleanup(localDatabase.downloadedApkSetDao(), get(), get())
    }
    single {
        ActiveDownloadOperation(
            downloadApkSet = get<ApkSetDownloader>()::download,
            downloadedApkSetCleanup = get(),
            downloadedApkSetEntityFactory = get(),
            persistDownloadedApkSet = get<ShipWingDatabase>().downloadedApkSetDao()::upsert,
            networkPolicy = get(),
            applicationScope = get(named(APPLICATION_SCOPE)),
            dispatchers = get(),
        )
    }
    single<HistoryRepository> { RoomHistoryRepository(get<ShipWingDatabase>().installationAttemptDao(), get(), get()) }
    single<DownloadedBuildVerifier> { DownloadedApkSetVerifier(androidContext(), get()) }
    single<DownloadedBuildInstaller> { AndroidPackageInstaller(androidContext(), get()) }
    single { DownloadedBuildInstallation(get(), get()) }
    single {
        InstallDownloadedBuildUseCase(
            downloadRepository = get(),
            downloadedBuildInstallation = get(),
            historyRepository = get(),
            applicationScope = get(named(APPLICATION_SCOPE)),
            dispatchers = get(),
            clock = get(),
        )
    }
    single<SettingsRepository> { RoomSettingsRepository(get<ShipWingDatabase>().settingsDao(), get()) }
    single { PrivacySession(get(), get(), get(named(APPLICATION_SCOPE))) }
    single<StoreAppBuildNotificationSource> {
        val localDatabase = get<ShipWingDatabase>()
        RoomStoreAppBuildNotificationSource(localDatabase.storeAppDao(), localDatabase.accountDao())
    }
    single<PublishedBuildNotificationRepository> {
        RoomPublishedBuildNotificationRepository(get<ShipWingDatabase>().publishedBuildNotificationDao())
    }
    single<StoreAppBuildNotificationPublisher> { AndroidStoreAppBuildNotificationPublisher(androidContext()) }
    single<SecureDataEraser> {
        LocalSecureDataEraser(
            context = androidContext(),
            localDatabase = get(),
            localDownloads = get(),
            localPassphraseStore = get(),
            localEncryption = get(),
            dispatchers = get(),
        )
    }
}

private val useCaseModule = module {
    factory { ConnectGoogleAccountUseCase(get(), get()) }
    factory { RefreshStoreAppsUseCase(get(), get(), get(), get(), get()) }
    factory { RemoveAccountUseCase(get(), get(), get(), get()) }
    factory { StoreAppBuildNotificationPolicy(get()) }
    single { NotifyAboutStoreAppBuildsUseCase(get(), get(), get(), get()) }
}

private val presentationModule = module {
    viewModelOf(::MainViewModel)
    viewModelOf(::ApplicationsViewModel)
    viewModelOf(::AccountsViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::ApplicationDetailsViewModel)
    viewModelOf(::BuildDetailsViewModel)
    viewModelOf(::DownloadsViewModel)
    viewModelOf(::HistoryViewModel)
    viewModelOf(::SettingsViewModel)
}

private val workerModule = module {
    worker { parameters ->
        MetadataRefreshWorker(
            parameters.get<Context>(),
            parameters.get<WorkerParameters>(),
            get(),
        )
    }
    worker { parameters ->
        LocalCleanupWorker(
            parameters.get<Context>(),
            parameters.get<WorkerParameters>(),
            get(),
            get(),
        )
    }
}

val shipWingModule: Module = module {
    includes(
        coreModule,
        networkModule,
        repositoryModule,
        useCaseModule,
        presentationModule,
        workerModule,
    )
}

private fun createRetrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
    .baseUrl(baseUrl)
    .client(client)
    .addConverterFactory(GsonConverterFactory.create())
    .build()

private const val APPLICATION_SCOPE = "applicationScope"
private const val TOKEN_RETROFIT = "tokenRetrofit"
private const val USER_INFO_RETROFIT = "userInfoRetrofit"
private const val REPORTING_RETROFIT = "reportingRetrofit"
private const val PUBLISHER_RETROFIT = "publisherRetrofit"
private const val NETWORK_TIMEOUT_SECONDS = 30L
private const val TOKEN_BASE_URL = "https://oauth2.googleapis.com/"
private const val USER_INFO_BASE_URL = "https://www.googleapis.com/"
private const val REPORTING_BASE_URL = "https://playdeveloperreporting.googleapis.com/"
private const val PUBLISHER_BASE_URL = "https://androidpublisher.googleapis.com/"
