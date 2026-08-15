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
import com.tomasrepcik.shipwing.core.model.TrackType
import java.time.Instant

object TestFixtures {
    val accountId = AccountId("account-id")
    val identity = AppIdentity(accountId, "com.example.shipwing")

    fun account(
        id: AccountId = accountId,
        connected: Boolean = true,
    ) = AccountProfile(id, "QA", AccountType.SERVICE_ACCOUNT, "qa@example.com", connected, null)

    fun application(
        identity: AppIdentity = this.identity,
        installedVersionCode: Long? = 40,
        latestVersionCode: Long? = 42,
    ) = ApplicationSummary(identity, "Example", "QA", false, installedVersionCode, latestVersionCode, Instant.EPOCH)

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

    fun download(id: String = "download-id") = DownloadRecord(
        id = id,
        identity = identity,
        applicationName = "Example",
        track = "internal",
        versionCode = 42,
        state = DownloadState.DOWNLOADED,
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
}
