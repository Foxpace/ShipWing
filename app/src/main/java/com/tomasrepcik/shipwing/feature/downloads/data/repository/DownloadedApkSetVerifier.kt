package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.content.Context
import android.os.Build
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildVerifier
import java.util.Locale

class DownloadedApkSetVerifier(
    context: Context,
    localApkFiles: StoredApkFileStore,
) : DownloadedBuildVerifier {
    private val localApkInspector = ApkInspector(localApkFiles)
    private val packageIdentityCheck = PackageIdentityCheck()
    private val splitCompletenessCheck = SplitCompletenessCheck()
    private val signingCompatibilityCheck = SigningCompatibilityCheck(context.applicationContext.packageManager)

    override fun verifyInstallable(downloadedApkSet: DownloadedApkSet): AppResult<Unit> {
        val localApkFileKeys = downloadedApkSet.storedApkFileKeys
        if (localApkFileKeys.isEmpty()) return createApkVerificationFailure(APK_REASON_EMPTY_SET)

        val inspectedApks = mutableListOf<ApkMetadata>()

        for (localApkFileKey in localApkFileKeys) {
            when (val localInspectionResult = localApkInspector.inspect(localApkFileKey)) {
                is AppResult.Success -> inspectedApks += localInspectionResult.value
                is AppResult.Failure -> return localInspectionResult
            }
        }

        val apkSetVerificationInput = ApkSetVerificationInput(
            expectedApkSet = downloadedApkSet,
            inspectedApks = inspectedApks,
            deviceSdkVersion = Build.VERSION.SDK_INT,
            deviceAbis = Build.SUPPORTED_ABIS.map { abi -> abi.lowercase(Locale.ROOT).replace('_', '-') }.toSet(),
        )

        val verificationError = listOf(
            packageIdentityCheck::findError,
            splitCompletenessCheck::findError,
            signingCompatibilityCheck::findError,
        ).firstNotNullOfOrNull { verificationCheck -> verificationCheck(apkSetVerificationInput) }

        return if (verificationError == null) {
            AppResult.Success(Unit)
        } else {
            AppResult.Failure(verificationError)
        }
    }
}
