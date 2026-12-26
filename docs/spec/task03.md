# Task 03 — Repository interfaces, use cases, fakes, tests

**Goal:** the contracts between the UI and the data, the use cases that hold multi-step logic, and in-memory fakes that every later ViewModel test reuses.
**Read first:** `core/domain/src/main/kotlin/com/vehiclemanager/domain/model/*.kt`, plus the signatures (not bodies) in `logic/*.kt`.
**Base path:** `core/domain/src/main/kotlin/com/vehiclemanager/domain/`

## 1. Repository interfaces (`repository/`)
```kotlin
interface AuthRepository {
    val currentUser: StateFlow<AppUser?>
    suspend fun signInWithGoogleIdToken(idToken: String): AppUser
    suspend fun signOut()
}
data class CreatedVehicle(val id: String, val outcome: WriteOutcome)
interface VehicleRepository {
    fun observeMyVehicles(): Flow<List<Vehicle>>          // every status incl. ARCHIVED, sorted by name; empty when signed out
    fun observeVehicle(vehicleId: String): Flow<Vehicle?> // emits null if deleted or access lost
    suspend fun createVehicle(draft: VehicleDraft, inviteCode: String, owner: AppUser): CreatedVehicle
    suspend fun updateVehicle(vehicleId: String, draft: VehicleDraft): WriteOutcome
    suspend fun findVehicleIdByInviteCode(code: String): String?                     // online only
    suspend fun joinVehicle(vehicleId: String, code: String, user: AppUser)           // online only
    suspend fun regenerateInviteCode(vehicleId: String, oldCode: String, newCode: String): Boolean // online only; false = newCode taken
    suspend fun setMemberRole(vehicleId: String, uid: String, role: Role): WriteOutcome
    suspend fun removeMember(vehicleId: String, uid: String): WriteOutcome
    suspend fun deleteVehicle(vehicleId: String, inviteCode: String)                  // online only
}
interface ComplianceRepository {
    fun observeRecords(vehicleId: String): Flow<List<ComplianceRecord>>
    suspend fun addRecord(vehicleId: String, draft: ComplianceDraft, author: AppUser): WriteOutcome
    suspend fun updateRecord(vehicleId: String, recordId: String, draft: ComplianceDraft): WriteOutcome
    suspend fun deleteRecord(vehicleId: String, recordId: String): WriteOutcome
}
interface LogRepository {
    fun observeLogs(vehicleId: String): Flow<List<LogEntry>>   // newest performedAt first
    suspend fun addLog(vehicleId: String, draft: LogDraft, author: AppUser, newVehicleOdometerKm: Long?): WriteOutcome
    suspend fun updateLog(vehicleId: String, logId: String, draft: LogDraft, newVehicleOdometerKm: Long?): WriteOutcome
    suspend fun deleteLog(vehicleId: String, logId: String): WriteOutcome
}
interface SettingsRepository {
    val remindersEnabled: Flow<Boolean>                      // default true
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun lastNotifiedBucket(key: String): ReminderBucket?
    suspend fun setLastNotifiedBucket(key: String, bucket: ReminderBucket)
}
```
Repositories throw `DomainException`. Drafts passed in are already validated and normalized.

## 2. Use cases (`usecase/`)
Each one is a class with an `@Inject constructor` and an `operator fun invoke`. Wrap the body in a helper `runDomain { }` (put it in `usecase/RunDomain.kt`) that:
- returns `Result.success`,
- turns any `DomainException` into `Result.failure(it)`,
- turns any other exception into `Result.failure(DomainException.Unknown(e.message ?: "Error"))`,
- **rethrows `CancellationException`**.

The `user` below is `auth.currentUser.value ?: throw NotSignedIn`.

