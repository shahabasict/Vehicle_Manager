package com.vehiclemanager.domain.fake

import com.vehiclemanager.domain.util.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class FixedClock(var today: LocalDate = LocalDate.of(2026, 6, 15)) : Clock {
    override fun today(): LocalDate = today
    override fun now(): Instant = today.atStartOfDay().toInstant(ZoneOffset.UTC)
}
