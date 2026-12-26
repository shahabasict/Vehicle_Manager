package com.vehiclemanager.domain.usecase

import app.cash.turbine.test
import com.vehiclemanager.domain.fake.FakeAuthRepository
import com.vehiclemanager.domain.fake.FakeComplianceRepository
import com.vehiclemanager.domain.fake.FakeLogRepository
import com.vehiclemanager.domain.fake.FakeSettingsRepository
import com.vehiclemanager.domain.fake.FakeVehicleRepository
import com.vehiclemanager.domain.fake.FixedClock
import com.vehiclemanager.domain.fake.TestData
import com.vehiclemanager.domain.fake.TestData.USER_A
import com.vehiclemanager.domain.fake.TestData.USER_B
import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.Member
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.VehicleStatus
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

abstract class UseCaseTestBase {
    val clock = FixedClock()
    val auth = FakeAuthRepository(USER_A)
    val vehicles = FakeVehicleRepository(auth)
    val compliance = FakeComplianceRepository()
    val logs = FakeLogRepository()
    val settings = FakeSettingsRepository()
    val owner = Member("A", "Test User A", Role.OWNER)
    val contributor = Member("B", "Test User B", Role.CONTRIBUTOR)
    val viewer = Member("B", "Test User B", Role.VIEWER)
}

class SaveVehicleUseCaseTest : UseCaseTestBase() {
    private val save = SaveVehicleUseCase(vehicles, auth)
    private val draft = VehicleDraft(" Test Swift ", "kl 01 aa 0001", VehicleCategory.CAR, FuelType.PETROL, 12000)

    @Test fun createsWithOwnerAndValidCode() = runTest {
        val created = save(null, draft).getOrThrow()
        val v = vehicles.vehicles.value.getValue(created.id)
        assertEquals("Test Swift", v.name)
        assertEquals("KL01AA0001", v.regNumber)
        assertTrue(InviteCode.isValid(v.inviteCode))
        assertEquals(Role.OWNER, v.roleOf("A"))
    }

    @Test fun validationFailure() = runTest {
        val e = save(null, draft.copy(name = "")).exceptionOrNull()
        assertIs<DomainException.Validation>(e)
        assertEquals(Field.NAME, e.errors.single().field)
    }

    @Test fun contributorCannotEdit() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(USER_B)
        assertEquals(DomainException.PermissionDenied, save("v1", draft).exceptionOrNull())
    }

    @Test fun ownerEdits() = runTest {
        vehicles.put(TestData.vehicle())
        save("v1", draft.copy(status = VehicleStatus.PARKED)).getOrThrow()
        assertEquals(VehicleStatus.PARKED, vehicles.vehicles.value.getValue("v1").status)
    }
}

class SaveLogEntryUseCaseTest : UseCaseTestBase() {
    private val save = SaveLogEntryUseCase(vehicles, logs, auth, clock)
    private val draft = LogDraft(LogCategory.SERVICE, "Periodic service", clock.today, 12_500, 450_000, "", "")

    @Test fun higherOdometerRaisesVehicle() = runTest {
        vehicles.put(TestData.vehicle(odometerKm = 12_000))
        save("v1", draft, null).getOrThrow()
        assertEquals(12_500, logs.lastNewOdometer)
    }

    @Test fun lowerOdometerDoesNot() = runTest {
        vehicles.put(TestData.vehicle(odometerKm = 13_000))
        save("v1", draft, null).getOrThrow()
        assertNull(logs.lastNewOdometer)
    }

    @Test fun viewerDenied() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, viewer)))
        auth.setUser(USER_B)
        assertEquals(DomainException.PermissionDenied, save("v1", draft, null).exceptionOrNull())
    }

    @Test fun contributorEditsOwnButNotOthers() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(USER_B)
        assertTrue(save("v1", draft, TestData.log(loggedByUid = "B")).isSuccess)
        assertEquals(DomainException.PermissionDenied, save("v1", draft, TestData.log(loggedByUid = "A")).exceptionOrNull())
    }

    @Test fun futureDateInvalid() = runTest {
        vehicles.put(TestData.vehicle())
        val e = save("v1", draft.copy(performedAt = clock.today.plusDays(1)), null).exceptionOrNull()
        assertIs<DomainException.Validation>(e)
    }
}

class SaveComplianceRecordUseCaseTest : UseCaseTestBase() {
    private val save = SaveComplianceRecordUseCase(vehicles, compliance, auth)
    private val draft = ComplianceDraft(DocType.PUCC, "", "", null, clock.today.plusMonths(6), "")

    @Test fun puccOnElectricInvalid() = runTest {
        vehicles.put(TestData.vehicle(fuelType = FuelType.ELECTRIC))
        assertIs<DomainException.Validation>(save("v1", draft, null).exceptionOrNull())
    }

    @Test fun ownerAdds() = runTest {
        vehicles.put(TestData.vehicle())
        save("v1", draft, null).getOrThrow()
        assertEquals(listOf("addRecord"), compliance.calls)
    }
}

class JoinVehicleUseCaseTest : UseCaseTestBase() {
    private val join = JoinVehicleUseCase(vehicles, auth)

    @Test fun invalidFormat() = runTest { assertEquals(DomainException.InvalidInviteCode, join("AB1").exceptionOrNull()) }

    @Test fun unknownCode() = runTest { assertEquals(DomainException.InvalidInviteCode, join("ZZZ222").exceptionOrNull()) }

    @Test fun joinsAsContributor() = runTest {
        vehicles.put(TestData.vehicle())
        auth.setUser(USER_B)
        assertEquals("v1", join(" abc-234 ").getOrThrow())
        assertEquals(Role.CONTRIBUTOR, vehicles.vehicles.value.getValue("v1").roleOf("B"))
    }