| Class | Signature | Logic |
|---|---|---|
| `SaveVehicleUseCase` | `suspend operator fun invoke(vehicleId: String?, draft: VehicleDraft): Result<CreatedVehicle>` | Trim the name and normalize the reg number. Validate (`Validation` on failure). If `vehicleId == null`: create with `InviteCode.generate()` and the user as owner. Else: the vehicle must exist (`NotFound`) and the user must be able to edit it (`PermissionDenied`); then update and return `CreatedVehicle(vehicleId, outcome)`. |
| `SaveComplianceRecordUseCase` | `suspend operator fun invoke(vehicleId: String, draft: ComplianceDraft, existing: ComplianceRecord?): Result<WriteOutcome>` | Get the vehicle with `observeVehicle(vehicleId).first()` (`NotFound` if null). Validate with the vehicle's fuel. New record: needs `canAddEntries`. Existing: needs `canEditEntry(role, existing.createdByUid, uid)`. Trim the strings. |
| `SaveLogEntryUseCase` | `suspend operator fun invoke(vehicleId: String, draft: LogDraft, existing: LogEntry?): Result<WriteOutcome>` | Same pattern. Validate with `clock.today()`. `newOdo = Odometer.newVehicleOdometer(vehicle.odometerKm, draft.odometerKm)`, then add or update. |
| `DeleteEntryUseCase` | `suspend fun log(vehicleId, logId)` / `suspend fun compliance(vehicleId, recordId)`, both `Result<WriteOutcome>` | Requires `canDelete`. |
| `JoinVehicleUseCase` | `suspend operator fun invoke(rawCode: String): Result<String>` (vehicleId) | Normalize the code. If invalid, `InvalidInviteCode`. `findVehicleIdByInviteCode`; null means `InvalidInviteCode`. If the vehicle is already in `observeMyVehicles().first()`, return its id. Else `joinVehicle(...)` and return the id. |
| `ManageMembersUseCase` | `suspend fun changeRole(vehicleId, uid, role): Result<WriteOutcome>`, `suspend fun remove(vehicleId, uid): Result<WriteOutcome>` | The caller must be OWNER. If the change would leave zero owners, `LastOwnerCannotLeave`. |
| `LeaveVehicleUseCase` | `suspend operator fun invoke(vehicleId): Result<WriteOutcome>` | If my role is OWNER and `ownerCount == 1`, `LastOwnerCannotLeave`. Else `removeMember(vehicleId, myUid)`. |
| `RegenerateInviteCodeUseCase` | `suspend operator fun invoke(vehicleId): Result<String>` (new code) | Must be OWNER. Up to 3 tries with a fresh code each time while the repository returns false. After 3 failures, `Unknown("Try again")`. |
| `DeleteVehicleUseCase` | `suspend operator fun invoke(vehicleId): Result<Unit>` | Must be OWNER. `deleteVehicle(id, vehicle.inviteCode)`. |
| `ObserveGarageUseCase` | `operator fun invoke(): Flow<GarageOverview>` | See below. |
| `ObserveGarageSpendUseCase` | `operator fun invoke(year: Int): Flow<GarageSpendSummary>` | `observeMyVehicles().flatMapLatest`. For each vehicle, combine `observeLogs`, then `SpendCalculator.forGarage`. **If the list is empty, emit an empty summary** (`combine` of an empty list never emits). |
| `PlanRemindersUseCase` | `suspend operator fun invoke(): List<Reminder>` plus `suspend fun markNotified(r: Reminder)` | If reminders are disabled or no user is signed in, return an empty list. Read vehicles and each vehicle's records with `.first()`, then `ReminderPlanner.plan(...)` with `lastNotified = settings::lastNotifiedBucket`. This is a suspend lambda, so read all the keys first into a map. `markNotified` calls `setLastNotifiedBucket(r.key, r.bucket)`. |

**ObserveGarageUseCase:**
```kotlin
data class VehicleCardData(val vehicle: Vehicle, val myRole: Role?, val health: VehicleHealth)
data class AttentionItem(val vehicleId: String, val vehicleName: String, val regNumber: String,
                         val docType: DocType, val validUntil: LocalDate, val daysLeft: Long, val status: ComplianceStatus)
data class GarageOverview(val cards: List<VehicleCardData>, val attention: List<AttentionItem>)
```
- Combine `auth.currentUser`, `observeMyVehicles()`, and each vehicle's `observeRecords`.
- Health comes from `ComplianceEvaluator.summarize(vehicle.fuelType, records, clock.today())`.
- `attention` lists the EXPIRED and EXPIRING_SOON current records of non-archived vehicles, sorted by daysLeft (smallest first).
- An empty vehicle list emits `GarageOverview(emptyList(), emptyList())`.

