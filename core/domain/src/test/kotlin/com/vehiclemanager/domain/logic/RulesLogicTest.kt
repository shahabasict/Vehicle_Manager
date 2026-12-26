package com.vehiclemanager.domain.logic

import com.vehiclemanager.domain.fake.TestData
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.ComplianceStatus
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val TODAY = LocalDate.of(2026, 6, 15)

class ComplianceEvaluatorTest {
    @Test fun statusBoundaries() {
        assertEquals(ComplianceStatus.VALID, ComplianceEvaluator.status(TODAY.plusDays(31), TODAY))
        assertEquals(ComplianceStatus.EXPIRING_SOON, ComplianceEvaluator.status(TODAY.plusDays(30), TODAY))
        assertEquals(ComplianceStatus.EXPIRING_SOON, ComplianceEvaluator.status(TODAY, TODAY))
        assertEquals(ComplianceStatus.EXPIRED, ComplianceEvaluator.status(TODAY.minusDays(1), TODAY))
        assertEquals(-1, ComplianceEvaluator.daysLeft(TODAY.minusDays(1), TODAY))
    }

    @Test fun electricHasNoPucc() {
        assertEquals(listOf(DocType.INSURANCE, DocType.TAX, DocType.FITNESS), ComplianceEvaluator.applicableDocTypes(FuelType.ELECTRIC))
        assertEquals(4, ComplianceEvaluator.applicableDocTypes(FuelType.PETROL).size)
    }

    @Test fun currentIsLatestAndHistoryHoldsOlder() {
        val old = TestData.record(id = "old", validUntil = TODAY.minusDays(300))
        val new = TestData.record(id = "new", validUntil = TODAY.plusDays(65))
        assertEquals("new", ComplianceEvaluator.currentRecords(listOf(old, new))[DocType.INSURANCE]?.id)
        val item = ComplianceEvaluator.summarize(FuelType.PETROL, listOf(old, new), TODAY).items.first()
        assertEquals("new", item.current?.id)
        assertEquals(listOf("old"), item.history.map { it.id })
        assertEquals(65, item.daysLeft)
    }

    @Test fun summaryCounts() {
        val records = listOf(
            TestData.record(id = "1", docType = DocType.INSURANCE, validUntil = TODAY.plusDays(200)),
            TestData.record(id = "2", docType = DocType.PUCC, validUntil = TODAY.plusDays(10)),
            TestData.record(id = "3", docType = DocType.TAX, validUntil = TODAY.minusDays(5)),
        )
        val health = ComplianceEvaluator.summarize(FuelType.PETROL, records, TODAY)
        assertEquals(ComplianceStatus.EXPIRED, health.worst)
        assertEquals(1, health.expiredCount)
        assertEquals(1, health.expiringCount)
        assertEquals(1, health.missingCount)
        assertNull(ComplianceEvaluator.summarize(FuelType.PETROL, emptyList(), TODAY).worst)
    }
}

class PermissionsTest {
    @Test fun ownerOnlyActions() {
        for (check in listOf(Permissions::canEditVehicle, Permissions::canManageMembers, Permissions::canSeeInviteCode, Permissions::canDelete)) {
            assertTrue(check(Role.OWNER)); assertFalse(check(Role.CONTRIBUTOR)); assertFalse(check(Role.VIEWER)); assertFalse(check(null))
        }
    }

    @Test fun entries() {
        assertTrue(Permissions.canAddEntries(Role.OWNER))
        assertTrue(Permissions.canAddEntries(Role.CONTRIBUTOR))
        assertFalse(Permissions.canAddEntries(Role.VIEWER))
        assertFalse(Permissions.canAddEntries(null))
        assertTrue(Permissions.canEditEntry(Role.OWNER, "B", "A"))
        assertTrue(Permissions.canEditEntry(Role.CONTRIBUTOR, "B", "B"))
        assertFalse(Permissions.canEditEntry(Role.CONTRIBUTOR, "A", "B"))
        assertFalse(Permissions.canEditEntry(Role.VIEWER, "B", "B"))
    }
}

