package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRequest
import com.tomasrepcik.shipwing.feature.notifications.domain.model.NewBuildNotification
import java.time.Instant

object TestFixtures {
    val accountId = AccountId("account-id")
    val identity = AppIdentity(accountId, "com.example.shipwing")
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
    ) = AccountProfile(id, "QA", AccountType.SERVICE_ACCOUNT, "qa@example.com", connected, null)

    fun serviceAccountCredential() = AccountCredential.ServiceAccount(
        email = "qa@example.com",
        projectId = "shipwing",
        privateKeyPem = "secret",
        tokenUri = "https://oauth2.googleapis.com/token",
    )

    fun googleCredential() = AccountCredential.GoogleOAuth("qa@example.com", "token")

    fun application(
        identity: AppIdentity = this.identity,
        installedVersionCode: Long? = 40,
        latestVersionCode: Long? = 42,
    ) = ApplicationSummary(
        identity,
        "Example",
        "QA",
        false,
        installedVersionCode,
        latestVersionCode,
        Instant.EPOCH,
    )

    fun build(
        identity: AppIdentity = this.identity,
        versionCode: Long = 42,
        artifactUrls: List<String> = listOf("https://example.test/base.apk"),
    ) = ReleaseBuild(
        identity = identity,
        accountLabel = "QA",
        applicationName = "Example",
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "Version $versionCode",
        versionCode = versionCode,
        lifecycleStatus = "completed",
        state = BuildState.AVAILABLE,
        compatibilityExplanation = null,
        releaseNotes = "Release notes",
        downloadSizeBytes = 1_024,
        artifactUrls = artifactUrls,
        discoveredAt = Instant.EPOCH,
    )

    fun download(
        id: String = "download-id",
        identity: AppIdentity = this.identity,
        state: DownloadState = DownloadState.DOWNLOADED,
    ) = DownloadRecord(
        id = id,
        identity = identity,
        applicationName = "Example",
        track = "internal",
        versionCode = 42,
        state = state,
        bytesDownloaded = 1_024,
        totalBytes = 1_024,
        expiresAt = null,
        failureMessage = null,
    )

    fun history() = InstallationHistory(
        id = 1,
        identity = identity,
        applicationName = "Example",
        track = "internal",
        releaseName = "Version 42",
        versionCode = 42,
        timestamp = Instant.EPOCH,
        action = InstallAction.INSTALL,
        result = InstallResult.COMPLETED,
        errorCode = null,
        safeDiagnostic = null,
    )

    fun notification(
        identity: AppIdentity = this.identity,
        track: String = "internal",
        trackType: TrackType = TrackType.INTERNAL,
        versionCode: Long = 42,
    ): NewBuildNotification {
        val key = ReleaseKey(identity.accountId, identity.packageName, track, versionCode)
        return NewBuildNotification(
            key = key,
            identity = identity,
            applicationName = "Example",
            accountLabel = "QA",
            track = track,
            trackType = trackType,
            releaseName = "Version $versionCode",
            versionCode = versionCode,
        )
    }

    fun installationRequest(
        downloadId: String = "download-id",
        packageName: String = identity.packageName,
        action: InstallAction = InstallAction.DOWNGRADE,
    ) = InstallationRequest(downloadId, packageName, action)
}
