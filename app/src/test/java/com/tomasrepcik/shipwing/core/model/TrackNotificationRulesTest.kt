package com.tomasrepcik.shipwing.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackNotificationRulesTest {
    @Test
    fun `Given track notification rules when encoded and decoded then every owned field round trips`() {
        // GIVEN
        val trackRules = TrackNotificationRules(
            internal = NotificationStatus.DISABLED,
            closed = NotificationStatus.ENABLED,
            open = NotificationStatus.DISABLED,
            production = NotificationStatus.ENABLED,
        )

        // WHEN
        val decoded = TrackNotificationRules.decode(trackRules.encode())

        // THEN
        assertEquals(trackRules, decoded)
    }

    @Test
    fun `Given persisted notification statuses when decoded then every rule is preserved`() {
        // GIVEN
        val persisted = """{"internal":"ENABLED","closed":"DISABLED","open":"ENABLED","production":"DISABLED"}"""

        // WHEN
        val decoded = TrackNotificationRules.decode(persisted)

        // THEN
        assertEquals(
            TrackNotificationRules(
                internal = NotificationStatus.ENABLED,
                closed = NotificationStatus.DISABLED,
                open = NotificationStatus.ENABLED,
                production = NotificationStatus.DISABLED,
            ),
            decoded,
        )
    }
}
