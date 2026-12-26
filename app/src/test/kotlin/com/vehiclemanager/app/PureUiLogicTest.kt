package com.vehiclemanager.app

import com.vehiclemanager.app.reminders.ReminderText
import com.vehiclemanager.app.ui.components.toLocalDateUtc
import com.vehiclemanager.app.ui.components.toUtcMillis
import com.vehiclemanager.app.ui.format.UiFormat
import com.vehiclemanager.app.ui.vehicle.logs.groupByMonth
import com.vehiclemanager.domain.fake.TestData
import com.vehiclemanager.domain.model.LogCategory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class UiFormatTest {
    @Test fun dates() {
        assertEquals("05 Mar 2027", UiFormat.date(LocalDate.of(2027, 3, 5)))
        assertEquals("March 2027", UiFormat.monthYear(YearMonth.of(2027, 3)))
    }

    @Test fun relativeExpiry() {
        assertEquals("Expires in 78 days", UiFormat.relativeExpiry(78))
        assertEquals("Expires in 6 months", UiFormat.relativeExpiry(200))
        assertEquals("Expires in 12 years", UiFormat.relativeExpiry(4383))
        assertEquals("Expires tomorrow", UiFormat.relativeExpiry(1))
        assertEquals("Expires today", UiFormat.relativeExpiry(0))
        assertEquals("Expired yesterday", UiFormat.relativeExpiry(-1))
        assertEquals("Expired 3 days ago", UiFormat.relativeExpiry(-3))
    }

    @Test fun initials() {
        assertEquals("TA", UiFormat.initials("Test User A"))
        assertEquals("R", UiFormat.initials("Ravi"))
        assertEquals("?", UiFormat.initials(" "))
    }

    @Test fun datePickerConversionNeverShiftsTheDay() {
        val first = LocalDate.of(2026, 3, 1)
        assertEquals(first, first.toUtcMillis().toLocalDateUtc())
        assertEquals(LocalDate.of(1969, 12, 31), (-1L).toLocalDateUtc())
    }
}

class ReminderTextTest {
    @Test fun titles() {
        assertEquals("Insurance expires in 7 days", ReminderText.title("Insurance", 7))
        assertEquals("PUCC expires tomorrow", ReminderText.title("PUCC", 1))
        assertEquals("Road tax expires today", ReminderText.title("Road tax", 0))
        assertEquals("Road tax expired yesterday", ReminderText.title("Road tax", -1))
        assertEquals("Road tax expired 5 days ago", ReminderText.title("Road tax", -5))
    }

    @Test fun body() {
        assertEquals("Test Swift · KL01AA0001 · valid until 05 Mar 2027", ReminderText.body("Test Swift", "KL01AA0001", LocalDate.of(2027, 3, 5)))
    }
}

class LogGroupingTest {
    private val logs = listOf(
        TestData.log(id = "1", category = LogCategory.WASH, performedAt = LocalDate.of(2026, 5, 20), costPaise = 300),
        TestData.log(id = "2", category = LogCategory.SERVICE, performedAt = LocalDate.of(2026, 5, 2), costPaise = 1000),
        TestData.log(id = "3", category = LogCategory.SERVICE, performedAt = LocalDate.of(2026, 3, 9), costPaise = 500),
    )

    @Test fun groupsNewestMonthFirstWithTotals() {
        val groups = groupByMonth(logs, null)
        assertEquals(listOf(YearMonth.of(2026, 5), YearMonth.of(2026, 3)), groups.map { it.month })
        assertEquals(1300, groups[0].totalPaise)
        assertEquals(listOf("1", "2"), groups[0].logs.map { it.id })
    }

    @Test fun filterDropsMonthsWithoutMatches() {
        val groups = groupByMonth(logs, LogCategory.WASH)
        assertEquals(1, groups.size)
        assertEquals(300, groups.single().totalPaise)
    }
}
