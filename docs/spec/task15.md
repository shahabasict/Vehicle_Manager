# Task 15 — End-to-end tests on the phone

**Goal:** automated UI tests that run the real app on the phone against the Firebase emulators, covering the main user journeys. Then a full test report (unit, rules, data device tests, E2E).
**Read first:** `app/.../ui/TestTags.kt`, `ui/components/VmTextField.kt`, `ui/components/DateField.kt`, `navigation/MainNavHost.kt`, data `emulator/EmulatorAuth.kt`, `core/data/src/androidTest/.../EmulatorTestBase.kt` (for the REST reset code).
**Rule:** arrange data through repositories, then act and assert through the UI. Don't drive date pickers in E2E; create dated records through the repository.

## 1. Test access to app singletons (debug source set)
`app/src/debug/kotlin/com/vehiclemanager/app/E2EEntryPoint.kt`:
```kotlin
@EntryPoint @InstallIn(SingletonComponent::class)
interface E2EEntryPoint {
    fun authRepository(): AuthRepository
    fun emulatorAuth(): EmulatorAuth
    fun vehicleRepository(): VehicleRepository
    fun complianceRepository(): ComplianceRepository
    fun logRepository(): LogRepository
}
```
It lives in `src/debug` (not androidTest), so Hilt includes it in the debug app's component.

## 2. Test infrastructure (`app/src/androidTest/kotlin/com/vehiclemanager/app/e2e/`)
- **`EmulatorResetRule : ExternalResource`**, `before()`:
  1. `val ep = EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext(), E2EEntryPoint::class.java)`
  2. `runBlocking { ep.authRepository().signOut() }`. This goes through the Hilt-provided FirebaseAuth, which is already wired to the emulator.
  3. HTTP DELETE the Firestore documents and the Auth accounts of `FirebaseApp.getInstance().options.projectId`. Copy the code from `EmulatorTestBase`.
- **`E2ETest`** base class:
  ```kotlin
  @get:Rule val chain: RuleChain = RuleChain.outerRule(EmulatorResetRule()).around(compose)
  val compose = createAndroidComposeRule<MainActivity>()
  val ep get() = EntryPointAccessors.fromApplication(ApplicationProvider.getApplicationContext(), E2EEntryPoint::class.java)
  ```
  (Declare `compose` before `chain`.)
- **`Robot.kt`** extensions on `ComposeContentTestRule`, all with `useUnmergedTree = true`:
  - `waitForTag(tag, timeoutMs = 15_000)`
  - `waitForText(text, substring = true, timeoutMs = 15_000)`
  - `tap(tag)`: wait, then `runCatching { performScrollTo() }`, then `performClick()`
  - `tapText(text)`
  - `type(tag, text)`: `performTextReplacement`
  - `assertTagMissing(tag)`
- **Helpers** (suspend, via `ep`):
  - `signInAs(key)`: `emulatorAuth().signInTestUser(key)`, then wait for the Garage
  - `createVehicle(name, reg, fuel = PETROL, odo = 12000): Vehicle` (repository + `observeVehicle(...).first { it != null }`)
  - `addRecord(vehicleId, type, validUntil)`
  - `addLog(vehicleId, title, costPaise, date = LocalDate.now(), odometer = null)`

If `VmTextField` doesn't put its `tag` on the actual `OutlinedTextField`, fix that first (text input needs the tag on the editable node).

## 3. Tests (one class each, or grouped. Each starts from a clean emulator.)
1. **`CreateVehicleTest`:**
   - Tap `signin_test_a`, wait for `garage_empty`, tap the text "Add vehicle".
   - Type into `vf_name`, `vf_reg` ("kl01aa0001") and `vf_odometer` ("12000"), then tap `vf_save`.
   - Wait for `vd_title` to show "Test Swift". Press back (`Espresso.pressBack()`).
   - `vehicle_card_KL01AA0001` exists.
2. **`DocumentStatusTest`:**
   - Sign in A. Create a vehicle. Add INSURANCE (today+200), PUCC (today+10), TAX (today-5).
   - Tap the card. `doc_card_insurance` contains "Valid", `doc_card_pucc` "Expiring soon", `doc_card_tax` "Expired".
   - Back. `garage_attention` exists and contains "Road tax".
3. **`ServiceLogOdometerTest`:**
   - Sign in A. Create a vehicle (odo 12000). Open it and tap `vd_tab_1`, then `logs_fab`.
   - Tap `lf_category_service`. Type `lf_title` "Periodic service", `lf_odometer` "12500", `lf_amount` "4500". Tap `lf_save`.
   - Wait for `vd_odometer` to contain "12,500 km". The text "Periodic service" is shown.
4. **`InviteJoinTest`:**
   - Sign in A, create a vehicle, read its `inviteCode`.
   - Sign out with `ep.authRepository().signOut()` and wait for `signin_test_b`. Tap it.
   - Tap the text "Join with code". Type `join_code`, tap `join_submit`.
   - Wait for `vd_title`. The text "contributor" is shown (substring). `vd_edit` is missing.
5. **`ViewerTest`:**
   - Sign in A, create a vehicle.
   - Sign in B (helper), then `findVehicleIdByInviteCode` + `joinVehicle` as B.
   - Sign in A, `setMemberRole(id, B.uid, VIEWER)`. Sign in B.
   - Open the card, tap `vd_tab_1`. `logs_fab` is missing.
6. **`GarageSpendTest`:**
   - Sign in A. Two vehicles. Logs ₹4,500 + ₹300 on one and ₹1,200 on the other, all this year.
   - Tap `garage_spend`. `gs_total` contains "₹6,000".
7. **`SignOutTest`:**
   - Sign in A. Tap `garage_settings`, then `settings_sign_out`, then `confirm_ok`.
   - `signin_google` is shown.

## 4. Run everything
```bash
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
scripts/emulators-stop.sh
firebase emulators:exec --only firestore --project demo-vehiclemanager "npm --prefix firebase-tests test"   # rules
scripts/emulators.sh
./gradlew test                                                   # all JVM unit tests
./gradlew :core:data:connectedDebugAndroidTest -PuseEmulator=true
./gradlew :app:connectedDebugAndroidTest -PuseEmulator=true
adb shell settings put global window_animation_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global animator_duration_scale 1
```
If a test is flaky, raise its waits. Don't add `Thread.sleep` without a comment explaining why. Re-run 2 times. A test must pass 3 runs in a row.

## Result file: add a **Test report** table
| Suite | Command | Tests | Passed | Failed |
|---|---|---|---|---|
| Domain + app unit | `./gradlew test` | | | |
| Data mappers | (part of the above) | | | |
| Firestore rules | vitest | | | |
| Data repositories (device) | `:core:data:connected…` | | | |
| E2E (device) | `:app:connected…` | | | |

## Acceptance criteria
- [ ] All 7 E2E tests pass 3 runs in a row on the phone.
- [ ] Every suite in the table is green. Report paths are listed.
- [ ] `E2EEntryPoint` is only in `src/debug`.
- [ ] Device animations restored to 1.
