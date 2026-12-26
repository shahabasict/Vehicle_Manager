# Task 02 — Domain models and pure logic, with tests

**Goal:** all business rules as plain Kotlin in `:core:domain`, fully unit-tested on the JVM. No Android, no Firebase.
**Read first:** `core/domain/build.gradle.kts`.
**Base path:** `core/domain/src/main/kotlin/com/vehiclemanager/domain/`. Tests go in `core/domain/src/test/kotlin/com/vehiclemanager/domain/`.

## 1. Models (`model/`)
```kotlin
// Enums.kt
enum class VehicleCategory { CAR, BIKE }
enum class FuelType { PETROL, DIESEL, CNG, ELECTRIC }
enum class VehicleStatus { ACTIVE, IN_WORKSHOP, PARKED, ARCHIVED }
enum class Role { OWNER, CONTRIBUTOR, VIEWER }
enum class DocType { INSURANCE, PUCC, TAX, FITNESS }      // this order = display order
enum class LogCategory { SERVICE, ALIGNMENT, WASH, GENERAL }
enum class ComplianceStatus { VALID, EXPIRING_SOON, EXPIRED }
enum class WriteOutcome { SYNCED, QUEUED }

// AppUser.kt
data class AppUser(val uid: String, val displayName: String, val email: String?)

// Vehicle.kt
data class Member(val uid: String, val name: String, val role: Role)
data class Vehicle(
    val id: String, val name: String, val regNumber: String,
    val category: VehicleCategory, val fuelType: FuelType,
    val odometerKm: Long, val status: VehicleStatus,
    val inviteCode: String, val members: List<Member>,
    val createdByUid: String, val hasPendingWrites: Boolean = false,
) {
    fun roleOf(uid: String): Role? = members.firstOrNull { it.uid == uid }?.role
    val ownerCount: Int get() = members.count { it.role == Role.OWNER }
}
data class VehicleDraft(
    val name: String, val regNumber: String, val category: VehicleCategory,
    val fuelType: FuelType, val odometerKm: Long, val status: VehicleStatus = VehicleStatus.ACTIVE,
)

// ComplianceRecord.kt
data class ComplianceRecord(
    val id: String, val vehicleId: String, val docType: DocType,
    val referenceNo: String, val provider: String,
    val validFrom: java.time.LocalDate?, val validUntil: java.time.LocalDate,
    val notes: String, val createdByUid: String, val createdByName: String,
    val hasPendingWrites: Boolean = false,
)
data class ComplianceDraft(
    val docType: DocType, val referenceNo: String, val provider: String,
    val validFrom: java.time.LocalDate?, val validUntil: java.time.LocalDate?, val notes: String,
)

// LogEntry.kt
data class LogEntry(
    val id: String, val vehicleId: String, val category: LogCategory, val title: String,
    val performedAt: java.time.LocalDate, val odometerKm: Long?, val costPaise: Long,
    val vendor: String, val notes: String, val loggedByUid: String, val loggedByName: String,
    val hasPendingWrites: Boolean = false,
)
data class LogDraft(
    val category: LogCategory, val title: String, val performedAt: java.time.LocalDate,
    val odometerKm: Long?, val costPaise: Long, val vendor: String, val notes: String,
)

// DomainException.kt
sealed class DomainException(message: String) : Exception(message) {
    object NotSignedIn : DomainException("Not signed in")
    object PermissionDenied : DomainException("You don't have permission to do this")
    object InvalidInviteCode : DomainException("No vehicle found for this code")
    object LastOwnerCannotLeave : DomainException("You're the only owner. Make someone else an owner first, or delete the vehicle.")
    object NetworkRequired : DomainException("You need to be online for this")
    object NotFound : DomainException("This item no longer exists")
    data class Validation(val errors: List<ValidationError>) : DomainException("Please fix the highlighted fields")
    data class Unknown(val reason: String) : DomainException(reason)
}
data class ValidationError(val field: Field, val message: String)
enum class Field { NAME, REG_NUMBER, ODOMETER, TITLE, DATE, AMOUNT, VENDOR, NOTES, REFERENCE, PROVIDER, VALID_FROM, VALID_UNTIL, DOC_TYPE, INVITE_CODE }
```

## 2. Logic (`logic/`). Each is an `object` with pure functions.

**`IndianNumberFormat.group(n: Long): String`** uses Indian digit grouping:
`0→"0"`, `999→"999"`, `1000→"1,000"`, `100000→"1,00,000"`, `12345678→"1,23,45,678"`. Negative numbers get a `-` prefix.

