package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.history.InstallationAction
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotification
import java.time.Instant

object TestFixtures {
    val accountId = AccountId("account-id")
    val storeAppPackageId = StoreAppPackageId(accountId, "com.example.shipwing")
    val serviceAccountJson = """
        {
          "type":"service_account",
          "client_email":"qa@example.com",
          "project_id":"shipwing",
          "private_key":"secret",
          "token_uri":"https://oauth2.googleapis.com/token",
          "client_id":"ignored-vendor-field"
        }
    """.trimIndent()

    fun account(
        id: AccountId = accountId,
        connected: Boolean = true,
    ) = Account(id, "QA", AccountType.SERVICE_ACCOUNT, "qa@example.com", connected, null)

    fun serviceAccountCredential() = AccountCredential.ServiceAccount(
        email = "qa@example.com",
        projectId = "shipwing",
        privateKeyPem = "secret",
        tokenUri = "https://oauth2.googleapis.com/token",
    )

    fun googleCredential() = AccountCredential.GoogleOAuth("qa@example.com", "token")

    fun storeAppPackage(
        storeAppPackageId: StoreAppPackageId = this.storeAppPackageId,
        installedVersionCode: Long? = 40,
        latestVersionCode: Long? = 42,
    ) = StoreAppPackage(
        storeAppPackageId,
        "Example",
        "QA",
        false,
        installedVersionCode,
        latestVersionCode,
        Instant.EPOCH,
    )

    fun build(
        storeAppPackageId: StoreAppPackageId = this.storeAppPackageId,
        versionCode: Long = 42,
        apkDownloadUrls: List<String> = listOf("https://example.test/base.apk"),
    ) = StoreAppBuild(
        storeAppPackageId = storeAppPackageId,
        accountLabel = "QA",
        storeAppName = "Example",
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "Version $versionCode",
        versionCode = versionCode,
        lifecycleStatus = "completed",
        buildState = BuildState.AVAILABLE,
        compatibilityExplanation = null,
        releaseNotes = "Release notes",
        downloadSizeBytes = 1_024,
        apkDownloadUrls = apkDownloadUrls,
        discoveredAt = Instant.EPOCH,
    )

    fun download(
        id: String = "download-id",
        storeAppPackageId: StoreAppPackageId = this.storeAppPackageId,
        state: ApkSetDownloadState = ApkSetDownloadState.DOWNLOADED,
    ) = ApkSetDownload(
        id = id,
        storeAppPackageId = storeAppPackageId,
        storeAppName = "Example",
        track = "internal",
        versionCode = 42,
        state = state,
        bytesDownloaded = 1_024,
        totalBytes = 1_024,
        expiresAt = null,
        failureMessage = null,
    )

    fun history() = InstallationAttempt(
        id = 1,
        storeAppPackageId = storeAppPackageId,
        storeAppName = "Example",
        track = "internal",
        releaseName = "Version 42",
        versionCode = 42,
        occurredAt = Instant.EPOCH,
        action = InstallationAction.INSTALL,
        result = InstallationResult.COMPLETED,
        error = null,
    )

    fun notification(
        storeAppPackageId: StoreAppPackageId = this.storeAppPackageId,
        track: String = "internal",
        trackType: TrackType = TrackType.INTERNAL,
        versionCode: Long = 42,
    ): StoreAppBuildNotification {
        val key = StoreAppBuildId(storeAppPackageId.accountId, storeAppPackageId.packageName, track, versionCode)
        return StoreAppBuildNotification(
            key = key,
            storeAppPackageId = storeAppPackageId,
            storeAppName = "Example",
            accountLabel = "QA",
            track = track,
            trackType = trackType,
            releaseName = "Version $versionCode",
            versionCode = versionCode,
        )
    }

    fun downloadedApkSet(
        downloadId: String = "download-id",
        packageName: String = storeAppPackageId.packageName,
        versionCode: Long = 42,
        installedVersionCode: Long? = 43,
    ) = DownloadedApkSet(
        id = downloadId,
        storeAppPackageId = StoreAppPackageId(accountId, packageName),
        storeAppName = "Example",
        track = "internal",
        versionCode = versionCode,
        storedApkFileKeys = listOf(
            StoredApkFileKey(
                (StoredApkFileId.parse("00000000-0000-0000-0000-000000000001") as AppResult.Success).value,
                StoredApkFileMetadata(accountId.value, packageName, versionCode, "digest"),
            ),
        ),
        expectedCertificateSha256 = "digest",
        installedVersionCode = installedVersionCode,
    )
}
