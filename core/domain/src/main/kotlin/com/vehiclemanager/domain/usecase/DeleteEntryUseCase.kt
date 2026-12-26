package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

/** Only owners delete logs and documents. */
class DeleteEntryUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val logs: LogRepository,
    private val compliance: ComplianceRepository,
    private val auth: AuthRepository,
) {
    suspend fun log(vehicleId: String, logId: String): Result<WriteOutcome> = runDomain {
        requireOwner(vehicleId)
        logs.deleteLog(vehicleId, logId)
    }

    suspend fun compliance(vehicleId: String, recordId: String): Result<WriteOutcome> = runDomain {
        requireOwner(vehicleId)
        compliance.deleteRecord(vehicleId, recordId)
    }

    private suspend fun requireOwner(vehicleId: String) {
        val user = auth.requireUser()
        if (!Permissions.canDelete(vehicles.requireVehicle(vehicleId).roleOf(user.uid))) throw DomainException.PermissionDenied
    }
}
