package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

/** Owner-only, online only. Deletes the vehicle with all its documents, logs and its invite. */
class DeleteVehicleUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(vehicleId: String): Result<Unit> = runDomain {
        val vehicle = vehicles.requireVehicle(vehicleId)
        if (!Permissions.canDelete(vehicle.roleOf(auth.requireUser().uid))) throw DomainException.PermissionDenied
        vehicles.deleteVehicle(vehicleId, vehicle.inviteCode)
    }
}
