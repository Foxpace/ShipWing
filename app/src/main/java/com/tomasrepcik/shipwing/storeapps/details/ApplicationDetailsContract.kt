package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.createUiText
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.platform.UiText
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.icons.AppIconBytes
import com.tomasrepcik.shipwing.storeapps.manage.AppInstallationState
import com.tomasrepcik.shipwing.storeapps.manage.InstallationAnswer
import com.tomasrepcik.shipwing.storeapps.manage.InstallationPrompt
import com.tomasrepcik.shipwing.storeapps.manage.installButton

data class ApplicationDetailsUiState(
    val history: BuildHistory = BuildHistory(),
    val earlier: EarlierBuilds? = null,
    val removingDownloads: Set<StoreAppBuildId> = emptySet(),
    val icon: AppIconBytes? = null,
    val installation: AppInstallationState? = null,
    val confirmUninstall: Boolean = false,
    val packageName: String = "",
    val isLoading: Boolean = true,
    val showBuildSearch: Boolean = false,
    val versionLookup: String = "",
    val foundBuild: StoreAppBuild? = null,
    val isLookingUp: Boolean = false,
    val lookupMessage: UiText? = null,
    val error: AppError? = null,
) {
    val installedVersionCode: Long? get() = history.app?.installedVersionCode

    val installationPrompt: InstallationPrompt?
        get() = installation as? InstallationPrompt

    fun installButtonFor(build: StoreAppBuild) =
        build.installButton(
            installedVersionCode,
            installation,
            removingDownload = removingDownloads.isNotEmpty(),
            isLatest = build.id == history.latestBuild?.id,
        )

    val visibleBuilds: List<StoreAppBuild> by lazy {
        val first = listOfNotNull(history.latestBuild, foundBuild)
        val remaining = (history.lane + history.unconfirmedBuildsForLane)
            .sortedByDescending(StoreAppBuild::versionCode)
        (first + remaining).distinctBy(StoreAppBuild::id)
    }

    fun canRemoveDownload(buildId: StoreAppBuildId): Boolean {
        if (installation?.isBusy == true) return false
        return buildId in history.downloadedBuilds && removingDownloads.isEmpty()
    }
}

sealed interface ApplicationDetailsAction {
    sealed interface BuildSearch : ApplicationDetailsAction
    sealed interface Uninstall : ApplicationDetailsAction

    data class RemoveDownload(val buildId: StoreAppBuildId) : ApplicationDetailsAction
    data object OpenBuildSearch : BuildSearch
    data object CloseBuildSearch : BuildSearch
    data class TrackSelected(val track: String) : ApplicationDetailsAction
    data object CheckEarlierBuilds : ApplicationDetailsAction
    data object StopCheckingBuilds : ApplicationDetailsAction
    data class InstallClicked(val build: StoreAppBuild) : ApplicationDetailsAction
    data class InstallationAnswered(val answer: InstallationAnswer) : ApplicationDetailsAction
    data object UninstallClicked : Uninstall
    data object UninstallConfirmed : Uninstall
    data object UninstallCancelled : Uninstall
    data object ScreenOpened : ApplicationDetailsAction
    data object RetryClicked : ApplicationDetailsAction
    data object BackClicked : ApplicationDetailsAction
    data class VersionLookupChanged(val versionCodeInput: String) : BuildSearch
    data object LookupClicked : BuildSearch
}

sealed interface ApplicationDetailsEffect {
    data object NavigateBack : ApplicationDetailsEffect
}

internal fun StoreAppBuild.compatibilityMessage(): UiText? {
    if (buildState == BuildState.UNAVAILABLE) return createUiText(R.string.build_issue_no_apks)
    if (buildState != BuildState.INCOMPATIBLE) return null
    return compatibilityMessages[compatibilityExplanation]?.let { createUiText(it) }
}

private val compatibilityMessages = mapOf(
    "ASSET_DELIVERY" to R.string.build_issue_asset_delivery,
    "NO_COMPATIBLE_VARIANT" to R.string.build_issue_no_compatible_variant,
    "DYNAMIC_FEATURE" to R.string.build_issue_dynamic_feature,
    "EMPTY_SET" to R.string.build_issue_empty_set,
    "APK_FILE_AUTHENTICATION" to R.string.build_issue_apk_file_authentication,
    "APK_SIGNATURE" to R.string.build_issue_apk_signature,
    "PACKAGE_NAME" to R.string.build_issue_package_name,
    "VERSION_CODE" to R.string.build_issue_version_code,
    "ANDROID_VERSION" to R.string.build_issue_android_version,
    "BASE_APK" to R.string.build_issue_base_apk,
    "DUPLICATE_SPLIT" to R.string.build_issue_duplicate_split,
    "MISSING_SPLIT" to R.string.build_issue_missing_split,
    "DEVICE_ABI" to R.string.build_issue_device_abi,
    "SPLIT_SIGNERS" to R.string.build_issue_split_signers,
    "GOOGLE_CERTIFICATE" to R.string.build_issue_google_certificate,
    "INSTALLED_CERTIFICATE" to R.string.build_issue_installed_certificate,
    "SIZE_LIMIT" to R.string.build_issue_size_limit,
)
