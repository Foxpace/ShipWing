package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import java.time.Instant

object AndroidTestFixtures {
    val accountId = AccountId("account")

    fun identity(packageName: String = "com.example.app") = AppIdentity(accountId, packageName)

    fun application(
        name: String = "Example",
        packageName: String = "com.example.app",
    ) = ApplicationSummary(
        identity = identity(packageName),
        name = name,
        accountLabel = "QA",
        isFavorite = false,
        installedVersionCode = 40,
        latestVersionCode = 42,
        lastUpdatedAt = Instant.EPOCH,
    )

    fun download() = DownloadRecord(
        id = "download-id",
        identity = identity(),
        applicationName = "Example",
        track = "internal",
        versionCode = 42,
        state = DownloadState.DOWNLOADED,
        bytesDownloaded = 1_024,
        totalBytes = 1_024,
        expiresAt = null,
        failureMessage = null,
    )
}
