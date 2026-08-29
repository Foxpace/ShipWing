package com.tomasrepcik.shipwing.feature.notifications.domain

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.PublishedBuildNotificationRepository
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.StoreAppBuildNotificationPolicy
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.NotifyAboutStoreAppBuildsUseCase
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class NotifyAboutStoreAppBuildsUseCaseTest {
    private lateinit var source: RecordingSource
    private lateinit var ledger: RecordingLedger
    private lateinit var publisher: RecordingPublisher
    private lateinit var sut: NotifyAboutStoreAppBuildsUseCase

    @Before
    fun setUp() {
        source = RecordingSource(NOTIFICATION)
        ledger = RecordingLedger()
        publisher = RecordingPublisher()
        sut = NotifyAboutStoreAppBuildsUseCase(
            source,
            ledger,
            StoreAppBuildNotificationPolicy(FakeSettingsRepository()),
            publisher,
        )
    }

    @Test
    fun `Given duplicate allowed builds when notifications run then one is published and marked handled`() = runTest {
        // GIVEN
        val duplicateKeys = listOf(KEY, KEY)

        // WHEN
        val notificationResult = sut(duplicateKeys)

        // THEN
        assertEquals(AppResult.Success(Unit), notificationResult)
        assertEquals(listOf(KEY), source.loaded)
        assertEquals(listOf(KEY), ledger.marked)
        assertEquals(1, publisher.published.size)
    }

    @Test
    fun `Given an already handled build when notifications run then loading and publication are skipped`() = runTest {
        // GIVEN
        ledger.handled += KEY

        // WHEN
        val notificationResult = sut(listOf(KEY))

        // THEN
        assertEquals(AppResult.Success(Unit), notificationResult)
        assertEquals(emptyList<StoreAppBuildId>(), source.loaded)
        assertEquals(emptyList<StoreAppBuildId>(), ledger.marked)
        assertEquals(0, publisher.published.size)
    }

    private class RecordingSource(
        private val storeAppBuildNotification: StoreAppBuildNotification,
    ) : StoreAppBuildNotificationSource {
        val loaded = mutableListOf<StoreAppBuildId>()

        override suspend fun notification(key: StoreAppBuildId): AppResult<StoreAppBuildNotification?> {
            loaded += key
            return AppResult.Success(storeAppBuildNotification)
        }
    }

    private class RecordingLedger(
        val handled: MutableSet<StoreAppBuildId> = mutableSetOf(),
    ) : PublishedBuildNotificationRepository {
        val marked = mutableListOf<StoreAppBuildId>()

        override suspend fun wasHandled(key: StoreAppBuildId): AppResult<Boolean> = AppResult.Success(key in handled)

        override suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit> {
            handled += key
            marked += key
            return AppResult.Success(Unit)
        }
    }

    private class RecordingPublisher : StoreAppBuildNotificationPublisher {
        val published = mutableListOf<StoreAppBuildNotification>()

        override fun createChannel(): AppResult<Unit> = AppResult.Success(Unit)

        override fun publish(notification: StoreAppBuildNotification): AppResult<Unit> {
            published += notification
            return AppResult.Success(Unit)
        }
    }

    private companion object {
        val NOTIFICATION = TestFixtures.notification()
        val KEY = NOTIFICATION.key
    }
}
