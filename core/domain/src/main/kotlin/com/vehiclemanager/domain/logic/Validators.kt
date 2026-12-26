package com.vehiclemanager.domain.logic

import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.ValidationError
import com.vehiclemanager.domain.model.VehicleDraft
import java.time.LocalDate

/** Each function returns the list of problems; empty means valid. Limits match firestore.rules. */
object Validators {
    fun vehicle(d: VehicleDraft): List<ValidationError> = buildList {
        val name = d.name.trim()
        when {
            name.isEmpty() -> add(ValidationError(Field.NAME, "Enter a name"))
            name.length > 40 -> add(ValidationError(Field.NAME, "Use 40 characters or fewer"))
        }
        if (!RegNumber.isValid(RegNumber.normalize(d.regNumber))) {
            add(ValidationError(Field.REG_NUMBER, "Use letters and digits, e.g. KL01AB1234"))
        }
        if (d.odometerKm !in 0..Odometer.MAX_KM) {
            add(ValidationError(Field.ODOMETER, "Enter a reading up to 20,00,000 km"))
        }
    }

    fun log(d: LogDraft, today: LocalDate): List<ValidationError> = buildList {
        val title = d.title.trim()
        when {
            title.isEmpty() -> add(ValidationError(Field.TITLE, "Describe what was done"))
            title.length > 60 -> add(ValidationError(Field.TITLE, "Use 60 characters or fewer"))
        }
        if (d.performedAt.isAfter(today)) add(ValidationError(Field.DATE, "Date can't be in the future"))
        if (d.odometerKm != null && d.odometerKm !in 0..Odometer.MAX_KM) {
            add(ValidationError(Field.ODOMETER, "Enter a reading up to 20,00,000 km"))
        }
        if (d.costPaise !in 0..Money.MAX_PAISE) add(ValidationError(Field.AMOUNT, "Enter a valid amount"))
        if (d.vendor.trim().length > 60) add(ValidationError(Field.VENDOR, "Use 60 characters or fewer"))
        if (d.notes.trim().length > 500) add(ValidationError(Field.NOTES, "Use 500 characters or fewer"))
    }

    fun compliance(d: ComplianceDraft, fuel: FuelType): List<ValidationError> = buildList {
        if (d.docType == DocType.PUCC && fuel == FuelType.ELECTRIC) {
            add(ValidationError(Field.DOC_TYPE, "PUCC isn't needed for electric vehicles"))
        }
        val until = d.validUntil
        if (until == null) {
            add(ValidationError(Field.VALID_UNTIL, "Choose the expiry date"))
        } else if (d.validFrom != null && d.validFrom.isAfter(until)) {
            add(ValidationError(Field.VALID_FROM, "Must be before the expiry date"))
        }
        if (d.referenceNo.trim().length > 40) add(ValidationError(Field.REFERENCE, "Use 40 characters or fewer"))
        if (d.provider.trim().length > 60) add(ValidationError(Field.PROVIDER, "Use 60 characters or fewer"))
        if (d.notes.trim().length > 300) add(ValidationError(Field.NOTES, "Use 300 characters or fewer"))
    }
}
