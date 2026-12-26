package com.vehiclemanager.data.mapper

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.VehicleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VehicleMapperTest {
    private val valid = mapOf(
        "name" to "Test Swift", "regNumber" to "KL01AA0001", "category" to "CAR", "fuelType" to "PETROL",
        "odometerKm" to 1200L, "status" to "ACTIVE", "inviteCode" to "ABC234",
        "memberIds" to listOf("B", "A", "X"), "roles" to mapOf("A" to "OWNER", "B" to "VIEWER"),
        "memberNames" to mapOf("A" to "Test User A", "B" to "Test User B"), "createdByUid" to "A",
    )

    @Test fun mapsValidVehicle() {
        val v = VehicleMapper.fromMap("v1", valid, hasPendingWrites = true)!!
        assertEquals("Test Swift", v.name)
        assertEquals(VehicleCategory.CAR, v.category)
        assertEquals(1200L, v.odometerKm)
        assertEquals(listOf("A", "B"), v.members.map { it.uid })
        assertEquals(Role.OWNER, v.roleOf("A"))
        assertTrue(v.hasPendingWrites)
    }

    @Test fun rejectsMalformed() {
        assertNull(VehicleMapper.fromMap("v1", valid - "name", false))
        assertNull(VehicleMapper.fromMap("v1", valid + ("category" to "TRUCK"), false))
        assertNull(VehicleMapper.fromMap("v1", valid + ("status" to "LOST"), false))
    }

    @Test fun numbersBecomeLong() {
        assertEquals(1500L, VehicleMapper.fromMap("v1", valid + ("odometerKm" to 1500.0), false)!!.odometerKm)
    }

    @Test fun createMapHasOwnerOnly() {
        val map = VehicleMapper.toCreateMap(
            VehicleDraft("Test Swift", "KL01AA0001", VehicleCategory.CAR, FuelType.PETROL, 100, VehicleStatus.ACTIVE),
            "ABC234", AppUser("A", "Test User A", null),
        )
        assertEquals(listOf("A"), map["memberIds"])
        assertEquals(mapOf("A" to "OWNER"), map["roles"])
        assertTrue(map["odometerKm"] is Long)
    }
}

class ComplianceMapperTest {
    private val valid = mapOf("docType" to "PUCC", "referenceNo" to "PUC-TEST-1", "provider" to "", "validFrom" to null,
        "validUntil" to "2027-01-31", "notes" to "", "createdByUid" to "A", "createdByName" to "Test User A")

    @Test fun maps() {
        val r = ComplianceMapper.fromMap("c1", "v1", valid, false)!!
        assertEquals(DocType.PUCC, r.docType)
        assertNull(r.validFrom)
        assertEquals(LocalDate.of(2027, 1, 31), r.validUntil)
    }

    @Test fun rejectsBadData() {
        assertNull(ComplianceMapper.fromMap("c1", "v1", valid + ("validUntil" to "31/01/2027"), false))
        assertNull(ComplianceMapper.fromMap("c1", "v1", valid + ("docType" to "PASSPORT"), false))
    }

    @Test fun writesExplicitNullValidFrom() {
        val map = ComplianceMapper.toCreateMap(ComplianceDraft(DocType.TAX, "", "", null, LocalDate.of(2030, 1, 1), ""), AppUser("A", "A", null))
        assertTrue(map.containsKey("validFrom"))
        assertNull(map["validFrom"])
        assertEquals("2030-01-01", map["validUntil"])
    }
}

class LogMapperTest {
    private val valid = mapOf("category" to "WASH", "title" to "Full wash", "performedAt" to "2026-06-01",
        "odometerKm" to null, "costPaise" to 45000.0, "vendor" to "", "notes" to "", "loggedByUid" to "A", "loggedByName" to "A")

    @Test fun maps() {
        val l = LogMapper.fromMap("l1", "v1", valid, false)!!
        assertEquals(LogCategory.WASH, l.category)
        assertNull(l.odometerKm)
        assertEquals(45000L, l.costPaise)
    }

    @Test fun rejectsUnknownCategory() {
        assertNull(LogMapper.fromMap("l1", "v1", valid + ("category" to "FUEL"), false))
    }
}
