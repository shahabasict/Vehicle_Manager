package com.vehiclemanager.app

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import app.cash.turbine.test
import com.vehiclemanager.app.ui.OFFLINE_SAVED_MESSAGE
import com.vehiclemanager.app.ui.common.FormMode
import com.vehiclemanager.app.ui.complianceform.ComplianceFormViewModel
import com.vehiclemanager.app.ui.garage.GarageFilter
import com.vehiclemanager.app.ui.garage.GarageUiState
import com.vehiclemanager.app.ui.garage.GarageViewModel
import com.vehiclemanager.app.ui.garagespend.GarageSpendViewModel
import com.vehiclemanager.app.ui.join.JoinEffect
import com.vehiclemanager.app.ui.join.JoinVehicleViewModel
import com.vehiclemanager.app.ui.logform.LogFormViewModel
import com.vehiclemanager.app.ui.settings.SettingsViewModel
import com.vehiclemanager.app.ui.signin.SignInViewModel
import com.vehiclemanager.app.ui.vehicle.VehicleDetailEffect
import com.vehiclemanager.app.ui.vehicle.VehicleDetailViewModel
import com.vehiclemanager.app.ui.vehicle.members.MembersViewModel
import com.vehiclemanager.app.ui.vehicle.spend.SpendViewModel
import com.vehiclemanager.app.ui.vehicleform.VehicleFormEffect
import com.vehiclemanager.app.ui.vehicleform.VehicleFormViewModel
import com.vehiclemanager.domain.fake.TestData
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Field
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.usecase.DeleteEntryUseCase
import com.vehiclemanager.domain.usecase.DeleteVehicleUseCase
import com.vehiclemanager.domain.usecase.JoinVehicleUseCase
import com.vehiclemanager.domain.usecase.LeaveVehicleUseCase
import com.vehiclemanager.domain.usecase.ManageMembersUseCase
import com.vehiclemanager.domain.usecase.ObserveGarageSpendUseCase
import com.vehiclemanager.domain.usecase.ObserveGarageUseCase
import com.vehiclemanager.domain.usecase.RegenerateInviteCodeUseCase
import com.vehiclemanager.domain.usecase.SaveComplianceRecordUseCase
import com.vehiclemanager.domain.usecase.SaveLogEntryUseCase
import com.vehiclemanager.domain.usecase.SaveVehicleUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SignInViewModelTest : VmTest() {
    private val testSignIn = FakeTestSignIn()
    private fun vm() = SignInViewModel(auth.also { it.setUser(null) }, testSignIn)

    @Test fun tokenSignsIn() {
        val vm = vm()
        vm.onIdToken("tok")
        assertEquals("tok", auth.currentUser.value?.uid)
        assertNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test fun repositoryFailureShowsError() {
        auth.failWith = DomainException.Unknown("Bad token")
        val vm = vm()
        vm.onIdToken("tok")
        assertEquals("Bad token", vm.uiState.value.error)
    }

    @Test fun cancelIsSilentAndMissingAccountExplained() {
        val vm = vm()
        vm.onGoogleError(GetCredentialCancellationException())
        assertNull(vm.uiState.value.error)
        vm.onGoogleError(NoCredentialException())
        assertTrue(vm.uiState.value.error!!.startsWith("No Google account"))
    }

    @Test fun testUsersFollowEmulatorFlag() {
        assertTrue(vm().uiState.value.showTestUsers)
        assertFalse(SignInViewModel(auth, FakeTestSignIn(enabled = false)).uiState.value.showTestUsers)
        vm().onTestUser("b")
        assertEquals(listOf("b"), testSignIn.keys)
    }
}

class GarageViewModelTest : VmTest() {
    private fun vm() = GarageViewModel(ObserveGarageUseCase(auth, vehicles, compliance, clock))

    @Test fun emptyGarage() = runTest {
        vm().uiState.test {
            val s = expectMostRecentItem() as GarageUiState.Content
            assertTrue(s.isEmpty)
        }
    }

    @Test fun filterSplitsActiveAndArchived() = runTest {
        vehicles.put(TestData.vehicle(id = "v1"), TestData.vehicle(id = "v2", name = "Old", status = VehicleStatus.ARCHIVED))
        val vm = vm()
        vm.uiState.test {
            var s = expectMostRecentItem() as GarageUiState.Content
            assertEquals(listOf("v1"), s.cards.map { it.vehicle.id })
            assertEquals(1, s.activeCount); assertEquals(1, s.archivedCount)
            vm.setFilter(GarageFilter.ARCHIVED)
            s = expectMostRecentItem() as GarageUiState.Content
            assertEquals(listOf("v2"), s.cards.map { it.vehicle.id })
        }
    }

    @Test fun listenerErrorShowsErrorState() = runTest {
        vehicles.flowError = IllegalStateException("boom")
        vm().uiState.test { assertTrue(expectMostRecentItem() is GarageUiState.Error) }
    }
}

class VehicleFormViewModelTest : VmTest() {
    private fun vm(vararg args: Pair<String, Any?>) =
        VehicleFormViewModel(handle(*args), vehicles, SaveVehicleUseCase(vehicles, auth), snackbar)

    @Test fun createEmitsSaved() = runTest {
        val vm = vm()
        vm.onName("Test Swift"); vm.onRegNumber("kl01aa0001"); vm.onOdometer("12000")
        vm.effects.test {
            vm.save()
            val saved = awaitItem() as VehicleFormEffect.Saved
            assertTrue(saved.created)
            assertEquals("KL01AA0001", vehicles.vehicles.value.getValue(saved.vehicleId).regNumber)
        }
    }

    @Test fun fieldErrors() {
        val vm = vm()
        vm.save()
        assertEquals(setOf(Field.ODOMETER), vm.uiState.value.errors.keys)
        vm.onName("Test Swift"); vm.onRegNumber("AB"); vm.onOdometer("10")
        vm.save()
        assertEquals(setOf(Field.REG_NUMBER), vm.uiState.value.errors.keys)
    }

    @Test fun editPrefillsAndQueuedShowsOfflineMessage() = runTest {
        vehicles.put(TestData.vehicle())
        vehicles.nextOutcome = WriteOutcome.QUEUED
        val vm = vm("vehicleId" to "v1")
        assertEquals("Test Swift", vm.uiState.value.name)
        assertTrue(vm.uiState.value.isEdit)
        vm.effects.test {
            vm.save()
            assertFalse((awaitItem() as VehicleFormEffect.Saved).created)
        }
        assertEquals(OFFLINE_SAVED_MESSAGE, nextSnackbar())
    }
}

class VehicleDetailViewModelTest : VmTest() {
    private fun vm() = VehicleDetailViewModel(
        handle("vehicleId" to "v1", "tab" to 1), vehicles, auth, SaveVehicleUseCase(vehicles, auth),
        DeleteVehicleUseCase(vehicles, auth), LeaveVehicleUseCase(vehicles, auth), snackbar,
    )

    @Test fun permissionsPerRole() {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        val ownerVm = vm()
        assertTrue(ownerVm.uiState.value.canEdit)
        assertEquals(1, ownerVm.uiState.value.selectedTab)
        auth.setUser(TestData.USER_B)
        val c = vm().uiState.value
        assertFalse(c.canEdit); assertTrue(c.canAddEntries); assertFalse(c.canDelete)
    }

    @Test fun losingAccessCloses() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        auth.setUser(TestData.USER_B)
        val vm = vm()
        vm.effects.test {
            vehicles.removeMember("v1", "B")
            assertEquals(VehicleDetailEffect.Close, awaitItem())
        }
    }

    @Test fun statusChangeAndLastOwnerLeave() = runTest {
        vehicles.put(TestData.vehicle())
        val vm = vm()
        vm.setStatus(VehicleStatus.PARKED)
        assertEquals(VehicleStatus.PARKED, vehicles.vehicles.value.getValue("v1").status)
        vm.leave()
        assertTrue(nextSnackbar().startsWith("You're the only owner"))
    }
}

