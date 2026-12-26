package com.vehiclemanager.domain.model

import java.time.LocalDate

data class LogEntry(
    val id: String,
    val vehicleId: String,
    val category: LogCategory,
    val title: String,
    val performedAt: LocalDate,
    val odometerKm: Long?,
    val costPaise: Long,
    val vendor: String,
    val notes: String,
    val loggedByUid: String,
    val loggedByName: String,
    val hasPendingWrites: Boolean = false,
)

data class LogDraft(
    val category: LogCategory,
    val title: String,
    val performedAt: LocalDate,
    val odometerKm: Long?,
    val costPaise: Long,
    val vendor: String,
    val notes: String,
)
