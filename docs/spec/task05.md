# Task 05 — Data layer 1: Firebase setup, helpers, auth and vehicle repositories

**Goal:** real implementations of `AuthRepository` and `VehicleRepository` on Firebase. Offline-safe write helpers, error mapping, emulator wiring and test-user sign-in for emulator builds.
**Read first:** `core/domain/.../repository/AuthRepository.kt`, `VehicleRepository.kt`, `model/Vehicle.kt`, `model/DomainException.kt`, `model/Enums.kt`.
**Base path:** `core/data/src/main/kotlin/com/vehiclemanager/data/`. Log tag `"VehicleManager"`.

## 1. `di/FirebaseModule.kt`
```kotlin
const val EMULATOR_HOST = "127.0.0.1"   // reaches the Mac through `adb reverse`
@Module @InstallIn(SingletonComponent::class)
object FirebaseModule {
    @Provides @Singleton fun auth(): FirebaseAuth = FirebaseAuth.getInstance().apply {
        if (BuildConfig.USE_EMULATOR) useEmulator(EMULATOR_HOST, 9099)
    }
    @Provides @Singleton fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().setSizeBytes(100L * 1024 * 1024).build())
            .build()
        if (BuildConfig.USE_EMULATOR) useEmulator(EMULATOR_HOST, 8080)
    }
}
```
Rule: no code may call `FirebaseAuth.getInstance()` or `FirebaseFirestore.getInstance()` anywhere else. Always inject.

## 2. `firestore/` helpers
**`Paths.kt`:** constants `VEHICLES="vehicles"`, `COMPLIANCE="compliance"`, `LOGS="logs"`, `INVITES="invites"`.

**`Errors.kt`:** `fun Throwable.toDomain(): DomainException`
- `DomainException` → itself
- `FirebaseFirestoreException`: `PERMISSION_DENIED` → `PermissionDenied`; `UNAVAILABLE`/`DEADLINE_EXCEEDED` → `NetworkRequired`; `NOT_FOUND` → `NotFound`; anything else → `Unknown(message)`
- `FirebaseNetworkException` → `NetworkRequired`
- anything else → `Unknown(message ?: "Unexpected error")`

**`Await.kt`:**
```kotlin
/** Offline-first write: SYNCED if the server confirmed within the timeout, QUEUED if it's waiting in the local cache. */
suspend fun Task<*>.awaitWrite(timeoutMs: Long = 2_500): WriteOutcome {
    addOnFailureListener { Log.w("VehicleManager", "Write failed", it) }
    return try { withTimeout(timeoutMs) { await() }; WriteOutcome.SYNCED }
    catch (e: TimeoutCancellationException) { WriteOutcome.QUEUED }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { throw e.toDomain() }
}
/** Online-only call: a timeout means "no network". */
suspend fun <T> Task<T>.awaitOnline(timeoutMs: Long = 10_000): T =
    try { withTimeout(timeoutMs) { await() } }
    catch (e: TimeoutCancellationException) { throw DomainException.NetworkRequired }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { throw e.toDomain() }
```
`await()` comes from `kotlinx.coroutines.tasks.await`. The order of the `catch` blocks matters: `TimeoutCancellationException` is a `CancellationException`.

**`Flows.kt`:** listeners as Flows, with metadata changes included so `hasPendingWrites` updates live:
```kotlin
fun Query.asFlow(): Flow<QuerySnapshot> = callbackFlow {
    val reg = addSnapshotListener(MetadataChanges.INCLUDE) { s, e ->
        if (e != null) close(e.toDomain()) else if (s != null) trySend(s)
    }
    awaitClose { reg.remove() }
}
fun DocumentReference.asFlow(): Flow<DocumentSnapshot> = /* same pattern */
```

