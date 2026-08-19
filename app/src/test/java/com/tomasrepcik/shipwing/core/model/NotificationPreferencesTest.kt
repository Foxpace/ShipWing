package com.tomasrepcik.shipwing.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationPreferencesTest {
    @Test
    fun `Given notification preferences when encoded and decoded then every owned field round trips`() {
        // GIVEN
        val preferences = NotificationPreferences(
            internal = false,
            closed = true,
            open = false,
            production = true,
        )

        // WHEN
        val decoded = NotificationPreferences.decode(preferences.encode())

        // THEN
        assertEquals(preferences, decoded)
    }

    @Test
    fun `Given the existing persisted JSON shape when decoded then its notification flags are preserved`() {
        // GIVEN
        val persisted = """{"internal":true,"closed":false,"open":true,"production":false}"""

        // WHEN
        val decoded = NotificationPreferences.decode(persisted)

        // THEN
        assertEquals(
            NotificationPreferences(internal = true, closed = false, open = true, production = false),
            decoded,
        )
    }
}
