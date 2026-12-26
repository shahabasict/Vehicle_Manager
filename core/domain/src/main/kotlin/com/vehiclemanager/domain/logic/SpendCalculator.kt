package com.vehiclemanager.domain.logic

import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.Vehicle

data class SpendSummary(
    val year: Int,
    val totalPaise: Long,
    /** All 4 categories, in enum order. */
    val byCategory: Map<LogCategory, Long>,
    /** 12 values, January first. */
    val byMonth: List<Long>,
    val entryCount: Int,
)

data class VehicleSpend(val vehicleId: String, val vehicleName: String, val regNumber: String, val totalPaise: Long)

data class GarageSpendSummary(
    val year: Int,
    val totalPaise: Long,
    /** Sorted by total, highest first. Includes vehicles with no spend. */
    val byVehicle: List<VehicleSpend>,
    val byCategory: Map<LogCategory, Long>,
    val entryCount: Int,
) {
    companion object {
        fun empty(year: Int) = GarageSpendSummary(year, 0, emptyList(), LogCategory.entries.associateWith { 0L }, 0)
    }
}

object SpendCalculator {
    fun forVehicle(logs: List<LogEntry>, year: Int): SpendSummary {
        val inYear = logs.filter { it.performedAt.year == year }
        return SpendSummary(
            year = year,
            totalPaise = inYear.sumOf { it.costPaise },
            byCategory = LogCategory.entries.associateWith { c -> inYear.filter { it.category == c }.sumOf { it.costPaise } },
            byMonth = (1..12).map { m -> inYear.filter { it.performedAt.monthValue == m }.sumOf { it.costPaise } },
            entryCount = inYear.size,
        )
    }

    fun forGarage(vehicles: List<Vehicle>, logsByVehicle: Map<String, List<LogEntry>>, year: Int): GarageSpendSummary {
        val perVehicle = vehicles.map { v -> v to forVehicle(logsByVehicle[v.id].orEmpty(), year) }
        val byVehicle = perVehicle
            .map { (v, s) -> VehicleSpend(v.id, v.name, v.regNumber, s.totalPaise) }
            .sortedWith(compareByDescending<VehicleSpend> { it.totalPaise }.thenBy { it.vehicleName.lowercase() })
        return GarageSpendSummary(
            year = year,
            totalPaise = byVehicle.sumOf { it.totalPaise },
            byVehicle = byVehicle,
            byCategory = LogCategory.entries.associateWith { c -> perVehicle.sumOf { it.second.byCategory.getValue(c) } },
            entryCount = perVehicle.sumOf { it.second.entryCount },
        )
    }

    /** Years that have logs, plus the current year, newest first. */
    fun availableYears(logs: List<LogEntry>, currentYear: Int): List<Int> =
        (logs.map { it.performedAt.year } + currentYear).distinct().sortedDescending()
}
