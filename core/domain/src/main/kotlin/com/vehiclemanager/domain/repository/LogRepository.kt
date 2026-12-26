package com.vehiclemanager.domain.repository

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.WriteOutcome
import kotlinx.coroutines.flow.Flow

interface LogRepository {
    /** Newest performedAt first. */
    fun observeLogs(vehicleId: String): Flow<List<LogEntry>>

    /** Writes the log and, if [newVehicleOdometerKm] is set, raises the vehicle odometer in the same batch. */
    suspend fun addLog(vehicleId: String, draft: LogDraft, author: AppUser, newVehicleOdometerKm: Long?): WriteOutcome
    suspend fun updateLog(vehicleId: String, logId: String, draft: LogDraft, newVehicleOdometerKm: Long?): WriteOutcome
    suspend fun deleteLog(vehicleId: String, logId: String): WriteOutcome
}