## 3. Test fakes: `core/domain/src/testFixtures/kotlin/com/vehiclemanager/domain/fake/`
Plain in-memory classes backed by `MutableStateFlow`. They are shared with `:app` tests through `testFixtures(project(":core:domain"))`.
- `FixedClock(var today: LocalDate)`: `now()` returns the start of that day in UTC.
- `FakeAuthRepository(initial: AppUser? = null)`:
  - `signInWithGoogleIdToken(token)` signs in `AppUser(uid = token, displayName = "User $token", email = null)`.
  - `fun setUser(u: AppUser?)`.
- `FakeVehicleRepository(auth: FakeAuthRepository)`:
  - Stores a `MutableStateFlow<Map<String, Vehicle>>` and a `codes: MutableMap<String, String>` (code → vehicleId).
  - `observeMyVehicles` filters by the current user's membership.
  - `joinVehicle` adds the user as CONTRIBUTOR.
  - `regenerateInviteCode` returns false if the code is taken.
  - Ids are `"v1"`, `"v2"`, …
  - Public `var failWith: DomainException? = null`: when set, every suspend function throws it.
  - Public `var nextOutcome: WriteOutcome = WriteOutcome.SYNCED`: every write returns it (lets ViewModel tests check the offline path).
  - Public `val calls = mutableListOf<String>()` records function names.
- `FakeComplianceRepository`, `FakeLogRepository`: same style (map keyed by vehicleId, `failWith`, `nextOutcome`, `calls`).
  - FakeLogRepository stores `lastNewOdometer: Long?` from the latest add/update call.
  - FakeLogRepository sorts newest first.
- `FakeSettingsRepository`: in-memory.
- `TestData.kt`: builders with defaults, e.g. `vehicle(id = "v1", members = listOf(Member("A", "Test User A", Role.OWNER)), …)`, `record(...)`, `log(...)`, plus users `USER_A = AppUser("A", "Test User A", null)` and `USER_B = AppUser("B", "Test User B", null)`.

## 4. Use case tests (`src/test/.../usecase/`) using the fakes
- **SaveVehicleUseCase:** creates with a valid 6-character code and the creator as OWNER. Normalizes the reg number. Validation failure for an empty name. A CONTRIBUTOR editing gets PermissionDenied.
- **SaveLogEntryUseCase:**
  - Higher odometer → `lastNewOdometer` set. Lower → null.
  - VIEWER gets PermissionDenied.
  - A CONTRIBUTOR editing their own entry passes. Editing someone else's is denied.
  - A future date gives Validation.
- **SaveComplianceRecordUseCase:** PUCC on ELECTRIC gives Validation. Owner adds OK.
- **JoinVehicleUseCase:** invalid format, unknown code, success makes the user a CONTRIBUTOR, an existing member gets the id back without a second join call, and `NetworkRequired` from the repository passes through.
- **LeaveVehicleUseCase / ManageMembersUseCase:** the last owner is blocked. A second owner can leave. A contributor can leave. A non-owner can't change roles.
- **RegenerateInviteCodeUseCase:** retries when the code is taken. A non-owner is denied.
- **ObserveGarageUseCase (Turbine):**
  - Empty list emits once.
  - Attention holds the expired and expiring items in order.
  - Archived vehicles are left out of attention.
- **ObserveGarageSpendUseCase:** an empty garage emits an empty summary. Two vehicles are totalled correctly.
- **PlanRemindersUseCase:** disabled → empty. After `markNotified`, the same reminder isn't returned again.

## Verify
```bash
./gradlew :core:domain:test
./gradlew assembleDebug test
```

## Acceptance criteria
- [ ] Interfaces, use cases and fakes exist with the exact names above.
- [ ] Every use case returns `Result` and never throws (except cancellation).
- [ ] Fakes are in `testFixtures` and compile.
- [ ] All tests pass. Put the counts (task 02 + task 03) in the result file.