class LogFormViewModelTest : VmTest() {
    private fun vm(vararg args: Pair<String, Any?>) = LogFormViewModel(
        handle("vehicleId" to "v1", *args), vehicles, logs, auth, SaveLogEntryUseCase(vehicles, logs, auth, clock),
        DeleteEntryUseCase(vehicles, logs, compliance, auth), snackbar, clock,
    )

    @Test fun higherOdometerAndAmountParsing() {
        vehicles.put(TestData.vehicle(odometerKm = 12_000))
        val vm = vm()
        vm.onTitle("Periodic service"); vm.onOdometer("12,500"); vm.onAmount("1,250.50")
        vm.save()
        assertEquals(12_500L, logs.lastNewOdometer)
        assertEquals(125_050L, logs.lastDraft?.costPaise)
    }

    @Test fun lowerOdometerDoesNotRaise() {
        vehicles.put(TestData.vehicle(odometerKm = 12_000))
        val vm = vm()
        vm.onTitle("Wash"); vm.onOdometer("11000")
        vm.save()
        assertNull(logs.lastNewOdometer)
    }

    @Test fun badAmountAndFutureDate() {
        vehicles.put(TestData.vehicle())
        val vm = vm()
        vm.onTitle("Wash"); vm.onAmount("1.2.3")
        vm.save()
        assertEquals(setOf(Field.AMOUNT), vm.uiState.value.errors.keys)
        vm.onAmount(""); vm.onDate(clock.today.plusDays(1))
        vm.save()
        assertEquals(setOf(Field.DATE), vm.uiState.value.errors.keys)
    }

