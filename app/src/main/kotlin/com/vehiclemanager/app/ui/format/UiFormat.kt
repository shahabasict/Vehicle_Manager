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
        daysLeft >= 730 -> "Expires in ${daysLeft / 365} years"
        daysLeft > 90 -> "Expires in ${daysLeft / 30} months"
        daysLeft > 1 -> "Expires in $daysLeft days"
        daysLeft == 1L -> "Expires tomorrow"
        daysLeft == 0L -> "Expires today"
        daysLeft == -1L -> "Expired yesterday"
        else -> "Expired ${-daysLeft} days ago"
    }

    /** First letters of the first and last words: "Test User A" → "TA". */
    fun initials(name: String): String {
        val words = name.split(' ', '.', '_').filter { it.isNotBlank() }
        return when {
            words.isEmpty() -> "?"
            words.size == 1 -> words[0].first().uppercase()
            else -> "${words.first().first()}${words.last().first()}".uppercase()
        }
    }
}