**`Money`**
- `parseToPaise(input: String): Long?`:
  - Trims, strips `₹` and `,`, then requires `^\d{1,10}(\.\d{1,2})?$`.
  - `"" → null`, `"1250" → 125000`, `"1,250.5" → 125050`, `"₹99.99" → 9999`.
  - `"-5"`, `"abc"`, `"1.234"` → null.
  - More than ₹10,00,00,000 (10 crore) → null.
- `format(paise: Long): String`:
  - Whole rupees → `"₹1,25,000"`. Otherwise two decimals → `"₹1,250.50"`. `0 → "₹0"`.
- `toInputText(paise: Long): String` gives the text a form field shows: `125000 → "1250"`, `125050 → "1250.50"`, `0 → ""`.

**`Odometer`**
- `MAX_KM = 2_000_000L`
- `parse(input: String): Long?`: trims and removes commas. Digits only, 0..MAX_KM. Empty → null.
- `format(km: Long) = IndianNumberFormat.group(km) + " km"`
- `newVehicleOdometer(current: Long, entryKm: Long?): Long?` returns `entryKm` only if it is not null and greater than `current`, otherwise null.

**`RegNumber`**
- `normalize(input)`: uppercase, then remove spaces, `-` and `.`.
- `isValid(normalized)`: matches `^[A-Z0-9]{4,12}$` and has at least one letter and one digit.

**`InviteCode`**
- `ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"`, `LENGTH = 6`
- `generate(random: kotlin.random.Random = java.security.SecureRandom().asKotlinRandom()): String`
- `normalize(input)`: uppercase, then remove spaces and `-`.
- `isValid(code)`: length 6 and every character is in ALPHABET.

**`ComplianceEvaluator`**
```kotlin
const val EXPIRING_SOON_DAYS = 30L
fun daysLeft(validUntil: LocalDate, today: LocalDate): Long          // ChronoUnit.DAYS.between(today, validUntil)
fun status(validUntil: LocalDate, today: LocalDate): ComplianceStatus // <0 EXPIRED, 0..30 EXPIRING_SOON, else VALID
fun applicableDocTypes(fuel: FuelType): List<DocType>               // DocType.entries, minus PUCC if ELECTRIC
fun currentRecords(records: List<ComplianceRecord>): Map<DocType, ComplianceRecord> // max validUntil per type
fun summarize(fuel: FuelType, records: List<ComplianceRecord>, today: LocalDate): VehicleHealth
```
```kotlin
data class DocStatusItem(val docType: DocType, val current: ComplianceRecord?, val status: ComplianceStatus?,
                         val daysLeft: Long?, val history: List<ComplianceRecord>) // history = older records, newest first
data class VehicleHealth(val items: List<DocStatusItem>, val worst: ComplianceStatus?,
                         val expiredCount: Int, val expiringCount: Int, val missingCount: Int)
```
- `items`: one per applicable doc type, in display order.
- `worst`: EXPIRED > EXPIRING_SOON > VALID, counting only items that have a current record. Null if none do.

**`Permissions`** (`role` may be null, meaning not a member, which gives false everywhere):
- `canEditVehicle(role)`, `canManageMembers(role)`, `canSeeInviteCode(role)`, `canDelete(role)`: OWNER only.
- `canAddEntries(role)`: OWNER or CONTRIBUTOR.
- `canEditEntry(role, authorUid, myUid)`: OWNER, or CONTRIBUTOR when `authorUid == myUid`.

**`Validators`**: each returns `List<ValidationError>` (empty means OK).
- `vehicle(d: VehicleDraft)`: name trimmed 1..40 (NAME). `RegNumber.isValid(normalize(regNumber))` (REG_NUMBER, "Use letters and digits, e.g. KL01AB1234"). odometer 0..MAX_KM (ODOMETER).
- `log(d: LogDraft, today: LocalDate)`: title trimmed 1..60 (TITLE). performedAt not after today (DATE, "Date can't be in the future"). odometer null or 0..MAX_KM. costPaise 0..10_000_000_000 (AMOUNT). vendor ≤60. notes ≤500.
- `compliance(d: ComplianceDraft, fuel: FuelType)`: validUntil not null (VALID_UNTIL, "Choose the expiry date"). validFrom null or ≤ validUntil (VALID_FROM, "Must be before the expiry date"). referenceNo ≤40. provider ≤60. notes ≤300. PUCC with ELECTRIC → DOC_TYPE "PUCC isn't needed for electric vehicles".

