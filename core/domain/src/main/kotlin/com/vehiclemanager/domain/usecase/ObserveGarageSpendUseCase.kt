package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.GarageSpendSummary
import com.vehiclemanager.domain.logic.SpendCalculator
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Spending across every vehicle the user can see (archived ones included). */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveGarageSpendUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val logs: LogRepository,
) {
    operator fun invoke(year: Int): Flow<GarageSpendSummary> = allLogs().map { (list, byVehicle) ->
        if (list.isEmpty()) GarageSpendSummary.empty(year) else SpendCalculator.forGarage(list, byVehicle, year)
    }

    /** Years that have any log, plus [currentYear], newest first. */
    fun years(currentYear: Int): Flow<List<Int>> = allLogs().map { (_, byVehicle) ->
        SpendCalculator.availableYears(byVehicle.values.flatten(), currentYear)
    }

    private fun allLogs(): Flow<Pair<List<Vehicle>, Map<String, List<LogEntry>>>> =
        vehicles.observeMyVehicles().flatMapLatest { list ->
            if (list.isEmpty()) flowOf(list to emptyMap())
            else combine(list.map { v -> logs.observeLogs(v.id).map { v.id to it } }) { list to it.toMap() }
        }
}