class ValidatorsTest {
    private val vehicle = VehicleDraft("Test Swift", "KL01AA0001", VehicleCategory.CAR, FuelType.PETROL, 1000)
    private val log = LogDraft(LogCategory.SERVICE, "Periodic service", TODAY, 1000, 100, "", "")
    private val doc = ComplianceDraft(DocType.INSURANCE, "", "", null, TODAY, "")

    private fun fields(errors: List<com.vehiclemanager.domain.model.ValidationError>) = errors.map { it.field }.toSet()

    @Test fun vehicle() {
        assertTrue(Validators.vehicle(vehicle).isEmpty())
        assertEquals(setOf(Field.NAME), fields(Validators.vehicle(vehicle.copy(name = "  "))))
        assertEquals(setOf(Field.NAME), fields(Validators.vehicle(vehicle.copy(name = "x".repeat(41)))))
        assertEquals(setOf(Field.REG_NUMBER), fields(Validators.vehicle(vehicle.copy(regNumber = "AB"))))
        assertEquals(setOf(Field.ODOMETER), fields(Validators.vehicle(vehicle.copy(odometerKm = -1))))
    }

    @Test fun log() {
        assertTrue(Validators.log(log, TODAY).isEmpty())
        assertEquals(setOf(Field.TITLE), fields(Validators.log(log.copy(title = ""), TODAY)))
        assertEquals(setOf(Field.DATE), fields(Validators.log(log.copy(performedAt = TODAY.plusDays(1)), TODAY)))
        assertEquals(setOf(Field.ODOMETER), fields(Validators.log(log.copy(odometerKm = 3_000_000), TODAY)))
        assertEquals(setOf(Field.AMOUNT), fields(Validators.log(log.copy(costPaise = -1), TODAY)))
        assertEquals(setOf(Field.VENDOR), fields(Validators.log(log.copy(vendor = "v".repeat(61)), TODAY)))
        assertEquals(setOf(Field.NOTES), fields(Validators.log(log.copy(notes = "n".repeat(501)), TODAY)))
    }

    @Test fun compliance() {
        assertTrue(Validators.compliance(doc, FuelType.PETROL).isEmpty())
        assertEquals(setOf(Field.VALID_UNTIL), fields(Validators.compliance(doc.copy(validUntil = null), FuelType.PETROL)))
        assertEquals(setOf(Field.VALID_FROM), fields(Validators.compliance(doc.copy(validFrom = TODAY.plusDays(1)), FuelType.PETROL)))
        assertEquals(setOf(Field.DOC_TYPE), fields(Validators.compliance(doc.copy(docType = DocType.PUCC), FuelType.ELECTRIC)))
        assertEquals(setOf(Field.REFERENCE), fields(Validators.compliance(doc.copy(referenceNo = "r".repeat(41)), FuelType.PETROL)))
        assertEquals(setOf(Field.PROVIDER), fields(Validators.compliance(doc.copy(provider = "p".repeat(61)), FuelType.PETROL)))
    }
}

class SpendCalculatorTest {
    private val logs = listOf(
        TestData.log(id = "1", category = LogCategory.SERVICE, performedAt = LocalDate.of(2026, 1, 5), costPaise = 450_000),
        TestData.log(id = "2", category = LogCategory.WASH, performedAt = LocalDate.of(2026, 1, 20), costPaise = 30_000),
        TestData.log(id = "3", category = LogCategory.WASH, performedAt = LocalDate.of(2026, 3, 2), costPaise = 30_000),
        TestData.log(id = "4", category = LogCategory.GENERAL, performedAt = LocalDate.of(2025, 12, 31), costPaise = 999_999),
    )

    @Test fun vehicleSummary() {
        val s = SpendCalculator.forVehicle(logs, 2026)
        assertEquals(510_000, s.totalPaise)
        assertEquals(3, s.entryCount)
        assertEquals(LogCategory.entries, s.byCategory.keys.toList())
        assertEquals(60_000, s.byCategory[LogCategory.WASH])
        assertEquals(0, s.byCategory[LogCategory.ALIGNMENT])
        assertEquals(12, s.byMonth.size)
        assertEquals(480_000, s.byMonth[0])
        assertEquals(30_000, s.byMonth[2])
    }

