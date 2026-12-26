package com.vehiclemanager.data.mapper

import com.google.firebase.firestore.FieldValue
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DocType

object ComplianceMapper {
    fun fromMap(id: String, vehicleId: String, d: Map<String, Any?>, hasPendingWrites: Boolean): ComplianceRecord? {
        val docType = enumOrNull<DocType>(d["docType"]) ?: return null
        val validUntil = d["validUntil"].asDate() ?: return null
        return ComplianceRecord(
            id = id,
            vehicleId = vehicleId,
            docType = docType,
            referenceNo = d["referenceNo"].asString(),
            provider = d["provider"].asString(),
            validFrom = d["validFrom"].asDate(),
            validUntil = validUntil,
            notes = d["notes"].asString(),
            createdByUid = d["createdByUid"].asString(),
            createdByName = d["createdByName"].asString(),
            hasPendingWrites = hasPendingWrites,
        )
    }

    fun toCreateMap(draft: ComplianceDraft, author: AppUser): Map<String, Any?> = toUpdateMap(draft) + mapOf(
        "createdByUid" to author.uid,
        "createdByName" to author.displayName.take(60),
        "createdAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(draft: ComplianceDraft): Map<String, Any?> = mapOf(
        "docType" to draft.docType.name,
        "referenceNo" to draft.referenceNo,
        "provider" to draft.provider,
        "validFrom" to draft.validFrom?.toString(),
        "validUntil" to requireNotNull(draft.validUntil) { "validUntil is required" }.toString(),
        "notes" to draft.notes,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
