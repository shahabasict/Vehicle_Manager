package com.vehiclemanager.domain.fake

import com.vehiclemanager.domain.logic.ReminderBucket
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeComplianceRepository : ComplianceRepository {
    val records = MutableStateFlow<Map<String, List<ComplianceRecord>>>(emptyMap())
    val calls = mutableListOf<String>()
    var failWith: DomainException? = null
    var nextOutcome: WriteOutcome = WriteOutcome.SYNCED
    private var nextId = 1

    fun put(vararg list: ComplianceRecord) {
        records.value = list.fold(records.value) { acc, r -> acc + (r.vehicleId to (acc[r.vehicleId].orEmpty() + r)) }
    }

    override fun observeRecords(vehicleId: String): Flow<List<ComplianceRecord>> =
        records.map { it[vehicleId].orEmpty().sortedByDescending { r -> r.validUntil } }

    override suspend fun addRecord(vehicleId: String, draft: ComplianceDraft, author: AppUser): WriteOutcome {
        calls += "addRecord"; failWith?.let { throw it }
        put(ComplianceRecord("c${nextId++}", vehicleId, draft.docType, draft.referenceNo, draft.provider, draft.validFrom,
            draft.validUntil!!, draft.notes, author.uid, author.displayName))
        return nextOutcome
    }

    override suspend fun updateRecord(vehicleId: String, recordId: String, draft: ComplianceDraft): WriteOutcome {
        calls += "updateRecord"; failWith?.let { throw it }
        change(vehicleId) { list -> list.map { if (it.id == recordId) it.copy(referenceNo = draft.referenceNo,
            provider = draft.provider, validFrom = draft.validFrom, validUntil = draft.validUntil!!, notes = draft.notes) else it } }
        return nextOutcome
    }

    override suspend fun deleteRecord(vehicleId: String, recordId: String): WriteOutcome {
        calls += "deleteRecord"; failWith?.let { throw it }
        change(vehicleId) { list -> list.filterNot { it.id == recordId } }
        return nextOutcome
    }

    private fun change(vehicleId: String, f: (List<ComplianceRecord>) -> List<ComplianceRecord>) {
        records.value = records.value + (vehicleId to f(records.value[vehicleId].orEmpty()))
    }
}

class FakeLogRepository : LogRepository {
    val logs = MutableStateFlow<Map<String, List<LogEntry>>>(emptyMap())
    val calls = mutableListOf<String>()
    var failWith: DomainException? = null
    var nextOutcome: WriteOutcome = WriteOutcome.SYNCED
    /** The newVehicleOdometerKm passed to the latest add/update call. */
    var lastNewOdometer: Long? = null
    var lastDraft: LogDraft? = null
    private var nextId = 1

    fun put(vararg list: LogEntry) {
        logs.value = list.fold(logs.value) { acc, l -> acc + (l.vehicleId to (acc[l.vehicleId].orEmpty() + l)) }
    }

    override fun observeLogs(vehicleId: String): Flow<List<LogEntry>> =
        logs.map { it[vehicleId].orEmpty().sortedByDescending { l -> l.performedAt } }

    override suspend fun addLog(vehicleId: String, draft: LogDraft, author: AppUser, newVehicleOdometerKm: Long?): WriteOutcome {
        calls += "addLog"; failWith?.let { throw it }
        lastNewOdometer = newVehicleOdometerKm; lastDraft = draft
        put(LogEntry("l${nextId++}", vehicleId, draft.category, draft.title, draft.performedAt, draft.odometerKm,
            draft.costPaise, draft.vendor, draft.notes, author.uid, author.displayName))
        return nextOutcome
    }

    override suspend fun updateLog(vehicleId: String, logId: String, draft: LogDraft, newVehicleOdometerKm: Long?): WriteOutcome {
        calls += "updateLog"; failWith?.let { throw it }
        lastNewOdometer = newVehicleOdometerKm; lastDraft = draft
        logs.value = logs.value + (vehicleId to logs.value[vehicleId].orEmpty().map {
            if (it.id == logId) it.copy(category = draft.category, title = draft.title, performedAt = draft.performedAt,
                odometerKm = draft.odometerKm, costPaise = draft.costPaise, vendor = draft.vendor, notes = draft.notes) else it
        })
        return nextOutcome
    }

    override suspend fun deleteLog(vehicleId: String, logId: String): WriteOutcome {
        calls += "deleteLog"; failWith?.let { throw it }
        logs.value = logs.value + (vehicleId to logs.value[vehicleId].orEmpty().filterNot { it.id == logId })
        return nextOutcome
    }
}

class FakeSettingsRepository : SettingsRepository {
    val enabled = MutableStateFlow(true)
    val buckets = mutableMapOf<String, ReminderBucket>()
    override val remindersEnabled: Flow<Boolean> = enabled
    override suspend fun setRemindersEnabled(enabled: Boolean) { this.enabled.value = enabled }
    override suspend fun lastNotifiedBucket(key: String): ReminderBucket? = buckets[key]
    override suspend fun setLastNotifiedBucket(key: String, bucket: ReminderBucket) { buckets[key] = bucket }
}
