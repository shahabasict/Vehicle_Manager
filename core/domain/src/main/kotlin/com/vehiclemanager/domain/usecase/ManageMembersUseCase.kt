package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

/** Owner-only member management. A vehicle must always keep at least one owner. */
class ManageMembersUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val auth: AuthRepository,
) {
    suspend fun changeRole(vehicleId: String, uid: String, role: Role): Result<WriteOutcome> = runDomain {
        val vehicle = vehicles.requireVehicle(vehicleId)
        if (!Permissions.canManageMembers(vehicle.roleOf(auth.requireUser().uid))) throw DomainException.PermissionDenied
        val target = vehicle.members.firstOrNull { it.uid == uid } ?: throw DomainException.NotFound
        if (target.role == Role.OWNER && role != Role.OWNER && vehicle.ownerCount == 1) throw DomainException.LastOwnerCannotLeave
        vehicles.setMemberRole(vehicleId, uid, role)
    }

    suspend fun remove(vehicleId: String, uid: String): Result<WriteOutcome> = runDomain {
        val vehicle = vehicles.requireVehicle(vehicleId)
        if (!Permissions.canManageMembers(vehicle.roleOf(auth.requireUser().uid))) throw DomainException.PermissionDenied
        val target = vehicle.members.firstOrNull { it.uid == uid } ?: throw DomainException.NotFound
        if (target.role == Role.OWNER && vehicle.ownerCount == 1) throw DomainException.LastOwnerCannotLeave
        vehicles.removeMember(vehicleId, uid)
    }
}
