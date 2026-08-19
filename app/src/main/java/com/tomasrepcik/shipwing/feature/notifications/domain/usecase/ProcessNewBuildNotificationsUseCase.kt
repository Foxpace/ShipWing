package com.tomasrepcik.shipwing.feature.notifications.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationLedger
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotifier

class ProcessNewBuildNotificationsUseCase(
    private val source: NewBuildNotificationSource,
    private val ledger: NewBuildNotificationLedger,
    private val policy: NewBuildNotificationPolicy,
    private val publisher: NewBuildNotificationPublisher,
) : NewBuildNotifier {
    override suspend fun notifyNewBuilds(releases: List<ReleaseKey>): AppResult<Unit> =
        publisher.createChannel().then { processAll(releases.distinct()) }

    private suspend fun processAll(releases: List<ReleaseKey>): AppResult<Unit> {
        for (key in releases.distinct()) {
            val result = ledger.wasHandled(key).then { handled ->
                if (handled) AppResult.Success(Unit) else process(key)
            }
            if (result is AppResult.Failure) return result
        }
        return AppResult.Success(Unit)
    }

    private suspend fun process(key: ReleaseKey): AppResult<Unit> = source.notification(key).then { notification ->
        val publication = if (notification == null) {
            AppResult.Success(Unit)
        } else {
            policy.allows(notification).then { allowed ->
                if (allowed) publisher.publish(notification) else AppResult.Success(Unit)
            }
        }
        publication.then { ledger.markHandled(key) }
    }
}

private suspend inline fun <T, R> AppResult<T>.then(
    crossinline transform: suspend (T) -> AppResult<R>,
): AppResult<R> = when (this) {
    is AppResult.Success -> transform(value)
    is AppResult.Failure -> this
}
