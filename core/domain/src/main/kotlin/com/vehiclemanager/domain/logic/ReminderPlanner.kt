package com.vehiclemanager.domain.logic

import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleStatus
import java.time.LocalDate

/** Reminder thresholds. D0 covers "expires today" and "already expired". */
enum class ReminderBucket(val days: Int) { D30(30), D7(7), D1(1), D0(0) }

data class Reminder(
    val key: String,
    val vehicleId: String,
    val vehicleName: String,
    val regNumber: String,
    val docType: DocType,
    val validUntil: LocalDate,
    val daysLeft: Long,
    val bucket: ReminderBucket,
)

object ReminderPlanner {
    fun bucketFor(daysLeft: Long): ReminderBucket? = when {
        daysLeft <= 0 -> ReminderBucket.D0
        daysLeft <= 1 -> ReminderBucket.D1
        daysLeft <= 7 -> ReminderBucket.D7
        daysLeft <= 30 -> ReminderBucket.D30
        else -> null
    }

    /** Notify when entering a closer bucket than the last one we notified for. */
    fun shouldNotify(current: ReminderBucket?, lastNotified: ReminderBucket?): Boolean =
        current != null && (lastNotified == null || current.days < lastNotified.days)

    /** Includes validUntil so editing the expiry date resets the reminder state. */
    fun keyFor(record: ComplianceRecord): String = "${record.id}|${record.validUntil}"

    fun plan(
        vehicles: List<Vehicle>,
        recordsByVehicle: Map<String, List<ComplianceRecord>>,
        today: LocalDate,
        lastNotified: (String) -> ReminderBucket?,
    ): List<Reminder> = vehicles
        .filter { it.status != VehicleStatus.ARCHIVED }
        .flatMap { vehicle ->
            val applicable = ComplianceEvaluator.applicableDocTypes(vehicle.fuelType)
            ComplianceEvaluator.currentRecords(recordsByVehicle[vehicle.id].orEmpty())
                .filterKeys { it in applicable }
                .values
                .mapNotNull { record ->
                    val daysLeft = ComplianceEvaluator.daysLeft(record.validUntil, today)
                    val bucket = bucketFor(daysLeft)
                    val key = keyFor(record)
                    if (bucket != null && shouldNotify(bucket, lastNotified(key))) {
                        Reminder(key, vehicle.id, vehicle.name, vehicle.regNumber, record.docType, record.validUntil, daysLeft, bucket)
                    } else null
                }
        }
        .sortedBy { it.daysLeft }
}
