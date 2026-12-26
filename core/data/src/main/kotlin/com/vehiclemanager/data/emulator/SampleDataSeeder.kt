package com.vehiclemanager.data.emulator

import com.vehiclemanager.domain.logic.InviteCode
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.ComplianceDraft
import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.LogDraft
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.VehicleStatus
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.ComplianceRepository
import com.vehiclemanager.domain.repository.LogRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import com.vehiclemanager.domain.util.Clock
import javax.inject.Inject

/**
 * Emulator builds only: fills the emulator with realistic fake data for Test User A, then has Test User B join one
 * vehicle and add a log, then signs A back in. Everything goes through the real repositories and security rules.
 */
class SampleDataSeeder @Inject constructor(
    private val emulatorAuth: EmulatorAuth,
    private val auth: AuthRepository,
    private val vehicles: VehicleRepository,
    private val compliance: ComplianceRepository,
    private val logs: LogRepository,
    private val clock: Clock,
) {
    suspend fun seed() {
        check(emulatorAuth.enabled) { "Emulator builds only" }
        val today = clock.today()
        emulatorAuth.signInTestUser("a")
        val a = auth.currentUser.value!!

        val swiftCode = InviteCode.generate()
        val swift = vehicle(a, swiftCode, "Family Swift", "KL01AA0001", VehicleCategory.CAR, FuelType.PETROL, 24_350)
        doc(a, swift, DocType.INSURANCE, today.minusDays(165), today.plusDays(200), "POL-TEST-2026", "Test Insurer")
        doc(a, swift, DocType.INSURANCE, today.minusDays(530), today.minusDays(166), "POL-TEST-2025", "Test Insurer")
        doc(a, swift, DocType.PUCC, today.minusDays(168), today.plusDays(12), "PUC-TEST-118", "Test Emission Centre")
        doc(a, swift, DocType.TAX, today.minusYears(3), today.plusYears(12), "TAX-TEST-77", "Test RTO")
        log(a, swift, LogCategory.SERVICE, "Periodic service", today.minusDays(20), 24_350, 6_250_00, "Test Motors")
        log(a, swift, LogCategory.WASH, "Full wash", today.minusDays(9), null, 450_00, "Sparkle Wash")
        log(a, swift, LogCategory.ALIGNMENT, "Alignment and balancing", today.minusDays(95), 22_900, 1_200_00, "Test Tyres")
        log(a, swift, LogCategory.GENERAL, "Battery", today.minusDays(150), 21_700, 5_400_00, "Test Batteries")
        log(a, swift, LogCategory.SERVICE, "Oil change", today.minusDays(200), 20_100, 2_850_00, "Test Motors")
        log(a, swift, LogCategory.WASH, "Interior cleaning", today.minusDays(260), null, 900_00, "Sparkle Wash")
        log(a, swift, LogCategory.GENERAL, "Tyres", today.minusDays(400), 15_000, 18_000_00, "Test Tyres")

        val activa = vehicle(a, InviteCode.generate(), "Activa", "KL01BB0002", VehicleCategory.BIKE, FuelType.PETROL, 8_120)
        doc(a, activa, DocType.INSURANCE, today.minusDays(371), today.minusDays(6), "POL-TEST-BIKE", "Test Insurer")
        doc(a, activa, DocType.PUCC, today.minusDays(60), today.plusDays(120), "PUC-TEST-221", "Test Emission Centre")
        log(a, activa, LogCategory.SERVICE, "Periodic service", today.minusDays(45), 8_120, 1_450_00, "Test Two Wheelers")
        log(a, activa, LogCategory.WASH, "Exterior wash", today.minusDays(3), null, 150_00, "Sparkle Wash")

        val nexon = vehicle(a, InviteCode.generate(), "Nexon EV", "KL01CC0003", VehicleCategory.CAR, FuelType.ELECTRIC, 3_400,
            VehicleStatus.IN_WORKSHOP)
        doc(a, nexon, DocType.INSURANCE, today.minusDays(65), today.plusDays(300), "POL-TEST-EV", "Test Insurer")
        doc(a, nexon, DocType.TAX, today.minusDays(65), today.plusYears(15), "TAX-TEST-EV", "Test RTO")
        log(a, nexon, LogCategory.SERVICE, "First free service", today.minusDays(14), 3_400, 0, "Test EV Centre")

        val alto = vehicle(a, InviteCode.generate(), "Old Alto", "KL01DD0004", VehicleCategory.CAR, FuelType.PETROL, 96_500,
            VehicleStatus.ARCHIVED)
        log(a, alto, LogCategory.SERVICE, "Last service before sale", today.minusDays(420), 96_500, 3_100_00, "Test Motors")

        // Test User B joins the Swift with its invite code and logs a wash.
        emulatorAuth.signInTestUser("b")
        val b = auth.currentUser.value!!
        val swiftId = vehicles.findVehicleIdByInviteCode(swiftCode)!!
        vehicles.joinVehicle(swiftId, swiftCode, b)
        log(b, swiftId, LogCategory.WASH, "Exterior wash", today.minusDays(30), null, 300_00, "Sparkle Wash")

        emulatorAuth.signInTestUser("a")
    }

    private suspend fun vehicle(
        owner: AppUser, code: String, name: String, reg: String, category: VehicleCategory, fuel: FuelType,
        km: Long, status: VehicleStatus = VehicleStatus.ACTIVE,
    ): String = vehicles.createVehicle(VehicleDraft(name, reg, category, fuel, km, status), code, owner).id

    private suspend fun doc(
        author: AppUser, vehicleId: String, type: DocType, from: java.time.LocalDate, until: java.time.LocalDate,
        ref: String, provider: String,
    ) = compliance.addRecord(vehicleId, ComplianceDraft(type, ref, provider, from, until, ""), author)

    private suspend fun log(
        author: AppUser, vehicleId: String, category: LogCategory, title: String, date: java.time.LocalDate,
        km: Long?, costPaise: Long, vendor: String,
    ) = logs.addLog(vehicleId, LogDraft(category, title, date, km, costPaise, vendor, ""), author, null)
}
