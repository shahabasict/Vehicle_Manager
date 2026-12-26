# Task 10 — Service and care logs, odometer

**Goal:** the **Logs** tab (grouped by month, filter by category, pending-sync icons) and the add/edit log form. Saving a log with a higher odometer reading also raises the vehicle's odometer, in one offline-safe batch.
**Read first:** `app/.../ui/vehicle/VehicleDetailScreen.kt`, `ui/vehicle/documents/DocumentsViewModel.kt` (for the pattern), `ui/complianceform/ComplianceFormViewModel.kt` (for the pattern), `ui/TestTags.kt`, `ui/format/Labels.kt`, domain `usecase/SaveLogEntryUseCase.kt`, `logic/Money.kt`, `logic/Odometer.kt` (signatures).
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Test tags (add)
`LOGS_LIST, LOGS_FAB, LOGS_EMPTY, LF_TITLE, LF_DATE, LF_ODOMETER, LF_AMOUNT, LF_VENDOR, LF_NOTES, LF_SAVE, LF_DELETE`
plus `fun logsFilter(c: LogCategory?) = "logs_filter_${c?.name?.lowercase() ?: "all"}"`, `fun lfCategory(c: LogCategory) = "lf_category_${c.name.lowercase()}"`, `fun logRow(title: String) = "log_row_$title"`.

## 2. Grouping logic (`ui/vehicle/logs/LogGrouping.kt`, pure and unit-tested)
```kotlin
data class MonthGroup(val month: YearMonth, val totalPaise: Long, val logs: List<LogEntry>)
fun groupByMonth(logs: List<LogEntry>, filter: LogCategory?): List<MonthGroup>
```
Filter by category (null = all), group by `YearMonth.from(performedAt)` with the newest month first, keep the input order inside each month (already newest first), and total the `costPaise` per group.

## 3. Logs tab (`ui/vehicle/logs/`)
**`LogsViewModel`** (SavedStateHandle → vehicleId, VehicleRepository, LogRepository, AuthRepository):
- State `LogsUiState(isLoading, groups: List<MonthGroup>, filter: LogCategory?, canAdd: Boolean, isEmpty: Boolean)`.
- `isEmpty` means the vehicle has no logs at all (before filtering).
- `fun setFilter(c: LogCategory?)`.

**UI:**
- A row of `FilterChip`s: All, Service, Alignment, Wash, General (tags `logsFilter`). It scrolls horizontally, with 16 dp padding.
- A `LazyColumn` (tag `LOGS_LIST`). For each group:
  - A sticky header: `UiFormat.monthYear(month)` on the left, `Money.format(total)` on the right, `labelLarge` `onSurfaceVariant`, on a `background` color.
  - Then a VmCard with the group's rows, divided by `outlineVariant`.
- **Row** (tag `logRow(title)`, clickable → `LogFormRoute(vehicleId, logId)`):
```
[category icon in 36dp circle, primary @14%]  Title (bodyLarge)                  ₹4,500 (titleMedium, NumberStyle)
                                              05 Dec · 12,500 km · Shop name     (bodySmall onSurfaceVariant; skip empty parts)
                                              by Test User A  [PendingSyncIcon if pending]   (labelSmall onSurfaceVariant)
```
  A cost of 0 shows "—" instead of ₹0.
- **Empty:** `EmptyState(ReceiptLong, "No logs yet", "Add services, washes and other upkeep as you pay for them.", "Add log" if canAdd)` (tag `LOGS_EMPTY`).
- **Filter empty:** `bodyMedium` "No ${category} logs".
- **FAB:** in `VehicleDetailScreen`'s `Scaffold`, show `ExtendedFloatingActionButton("Add log", Icons.Filled.Add)` (tag `LOGS_FAB`) only when `selectedTab == 1 && canAddEntries`. It navigates to `LogFormRoute(vehicleId)`.

