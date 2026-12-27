package com.tomasrepcik.shipwing.app.di

import com.tomasrepcik.shipwing.storeapps.details.ObserveBuildHistoryUseCase
import com.tomasrepcik.shipwing.storeapps.ReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.googleplay.GooglePlayReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.googleplay.PlayBuildHistoryService
import com.tomasrepcik.shipwing.storeapps.icons.ObserveInstalledIconsUseCase
import com.tomasrepcik.shipwing.storeapps.browse.ObserveApplicationsUseCase
import com.tomasrepcik.shipwing.downloads.PrepareBuildForInstallationUseCase
import com.tomasrepcik.shipwing.downloads.installation.PackageConfirmationRequests
import com.tomasrepcik.shipwing.downloads.installation.PackageInstallationCallbacks
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.icons.AppIconRepository
import com.tomasrepcik.shipwing.storeapps.icons.SystemAppIconRepository
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import com.tomasrepcik.shipwing.storeapps.storage.DeviceInstalledAppsRepository

import com.tomasrepcik.shipwing.diagnostics.DiagnosticRepository
import com.tomasrepcik.shipwing.diagnostics.DiagnosticsViewModel
import com.tomasrepcik.shipwing.diagnostics.storage.DiagnosticIssueDao
import com.tomasrepcik.shipwing.diagnostics.storage.DiagnosticRecorder
import com.tomasrepcik.shipwing.diagnostics.storage.RoomDiagnosticRepository

import android.content.res.Resources
import android.os.Build
import androidx.core.net.toUri
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.Identity
import com.tomasrepcik.shipwing.accounts.AccountDataRemover
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.ConnectAccountUseCase
import com.tomasrepcik.shipwing.accounts.LocalAccountDataRemover
import com.tomasrepcik.shipwing.accounts.RemoveAccountUseCase
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider
import com.tomasrepcik.shipwing.accounts.google.GoogleAccessTokenProvider
import com.tomasrepcik.shipwing.accounts.google.GoogleAccountAuthorizationRepository
import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.accounts.google.GoogleTokenService
import com.tomasrepcik.shipwing.accounts.google.GoogleUserInfoService
import com.tomasrepcik.shipwing.accounts.manage.AccountsViewModel
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingViewModel
import com.tomasrepcik.shipwing.accounts.onboarding.ServiceAccountFileReader
import com.tomasrepcik.shipwing.accounts.storage.AccountDao
import com.tomasrepcik.shipwing.accounts.storage.RoomAccountRepository
import com.tomasrepcik.shipwing.app.MainViewModel
import com.tomasrepcik.shipwing.introduction.IntroductionViewModel
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.installation.AndroidPackageInstaller
import com.tomasrepcik.shipwing.downloads.installation.DownloadedBuildInstaller
import com.tomasrepcik.shipwing.downloads.installation.DownloadedBuildVerifier
import com.tomasrepcik.shipwing.downloads.installation.PackageInstallationQueue
import com.tomasrepcik.shipwing.downloads.installation.RecordInstallationAttempt
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetCleanup
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetDao
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntityFactory
import com.tomasrepcik.shipwing.downloads.storage.RoomDownloadRepository
import com.tomasrepcik.shipwing.downloads.transfer.ActiveDownloadOperation
import com.tomasrepcik.shipwing.downloads.transfer.SaveDownloadedApkSet
import com.tomasrepcik.shipwing.downloads.transfer.ApkDownloadService
import com.tomasrepcik.shipwing.downloads.transfer.ApkSetDownloader
import com.tomasrepcik.shipwing.downloads.verification.DownloadedApkSetVerifier
import com.tomasrepcik.shipwing.history.HistoryRepository
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptDao
import com.tomasrepcik.shipwing.history.storage.RoomHistoryRepository
import com.tomasrepcik.shipwing.notifications.AndroidStoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.notifications.BuildNotificationDeliveryRepository
import com.tomasrepcik.shipwing.notifications.NotifyAboutStoreAppBuildsUseCase
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.notifications.storage.RoomBuildNotificationDeliveryRepository
import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.LocalCleanupWorker
import com.tomasrepcik.shipwing.platform.MetadataRefreshWorker
import com.tomasrepcik.shipwing.platform.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabaseFactory
import com.tomasrepcik.shipwing.platform.network.AndroidNetworkPolicy
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.platform.security.AndroidEncryptionKeyProvider
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.EncryptionKeyProvider
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.settings.PrivacySession
import com.tomasrepcik.shipwing.settings.SecureDataEraser
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.settings.SettingsViewModel
import com.tomasrepcik.shipwing.settings.storage.LocalSecureDataEraser
import com.tomasrepcik.shipwing.settings.storage.LocalDatabaseEraser
import com.tomasrepcik.shipwing.settings.storage.RoomSettingsRepository
import com.tomasrepcik.shipwing.settings.storage.ShipWingSettingsDao
import com.tomasrepcik.shipwing.storeapps.AndroidInstalledPackageProvider
import com.tomasrepcik.shipwing.storeapps.InstalledPackageProvider
import com.tomasrepcik.shipwing.storeapps.OfflineFirstStoreAppRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildLookup
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsViewModel
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsViewModel
import com.tomasrepcik.shipwing.storeapps.googleplay.AndroidPublisherService
import com.tomasrepcik.shipwing.storeapps.googleplay.AuthorizedGooglePlayClient
import com.tomasrepcik.shipwing.storeapps.googleplay.DeviceProfile
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSetSelector
import com.tomasrepcik.shipwing.storeapps.googleplay.GooglePlayStoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.googleplay.PlayReportingService
import com.tomasrepcik.shipwing.storeapps.googleplay.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import com.tomasrepcik.shipwing.storeapps.refresh.StoreAppRefreshOperation
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppDao
import java.time.Clock
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.worker
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.module.dsl.viewModel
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
            ShipWingDatabaseFactory(androidContext(), get()).create().recordFailure("openDatabase"),
        )
    }
    single<ShipWingDatabase> {
        get<DatabaseInitialization>().databaseOrNull()
            ?: error("Encrypted database initialization failed closed")
    }
    single<DiagnosticIssueDao> { get<ShipWingDatabase>().diagnosticIssueDao() }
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
        get<Retrofit>(named(REPORTING_RETROFIT)).create(PlayBuildHistoryService::class.java)
    }
    single {
        get<Retrofit>(named(PUBLISHER_RETROFIT)).create(AndroidPublisherService::class.java)
    }
    single {
        get<Retrofit>(named(PUBLISHER_RETROFIT)).create(ApkDownloadService::class.java)
    }
}

