package com.vehiclemanager.domain.logic

import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.ComplianceStatus
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DocStatusItem(
    val docType: DocType,
    val current: ComplianceRecord?,
    val status: ComplianceStatus?,
    val daysLeft: Long?,
    /** Older records of this type, newest first. */
    val history: List<ComplianceRecord>,
)

data class VehicleHealth(
    val items: List<DocStatusItem>,
    val worst: ComplianceStatus?,
    val expiredCount: Int,
    val expiringCount: Int,
    val missingCount: Int,
)

object ComplianceEvaluator {
    const val EXPIRING_SOON_DAYS = 30L

    fun daysLeft(validUntil: LocalDate, today: LocalDate): Long = ChronoUnit.DAYS.between(today, validUntil)

    fun status(validUntil: LocalDate, today: LocalDate): ComplianceStatus {
        val days = daysLeft(validUntil, today)
        return when {
            days < 0 -> ComplianceStatus.EXPIRED
            days <= EXPIRING_SOON_DAYS -> ComplianceStatus.EXPIRING_SOON
            else -> ComplianceStatus.VALID
        }
    }

    fun applicableDocTypes(fuel: FuelType): List<DocType> =
        DocType.entries.filterNot { it == DocType.PUCC && fuel == FuelType.ELECTRIC }

    private fun newestFirst(records: List<ComplianceRecord>) = records.sortedByDescending { it.validUntil }

    /** The record with the latest validUntil, per doc type. */
    fun currentRecords(records: List<ComplianceRecord>): Map<DocType, ComplianceRecord> =
        records.groupBy { it.docType }.mapValues { (_, list) -> newestFirst(list).first() }

    fun summarize(fuel: FuelType, records: List<ComplianceRecord>, today: LocalDate): VehicleHealth {
        val items = applicableDocTypes(fuel).map { type ->
            val ofType = newestFirst(records.filter { it.docType == type })
            val current = ofType.firstOrNull()
            DocStatusItem(
                docType = type,
                current = current,
                status = current?.let { status(it.validUntil, today) },
                daysLeft = current?.let { daysLeft(it.validUntil, today) },
                history = ofType.drop(1),
            )
        }
        val statuses = items.mapNotNull { it.status }
        val worst = when {
            ComplianceStatus.EXPIRED in statuses -> ComplianceStatus.EXPIRED
            ComplianceStatus.EXPIRING_SOON in statuses -> ComplianceStatus.EXPIRING_SOON
            ComplianceStatus.VALID in statuses -> ComplianceStatus.VALID
            else -> null
        }
        return VehicleHealth(
            items = items,
            worst = worst,
            expiredCount = statuses.count { it == ComplianceStatus.EXPIRED },
            expiringCount = statuses.count { it == ComplianceStatus.EXPIRING_SOON },
            missingCount = items.count { it.current == null },
        )
    }
}
