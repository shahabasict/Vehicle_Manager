package com.vehiclemanager.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RepositoryIntegrationTest : EmulatorTestBase() {
    private val draft = VehicleDraft("Test Swift", "KL01AA0001", VehicleCategory.CAR, FuelType.PETROL, 12_000)
    private val today = LocalDate.now()

    private suspend fun createAsA(code: String = "ABC234"): String {
        signIn("a")
        return vehicles.createVehicle(draft, code, authRepo.currentUser.value!!).id
    }

    private suspend fun <T> await(block: suspend () -> T) = withTimeout(15_000) { block() }

    @Test fun createdVehicleIsListedWithOwner() = runBlocking {
        val id = createAsA()
        val list = await { vehicles.observeMyVehicles().first { it.isNotEmpty() } }
        assertEquals(id, list.single().id)
        assertEquals(Role.OWNER, list.single().roleOf(authRepo.currentUser.value!!.uid))
    }

    @Test fun logWithHigherOdometerRaisesVehicle() = runBlocking {
        val id = createAsA()
        val a = authRepo.currentUser.value!!
        logs.addLog(id, LogDraft(LogCategory.SERVICE, "Periodic service", today, 15_000, 450_000, "", ""), a, 15_000)
        await { vehicles.observeVehicle(id).first { it?.odometerKm == 15_000L } }
        assertEquals("Periodic service", await { logs.observeLogs(id).first { it.isNotEmpty() } }.single().title)
    }

    @Test fun secondUserJoinsWithCode() = runBlocking {
        val id = createAsA()
        signIn("b")
        assertEquals(id, vehicles.findVehicleIdByInviteCode("ABC234"))
        vehicles.joinVehicle(id, "ABC234", authRepo.currentUser.value!!)
        val mine = await { vehicles.observeMyVehicles().first { it.isNotEmpty() } }
        assertEquals(Role.CONTRIBUTOR, mine.single().roleOf(authRepo.currentUser.value!!.uid))
    }

    @Test fun contributorCannotDeleteOwnersLog() = runBlocking {
        val id = createAsA()
        logs.addLog(id, LogDraft(LogCategory.WASH, "Full wash", today, null, 30_000, "", ""), authRepo.currentUser.value!!, null)
        val logId = await { logs.observeLogs(id).first { it.isNotEmpty() } }.single().id
        signIn("b")
        vehicles.joinVehicle(id, "ABC234", authRepo.currentUser.value!!)
        try {
            logs.deleteLog(id, logId)
            fail("Expected PermissionDenied")
        } catch (e: DomainException.PermissionDenied) {
            // expected
        }
    }

    @Test fun regeneratedCodeReplacesOldOne() = runBlocking {
        val id = createAsA()
        assertEquals(true, vehicles.regenerateInviteCode(id, "ABC234", "NEW234"))
        assertNull(vehicles.findVehicleIdByInviteCode("ABC234"))
        assertEquals(id, vehicles.findVehicleIdByInviteCode("NEW234"))
    }

    @Test fun removedMemberLosesAccess() = runBlocking {
        val id = createAsA()
        signIn("b")
        val bUid = authRepo.currentUser.value!!.uid
        vehicles.joinVehicle(id, "ABC234", authRepo.currentUser.value!!)
        signIn("a")
        vehicles.removeMember(id, bUid)
        signIn("b")
        assertNull(await { vehicles.observeVehicle(id).first() })
    }

    @Test fun complianceRecordRoundTrip() = runBlocking {
        val id = createAsA()
        val until = today.plusYears(1)
        compliance.addRecord(id, ComplianceDraft(DocType.INSURANCE, "POL-TEST-001", "Test Insurer", null, until, ""), authRepo.currentUser.value!!)
        val record = await { compliance.observeRecords(id).first { it.isNotEmpty() } }.single()
        assertNull(record.validFrom)
        assertEquals(until, record.validUntil)
    }
}