**`SpendCalculator`**
```kotlin
data class SpendSummary(val year: Int, val totalPaise: Long, val byCategory: Map<LogCategory, Long>,
                        val byMonth: List<Long>, val entryCount: Int)  // byCategory has all 4 keys in enum order; byMonth size 12
data class VehicleSpend(val vehicleId: String, val vehicleName: String, val regNumber: String, val totalPaise: Long)
data class GarageSpendSummary(val year: Int, val totalPaise: Long, val byVehicle: List<VehicleSpend>,
                              val byCategory: Map<LogCategory, Long>, val entryCount: Int)  // byVehicle sorted by total desc, includes 0-spend vehicles
fun forVehicle(logs: List<LogEntry>, year: Int): SpendSummary          // only logs with performedAt.year == year
fun forGarage(vehicles: List<Vehicle>, logsByVehicle: Map<String, List<LogEntry>>, year: Int): GarageSpendSummary
fun availableYears(logs: List<LogEntry>, currentYear: Int): List<Int> // distinct years plus currentYear, newest first
```

**`ReminderPlanner`**
```kotlin
enum class ReminderBucket(val days: Int) { D30(30), D7(7), D1(1), D0(0) }
data class Reminder(val key: String, val vehicleId: String, val vehicleName: String, val regNumber: String,
                    val docType: DocType, val validUntil: LocalDate, val daysLeft: Long, val bucket: ReminderBucket)
fun bucketFor(daysLeft: Long): ReminderBucket?   // <=0 D0, <=1 D1, <=7 D7, <=30 D30, else null
fun shouldNotify(current: ReminderBucket?, lastNotified: ReminderBucket?): Boolean // current != null && (last == null || current.days < last.days)
fun keyFor(record: ComplianceRecord) = "${record.id}|${record.validUntil}"
fun plan(vehicles: List<Vehicle>, recordsByVehicle: Map<String, List<ComplianceRecord>>, today: LocalDate,
         lastNotified: (String) -> ReminderBucket?): List<Reminder>
```
`plan` rules:
- Skip ARCHIVED vehicles.
- Use only current records (`ComplianceEvaluator.currentRecords`) of applicable doc types.
- Include a record when `shouldNotify(bucketFor(daysLeft), lastNotified(key))`.
- Sort by daysLeft, smallest first.

## 3. Tests (JUnit4 + `kotlin.test` asserts). One test class per object, covering at least:
- **IndianNumberFormatTest:** all examples above.
- **MoneyTest:** every parse and format example above, plus `toInputText`.
- **OdometerTest:** parse `"12,500"`→12500. `""`→null. `"2000001"`→null. `newVehicleOdometer(100, 150)=150`, `(100, 100)=null`, `(100, 50)=null`, `(100, null)=null`.
- **RegNumberTest:** `"kl 01-ab 1234"` → `"KL01AB1234"` (valid). `"ABCD"` invalid (no digit). `"12345"` invalid. A 13-character value is invalid.
- **InviteCodeTest:** 1000 generated codes are all valid. `normalize(" ab-c 234 ")` = `"ABC234"`. `"ABCDE1"` invalid (1 is not allowed). `"ABCDEO"` invalid.
- **ComplianceEvaluatorTest:**
  - Status for 31 days left (VALID), 30 (EXPIRING_SOON), 0 (EXPIRING_SOON) and -1 (EXPIRED).
  - Current record picks the latest validUntil; history holds the older ones.
  - ELECTRIC has no PUCC.
  - `worst`, the counts and `missingCount` are correct for a mixed set.
- **PermissionsTest:** every function for OWNER, CONTRIBUTOR, VIEWER and null. canEditEntry for own and others' entries.
- **ValidatorsTest:** at least one passing and one failing case per rule.
- **SpendCalculatorTest:**
  - Ignores other years. Fills all 4 categories and 12 months. Correct totals and entryCount.
  - Garage summary sorts vehicles by total and includes zero-spend vehicles.
  - `availableYears` always includes the current year.
- **ReminderPlannerTest:**
  - Buckets at 31, 30, 8, 7, 2, 1, 0 and -5 days.
  - No repeat when lastNotified equals the current bucket. Notifies again when moving D30 → D7.
  - Archived vehicles are skipped. Non-current records are skipped.

Use a fixed date like `LocalDate.of(2026, 6, 15)` as "today" in tests. Never use `LocalDate.now()`.

## Verify
```bash
./gradlew :core:domain:test
./gradlew assembleDebug
grep -rE "import (android|com\.google\.firebase)" core/domain/src && echo "FAIL: android import in domain" || echo "domain is pure: OK"
```

## Acceptance criteria
- [ ] All files above exist, with the exact names and signatures.
- [ ] `:core:domain:test` passes. Put the number of tests in the result file.
- [ ] No Android or Firebase imports in `core/domain`.
- [ ] `assembleDebug` still passes.
