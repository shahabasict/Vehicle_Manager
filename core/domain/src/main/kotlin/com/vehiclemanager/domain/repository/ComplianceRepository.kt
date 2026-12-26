package com.vehiclemanager.domain.repository

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.WriteOutcome
import kotlinx.coroutines.flow.Flow

interface ComplianceRepository {
    fun observeRecords(vehicleId: String): Flow<List<ComplianceRecord>>
    suspend fun addRecord(vehicleId: String, draft: ComplianceDraft, author: AppUser): WriteOutcome
    suspend fun updateRecord(vehicleId: String, recordId: String, draft: ComplianceDraft): WriteOutcome
    suspend fun deleteRecord(vehicleId: String, recordId: String): WriteOutcome
}