    @Test fun existingMemberGetsIdWithoutJoining() = runTest {
        vehicles.put(TestData.vehicle())
        assertEquals("v1", join("ABC234").getOrThrow())
        assertTrue("joinVehicle" !in vehicles.calls)
    }

    @Test fun networkErrorPassesThrough() = runTest {
        vehicles.put(TestData.vehicle())
        vehicles.failWith = DomainException.NetworkRequired
        assertEquals(DomainException.NetworkRequired, join("ABC234").exceptionOrNull())
    }
}

class MembershipUseCaseTest : UseCaseTestBase() {
    private val leave = LeaveVehicleUseCase(vehicles, auth)
    private val manage = ManageMembersUseCase(vehicles, auth)
    private val regenerate = RegenerateInviteCodeUseCase(vehicles, auth)

    @Test fun lastOwnerCannotLeave() = runTest {
        vehicles.put(TestData.vehicle())
        assertEquals(DomainException.LastOwnerCannotLeave, leave("v1").exceptionOrNull())
    }

    @Test fun secondOwnerCanLeave() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor.copy(role = Role.OWNER))))
        assertTrue(leave("v1").isSuccess)
        assertNull(vehicles.vehicles.value.getValue("v1").roleOf("A"))
    }

    @Test fun contributorCanLeave() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(USER_B)
        assertTrue(leave("v1").isSuccess)
    }

    @Test fun ownerChangesRoleButCannotDemoteLastOwner() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        manage.changeRole("v1", "B", Role.VIEWER).getOrThrow()
        assertEquals(Role.VIEWER, vehicles.vehicles.value.getValue("v1").roleOf("B"))
        assertEquals(DomainException.LastOwnerCannotLeave, manage.changeRole("v1", "A", Role.VIEWER).exceptionOrNull())
    }

    @Test fun nonOwnerCannotManage() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(USER_B)
        assertEquals(DomainException.PermissionDenied, manage.remove("v1", "A").exceptionOrNull())
    }

    @Test fun regenerateRetriesWhenTaken() = runTest {
        vehicles.put(TestData.vehicle())
        vehicles.regenerateFailures = 2
        val code = regenerate("v1").getOrThrow()
        assertNotEquals("ABC234", code)
        assertEquals(code, vehicles.vehicles.value.getValue("v1").inviteCode)
    }

    @Test fun regenerateDeniedForContributor() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(USER_B)
        assertEquals(DomainException.PermissionDenied, regenerate("v1").exceptionOrNull())
    }

    @Test fun deleteVehicleOwnerOnly() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(USER_B)
        assertEquals(DomainException.PermissionDenied, DeleteVehicleUseCase(vehicles, auth)("v1").exceptionOrNull())
        auth.setUser(USER_A)
        assertTrue(DeleteVehicleUseCase(vehicles, auth)("v1").isSuccess)
        assertTrue(vehicles.vehicles.value.isEmpty())
    }
}

class ObserveUseCasesTest : UseCaseTestBase() {
    @Test fun emptyGarageEmitsOnce() = runTest {
        ObserveGarageUseCase(auth, vehicles, compliance, clock)().test {
            val overview = awaitItem()
            assertTrue(overview.cards.isEmpty() && overview.attention.isEmpty())
        }
    }

    @Test fun attentionOrderedAndArchivedSkipped() = runTest {
        vehicles.put(TestData.vehicle(id = "v1"), TestData.vehicle(id = "v2", name = "Old", status = VehicleStatus.ARCHIVED))
        compliance.put(
            TestData.record(id = "c1", vehicleId = "v1", docType = DocType.PUCC, validUntil = clock.today.plusDays(10)),
            TestData.record(id = "c2", vehicleId = "v1", docType = DocType.TAX, validUntil = clock.today.minusDays(5)),
            TestData.record(id = "c3", vehicleId = "v1", docType = DocType.INSURANCE, validUntil = clock.today.plusDays(200)),
            TestData.record(id = "c4", vehicleId = "v2", docType = DocType.TAX, validUntil = clock.today.minusDays(50)),
        )
        ObserveGarageUseCase(auth, vehicles, compliance, clock)().test {
            val overview = expectMostRecentItem()
            assertEquals(2, overview.cards.size)
            assertEquals(listOf(DocType.TAX, DocType.PUCC), overview.attention.map { it.docType })
            assertTrue(overview.attention.all { it.vehicleId == "v1" })
        }
    }

    @Test fun garageSpend() = runTest {
        val spend = ObserveGarageSpendUseCase(vehicles, logs)
        spend(2026).test { assertEquals(0, awaitItem().totalPaise) }
        vehicles.put(TestData.vehicle(id = "v1"), TestData.vehicle(id = "v2", name = "Second"))
        logs.put(TestData.log(id = "1", vehicleId = "v1", costPaise = 100), TestData.log(id = "2", vehicleId = "v2", costPaise = 250))
        spend(2026).test {
            val s = expectMostRecentItem()
            assertEquals(350, s.totalPaise)
            assertEquals("v2", s.byVehicle.first().vehicleId)
        }
    }

    @Test fun remindersRespectSettingsAndMarking() = runTest {
        vehicles.put(TestData.vehicle())
        compliance.put(TestData.record(validUntil = clock.today.plusDays(5)))
        val plan = PlanRemindersUseCase(auth, vehicles, compliance, settings, clock)
        val due = plan()
        assertEquals(1, due.size)
        plan.markNotified(due.single())
        assertTrue(plan().isEmpty())
        settings.enabled.value = false
        settings.buckets.clear()
        assertTrue(plan().isEmpty())
    }
}
