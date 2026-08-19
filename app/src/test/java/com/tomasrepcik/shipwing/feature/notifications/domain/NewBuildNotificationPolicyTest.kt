package com.tomasrepcik.shipwing.feature.notifications.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.NewBuildNotificationPolicy
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class NewBuildNotificationPolicyTest {
    private lateinit var settings: FakeSettingsRepository
    private lateinit var sut: NewBuildNotificationPolicy

    @Before
    fun setUp() {
        settings = FakeSettingsRepository()
        sut = NewBuildNotificationPolicy(settings)
    }

    @Test
    fun `Given an enabled track rule when notification policy is checked then publication is allowed`() = runTest {
        // GIVEN
        settings.notifications.value =
            AppResult.Success(
                ApplicationNotificationPreferences(
                    rules = NotificationPreferences(internal = NotificationStatus.ENABLED),
                ),
            )

        // WHEN
        val result = sut.allows(TestFixtures.notification(trackType = TrackType.INTERNAL))

        // THEN
        assertEquals(AppResult.Success(true), result)
        assertEquals(listOf(TestFixtures.identity), settings.observedNotificationIdentities)
    }

    @Test
    fun `Given a disabled track rule when notification policy is checked then publication is denied`() = runTest {
        // GIVEN
        settings.notifications.value =
            AppResult.Success(
                ApplicationNotificationPreferences(
                    rules = NotificationPreferences(production = NotificationStatus.DISABLED),
                ),
            )

        // WHEN
        val result = sut.allows(TestFixtures.notification(trackType = TrackType.PRODUCTION))

        // THEN
        assertEquals(AppResult.Success(false), result)
    }

    @Test
    fun `Given notification settings fail when policy is checked then the failure is preserved`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "settings unavailable"))
        settings.notifications.value = failure

        // WHEN
        val result = sut.allows(TestFixtures.notification())

        // THEN
        assertEquals(failure, result)
    }

}