## 4. Log form (`ui/logform/`) for `LogFormRoute(vehicleId, logId?)`
**`LogFormViewModel`** (SavedStateHandle, VehicleRepository, LogRepository, AuthRepository, SaveLogEntryUseCase, DeleteEntryUseCase, SnackbarController, Clock):
- State: `category` (default SERVICE), `title`, `date` (default `clock.today()`), `odometerText`, `amountText`, `vendor`, `notes`, `errors`, `mode` (CREATE/EDIT/READ_ONLY, same rules as the document form using `loggedByUid`), `canDelete`, `currentOdometerKm`, `loggedByName`, `isSaving`.
- Edit mode fills the fields from the entry (`Money.toInputText`, and the odometer as plain digits).
- `titleSuggestions(category)`:
  - SERVICE: "Periodic service", "Oil change", "Brake service"
  - ALIGNMENT: "Wheel alignment", "Alignment and balancing", "Tyre rotation"
  - WASH: "Full wash", "Exterior wash", "Interior cleaning"
  - GENERAL: "Tyres", "Battery", "Insurance premium", "Repair"
- `save()`:
  - Amount: empty → 0. Otherwise `Money.parseToPaise`; null → AMOUNT error "Enter a valid amount".
  - Odometer: empty → null. Otherwise `Odometer.parse`; null → ODOMETER error.
  - Build a `LogDraft` and call the use case. QUEUED → offline snackbar. Success → `Close`.
- `delete()`: owner only, after ConfirmDialog("Delete this log?", …, destructive).

**`LogFormScreen`:**
- Top bar: "Add log" / "Edit log" / "Log". Overflow "Delete" (tag `LF_DELETE`).
- Fields:
  1. `SegmentedPicker` for the 4 categories (tags `lfCategory`), each showing its icon and label.
  2. VmTextField "What was done" (maxLength 60, tag `LF_TITLE`), with the suggestions below as `SuggestionChip`s. Tapping one sets the title.
  3. `DateField` "Date" (`allowFuture = false`, tag `LF_DATE`).
  4. VmTextField "Odometer (optional)": Number keyboard, suffix "km", tag `LF_ODOMETER`. Supporting text: "Current: 12,500 km. A higher reading updates the vehicle."
  5. VmTextField "Amount (optional)": Decimal keyboard, prefix "₹", tag `LF_AMOUNT`.
  6. VmTextField "Shop / vendor (optional)" (maxLength 60, tag `LF_VENDOR`).
  7. VmTextField "Notes (optional)" (multiline, maxLength 500, tag `LF_NOTES`).
  8. Edit/read-only only: `labelMedium` "Logged by {loggedByName}".
- Bottom: full-width Save (tag `LF_SAVE`).
- READ_ONLY disables everything and hides Save.

## 5. Wire up
- `MainNavHost`: `LogFormRoute` → the real screen.
- `VehicleDetailScreen`: tab 1 → `LogsTab`.

## 6. Tests
- **`LogGroupingTest`:** months are ordered, totals are correct, the filter works, and a month with no matching logs is left out.
- **`LogFormViewModelTest`:**
  - a higher odometer → `FakeLogRepository.lastNewOdometer == value`; lower → null
  - an amount of "1,250.50" is stored as 125050
  - a bad amount → error
  - a future date can't be selected (test the validator path via the use case)
  - a contributor editing someone else's log → READ_ONLY
  - an owner can delete
- **`LogsViewModelTest`:** the filter, `isEmpty`, and `canAdd` for a viewer.

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true
```
As Test user A on Test Swift (odometer 12000):
1. Logs tab → screenshot `logs_empty`.
2. Add a Service log: "Periodic service" (via its chip), odometer 12500, amount 4500, vendor "Test Motors". The header odometer must become **12,500 km**: screenshot `odometer_updated`.
3. Add a Wash log with amount 300 and no odometer, then an Alignment log with odometer 12100 (lower) and amount 800. The odometer stays 12,500.
4. Screenshot `logs_list`. Filter "Wash" and screenshot `logs_filter_wash`.
5. **Offline check:**
   - `adb reverse --remove tcp:8080` (the app loses the Firestore emulator).
   - Add a General log "Battery", amount 5200. The offline snackbar shows and the row has the pending icon: screenshot `log_pending`.
   - `adb reverse tcp:8080 tcp:8080`, wait up to 60 s. The pending icon disappears: screenshot `log_synced`.
6. Open the Service log and screenshot `log_form_edit`.

## Acceptance criteria
- [ ] Logs are grouped by month with totals. Filters work. Rows show date, odometer, vendor, amount and author.
- [ ] A higher odometer updates the vehicle. A lower one doesn't.
- [ ] Offline save is QUEUED, shows the pending icon, and syncs after reconnecting.
- [ ] Unit tests pass. The screenshots listed above are committed.
