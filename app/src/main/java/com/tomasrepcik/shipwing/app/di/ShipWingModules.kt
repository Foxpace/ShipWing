package com.tomasrepcik.shipwing.app.di

import android.content.Context
import android.content.res.Resources
import android.os.Build
import androidx.work.WorkerParameters
import com.tomasrepcik.shipwing.core.common.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.database.ShipWingDatabaseFactory
import com.tomasrepcik.shipwing.core.network.AndroidNetworkPolicy
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.core.security.KeystoreCipher
import com.tomasrepcik.shipwing.core.work.LocalCleanupWorker
import com.tomasrepcik.shipwing.core.work.MetadataSyncWorker
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleAccessTokenProvider
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleTokenService
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoService
import com.tomasrepcik.shipwing.feature.accounts.data.repository.EncryptedAccountRepository
import com.tomasrepcik.shipwing.feature.accounts.data.repository.EncryptedCredentialStore
import com.tomasrepcik.shipwing.feature.accounts.data.repository.GoogleIdentityAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.data.repository.RetrofitGoogleProfileRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleProfileRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.RemoveAccountUseCase
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsViewModel
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingViewModel
import com.tomasrepcik.shipwing.feature.applications.data.remote.AndroidPublisherService
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.remote.AuthorizedGooglePlayClient
import com.tomasrepcik.shipwing.feature.applications.data.remote.CatalogRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.DeviceProfile
import com.tomasrepcik.shipwing.feature.applications.data.remote.GeneratedArtifactSelector
import com.tomasrepcik.shipwing.feature.applications.data.remote.GoogleCatalogRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.PlayReportingService
import com.tomasrepcik.shipwing.feature.applications.data.repository.OfflineFirstCatalogRepository
import com.tomasrepcik.shipwing.feature.applications.data.repository.AndroidInstalledPackageProvider
import com.tomasrepcik.shipwing.feature.applications.data.repository.CatalogRefreshSnapshotFactory
import com.tomasrepcik.shipwing.feature.applications.data.repository.CatalogArtifactPersistence
import com.tomasrepcik.shipwing.feature.applications.data.repository.InstalledPackageProvider
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsViewModel
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsViewModel
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsViewModel
import com.tomasrepcik.shipwing.feature.downloads.data.remote.ArtifactDownloadService
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.repository.EncryptedDownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.data.repository.EncryptedArtifactDownloader
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadEntityFactory
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadExecutionCoordinator
import com.tomasrepcik.shipwing.feature.downloads.data.repository.DownloadRetentionStore
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ApkSetVerifier
import com.tomasrepcik.shipwing.feature.downloads.data.repository.AndroidPackageInstaller
import com.tomasrepcik.shipwing.feature.downloads.data.repository.PackageInstallerInstallationRepository
import com.tomasrepcik.shipwing.feature.downloads.data.repository.RoomInstallationWorkflow
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationWorkflow
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.ProcessInstallationRequestUseCase
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsViewModel
import com.tomasrepcik.shipwing.feature.history.data.repository.RoomHistoryRepository
import com.tomasrepcik.shipwing.feature.history.data.local.HistoryDao
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryViewModel
import com.tomasrepcik.shipwing.feature.notifications.data.repository.AndroidNewBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.data.repository.RoomNewBuildNotificationLedger
import com.tomasrepcik.shipwing.feature.notifications.data.repository.RoomNewBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationLedger
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotifier
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.NewBuildNotificationPolicy
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.ProcessNewBuildNotificationsUseCase
import com.tomasrepcik.shipwing.feature.settings.data.repository.LocalSecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceDao
import com.tomasrepcik.shipwing.feature.settings.data.repository.RoomSettingsRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsViewModel
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacyLockCoordinator
import java.util.concurrent.TimeUnit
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
    single<DispatchersProvider> { DefaultDispatchersProvider() }
    single { KeystoreCipher() }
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
    single<CatalogDao> { get<ShipWingDatabase>().catalogDao() }
    single<DownloadDao> { get<ShipWingDatabase>().downloadDao() }
    single<HistoryDao> { get<ShipWingDatabase>().historyDao() }
    single<PreferenceDao> { get<ShipWingDatabase>().preferenceDao() }
    single(named(APPLICATION_SCOPE)) {
        val dispatchers = get<DispatchersProvider>()
        CoroutineScope(SupervisorJob() + dispatchers.default)
    }
    single { EncryptedArtifactStore(androidContext(), get()) }
    single<NetworkPolicy> { AndroidNetworkPolicy(androidContext()) }
}

private val networkModule = module {
    single {
        OkHttpClient.Builder()
            .connectTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
    single(named(TOKEN_RETROFIT)) { retrofit(TOKEN_BASE_URL, get()) }
    single(named(USER_INFO_RETROFIT)) { retrofit(USER_INFO_BASE_URL, get()) }
    single(named(REPORTING_RETROFIT)) { retrofit(REPORTING_BASE_URL, get()) }
    single(named(PUBLISHER_RETROFIT)) { retrofit(PUBLISHER_BASE_URL, get()) }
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
        get<Retrofit>(named(PUBLISHER_RETROFIT)).create(ArtifactDownloadService::class.java)
    }
}

