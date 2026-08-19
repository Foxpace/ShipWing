package com.tomasrepcik.shipwing.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationPreferencesTest {
    @Test
    fun `Given notification preferences when encoded and decoded then every owned field round trips`() {
        // GIVEN
        val preferences = NotificationPreferences(
            internal = NotificationStatus.DISABLED,
            closed = NotificationStatus.ENABLED,
            open = NotificationStatus.DISABLED,
            production = NotificationStatus.ENABLED,
        )

        // WHEN
        val decoded = NotificationPreferences.decode(preferences.encode())

        // THEN
        assertEquals(preferences, decoded)
    }

    @Test
    fun `Given persisted notification statuses when decoded then every rule is preserved`() {
        // GIVEN
        val persisted = """{"internal":"ENABLED","closed":"DISABLED","open":"ENABLED","production":"DISABLED"}"""

        // WHEN
        val decoded = NotificationPreferences.decode(persisted)

        // THEN
        assertEquals(
            NotificationPreferences(
                internal = NotificationStatus.ENABLED,
                closed = NotificationStatus.DISABLED,
                open = NotificationStatus.ENABLED,
                production = NotificationStatus.DISABLED,
            ),
            decoded,
        )
    }
}
