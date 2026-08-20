package com.tomasrepcik.shipwing.feature.applications.presentation.details

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationOverride
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType

data class ApplicationDetailsUiState(
    val packageName: String = "",
    val installedVersionCode: Long? = null,
    val isLoading: Boolean = true,
    val releases: List<ReleaseBuild> = emptyList(),
    val applicationNotifications: ApplicationNotificationPreferences = ApplicationNotificationPreferences(),
    val versionLookup: String = "",
    val lookupMessage: UiText? = null,
    val error: AppError? = null,
    val userMessage: UiText? = null,
)

sealed interface ApplicationDetailsAction {
    data object Started : ApplicationDetailsAction
    data object BackClicked : ApplicationDetailsAction
    data class BuildClicked(val build: ReleaseBuild) : ApplicationDetailsAction
    data class VersionLookupChanged(val value: String) : ApplicationDetailsAction
    data object LookupClicked : ApplicationDetailsAction
    data class NotificationOverrideChanged(val override: NotificationOverride) : ApplicationDetailsAction
    data class TrackNotificationChanged(
        val trackType: TrackType,
        val status: NotificationStatus,
    ) : ApplicationDetailsAction
}

sealed interface ApplicationDetailsEffect {
    data object NavigateBack : ApplicationDetailsEffect
    data class NavigateToBuild(val build: ReleaseBuild) : ApplicationDetailsEffect
}