    @Test fun garageSummary() {
        val v1 = TestData.vehicle(id = "v1", name = "Alpha")
        val v2 = TestData.vehicle(id = "v2", name = "Beta")
        val v3 = TestData.vehicle(id = "v3", name = "Gamma")
        val s = SpendCalculator.forGarage(listOf(v1, v2, v3),
            mapOf("v1" to logs, "v2" to listOf(TestData.log(id = "x", vehicleId = "v2", performedAt = LocalDate.of(2026, 2, 1), costPaise = 900_000))), 2026)
        assertEquals(1_410_000, s.totalPaise)
        assertEquals(listOf("v2", "v1", "v3"), s.byVehicle.map { it.vehicleId })
        assertEquals(0, s.byVehicle.last().totalPaise)
        assertEquals(4, s.entryCount)
    }

    @Test fun years() {
        assertEquals(listOf(2027, 2026, 2025), SpendCalculator.availableYears(logs, 2027))
        assertEquals(listOf(2026), SpendCalculator.availableYears(emptyList(), 2026))
    }
}

class ReminderPlannerTest {
    @Test fun buckets() {
        assertNull(ReminderPlanner.bucketFor(31))
        assertEquals(ReminderBucket.D30, ReminderPlanner.bucketFor(30))
        assertEquals(ReminderBucket.D30, ReminderPlanner.bucketFor(8))
        assertEquals(ReminderBucket.D7, ReminderPlanner.bucketFor(7))
        assertEquals(ReminderBucket.D7, ReminderPlanner.bucketFor(2))
        assertEquals(ReminderBucket.D1, ReminderPlanner.bucketFor(1))
        assertEquals(ReminderBucket.D0, ReminderPlanner.bucketFor(0))
        assertEquals(ReminderBucket.D0, ReminderPlanner.bucketFor(-5))
    }

    @Test fun shouldNotify() {
        assertTrue(ReminderPlanner.shouldNotify(ReminderBucket.D30, null))
        assertFalse(ReminderPlanner.shouldNotify(ReminderBucket.D7, ReminderBucket.D7))
        assertTrue(ReminderPlanner.shouldNotify(ReminderBucket.D7, ReminderBucket.D30))
        assertFalse(ReminderPlanner.shouldNotify(ReminderBucket.D30, ReminderBucket.D7))
        assertFalse(ReminderPlanner.shouldNotify(null, null))
    }

    @Test fun plan() {
        val active = TestData.vehicle(id = "v1")
        val archived = TestData.vehicle(id = "v2", status = com.vehiclemanager.domain.model.VehicleStatus.ARCHIVED)
        val soon = TestData.record(id = "c1", vehicleId = "v1", docType = DocType.PUCC, validUntil = TODAY.plusDays(5))
        val oldInsurance = TestData.record(id = "c2", vehicleId = "v1", docType = DocType.INSURANCE, validUntil = TODAY.minusDays(1))
        val renewed = TestData.record(id = "c3", vehicleId = "v1", docType = DocType.INSURANCE, validUntil = TODAY.plusDays(300))
        val archivedDoc = TestData.record(id = "c4", vehicleId = "v2", validUntil = TODAY)
        val records = mapOf("v1" to listOf(soon, oldInsurance, renewed), "v2" to listOf(archivedDoc))

        val first = ReminderPlanner.plan(listOf(active, archived), records, TODAY) { null }
        assertEquals(listOf("c1"), first.map { it.key.substringBefore('|') })
        assertEquals(ReminderBucket.D7, first.single().bucket)

        val again = ReminderPlanner.plan(listOf(active, archived), records, TODAY) { if (it == first.single().key) ReminderBucket.D7 else null }
        assertTrue(again.isEmpty())
    }
}
