package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.UiText
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.settings.StoreAppNotificationRules
import com.tomasrepcik.shipwing.settings.StoreAppNotificationRuleMode
import com.tomasrepcik.shipwing.settings.NotificationStatus
import com.tomasrepcik.shipwing.storeapps.TrackType

data class ApplicationDetailsUiState(
    val packageName: String = "",
    val installedVersionCode: Long? = null,
    val isLoading: Boolean = true,
    val releases: List<StoreAppBuild> = emptyList(),
    val applicationNotifications: StoreAppNotificationRules = StoreAppNotificationRules(),
    val versionLookup: String = "",
    val lookupMessage: UiText? = null,
    val error: AppError? = null,
)

sealed interface ApplicationDetailsAction {
    data object ScreenOpened : ApplicationDetailsAction
    data object RetryClicked : ApplicationDetailsAction
    data object BackClicked : ApplicationDetailsAction
    data class BuildClicked(val build: StoreAppBuild) : ApplicationDetailsAction
    data class VersionLookupChanged(val versionCodeInput: String) : ApplicationDetailsAction
    data object LookupClicked : ApplicationDetailsAction
    data class NotificationOverrideChanged(val override: StoreAppNotificationRuleMode) : ApplicationDetailsAction
    data class TrackNotificationChanged(
        val trackType: TrackType,
        val status: NotificationStatus,
    ) : ApplicationDetailsAction
}

sealed interface ApplicationDetailsEffect {
    data object NavigateBack : ApplicationDetailsEffect
    data class NavigateToBuild(val build: StoreAppBuild) : ApplicationDetailsEffect
}
