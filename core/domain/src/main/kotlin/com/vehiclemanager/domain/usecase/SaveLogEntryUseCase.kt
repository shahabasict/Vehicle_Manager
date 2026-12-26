package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.logic.Odometer
import com.vehiclemanager.domain.logic.Permissions
import com.vehiclemanager.domain.logic.Validators
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.util.Clock
import javax.inject.Inject

/** Saves a log; a higher odometer reading also raises the vehicle's odometer (same batch in the repository). */
class SaveLogEntryUseCase @Inject constructor(
    private val vehicles: VehicleRepository,
    private val logs: LogRepository,
    private val auth: AuthRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(vehicleId: String, draft: LogDraft, existing: LogEntry?): Result<WriteOutcome> = runDomain {
        val user = auth.requireUser()
        val vehicle = vehicles.requireVehicle(vehicleId)
        val role = vehicle.roleOf(user.uid)
        val allowed = if (existing == null) Permissions.canAddEntries(role)
        else Permissions.canEditEntry(role, existing.loggedByUid, user.uid)
        if (!allowed) throw DomainException.PermissionDenied

        val clean = draft.copy(title = draft.title.trim(), vendor = draft.vendor.trim(), notes = draft.notes.trim())
        val errors = Validators.log(clean, clock.today())
        if (errors.isNotEmpty()) throw DomainException.Validation(errors)

        val newOdometer = Odometer.newVehicleOdometer(vehicle.odometerKm, clean.odometerKm)
        if (existing == null) logs.addLog(vehicleId, clean, user, newOdometer)
        else logs.updateLog(vehicleId, existing.id, clean, newOdometer)
    }
}
