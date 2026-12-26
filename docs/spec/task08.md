# Task 08 — Garage screen and add/edit vehicle

**Goal:** the home screen lists the user's vehicles with their health, shows a "Needs attention" strip, filters Active/Archived, and lets the user add or edit a vehicle.
**Read first:** `app/.../navigation/MainNavHost.kt`, `ui/TestTags.kt`, the component signatures in `ui/components/` (signatures only), `ui/format/Labels.kt`, domain `usecase/ObserveGarageUseCase.kt` (its data classes), `usecase/SaveVehicleUseCase.kt` (signature), `model/Vehicle.kt`.
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Test tags (add to TestTags)
`GARAGE_LIST, GARAGE_FAB, GARAGE_ADD_VEHICLE, GARAGE_JOIN, GARAGE_EMPTY, GARAGE_FILTER_ACTIVE, GARAGE_FILTER_ARCHIVED, GARAGE_ATTENTION, GARAGE_SPEND, VF_NAME, VF_REG, VF_ODOMETER, VF_SAVE`
plus functions `fun vehicleCard(reg: String) = "vehicle_card_$reg"`, `fun vfCategory(c: VehicleCategory) = "vf_category_${c.name.lowercase()}"`, `fun vfFuel(f: FuelType) = "vf_fuel_${f.name.lowercase()}"`, `fun vfStatus(s: VehicleStatus) = "vf_status_${s.name.lowercase()}"`.
(`GARAGE_SETTINGS` already exists.)

## 2. Garage (`ui/garage/`)
**`GarageViewModel`** (ObserveGarageUseCase):
```kotlin
enum class GarageFilter { ACTIVE, ARCHIVED }
sealed interface GarageUiState {
    object Loading : GarageUiState
    data class Content(val cards: List<VehicleCardData>, val attention: List<AttentionItem>,
                       val filter: GarageFilter, val activeCount: Int, val archivedCount: Int,
                       val isEmpty: Boolean) : GarageUiState   // isEmpty = no vehicles at all
    data class Error(val message: String) : GarageUiState
}
```
- `uiState = combine(observeGarage(), filterFlow)`, filtered: ACTIVE = status != ARCHIVED, ARCHIVED = status == ARCHIVED.
- `.catch { emit(Error(it.message)) }`, then `stateIn(viewModelScope, WhileSubscribed(5_000), Loading)`.
- `fun setFilter(f)`, `fun retry()`.

**`GarageScreen`** (callbacks `onOpenVehicle(id, tab)`, `onAddVehicle`, `onJoin`, `onOpenSpend`, `onOpenSettings`):
- **Top bar:** `VmTopBar("Garage")` with icon actions:
  - `Icons.Outlined.BarChart`, contentDescription "Spending", tag `GARAGE_SPEND`
  - `Icons.Outlined.Settings`, contentDescription "Settings", tag `GARAGE_SETTINGS`
- **FAB:** `ExtendedFloatingActionButton("Add", Icons.Filled.Add)`, primary container, tag `GARAGE_FAB`. Hidden when `isEmpty`. It opens a `ModalBottomSheet` (`surfaceContainerHigh`) with 2 rows. Each row is an icon in a 40 dp `primaryContainer` circle, a title, and a subtitle in `bodySmall` `onSurfaceVariant`:
  - `Icons.Outlined.AddCircle`: "Add a vehicle" / "Create it and invite your family" (tag `GARAGE_ADD_VEHICLE`)
  - `Icons.Outlined.GroupAdd`: "Join with a code" / "Enter a 6-character invite code" (tag `GARAGE_JOIN`)
