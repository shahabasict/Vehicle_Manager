package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Joins a vehicle with an invite code (online only). Returns the vehicle id; already-members just get the id back. */
class JoinVehicleUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(rawCode: String): Result<String> = runDomain {
        val user = auth.requireUser()
        val code = InviteCode.normalize(rawCode)
        if (!InviteCode.isValid(code)) throw DomainException.InvalidInviteCode
        val vehicleId = vehicles.findVehicleIdByInviteCode(code) ?: throw DomainException.InvalidInviteCode
        if (vehicles.observeMyVehicles().first().none { it.id == vehicleId }) {
            try {
                vehicles.joinVehicle(vehicleId, code, user)
            } catch (e: DomainException.PermissionDenied) {
                // The rules reject a join by an existing member; the local list may just have been stale.
                vehicles.observeVehicle(vehicleId).first() ?: throw e
            }
        }
        vehicleId
    }
}