## 3. `mapper/VehicleMapper.kt` (pure functions on Maps, so they're JVM-testable)
- `fun fromMap(id: String, d: Map<String, Any?>, hasPendingWrites: Boolean): Vehicle?`
  - Return null (and `Log.w`) if `name`, `regNumber`, `category`, `fuelType`, `status` or `inviteCode` is missing or unknown.
  - Numbers: `(d["odometerKm"] as? Number)?.toLong() ?: 0L`.
  - Members come from `memberIds` (List), `roles` (Map) and `memberNames` (Map). Skip ids with no valid role. A missing name becomes `"Member"`.
  - Sort members: OWNER, then CONTRIBUTOR, then VIEWER, then by name.
- `fun toCreateMap(draft: VehicleDraft, inviteCode: String, owner: AppUser): Map<String, Any?>`
  - All model fields. `memberIds = listOf(owner.uid)`, `roles = mapOf(owner.uid to "OWNER")`, `memberNames = mapOf(owner.uid to owner.displayName.take(60))`.
  - `createdByUid`, `createdAt` and `updatedAt` = `FieldValue.serverTimestamp()`.
  - `odometerKm` must be a `Long`, never a Double.
- `fun toUpdateMap(draft: VehicleDraft): Map<String, Any?>`: name, regNumber, category, fuelType, odometerKm, status, `updatedAt`.
- Put a shared helper `inline fun <reified T : Enum<T>> enumOrNull(v: Any?): T?` in `mapper/MapperUtils.kt`.

## 4. `repository/FirebaseAuthRepository.kt`
```kotlin
@Singleton class FirebaseAuthRepository @Inject constructor(private val auth: FirebaseAuth) : AuthRepository {
    private val user = MutableStateFlow(auth.currentUser?.toAppUser())
    override val currentUser: StateFlow<AppUser?> = user.asStateFlow()
    init { auth.addAuthStateListener { user.value = it.currentUser?.toAppUser() } }
    fun refreshUser() { user.value = auth.currentUser?.toAppUser() }
    override suspend fun signInWithGoogleIdToken(idToken: String): AppUser = try {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await().user!!.toAppUser().also { user.value = it }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { throw e.toDomain() }
    override suspend fun signOut() { auth.signOut(); user.value = null }
}
fun FirebaseUser.toAppUser() = AppUser(uid, displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@') ?: "Member", email)
```

## 5. `emulator/EmulatorAuth.kt` (used by the debug "Test user" buttons and device tests)
```kotlin
@Singleton class EmulatorAuth @Inject constructor(private val auth: FirebaseAuth, private val repo: FirebaseAuthRepository) {
    val enabled: Boolean get() = BuildConfig.USE_EMULATOR
    suspend fun signInTestUser(key: String) {          // key = "a" or "b"
        check(enabled) { "Emulator only" }
        val name = "Test User ${key.uppercase()}"; val email = "test.$key@example.com"
        val fakeGoogleToken = """{"sub":"test-$key","email":"$email","name":"$name","email_verified":true}"""
        try {
            auth.signInWithCredential(GoogleAuthProvider.getCredential(fakeGoogleToken, null)).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w("VehicleManager", "Fake Google token rejected, using email/password", e)
            try { auth.signInWithEmailAndPassword(email, "test-password").await() }
            catch (_: Exception) { auth.createUserWithEmailAndPassword(email, "test-password").await() }
        }
        auth.currentUser?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build())?.await()
        repo.refreshUser()
    }
}
```

## 6. `repository/FirestoreVehicleRepository.kt`
Inject `FirebaseFirestore` and `AuthRepository`. Let `vehicles = db.collection(VEHICLES)` and `invites = db.collection(INVITES)`.

