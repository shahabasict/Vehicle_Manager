# Task 06 — Data layer 2: documents, logs, settings, and repository tests on the phone

**Goal:** the remaining repositories, plus instrumented tests that run the real repositories against the Firebase emulators from the phone. This proves the mapping, the rules and the offline helpers work together.
**Read first:** `core/data/.../firestore/*.kt`, `mapper/VehicleMapper.kt`, `repository/FirestoreVehicleRepository.kt`, `emulator/EmulatorAuth.kt`, and the domain files `repository/ComplianceRepository.kt`, `LogRepository.kt`, `SettingsRepository.kt`, `model/ComplianceRecord.kt`, `model/LogEntry.kt`, `logic/ReminderPlanner.kt` (only `ReminderBucket`).
**Base path:** `core/data/src/main/kotlin/com/vehiclemanager/data/`

## 1. Mappers
**`mapper/ComplianceMapper.kt`**
- `fromMap(id, vehicleId, d, hasPendingWrites): ComplianceRecord?`: null if docType is unknown or validUntil doesn't parse (`LocalDate.parse`). Missing strings become `""`. validFrom is optional.
- `toCreateMap(draft, author: AppUser)`: docType, referenceNo, provider, `validFrom` (ISO string or **explicit null**), `validUntil` (ISO), notes, `createdByUid`, `createdByName` (take 60), `createdAt`, `updatedAt` (server timestamps).
- `toUpdateMap(draft)`: the same without the `createdBy*` and `createdAt` fields.

**`mapper/LogMapper.kt`**
- `fromMap(id, vehicleId, d, hasPendingWrites): LogEntry?`: null if category is unknown or performedAt doesn't parse. `odometerKm` may be null. `costPaise` via `(as? Number)?.toLong() ?: 0`.
- `toCreateMap(draft, author)`: category, title, performedAt (ISO), `odometerKm` (Long or explicit null), `costPaise` (Long), vendor, notes, `loggedByUid`, `loggedByName`, `createdAt`, `updatedAt`.
- `toUpdateMap(draft)`: without `loggedBy*` and `createdAt`.

## 2. Repositories
**`repository/FirestoreComplianceRepository.kt`** (`col(v) = db.collection(VEHICLES).document(v).collection(COMPLIANCE)`)
- `observeRecords(v)`: `col(v).asFlow()`, mapped and sorted by validUntil (latest first). `.catch` PermissionDenied → `emit(emptyList())`.
- `addRecord`: `col(v).document().set(toCreateMap(...)).awaitWrite()`
- `updateRecord`: `col(v).document(id).update(toUpdateMap(...)).awaitWrite()`
- `deleteRecord`: `col(v).document(id).delete().awaitWrite()`

**`repository/FirestoreLogRepository.kt`**
- `observeLogs(v)`: `col(v).orderBy("performedAt", Query.Direction.DESCENDING).asFlow()`, mapped. `.catch` PermissionDenied → `emit(emptyList())`.
- `addLog(v, draft, author, newOdo)`: one batch with `set(col(v).document(), toCreateMap)`. If `newOdo != null`, also `update(vehicleDoc, mapOf("odometerKm" to newOdo, "updatedAt" to serverTimestamp()))`. Then `commit().awaitWrite()`.
- `updateLog`: the same batch pattern with `update(col(v).document(id), toUpdateMap)`.
- `deleteLog`: `delete().awaitWrite()`

**`settings/DataStoreSettingsRepository.kt`**
```kotlin
private val Context.settingsStore by preferencesDataStore(name = "settings")
@Singleton class DataStoreSettingsRepository @Inject constructor(@ApplicationContext context: Context) : SettingsRepository {
    private val store = context.settingsStore
    private val remindersKey = booleanPreferencesKey("reminders_enabled")
    private fun bucketKey(k: String) = stringPreferencesKey("reminder_$k")
    override val remindersEnabled = store.data.map { it[remindersKey] ?: true }
    override suspend fun setRemindersEnabled(enabled: Boolean) { store.edit { it[remindersKey] = enabled } }
    override suspend fun lastNotifiedBucket(key: String) =
        store.data.first()[bucketKey(key)]?.let { runCatching { ReminderBucket.valueOf(it) }.getOrNull() }
    override suspend fun setLastNotifiedBucket(key: String, bucket: ReminderBucket) { store.edit { it[bucketKey(key)] = bucket.name } }
}
```
Bind all three in `DataModule` (`@Binds @Singleton`).

