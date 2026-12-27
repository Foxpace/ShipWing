package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.accounts.storage.AccountEntity
import com.tomasrepcik.shipwing.accounts.storage.toDomain
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsUiState
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsUiState
import com.tomasrepcik.shipwing.storeapps.details.BuildHistory
import com.tomasrepcik.shipwing.storeapps.manage.AppInstallationState
import java.time.Instant

object AndroidTestFixtures {
    val accountId = AccountId("account")

    fun connectedAccount(id: AccountId = accountId, label: String = "QA") = AccountEntity(
        id = id.value,
        label = label,
        type = AccountType.GOOGLE.name,
        email = "qa@example.com",
        encryptedCredential = "",
        isConnected = true,
        lastRefreshedAtEpochMillis = null,
    )

    fun storeAppPackageId(packageName: String = "com.example.app") = StoreAppPackageId(accountId, packageName)

    fun storeAppPackage(
        name: String = "Example",
        packageName: String = "com.example.app",
    ) = StoreAppPackage(
        storeAppPackageId = storeAppPackageId(packageName),
        displayName = name,
        accountLabel = "QA",
        isFavorite = false,
        installedVersionCode = 40,
        latestVersionCode = 42,
        lastUpdatedAt = Instant.EPOCH,
    )

    fun storeAppBuild(app: StoreAppPackage = storeAppPackage()) = StoreAppBuild(
        storeAppPackageId = app.storeAppPackageId,
        accountLabel = app.accountLabel,
        storeAppName = app.displayName,
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "1.2.0",
        versionCode = checkNotNull(app.latestVersionCode),
        lifecycleStatus = "serving",
        buildState = BuildState.AVAILABLE,
        compatibilityExplanation = null,
        downloadSizeBytes = null,
        apkDownloadUrls = emptyList(),
        discoveredAt = Instant.EPOCH,
    )

    fun applications(vararg apps: StoreAppPackage) = ApplicationsUiState(
        isLoading = false,
        applications = apps.toList(),
    )

    fun connectedApps(vararg apps: StoreAppPackage) = applications(*apps).copy(
        accounts = listOf(connectedAccount(label = FIXTURE_ACCOUNT).toDomain()),
    )

    fun availableApp(): StoreAppPackage {
        val app = storeAppPackage().copy(installedVersionCode = null)
        return app.copy(latestBuild = storeAppBuild(app))
    }

    fun installing(build: StoreAppBuild) = AppInstallationState.Installing(build)

    fun savedBuild(
        build: StoreAppBuild,
        app: StoreAppPackage? = null,
        builds: List<StoreAppBuild> = listOf(build),
    ) = ApplicationDetailsUiState(
        isLoading = false,
        packageName = build.storeAppPackageId.packageName,
        history = BuildHistory(
            app = app,
            track = build.track,
            tracks = listOf(build.track),
            latestBuild = build,
            builds = builds,
            lane = builds,
            downloadedBuilds = setOf(build.id),
        ),
    )
}
