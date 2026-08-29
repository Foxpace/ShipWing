package com.tomasrepcik.shipwing.feature.notifications.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRules
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.StoreAppBuildNotificationPolicy
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class StoreAppBuildNotificationPolicyTest {
    private lateinit var settings: FakeSettingsRepository
    private lateinit var sut: StoreAppBuildNotificationPolicy

    @Before
    fun setUp() {
        settings = FakeSettingsRepository()
        sut = StoreAppBuildNotificationPolicy(settings)
    }

    @Test
    fun `Given an enabled track rule when notification policy is checked then publication is allowed`() = runTest {
        // GIVEN
        settings.storeAppNotificationRules.value =
            AppResult.Success(
                StoreAppNotificationRules(
                    trackRules = TrackNotificationRules(internal = NotificationStatus.ENABLED),
                ),
            )

        // WHEN
        val notificationPolicyResult = sut.allows(TestFixtures.notification(trackType = TrackType.INTERNAL))

        // THEN
        assertEquals(AppResult.Success(true), notificationPolicyResult)
        assertEquals(listOf(TestFixtures.storeAppPackageId), settings.observedStoreAppPackageIds)
    }

    @Test
    fun `Given a disabled track rule when notification policy is checked then publication is denied`() = runTest {
        // GIVEN
        settings.storeAppNotificationRules.value =
            AppResult.Success(
                StoreAppNotificationRules(
                    trackRules = TrackNotificationRules(production = NotificationStatus.DISABLED),
                ),
            )

        // WHEN
        val notificationPolicyResult = sut.allows(TestFixtures.notification(trackType = TrackType.PRODUCTION))

        // THEN
        assertEquals(AppResult.Success(false), notificationPolicyResult)
    }

    @Test
    fun `Given notification settings fail when policy is checked then the failure is preserved`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "settings unavailable"))
        settings.storeAppNotificationRules.value = failure

        // WHEN
        val notificationPolicyResult = sut.allows(TestFixtures.notification())

        // THEN
        assertEquals(failure, notificationPolicyResult)
    }

}
