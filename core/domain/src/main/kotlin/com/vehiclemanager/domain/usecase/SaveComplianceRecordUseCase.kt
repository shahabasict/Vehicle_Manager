package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.logic.Validators
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import javax.inject.Inject

class SaveComplianceRecordUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val compliance: ComplianceRepository,
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(vehicleId: String, draft: ComplianceDraft, existing: ComplianceRecord?): Result<WriteOutcome> =
        runDomain {
            val user = auth.requireUser()
            val vehicle = vehicles.requireVehicle(vehicleId)
            val role = vehicle.roleOf(user.uid)
            val allowed = if (existing == null) Permissions.canAddEntries(role)
            else Permissions.canEditEntry(role, existing.createdByUid, user.uid)
            if (!allowed) throw DomainException.PermissionDenied

            val clean = draft.copy(referenceNo = draft.referenceNo.trim(), provider = draft.provider.trim(), notes = draft.notes.trim())
            val errors = Validators.compliance(clean, vehicle.fuelType)
            if (errors.isNotEmpty()) throw DomainException.Validation(errors)

            if (existing == null) compliance.addRecord(vehicleId, clean, user)
            else compliance.updateRecord(vehicleId, existing.id, clean)
        }
}
