package com.vehiclemanager.domain.model

import java.time.LocalDate

data class ComplianceRecord(
    val id: String,
    val vehicleId: String,
    val docType: DocType,
    val referenceNo: String,
    val provider: String,
    val validFrom: LocalDate?,
    val validUntil: LocalDate,
    val notes: String,
    val createdByUid: String,
    val createdByName: String,
    val hasPendingWrites: Boolean = false,
)

data class ComplianceDraft(
    val docType: DocType,
    val referenceNo: String,
    val provider: String,
    val validFrom: LocalDate?,
    val validUntil: LocalDate?,
    val notes: String,
)