    @Test fun contributorSeesOwnersLogReadOnly() {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        logs.put(TestData.log(id = "l1", loggedByUid = "A"))
        auth.setUser(TestData.USER_B)
        assertEquals(FormMode.READ_ONLY, vm("logId" to "l1").uiState.value.mode)
    }

    @Test fun ownerCanDelete() {
        vehicles.put(TestData.vehicle())
        logs.put(TestData.log(id = "l1", loggedByUid = "A"))
        val vm = vm("logId" to "l1")
        assertTrue(vm.uiState.value.canDelete)
        vm.delete()
        assertTrue("deleteLog" in logs.calls)
    }
}

class ComplianceFormViewModelTest : VmTest() {
    private fun vm(vararg args: Pair<String, Any?>) = ComplianceFormViewModel(
        handle("vehicleId" to "v1", *args), vehicles, compliance, auth, SaveComplianceRecordUseCase(vehicles, compliance, auth),
        DeleteEntryUseCase(vehicles, logs, compliance, auth), snackbar, clock,
    )

    @Test fun renewPrefillsProviderAndStart() {
        vehicles.put(TestData.vehicle())
        compliance.put(TestData.record(validUntil = clock.today.plusDays(10)))
        val s = vm("docType" to "INSURANCE").uiState.value
        assertEquals("Test Insurer", s.provider)
        assertEquals(clock.today.plusDays(11), s.validFrom)
        assertEquals("", s.referenceNo)
    }

    @Test fun renewFarAwayLeavesStartEmpty() {
        vehicles.put(TestData.vehicle())
        compliance.put(TestData.record(validUntil = clock.today.plusDays(100)))
        assertNull(vm("docType" to "INSURANCE").uiState.value.validFrom)
    }

    @Test fun plusOneYearAndRequiredExpiry() {
        vehicles.put(TestData.vehicle())
        val vm = vm("docType" to "TAX")
        vm.save()
        assertEquals(setOf(Field.VALID_UNTIL), vm.uiState.value.errors.keys)
        vm.onValidFrom(LocalDate.of(2026, 4, 1))
        vm.plusMonths(12)
        assertEquals(LocalDate.of(2027, 3, 31), vm.uiState.value.validUntil)
    }

    @Test fun contributorSeesOwnersRecordReadOnly() {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        compliance.put(TestData.record(id = "c1", createdByUid = "A"))
        auth.setUser(TestData.USER_B)
        assertEquals(FormMode.READ_ONLY, vm("recordId" to "c1").uiState.value.mode)
    }

    @Test fun electricVehicleHasNoPuccOption() {
        vehicles.put(TestData.vehicle(fuelType = com.vehiclemanager.domain.model.FuelType.ELECTRIC))
        assertFalse(DocType.PUCC in vm().uiState.value.applicableTypes)
    }
}