- **Empty** (`isEmpty`): `EmptyState(DirectionsCar, "Your garage is empty", "Add your first vehicle, or join a family member's vehicle with an invite code.", "Add vehicle" to onAddVehicle, "Join with code" to onJoin)`, tag `GARAGE_EMPTY`.
- **Content:** a `LazyColumn` (tag `GARAGE_LIST`) with 16 dp side padding and 96 dp bottom padding (so the FAB doesn't cover anything).
  1. **Needs attention** (only if `attention` is not empty and filter is ACTIVE): `SectionHeader("Needs attention", trailing = count)`, then one VmCard (tag `GARAGE_ATTENTION`) holding up to 3 rows, with dividers in `outlineVariant`. If there are more than 3, a TextButton "Show all (n)" expands the list.
     - Row: `StatusDot(statusColor)` · column(`"${docType.label()} · ${vehicleName}"` in `bodyMedium`, regNumber in `labelMedium` `onSurfaceVariant`) · end text `UiFormat.relativeExpiry(daysLeft)` in `labelMedium` with the status color.
     - Tapping a row calls `onOpenVehicle(vehicleId, 0)`.
  2. **Filter chips:** `FilterChip("Active (n)")` and `FilterChip("Archived (n)")` (tags `GARAGE_FILTER_ACTIVE`/`_ARCHIVED`), 8 dp apart, 16 dp vertical padding.
  3. **Vehicle cards**, 12 dp apart. If the filtered list is empty, a small `bodyMedium` `onSurfaceVariant` "No archived vehicles".

**`VehicleCard(card: VehicleCardData, onClick)`**: a VmCard with tag `TestTags.vehicleCard(regNumber)`:
```
[icon box]  Name (titleMedium)                              [status Pill, only if status != ACTIVE]
            KL01AA0001 (labelMedium, onSurfaceVariant, letterSpacing 1.sp)
            12,500 km · Petrol (bodySmall, onSurfaceVariant, NumberStyle)
            ● All valid  /  ● 1 expired  /  ● 2 expiring  /  ● No documents   [role pill "Contributor"/"Viewer" if not owner]
```
- **Icon box:** 44 dp, `medium` corners, `surfaceContainerHigh`, category icon tinted `primary`.
- **Health line:** the dot color is the worst status (notAdded grey when null). The text is "N expired" if `expiredCount > 0`, else "N expiring" if `expiringCount > 0`, else "All valid" if any record exists, else "No documents".
- Show `PendingSyncIcon()` after the name if `vehicle.hasPendingWrites`.

## 3. Vehicle form (`ui/vehicleform/`) for `VehicleFormRoute(vehicleId: String?)`
**`VehicleFormViewModel`** (SavedStateHandle, VehicleRepository, SaveVehicleUseCase, SnackbarController):
```kotlin
data class VehicleFormUiState(
    val isEdit: Boolean, val isLoading: Boolean, val name: String = "", val regNumber: String = "",
    val category: VehicleCategory = CAR, val fuelType: FuelType = PETROL, val odometerText: String = "",
    val status: VehicleStatus = ACTIVE, val errors: Map<Field, String> = emptyMap(), val isSaving: Boolean = false)
sealed interface VehicleFormEffect { data class Saved(val vehicleId: String, val created: Boolean) : VehicleFormEffect }
```
- Edit mode: load once with `observeVehicle(id).first()` and fill the fields.
- `save()`:
  - Parse the odometer with `Odometer.parse` (null → error on ODOMETER "Enter the current reading").
  - Call the use case. On `Validation`, map the errors into `errors`. On another failure, `snackbar.show(message)`.
  - On success: if `outcome == QUEUED`, `snackbar.show("Saved offline. It will sync when you're online.")`. Then send `Saved`.
- Typing in a field clears that field's error.

**`VehicleFormScreen`:**
- Top bar: "Add vehicle" / "Edit vehicle", with back.
- Scroll column, 16 dp padding, 16 dp gaps:
  1. VmTextField "Vehicle name", placeholder-style supporting text "e.g. Family Swift", maxLength 40, tag `VF_NAME`.
  2. VmTextField "Registration number", `Characters` capitalization, supporting "e.g. KL 01 AB 1234", maxLength 15, tag `VF_REG`.
  3. Label "Type" (`labelLarge` `onSurfaceVariant`), then `SegmentedPicker` Car/Bike.
  4. Label "Fuel", then `SegmentedPicker` Petrol/Diesel/CNG/Electric.
  5. VmTextField "Current odometer", Number keyboard, suffix "km", tag `VF_ODOMETER`.
  6. Edit mode only: label "Status", then `SegmentedPicker` of the 4 statuses (it may scroll horizontally).
- A full-width `Button` "Save" (52 dp, tag `VF_SAVE`) at the bottom, above the IME (`imePadding`). Shows a progress indicator while saving.
- Navigation on `Saved`:
  - created → `navigate(VehicleDetailRoute(id)) { popUpTo<VehicleFormRoute> { inclusive = true } }`
  - edited → `popBackStack()`

## 4. Wire up `MainNavHost`
- `GarageRoute` → GarageRoute composable.
  - `onAddVehicle` → `VehicleFormRoute()`
  - `onJoin` → `JoinVehicleRoute`
  - `onOpenVehicle` → `VehicleDetailRoute(id, tab)`
  - spend → `GarageSpendRoute`
  - settings → `SettingsRoute`
- `VehicleFormRoute` → the form.

## 5. Tests
- **`GarageViewModelTest`:** build the real `ObserveGarageUseCase` with the fakes from testFixtures and `FixedClock`. Cover:
  - Loading → Content
  - empty → `isEmpty`
  - the filter splits active and archived and the counts are right
  - attention is passed through
  - a repository error → Error
- **`VehicleFormViewModelTest`:**
  - a create emits `Saved(created = true)` and the vehicle exists in the fake repo
  - a bad reg number shows its error
  - an empty odometer shows its error
  - edit mode prefills the fields and saves with `created = false`
  - QUEUED shows the offline snackbar (set `fakeVehicleRepository.nextOutcome = WriteOutcome.QUEUED`)

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true && adb shell pm clear com.vehiclemanager.app
adb shell am start -n com.vehiclemanager.app/.MainActivity && sleep 3 && scripts/tap.sh signin_test_a && sleep 3
scripts/screenshot.sh task08 garage_empty
```
Then drive the app with `scripts/tap.sh` and `scripts/type.sh`, using `scripts/dump.sh` to find elements:
1. Add "Test Swift", `kl 01 aa 0001`, Car, Petrol, 12000. You land on the vehicle detail placeholder; go back.
2. Add "Test Activa", `KL01BB0002`, Bike, Petrol, 8000.
3. Add "Test Nexon EV", `KL01CC0003`, Car, Electric, 500.
4. Screenshot `garage_list`.
5. Open the FAB sheet and screenshot `garage_add_sheet`. Close it with the phone's back button (`adb shell input keyevent 4`).
6. There's no detail screen yet, so check edit mode with `adb shell am start` deep navigation, or skip it. Edit is covered by the unit tests; record what you did.
7. Screenshot the add form with an invalid reg number ("AB") after tapping Save: `vehicle_form_error`.

## Acceptance criteria
- [ ] The Garage shows the cards with name, reg number, odometer, fuel and health line. Empty state and FAB sheet work.
- [ ] Creating a vehicle saves it to the emulator and it appears in the list (screenshot).
- [ ] Validation errors show under the fields.
- [ ] Unit tests pass.
- [ ] Screenshots: `garage_empty`, `garage_list`, `garage_add_sheet`, `vehicle_form_error`.
