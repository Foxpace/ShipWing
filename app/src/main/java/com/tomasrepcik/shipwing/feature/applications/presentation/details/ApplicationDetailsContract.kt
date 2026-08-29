package com.tomasrepcik.shipwing.feature.applications.presentation.details

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRules
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRuleMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType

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
