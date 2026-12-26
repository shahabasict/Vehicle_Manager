package com.vehiclemanager.app.ui.vehicle.logs

import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogEntry
import java.time.YearMonth

data class MonthGroup(val month: YearMonth, val totalPaise: Long, val logs: List<LogEntry>)

/** Filters by category (null = all) and groups by month, newest month first, keeping the input order inside. */
fun groupByMonth(logs: List<LogEntry>, filter: LogCategory?): List<MonthGroup> =
    logs.filter { filter == null || it.category == filter }
        .groupBy { YearMonth.from(it.performedAt) }
        .toSortedMap(compareByDescending { it })
        .map { (month, list) -> MonthGroup(month, list.sumOf { it.costPaise }, list) }