| Function | Implementation |
|---|---|
| `observeMyVehicles()` | `auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else vehicles.whereArrayContains("memberIds", u.uid).asFlow().map { docs → fromMap(...) non-null, sortedBy name lowercase } }.distinctUntilChanged()` |
| `observeVehicle(id)` | `vehicles.document(id).asFlow().map { if (it.exists()) fromMap(...) else null }.catch { if (it is PermissionDenied \|\| it is NotFound) emit(null) else throw it }` |
| `createVehicle` | `id = vehicles.document().id`. One batch: `set(vehicles/id, toCreateMap)` + `set(invites/code, {vehicleId:id, createdByUid:owner.uid, createdAt:serverTimestamp})`. `CreatedVehicle(id, batch.commit().awaitWrite())` |
| `updateVehicle` | `vehicles.document(id).update(toUpdateMap(draft)).awaitWrite()` |
| `findVehicleIdByInviteCode` | `invites.document(code).get(Source.SERVER).awaitOnline()`. If it exists, return `getString("vehicleId")`, else null |
| `joinVehicle` | `update(FieldPath.of("memberIds"), FieldValue.arrayUnion(uid), FieldPath.of("roles", uid), "CONTRIBUTOR", FieldPath.of("memberNames", uid), name.take(60), FieldPath.of("joinCode"), code, FieldPath.of("updatedAt"), serverTimestamp()).awaitOnline()` |
| `regenerateInviteCode` | If `invites/newCode` exists (`get(Source.SERVER).awaitOnline()`), return false. One batch: set the new invite (vehicleId, createdByUid = current uid, createdAt), delete `invites/oldCode`, update the vehicle's `inviteCode` and `updatedAt`. `commit().awaitOnline()`, return true. |
| `setMemberRole` | `update(FieldPath.of("roles", uid), role.name, FieldPath.of("updatedAt"), serverTimestamp()).awaitWrite()` |
| `removeMember` | `update(FieldPath.of("memberIds"), arrayRemove(uid), FieldPath.of("roles", uid), FieldValue.delete(), FieldPath.of("memberNames", uid), FieldValue.delete(), FieldPath.of("updatedAt"), serverTimestamp()).awaitWrite()` |
| `deleteVehicle` | For `logs`, then `compliance`: `get(Source.SERVER).awaitOnline()`, delete in batches of 400 (`awaitOnline` each). Then one batch: delete `invites/code` + delete the vehicle, `awaitOnline()`. |

Always use `FieldPath.of(...)` for map keys, never string concatenation like `"roles.$uid"`.

## 7. Bindings: `di/DataModule.kt`
`@Binds @Singleton` binds `AuthRepository` → `FirebaseAuthRepository` and `VehicleRepository` → `FirestoreVehicleRepository`.

## 8. Emulator networking (app module, debug only)
- `app/src/debug/res/xml/network_security_config.xml`: allow cleartext for the domains `127.0.0.1` and `localhost` (each with `includeSubdomains="false"`).
- `app/src/debug/AndroidManifest.xml`: `<application android:networkSecurityConfig="@xml/network_security_config" />`

## 9. Tests (`core/data/src/test/kotlin/.../mapper/VehicleMapperTest.kt`)
- Valid map → correct Vehicle; members sorted OWNER first.
- A missing `name`, or an unknown `category`/`status`, → null.
- A Long or Double `odometerKm` both map to Long.
- `toCreateMap` contains the owner as the only member with role OWNER, and `odometerKm` is a `Long`.

If `FieldValue` crashes on the JVM, add `testOptions { unitTests.isReturnDefaultValues = true }` to `core/data/build.gradle.kts` and record it.

## Verify
```bash
./gradlew :core:data:testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleDebug -PuseEmulator=true
grep -rn "getInstance()" core/data/src/main app/src/main | grep -v FirebaseModule || echo "no stray getInstance: OK"
```

## Acceptance criteria
- [ ] All files above exist. The repositories are bound in DataModule.
- [ ] Every write uses `awaitWrite()` or `awaitOnline()`. There are no transactions.
- [ ] Mapper tests pass. Both build variants compile.
- [ ] `FirebaseAuth`/`FirebaseFirestore` are obtained only in FirebaseModule.