class JoinVehicleViewModelTest : VmTest() {
    private fun vm() = JoinVehicleViewModel(JoinVehicleUseCase(vehicles, auth))

    @Test fun filtersInput() {
        val vm = vm()
        vm.onCodeChange("ab-c 1o2")
        assertEquals("ABC2", vm.uiState.value.code)
        assertFalse(vm.uiState.value.canSubmit)
    }

    @Test fun errorsAndSuccess() = runTest {
        vehicles.put(TestData.vehicle())
        auth.setUser(TestData.USER_B)
        val vm = vm()
        vm.onCodeChange("ZZZ222"); vm.join()
        assertEquals("No vehicle found for this code", vm.uiState.value.error)
        vehicles.failWith = DomainException.NetworkRequired
        vm.onCodeChange("ABC234"); vm.join()
        assertEquals("You need to be online to join", vm.uiState.value.error)
        vehicles.failWith = null
        vm.effects.test {
            vm.join()
            assertEquals(JoinEffect.Joined("v1"), awaitItem())
        }
    }
}

class MembersViewModelTest : VmTest() {
    private fun vm() = MembersViewModel(
        handle("vehicleId" to "v1"), vehicles, auth, ManageMembersUseCase(vehicles, auth), RegenerateInviteCodeUseCase(vehicles, auth), snackbar,
    )

    @Test fun ownerSeesCodeContributorDoesNot() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        vm().uiState.test { assertEquals("ABC234", expectMostRecentItem().inviteCode) }
        auth.setUser(TestData.USER_B)
        vm().uiState.test { assertNull(expectMostRecentItem().inviteCode) }
    }

    @Test fun changeRoleAndRegenerate() = runTest {
        vehicles.put(TestData.vehicle(members = listOf(owner, contributor)))
        val vm = vm()
        vm.uiState.test {
            vm.changeRole("B", Role.VIEWER)
            assertEquals(Role.VIEWER, vehicles.vehicles.value.getValue("v1").roleOf("B"))
            vm.regenerate()
            val code = vehicles.vehicles.value.getValue("v1").inviteCode
            assertTrue(code != "ABC234")
            assertEquals(code, expectMostRecentItem().inviteCode)
            cancelAndIgnoreRemainingEvents()
        }
    }
}

class SpendViewModelsTest : VmTest() {
    @Test fun vehicleSpendYears() = runTest {
        logs.put(TestData.log(id = "1", performedAt = LocalDate.of(2026, 2, 1), costPaise = 100), TestData.log(id = "2", performedAt = LocalDate.of(2024, 2, 1), costPaise = 50))
        val vm = SpendViewModel(handle("vehicleId" to "v1"), logs, clock)
        vm.uiState.test {
            var s = expectMostRecentItem()
            assertEquals(2026, s.year); assertEquals(100, s.summary!!.totalPaise)
            assertEquals(listOf(2026, 2024), s.years)
            vm.setYear(2024)
            s = expectMostRecentItem()
            assertEquals(50, s.summary!!.totalPaise)
        }
    }

    @Test fun garageSpendTotalsAndEmpty() = runTest {
        GarageSpendViewModel(ObserveGarageSpendUseCase(vehicles, logs), clock).uiState.test {
            assertEquals(0L, expectMostRecentItem().summary?.totalPaise)
        }
        vehicles.put(TestData.vehicle(id = "v1"), TestData.vehicle(id = "v2", name = "Second"))
        logs.put(TestData.log(id = "1", vehicleId = "v1", costPaise = 450_000), TestData.log(id = "2", vehicleId = "v2", costPaise = 150_000))
        GarageSpendViewModel(ObserveGarageSpendUseCase(vehicles, logs), clock).uiState.test {
            assertEquals(600_000L, expectMostRecentItem().summary?.totalPaise)
        }
    }
}

class SettingsViewModelTest : VmTest() {
    @Test fun remindersAndSignOut() = runTest {
        val signOut = FakeSignOut()
        val vm = SettingsViewModel(auth, settings, signOut, FakeSampleData(), snackbar)
        vm.setReminders(false)
        assertFalse(settings.remindersEnabled.first())
        vm.signOut()
        assertEquals(1, signOut.calls)
    }
}
