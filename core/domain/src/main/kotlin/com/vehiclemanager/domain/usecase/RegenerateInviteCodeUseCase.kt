package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

/** Owner-only, online only. Returns the new code; the old one stops working. */
class RegenerateInviteCodeUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(vehicleId: String): Result<String> = runDomain {
        val vehicle = vehicles.requireVehicle(vehicleId)
        if (!Permissions.canSeeInviteCode(vehicle.roleOf(auth.requireUser().uid))) throw DomainException.PermissionDenied
        repeat(MAX_TRIES) {
            val code = InviteCode.generate()
            if (code != vehicle.inviteCode && vehicles.regenerateInviteCode(vehicleId, vehicle.inviteCode, code)) {
                return@runDomain code
            }
        }
        throw DomainException.Unknown("Couldn't create a new code. Try again.")
    }

    private companion object { const val MAX_TRIES = 3 }
}
