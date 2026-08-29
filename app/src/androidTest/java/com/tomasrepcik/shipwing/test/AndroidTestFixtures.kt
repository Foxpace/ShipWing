package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.ApkSetDownload
import com.tomasrepcik.shipwing.core.model.ApkSetDownloadState
import java.time.Instant

object AndroidTestFixtures {
    val accountId = AccountId("account")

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

    fun download() = ApkSetDownload(
        id = "download-id",
        storeAppPackageId = storeAppPackageId(),
        storeAppName = "Example",
        track = "internal",
        versionCode = 42,
        state = ApkSetDownloadState.DOWNLOADED,
        bytesDownloaded = 1_024,
        totalBytes = 1_024,
        expiresAt = null,
        failureMessage = null,
    )
}
