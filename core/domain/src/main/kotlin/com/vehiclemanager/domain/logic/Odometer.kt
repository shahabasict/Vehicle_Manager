package com.vehiclemanager.domain.logic

object Odometer {
    const val MAX_KM = 2_000_000L

    fun parse(input: String): Long? {
        val s = input.trim().replace(",", "")
        if (s.isEmpty() || s.length > 7 || !s.all { it.isDigit() }) return null
        return s.toLong().takeIf { it in 0..MAX_KM }
    }

    fun format(km: Long): String = IndianNumberFormat.group(km) + " km"

    /** The vehicle's new odometer if this entry's reading is higher than the current one, else null. */
    fun newVehicleOdometer(current: Long, entryKm: Long?): Long? = entryKm?.takeIf { it > current }
}