private val repositoryModule = module {
    single { EncryptedCredentialStore(get<ShipWingDatabase>().accountDao(), get()) }
    single<AccountRepository> { EncryptedAccountRepository(get<ShipWingDatabase>().accountDao(), get(), get()) }
    single<GoogleAuthorizationRepository> { GoogleIdentityAuthorizationRepository(androidContext()) }
    single<GoogleProfileRepository> { RetrofitGoogleProfileRepository(get()) }
    single<AccessTokenProvider> { GoogleAccessTokenProvider(androidContext(), get(), get()) }
    single { AuthorizedGooglePlayClient(get()) }
    single {
        DeviceProfile(
            sdkVersion = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            densityDpi = Resources.getSystem().displayMetrics.densityDpi,
        )
    }
    single { GeneratedArtifactSelector(get()) }
    single<CatalogRemoteDataSource> { GoogleCatalogRemoteDataSource(get(), get(), get(), get()) }
    single<InstalledPackageProvider> { AndroidInstalledPackageProvider(androidContext()) }
    single { CatalogRefreshSnapshotFactory(get()) }
    single {
        val database = get<ShipWingDatabase>()
        CatalogArtifactPersistence(database.catalogDao(), database.accountDao(), get())
    }
    single<CatalogRepository> {
        val database = get<ShipWingDatabase>()
        OfflineFirstCatalogRepository(database.catalogDao(), database.accountDao(), get(), get(), get(), get())
    }
    single<DownloadRepository> {
        EncryptedDownloadRepository(
            dao = get<ShipWingDatabase>().downloadDao(),
            catalogDao = get<ShipWingDatabase>().catalogDao(),
            downloader = get(),
            execution = get(),
            retention = get(),
            entities = get(),
        )
    }
    single {
        EncryptedArtifactDownloader(
            service = get(),
            tokens = get(),
            artifacts = get(),
            downloads = get<ShipWingDatabase>().downloadDao(),
        )
    }
    single { DownloadEntityFactory() }
    single { DownloadExecutionCoordinator(get(), get(named(APPLICATION_SCOPE)), get()) }
    single {
        val database = get<ShipWingDatabase>()
        DownloadRetentionStore(database.downloadDao(), database.catalogDao(), get())
    }
    single<HistoryRepository> { RoomHistoryRepository(get<ShipWingDatabase>().historyDao(), get()) }
    single { ApkSetVerifier(androidContext(), get()) }
    single { AndroidPackageInstaller(androidContext(), get()) }
    single<InstallationWorkflow> {
        RoomInstallationWorkflow(
            downloads = get<ShipWingDatabase>().downloadDao(),
            catalog = get<ShipWingDatabase>().catalogDao(),
            verifier = get(),
            installer = get(),
            history = get(),
        )
    }
    single { ProcessInstallationRequestUseCase(get()) }
    single<InstallationRepository> {
        PackageInstallerInstallationRepository(
            dao = get<ShipWingDatabase>().downloadDao(),
            catalogDao = get<ShipWingDatabase>().catalogDao(),
            packageInstaller = get(),
            processInstallation = get(),
            applicationScope = get(named(APPLICATION_SCOPE)),
            dispatchers = get(),
        )
    }
    single<SettingsRepository> { RoomSettingsRepository(get<ShipWingDatabase>().preferenceDao(), get()) }
    single<NewBuildNotificationSource> {
        val database = get<ShipWingDatabase>()
        RoomNewBuildNotificationSource(database.catalogDao(), database.accountDao())
    }
    single<NewBuildNotificationLedger> {
        RoomNewBuildNotificationLedger(get<ShipWingDatabase>().preferenceDao())
    }
    single<NewBuildNotificationPublisher> { AndroidNewBuildNotificationPublisher(androidContext()) }
    single<SecureDataEraser> {
        LocalSecureDataEraser(
            context = androidContext(),
            database = get(),
            downloads = get(),
            passphraseStore = get(),
            cipher = get(),
            dispatchers = get(),
        )
    }
}

private val useCaseModule = module {
    factory { ConnectGoogleAccountUseCase(get(), get()) }
    factory { SyncCatalogUseCase(get(), get(), get(), get(), get()) }
    factory { RemoveAccountUseCase(get(), get(), get(), get(), get()) }
    factory { PrivacyLockCoordinator(get()) }
    factory { NewBuildNotificationPolicy(get()) }
    single<NewBuildNotifier> { ProcessNewBuildNotificationsUseCase(get(), get(), get(), get()) }
}

private val presentationModule = module {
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
        MetadataSyncWorker(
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

private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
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
