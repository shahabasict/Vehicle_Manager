package com.vehiclemanager.app.reminders

import com.vehiclemanager.app.ui.format.UiFormat
import java.time.LocalDate

object ReminderText {
    fun title(docLabel: String, daysLeft: Long): String = when {
        daysLeft > 1 -> "$docLabel expires in $daysLeft days"
        daysLeft == 1L -> "$docLabel expires tomorrow"
        daysLeft == 0L -> "$docLabel expires today"
        daysLeft == -1L -> "$docLabel expired yesterday"
        else -> "$docLabel expired ${-daysLeft} days ago"
    }

    fun body(vehicleName: String, regNumber: String, validUntil: LocalDate): String =
        "$vehicleName · $regNumber · valid until ${UiFormat.date(validUntil)}"
}
