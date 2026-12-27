package com.tomasrepcik.shipwing.testing

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class TestClock(var now: Instant = Instant.parse("2026-09-06T12:00:00Z")) : Clock() {
    constructor(epochMillis: Long) : this(Instant.ofEpochMilli(epochMillis))

    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
}
