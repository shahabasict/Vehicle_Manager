package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

class LeaveVehicleUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(vehicleId: String): Result<WriteOutcome> = runDomain {
        val user = auth.requireUser()
        val vehicle = vehicles.requireVehicle(vehicleId)
        val role = vehicle.roleOf(user.uid) ?: throw DomainException.NotFound
        if (role == Role.OWNER && vehicle.ownerCount == 1) throw DomainException.LastOwnerCannotLeave
        vehicles.removeMember(vehicleId, user.uid)
    }
}
