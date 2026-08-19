package com.tomasrepcik.shipwing.feature.notifications.domain

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.notifications.domain.model.NewBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationLedger
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.NewBuildNotificationPolicy
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.ProcessNewBuildNotificationsUseCase
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ProcessNewBuildNotificationsUseCaseTest {
    private lateinit var source: RecordingSource
    private lateinit var ledger: RecordingLedger
    private lateinit var publisher: RecordingPublisher
    private lateinit var sut: ProcessNewBuildNotificationsUseCase

    @Before
    fun setUp() {
        source = RecordingSource(NOTIFICATION)
        ledger = RecordingLedger()
        publisher = RecordingPublisher()
        sut = ProcessNewBuildNotificationsUseCase(
            source,
            ledger,
            NewBuildNotificationPolicy(FakeSettingsRepository()),
            publisher,
        )
    }

    @Test
    fun `Given duplicate allowed builds when notifications run then one is published and marked handled`() = runTest {
        // GIVEN
        val duplicateKeys = listOf(KEY, KEY)

        // WHEN
        val result = sut.notifyNewBuilds(duplicateKeys)

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf(KEY), source.loaded)
        assertEquals(listOf(KEY), ledger.marked)
        assertEquals(1, publisher.published.size)
    }

    @Test
    fun `Given an already handled build when notifications run then loading and publication are skipped`() = runTest {
        // GIVEN
        ledger.handled += KEY

        // WHEN
        val result = sut.notifyNewBuilds(listOf(KEY))

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertEquals(emptyList<ReleaseKey>(), source.loaded)
        assertEquals(emptyList<ReleaseKey>(), ledger.marked)
        assertEquals(0, publisher.published.size)
    }

    private class RecordingSource(
        private val value: NewBuildNotification,
    ) : NewBuildNotificationSource {
        val loaded = mutableListOf<ReleaseKey>()

        override suspend fun notification(key: ReleaseKey): AppResult<NewBuildNotification?> {
            loaded += key
            return AppResult.Success(value)
        }
    }

    private class RecordingLedger(
        val handled: MutableSet<ReleaseKey> = mutableSetOf(),
    ) : NewBuildNotificationLedger {
        val marked = mutableListOf<ReleaseKey>()

        override suspend fun wasHandled(key: ReleaseKey): AppResult<Boolean> = AppResult.Success(key in handled)

        override suspend fun markHandled(key: ReleaseKey): AppResult<Unit> {
            handled += key
            marked += key
            return AppResult.Success(Unit)
        }
    }

    private class RecordingPublisher : NewBuildNotificationPublisher {
        val published = mutableListOf<NewBuildNotification>()

        override fun createChannel(): AppResult<Unit> = AppResult.Success(Unit)

        override fun publish(notification: NewBuildNotification): AppResult<Unit> {
            published += notification
            return AppResult.Success(Unit)
        }
    }

    private companion object {
        val NOTIFICATION = TestFixtures.notification()
        val KEY = NOTIFICATION.key
    }
}
