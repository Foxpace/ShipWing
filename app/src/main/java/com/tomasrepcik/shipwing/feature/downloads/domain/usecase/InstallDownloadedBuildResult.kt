package com.tomasrepcik.shipwing.feature.downloads.domain.usecase

enum class InstallDownloadedBuildResult {
    STARTED,
    REQUIRES_OLDER_BUILD_CONFIRMATION,
}
