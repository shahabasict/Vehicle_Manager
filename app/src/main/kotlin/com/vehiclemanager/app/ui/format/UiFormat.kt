package com.vehiclemanager.app.ui.format

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object UiFormat {
    private val dateFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val shortDateFormat = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    private val monthYearFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    fun date(d: LocalDate): String = d.format(dateFormat)
    fun shortDate(d: LocalDate): String = d.format(shortDateFormat)
    fun monthYear(m: YearMonth): String = m.format(monthYearFormat)

    fun relativeExpiry(daysLeft: Long): String = when {
        daysLeft > 1 -> "Expires in $daysLeft days"
        daysLeft == 1L -> "Expires tomorrow"
        daysLeft == 0L -> "Expires today"
        daysLeft == -1L -> "Expired yesterday"
        else -> "Expired ${-daysLeft} days ago"
    }

    fun initials(name: String): String =
        name.split(' ', '.', '_').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
}
