package com.vehiclemanager.domain.fake

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceRecord
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogEntry
import com.vehiclemanager.domain.model.Member
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleStatus
import java.time.LocalDate

/** Builders with sensible defaults for tests. All data is fake. */
object TestData {
    val USER_A = AppUser("A", "Test User A", null)
    val USER_B = AppUser("B", "Test User B", null)
    val USER_C = AppUser("C", "Test User C", null)

    fun vehicle(
        id: String = "v1",
        name: String = "Test Swift",
        regNumber: String = "KL01AA0001",
        category: VehicleCategory = VehicleCategory.CAR,
        fuelType: FuelType = FuelType.PETROL,
        odometerKm: Long = 12_000,
        status: VehicleStatus = VehicleStatus.ACTIVE,
        inviteCode: String = "ABC234",
        members: List<Member> = listOf(Member("A", "Test User A", Role.OWNER)),
    ) = Vehicle(id, name, regNumber, category, fuelType, odometerKm, status, inviteCode, members, members.first().uid)

    fun record(
        id: String = "c1",
        vehicleId: String = "v1",
        docType: DocType = DocType.INSURANCE,
        validUntil: LocalDate = LocalDate.of(2027, 1, 1),
        validFrom: LocalDate? = null,
        createdByUid: String = "A",
    ) = ComplianceRecord(id, vehicleId, docType, "POL-TEST-001", "Test Insurer", validFrom, validUntil, "", createdByUid, "Test User $createdByUid")

    fun log(
        id: String = "l1",
        vehicleId: String = "v1",
        category: LogCategory = LogCategory.SERVICE,
        title: String = "Periodic service",
        performedAt: LocalDate = LocalDate.of(2026, 5, 10),
        odometerKm: Long? = null,
        costPaise: Long = 450_000,
        loggedByUid: String = "A",
    ) = LogEntry(id, vehicleId, category, title, performedAt, odometerKm, costPaise, "Test Motors", "", loggedByUid, "Test User $loggedByUid")
}