## 3. Project id for device tests
In `core/data/build.gradle.kts` `defaultConfig`, read the project id from `app/google-services.json` so the tests use the same emulator project as the app:
```kotlin
val gs = rootProject.file("app/google-services.json")
val firebaseProjectId = if (gs.exists())
    Regex("\"project_id\"\\s*:\\s*\"([^\"]+)\"").find(gs.readText())?.groupValues?.get(1) ?: "demo-vehiclemanager"
else "demo-vehiclemanager"
buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")
```

## 4. JVM tests (`src/test/.../mapper/`)
- `ComplianceMapperTest`: valid map; null validFrom; bad date → null; unknown docType → null; `toCreateMap` writes `validFrom = null` explicitly.
- `LogMapperTest`: valid map; null odometer; Double cost → Long; unknown category → null.

## 5. Device tests (`core/data/src/androidTest/kotlin/com/vehiclemanager/data/`)
**`core/data/src/androidTest/AndroidManifest.xml`:** INTERNET permission and `<application android:usesCleartextTraffic="true" />`.

**`EmulatorTestBase.kt`:**
- Initialize a **named** FirebaseApp `"itest"` with `FirebaseOptions.Builder().setProjectId(BuildConfig.FIREBASE_PROJECT_ID).setApplicationId("1:000000000000:android:0000000000000000").setApiKey("fake-api-key-emulator-only").build()`.
- `FirebaseAuth.getInstance(app)` with `useEmulator("127.0.0.1", 9099)`.
- `FirebaseFirestore.getInstance(app)` with `MemoryCacheSettings` and `useEmulator("127.0.0.1", 8080)`.
- Do each once, using a companion `lazy`.
- Build the real classes by hand (no Hilt): `FirebaseAuthRepository(auth)`, `EmulatorAuth(auth, authRepo)`, `FirestoreVehicleRepository(db, authRepo)`, `FirestoreComplianceRepository(db)`, `FirestoreLogRepository(db)`.
- `@Before`:
  - sign out
  - HTTP `DELETE http://127.0.0.1:8080/emulator/v1/projects/<id>/databases/(default)/documents`
  - HTTP `DELETE http://127.0.0.1:9099/emulator/v1/projects/<id>/accounts`
  - Use `HttpURLConnection` and check the response code is 200.
- Helper `suspend fun signIn(key: String)` = `emulatorAuth.signInTestUser(key)`.

**`RepositoryIntegrationTest.kt`** (use `runBlocking`, and `withTimeout(10_000)` around each flow `first { … }`):
1. A creates a vehicle. `observeMyVehicles().first { it.isNotEmpty() }` contains it with A as OWNER.
2. A adds a log with odometer 15000 and `newVehicleOdometerKm = 15000`. The vehicle's odometer becomes 15000 and the log is listed.
3. A creates; B signs in; `findVehicleIdByInviteCode(code)` returns the id; `joinVehicle(...)`. B's `observeMyVehicles` contains it with B as CONTRIBUTOR.
4. As B (contributor), `deleteLog` on A's log throws `DomainException.PermissionDenied`.
5. A regenerates the code. `findVehicleIdByInviteCode(oldCode)` returns null and the new code returns the id.
6. A removes B. Then, as B, `observeVehicle(id).first()` is null.
7. A adds a compliance record with `validFrom = null`. `observeRecords` returns it with the right dates.

Run (the emulators must be running):
```bash
scripts/emulators.sh
./gradlew :core:data:connectedDebugAndroidTest -PuseEmulator=true
```
If test 4 is flaky because the write came back as QUEUED instead of an error, raise that test's timeout and record it.

## Verify
```bash
./gradlew :core:data:testDebugUnitTest
scripts/emulators.sh && ./gradlew :core:data:connectedDebugAndroidTest -PuseEmulator=true
./gradlew assembleDebug test
```

## Acceptance criteria
- [ ] The three repositories exist, are bound, and use the helpers from task 05.
- [ ] A log plus an odometer raise is written in **one batch**.
- [ ] Mapper JVM tests pass.
- [ ] All 7 device tests pass on the phone. Paste the summary line and the report path `core/data/build/reports/androidTests/connected/`.
