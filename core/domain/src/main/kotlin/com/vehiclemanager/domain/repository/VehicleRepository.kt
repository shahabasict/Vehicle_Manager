package com.vehiclemanager.domain.repository

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.WriteOutcome
import kotlinx.coroutines.flow.Flow

data class CreatedVehicle(val id: String, val outcome: WriteOutcome)

interface VehicleRepository {
    /** Every status including ARCHIVED, sorted by name. Empty when signed out. */
    fun observeMyVehicles(): Flow<List<Vehicle>>

    /** Emits null when the vehicle is deleted or the user loses access. */
    fun observeVehicle(vehicleId: String): Flow<Vehicle?>

    suspend fun createVehicle(draft: VehicleDraft, inviteCode: String, owner: AppUser): CreatedVehicle
    suspend fun updateVehicle(vehicleId: String, draft: VehicleDraft): WriteOutcome

    /** Online only. */
    suspend fun findVehicleIdByInviteCode(code: String): String?

    /** Online only. */
    suspend fun joinVehicle(vehicleId: String, code: String, user: AppUser)

    /** Online only. Returns false when [newCode] is already taken. */
    suspend fun regenerateInviteCode(vehicleId: String, oldCode: String, newCode: String): Boolean

    suspend fun setMemberRole(vehicleId: String, uid: String, role: Role): WriteOutcome
    suspend fun removeMember(vehicleId: String, uid: String): WriteOutcome

    /** Online only. */
    suspend fun deleteVehicle(vehicleId: String, inviteCode: String)
}
