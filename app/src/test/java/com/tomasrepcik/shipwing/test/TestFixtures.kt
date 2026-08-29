package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.Account
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ApkSetDownload
import com.tomasrepcik.shipwing.core.model.ApkSetDownloadState
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileId
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileMetadata
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification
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
