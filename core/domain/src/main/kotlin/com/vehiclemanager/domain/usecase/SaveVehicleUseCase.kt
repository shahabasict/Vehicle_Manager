package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.logic.RegNumber
import com.vehiclemanager.domain.logic.Validators
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.CreatedVehicle
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

/** Creates a vehicle (vehicleId == null) or updates one. Normalizes and validates the draft first. */
class SaveVehicleUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(vehicleId: String?, draft: VehicleDraft): Result<CreatedVehicle> = runDomain {
        val user = auth.requireUser()
        val clean = draft.copy(name = draft.name.trim(), regNumber = RegNumber.normalize(draft.regNumber))
        val errors = Validators.vehicle(clean)
        if (errors.isNotEmpty()) throw DomainException.Validation(errors)
        if (vehicleId == null) {
            vehicles.createVehicle(clean, InviteCode.generate(), user)
        } else {
            val vehicle = vehicles.requireVehicle(vehicleId)
            if (!Permissions.canEditVehicle(vehicle.roleOf(user.uid))) throw DomainException.PermissionDenied
            CreatedVehicle(vehicleId, vehicles.updateVehicle(vehicleId, clean))
        }
    }
}
