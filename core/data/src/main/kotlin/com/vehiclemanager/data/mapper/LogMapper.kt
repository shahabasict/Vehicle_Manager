package com.vehiclemanager.data.mapper

import com.google.firebase.firestore.FieldValue
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.LogEntry

object LogMapper {
    fun fromMap(id: String, vehicleId: String, d: Map<String, Any?>, hasPendingWrites: Boolean): LogEntry? {
        val category = enumOrNull<LogCategory>(d["category"]) ?: return null
        val performedAt = d["performedAt"].asDate() ?: return null
        return LogEntry(
            id = id,
            vehicleId = vehicleId,
            category = category,
            title = d["title"].asString(),
            performedAt = performedAt,
            odometerKm = d["odometerKm"].asLong(),
            costPaise = d["costPaise"].asLong() ?: 0L,
            vendor = d["vendor"].asString(),
            notes = d["notes"].asString(),
            loggedByUid = d["loggedByUid"].asString(),
            loggedByName = d["loggedByName"].asString(),
            hasPendingWrites = hasPendingWrites,
        )
    }

    fun toCreateMap(draft: LogDraft, author: AppUser): Map<String, Any?> = toUpdateMap(draft) + mapOf(
        "loggedByUid" to author.uid,
        "loggedByName" to author.displayName.take(60),
        "createdAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(draft: LogDraft): Map<String, Any?> = mapOf(
        "category" to draft.category.name,
        "title" to draft.title,
        "performedAt" to draft.performedAt.toString(),
        "odometerKm" to draft.odometerKm,
        "costPaise" to draft.costPaise,
        "vendor" to draft.vendor,
        "notes" to draft.notes,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
