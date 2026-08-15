package com.tomasrepcik.shipwing.feature.notifications.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ReleaseKey

interface NewBuildNotifier {
    suspend fun notifyNewBuilds(releases: List<ReleaseKey>): AppResult<Unit>
}
