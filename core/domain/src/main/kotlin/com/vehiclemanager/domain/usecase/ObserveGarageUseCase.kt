package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.ComplianceEvaluator
import com.vehiclemanager.domain.logic.VehicleHealth
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.ComplianceStatus
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.util.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

data class VehicleCardData(val vehicle: Vehicle, val myRole: Role?, val health: VehicleHealth)

data class AttentionItem(
    val vehicleId: String,
    val vehicleName: String,
    val regNumber: String,
    val docType: DocType,
    val validUntil: LocalDate,
    val daysLeft: Long,
    val status: ComplianceStatus,
)

data class GarageOverview(val cards: List<VehicleCardData>, val attention: List<AttentionItem>)

/** Home screen data: every vehicle with its document health, plus documents that need attention. */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveGarageUseCase @Inject constructor(
    private val auth: AuthRepository,
    private val vehicles: VehicleRepository,
    private val compliance: ComplianceRepository,
    private val clock: Clock,
) {
    operator fun invoke(): Flow<GarageOverview> {
        val myVehicles = vehicles.observeMyVehicles()
        // Re-subscribe to document listeners only when the set of vehicles changes, not on every vehicle edit.
        val recordsByVehicle: Flow<Map<String, List<ComplianceRecord>>> = myVehicles
            .map { list -> list.map { it.id } }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids.isEmpty()) flowOf(emptyMap())
                else combine(ids.map { id -> compliance.observeRecords(id).map { id to it } }) { it.toMap() }
            }
        return combine(auth.currentUser, myVehicles, recordsByVehicle) { user, list, records ->
            build(user?.uid, list, records, clock.today())
        }
    }

    private fun build(
        uid: String?,
        list: List<Vehicle>,
        records: Map<String, List<ComplianceRecord>>,
        today: LocalDate,
    ): GarageOverview {
        val cards = list.map { v ->
            VehicleCardData(v, uid?.let(v::roleOf), ComplianceEvaluator.summarize(v.fuelType, records[v.id].orEmpty(), today))
        }
        val attention = cards
            .filter { it.vehicle.status != VehicleStatus.ARCHIVED }
            .flatMap { card ->
                card.health.items.mapNotNull { item ->
                    val current = item.current ?: return@mapNotNull null
                    val status = item.status ?: return@mapNotNull null
                    if (status == ComplianceStatus.VALID) return@mapNotNull null
                    AttentionItem(card.vehicle.id, card.vehicle.name, card.vehicle.regNumber, item.docType,
                        current.validUntil, item.daysLeft ?: 0, status)
                }
            }
            .sortedBy { it.daysLeft }
        return GarageOverview(cards, attention)
    }
}
