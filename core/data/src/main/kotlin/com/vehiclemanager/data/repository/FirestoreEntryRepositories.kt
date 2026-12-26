package com.vehiclemanager.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.vehiclemanager.data.firestore.COMPLIANCE
import com.vehiclemanager.data.firestore.LOGS
import com.vehiclemanager.data.firestore.VEHICLES
import com.vehiclemanager.data.firestore.asFlow
import com.vehiclemanager.data.firestore.awaitWrite
import com.vehiclemanager.data.firestore.settleCachedEmpty
import com.vehiclemanager.data.mapper.ComplianceMapper
import com.vehiclemanager.data.mapper.LogMapper
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.LogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreComplianceRepository @Inject constructor(private val db: FirebaseFirestore) : ComplianceRepository {
    private fun col(vehicleId: String) = db.collection(VEHICLES).document(vehicleId).collection(COMPLIANCE)

    override fun observeRecords(vehicleId: String): Flow<List<ComplianceRecord>> = col(vehicleId).asFlow().settleCachedEmpty()
        .map { snap ->
            snap.documents
                .mapNotNull { doc -> doc.data?.let { ComplianceMapper.fromMap(doc.id, vehicleId, it, doc.metadata.hasPendingWrites()) } }
                .sortedByDescending { it.validUntil }
        }
        .catch { e -> if (e is DomainException.PermissionDenied) emit(emptyList()) else throw e }
        .distinctUntilChanged()

    override suspend fun addRecord(vehicleId: String, draft: ComplianceDraft, author: AppUser): WriteOutcome =
        col(vehicleId).document().set(ComplianceMapper.toCreateMap(draft, author)).awaitWrite()

    override suspend fun updateRecord(vehicleId: String, recordId: String, draft: ComplianceDraft): WriteOutcome =
        col(vehicleId).document(recordId).update(ComplianceMapper.toUpdateMap(draft)).awaitWrite()

    override suspend fun deleteRecord(vehicleId: String, recordId: String): WriteOutcome =
        col(vehicleId).document(recordId).delete().awaitWrite()
}

@Singleton
class FirestoreLogRepository @Inject constructor(private val db: FirebaseFirestore) : LogRepository {
    private fun vehicleDoc(vehicleId: String) = db.collection(VEHICLES).document(vehicleId)
    private fun col(vehicleId: String) = vehicleDoc(vehicleId).collection(LOGS)

    override fun observeLogs(vehicleId: String): Flow<List<LogEntry>> = col(vehicleId)
        .orderBy("performedAt", Query.Direction.DESCENDING)
        .asFlow().settleCachedEmpty()
        .map { snap ->
            snap.documents.mapNotNull { doc -> doc.data?.let { LogMapper.fromMap(doc.id, vehicleId, it, doc.metadata.hasPendingWrites()) } }
        }
        .catch { e -> if (e is DomainException.PermissionDenied) emit(emptyList()) else throw e }
        .distinctUntilChanged()

    override suspend fun addLog(vehicleId: String, draft: LogDraft, author: AppUser, newVehicleOdometerKm: Long?): WriteOutcome {
        val batch = db.batch().set(col(vehicleId).document(), LogMapper.toCreateMap(draft, author))
        if (newVehicleOdometerKm != null) batch.update(vehicleDoc(vehicleId), odometerUpdate(newVehicleOdometerKm))
        return batch.commit().awaitWrite()
    }

    override suspend fun updateLog(vehicleId: String, logId: String, draft: LogDraft, newVehicleOdometerKm: Long?): WriteOutcome {
        val batch = db.batch().update(col(vehicleId).document(logId), LogMapper.toUpdateMap(draft))
        if (newVehicleOdometerKm != null) batch.update(vehicleDoc(vehicleId), odometerUpdate(newVehicleOdometerKm))
        return batch.commit().awaitWrite()
    }

    override suspend fun deleteLog(vehicleId: String, logId: String): WriteOutcome =
        col(vehicleId).document(logId).delete().awaitWrite()

    private fun odometerUpdate(km: Long) = mapOf("odometerKm" to km, "updatedAt" to FieldValue.serverTimestamp())
}