private val repositoryModule = module {
    single<DiagnosticRepository> { RoomDiagnosticRepository(get(), get()) }
    single { DiagnosticRecorder(get(), get(), get(named(APPLICATION_SCOPE))) }
    single<AccountRepository> { RoomAccountRepository(get(), get(), get()) }
    single<AccountDataRemover> { LocalAccountDataRemover(get(), get(), get()) }
    single<GoogleAuthorizationRepository> {
        val client = get<AuthorizationClient>()
        GoogleAccountAuthorizationRepository({ client }, get())
    }
    single<AccessTokenProvider> { GoogleAccessTokenProvider(get(), get(), get(), get()) }
    single { AuthorizedGooglePlayClient(get()) }
    single<ReportedBuildsRepository> { GooglePlayReportedBuildsRepository(get(), get(), get()) }
    single {
        DeviceProfile(
            sdkVersion = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            densityDpi = Resources.getSystem().displayMetrics.densityDpi,
        )
    }
    single { DownloadableApkSetSelector(get()) }
    single<StoreAppRemoteDataSource> { GooglePlayStoreAppRemoteDataSource(get(), get(), get(), get()) }
    single<InstalledAppsRepository> {
        DeviceInstalledAppsRepository(get<StoreAppDao>(), get(), get())
    }
    single<InstalledPackageProvider> { AndroidInstalledPackageProvider(androidContext()) }
    single {
        StoreAppRefreshOperation(
            database = get(),
            remoteStoreAppSource = get(),
            localInstalledPackages = get(),
            clock = get(),
        )
    }
    single {
        StoreAppBuildLookup(
            localStoreApps = get(),
            localAccounts = get(),
            remoteStoreAppSource = get(),
            clock = get(),
        )
    }
    single<StoreAppRepository> {
        OfflineFirstStoreAppRepository(
            database = get(),
            dispatchers = get(),
            refreshOperation = get(),
            versionLookup = get(),
            settingsRepository = get(),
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
    single { DownloadedApkSetCleanup(get<DownloadedApkSetDao>(), get(), get()) }
    single {
        ActiveDownloadOperation(
            downloadApkSet = get<ApkSetDownloader>()::download,
            saveDownload = SaveDownloadedApkSet(get(), get(), get<DownloadedApkSetDao>()::upsert),
            networkPolicy = get(),
            applicationScope = get(named(APPLICATION_SCOPE)),
            dispatchers = get(),
        )
    }
    single<HistoryRepository> { RoomHistoryRepository(get(), get(), get()) }
    single<DownloadedBuildVerifier> { DownloadedApkSetVerifier(androidContext(), get()) }
    single { PackageConfirmationRequests() }
    single { PackageInstallationCallbacks() }
    single<DownloadedBuildInstaller> { AndroidPackageInstaller(androidContext(), get(), get(), get()) }
    single<AppIconRepository> {
        SystemAppIconRepository(androidContext(), get())
    }
    single { PrepareBuildForInstallationUseCase(get(), get()) }
    single {
        ManageStoreAppUseCase(
            prepareBuild = get(),
            storeApps = get(),
            downloads = get(),
            packageChanges = get(),
            settings = get(),
            applicationScope = get(named(APPLICATION_SCOPE)),
        )
    }
    single {
        PackageInstallationQueue(
            downloadRepository = get(),
            verifier = get(),
            installer = get(),
            installedPackages = get(),
            attempts = RecordInstallationAttempt(get(), get()),
            dispatchers = get(),
        )
    }
    single<SettingsRepository> { RoomSettingsRepository(get(), get()) }
    single { PrivacySession(get(), get(), get(named(APPLICATION_SCOPE))) }
    single<BuildNotificationDeliveryRepository> {
        RoomBuildNotificationDeliveryRepository(get<ShipWingDatabase>().buildNotificationDeliveryDao())
    }
    single<StoreAppBuildNotificationPublisher> { AndroidStoreAppBuildNotificationPublisher(androidContext()) }
    single { LocalDatabaseEraser(androidContext(), get(), get()) }
    single<SecureDataEraser> {
        LocalSecureDataEraser(
            databaseEraser = get(),
            localDownloads = get(),
            localEncryption = get(),
            dispatchers = get(),
            diagnosticRecorder = get(),
        )
    }
}

private val useCaseModule = module {
    factory { ObserveBuildHistoryUseCase(get(), get(), get(), get(), get()) }
    factory { ObserveApplicationsUseCase(get(), get()) }
    factory { ObserveInstalledIconsUseCase(get()) }
    factory { ConnectAccountUseCase(get(), get(), get()) }
    factory { RefreshStoreAppsUseCase(get(), get(), get(), get(), get()) }
    factory { RemoveAccountUseCase(get(), get(), get(), get()) }
    single { NotifyAboutStoreAppBuildsUseCase(get(), get(), get()) }
}

private val presentationModule = module {
    factory {
        val resolver = androidContext().contentResolver
        ServiceAccountFileReader({ reference -> resolver.openInputStream(reference.toUri()) }, get())
    }
    viewModelOf(::MainViewModel)
    viewModelOf(::IntroductionViewModel)
    viewModelOf(::ApplicationsViewModel)
    viewModelOf(::AccountsViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::ApplicationDetailsViewModel)
    viewModel { SettingsViewModel(get(), get(), get(), PRIVACY_POLICY_URL) }
    viewModelOf(::DiagnosticsViewModel)
}

private val workerModule = module {
    worker { parameters ->
        MetadataRefreshWorker(
            androidContext(),
            parameters.get<WorkerParameters>(),
            get(),
        )
    }
    worker { parameters ->
        LocalCleanupWorker(
            androidContext(),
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
private const val PRIVACY_POLICY_URL = "https://tomasrepcik.dev/shipwing/privacy-policy"
