package com.vehiclemanager.domain.fake

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Member
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.CreatedVehicle
import com.vehiclemanager.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** In-memory VehicleRepository that behaves like the Firestore one, including membership filtering. */
class FakeVehicleRepository(private val auth: FakeAuthRepository) : VehicleRepository {
    val vehicles = MutableStateFlow<Map<String, Vehicle>>(emptyMap())
    val codes = mutableMapOf<String, String>()
    val calls = mutableListOf<String>()
    var failWith: DomainException? = null
    /** Error to throw only from flows (simulates a failing listener). */
    var flowError: Throwable? = null
    var nextOutcome: WriteOutcome = WriteOutcome.SYNCED
    /** How many upcoming regenerateInviteCode calls should report "code taken". */
    var regenerateFailures = 0
    private var nextId = 1

    fun put(vararg list: Vehicle) {
        vehicles.value = vehicles.value + list.associateBy { it.id }
        list.forEach { codes[it.inviteCode] = it.id }
    }

    private fun record(name: String) { calls += name; failWith?.let { throw it } }

    override fun observeMyVehicles(): Flow<List<Vehicle>> = combine(auth.currentUser, vehicles) { user, map ->
        flowError?.let { throw it }
        if (user == null) emptyList() else map.values.filter { v -> v.members.any { it.uid == user.uid } }.sortedBy { it.name.lowercase() }
    }

    override fun observeVehicle(vehicleId: String): Flow<Vehicle?> = combine(auth.currentUser, vehicles) { user, map ->
        map[vehicleId]?.takeIf { v -> user != null && v.members.any { it.uid == user.uid } }
    }

    override suspend fun createVehicle(draft: VehicleDraft, inviteCode: String, owner: AppUser): CreatedVehicle {
        record("createVehicle")
        val id = "v${nextId++}"
        put(Vehicle(id, draft.name, draft.regNumber, draft.category, draft.fuelType, draft.odometerKm, draft.status,
            inviteCode, listOf(Member(owner.uid, owner.displayName, Role.OWNER)), owner.uid))
        return CreatedVehicle(id, nextOutcome)
    }

    override suspend fun updateVehicle(vehicleId: String, draft: VehicleDraft): WriteOutcome {
        record("updateVehicle")
        update(vehicleId) { it.copy(name = draft.name, regNumber = draft.regNumber, category = draft.category,
            fuelType = draft.fuelType, odometerKm = draft.odometerKm, status = draft.status) }
        return nextOutcome
    }

    override suspend fun findVehicleIdByInviteCode(code: String): String? { record("findVehicleIdByInviteCode"); return codes[code] }

    override suspend fun joinVehicle(vehicleId: String, code: String, user: AppUser) {
        record("joinVehicle")
        update(vehicleId) { it.copy(members = it.members + Member(user.uid, user.displayName, Role.CONTRIBUTOR)) }
    }

    override suspend fun regenerateInviteCode(vehicleId: String, oldCode: String, newCode: String): Boolean {
        record("regenerateInviteCode")
        if (regenerateFailures > 0) { regenerateFailures--; return false }
        if (codes.containsKey(newCode)) return false
        codes.remove(oldCode); codes[newCode] = vehicleId
        update(vehicleId) { it.copy(inviteCode = newCode) }
        return true
    }

    override suspend fun setMemberRole(vehicleId: String, uid: String, role: Role): WriteOutcome {
        record("setMemberRole")
        update(vehicleId) { v -> v.copy(members = v.members.map { if (it.uid == uid) it.copy(role = role) else it }) }
        return nextOutcome
    }

    override suspend fun removeMember(vehicleId: String, uid: String): WriteOutcome {
        record("removeMember")
        update(vehicleId) { v -> v.copy(members = v.members.filterNot { it.uid == uid }) }
        return nextOutcome
    }

    override suspend fun deleteVehicle(vehicleId: String, inviteCode: String) {
        record("deleteVehicle")
        codes.remove(inviteCode)
        vehicles.value = vehicles.value - vehicleId
    }

    private fun update(id: String, change: (Vehicle) -> Vehicle) {
        val v = vehicles.value[id] ?: throw DomainException.NotFound
        vehicles.value = vehicles.value + (id to change(v))
    }
}
