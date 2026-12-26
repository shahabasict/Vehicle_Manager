package com.vehiclemanager.domain.util

import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** Source of "now". Inject it instead of calling LocalDate.now() so logic stays testable. */
interface Clock {
    fun today(): LocalDate
    fun now(): Instant
}

class DefaultClock @Inject constructor() : Clock {
    override fun today(): LocalDate = LocalDate.now()
    override fun now(): Instant = Instant.now()
}
