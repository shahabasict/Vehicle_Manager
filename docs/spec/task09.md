# Task 09 — Vehicle detail screen and documents (compliance)

**Goal:** the vehicle detail screen (header, 4 tabs, owner menu), the **Documents** tab with status cards and history, and the add/edit/renew document form.
**Read first:** `app/.../navigation/MainNavHost.kt`, `navigation/Routes.kt`, `ui/TestTags.kt`, the component signatures in `ui/components/`, `ui/format/Labels.kt`, `ui/format/UiFormat.kt`, `ui/garage/VehicleCard.kt` (for style), domain `logic/ComplianceEvaluator.kt` (data classes), `logic/Permissions.kt`, `usecase/SaveComplianceRecordUseCase.kt`, `usecase/DeleteEntryUseCase.kt`, `usecase/DeleteVehicleUseCase.kt` (signatures).
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Test tags (add to TestTags)
`VD_TITLE, VD_EDIT, VD_MENU, VD_MENU_STATUS, VD_MENU_DELETE, VD_ODOMETER, CF_REF, CF_PROVIDER, CF_VALID_FROM, CF_VALID_UNTIL, CF_NOTES, CF_SAVE, CF_DELETE, CF_PLUS_6M, CF_PLUS_1Y`
plus `fun vdTab(i: Int) = "vd_tab_$i"`, `fun docCard(t: DocType) = "doc_card_${t.name.lowercase()}"`, `fun docAction(t: DocType) = "doc_action_${t.name.lowercase()}"`, `fun cfType(t: DocType) = "cf_type_${t.name.lowercase()}"`, `fun statusOption(s: VehicleStatus) = "status_option_${s.name.lowercase()}"`.

## 2. Vehicle detail shell (`ui/vehicle/`)
**`VehicleDetailViewModel`** (SavedStateHandle → `toRoute<VehicleDetailRoute>()`, VehicleRepository, AuthRepository, SaveVehicleUseCase, DeleteVehicleUseCase, SnackbarController):
- State `VehicleDetailUiState(isLoading, vehicle: Vehicle?, myRole: Role?, myUid: String, selectedTab: Int)`, with derived booleans `canEdit`, `canAddEntries`, `canDelete` from `Permissions`.
- If the vehicle flow emits null after it once had a value (deleted or access removed): snackbar "You no longer have access to this vehicle", then the `Close` effect.
- `fun selectTab(i)`.
- `fun setStatus(s)`: calls `SaveVehicleUseCase(id, draft with the new status)`.
- `fun delete()`: the use case, then `Close`. The failure `NetworkRequired` shows "You need to be online to delete a vehicle".

**`VehicleDetailScreen`:**
- **Top bar:** title = vehicle name (tag `VD_TITLE`), back.
  - Actions when `canEdit`: an `Edit` icon (tag `VD_EDIT`) → `VehicleFormRoute(id)`, and a `MoreVert` menu (tag `VD_MENU`) with "Change status" (tag `VD_MENU_STATUS`) and "Delete vehicle" (tag `VD_MENU_DELETE`, error color).
  - Task 11 adds "Leave vehicle" to this menu for everyone.
- **Header** (16 dp padding):
  - Row 1: regNumber in `titleMedium` with letterSpacing 1.sp, then a status `Pill` (`VehicleStatus.color()`).
  - Row 2 (`bodyMedium`, `onSurfaceVariant`): category label · fuel label · role label ("You're an owner/contributor/viewer").
  - **Odometer:** a VmCard row with label "Odometer" and the value `Odometer.format(...)` in `titleLarge` + `NumberStyle` (tag `VD_ODOMETER`).
- **Tabs:** `PrimaryTabRow` with "Documents", "Logs", "Spend", "Members" (tags `vdTab(0..3)`), using `selectedTab`. The initial value comes from `route.tab`.
- Content by tab:
  - 0 → `DocumentsTab(vehicleId, ...)`
  - 1–3 → `Text("Coming soon")` placeholders. Tasks 10, 11 and 12 replace them.
- **Change status:** a ModalBottomSheet listing the 4 statuses (radio rows, tags `statusOption(s)`). Selecting one calls `setStatus`.
- **Delete:** `ConfirmDialog("Delete ${name}?", "This deletes the vehicle, all its documents and logs for every member. This can't be undone.", "Delete", destructive = true)`.

## 3. Documents tab (`ui/vehicle/documents/`)
**`DocumentsViewModel`**: scoped to the same back-stack entry, so call `hiltViewModel()` inside the tab. It reads `vehicleId` from the SavedStateHandle. Injects VehicleRepository, ComplianceRepository, AuthRepository, Clock.
- State `DocumentsUiState(isLoading, items: List<DocStatusItem>, isElectric: Boolean, canAdd: Boolean, myRole: Role?, myUid: String)`.
- Combine the vehicle with `observeRecords`, then `ComplianceEvaluator.summarize(...)`.

**UI:** a `LazyColumn` (16 dp padding, 12 dp gaps) with one **DocumentCard** per item (tag `docCard(type)`):
```
[icon 40dp circle]  Insurance (titleMedium)                         [Pill: Valid / Expiring soon / Expired / Not added]
                    Valid until 05 Mar 2027 · Expires in 78 days   (bodyMedium; the relative part in the status color)
                    Ref POL-TEST-001 · Acme Insurance              (bodySmall onSurfaceVariant; omit empty parts)
                    [TextButton "Renew" or "Add"] (tag docAction(type))        [TextButton "History (n)" if n>0]
```
- The icon circle is the status color at 14% alpha, with the doc icon in the status color.
- Not added: the text is "No record yet". Only the Add button shows (if `canAdd`).
- **Renew/Add:** navigate to `ComplianceFormRoute(vehicleId, docType = type.name)`.
- **Tapping the card body** with a current record: navigate to `ComplianceFormRoute(vehicleId, recordId = current.id)`.
- **History (n):** expands inline rows "01 Jan 2025 – 31 Dec 2025 · Ref …" (`bodySmall`). Tapping a row opens it in the form.
- After the list, for electric vehicles: `bodySmall` `onSurfaceVariant` "PUCC isn't needed for electric vehicles."
- Show `PendingSyncIcon` beside the title if the current record `hasPendingWrites`.

## 4. Document form (`ui/complianceform/`) for `ComplianceFormRoute(vehicleId, recordId?, docType?)`
**`ComplianceFormViewModel`** (SavedStateHandle, VehicleRepository, ComplianceRepository, AuthRepository, SaveComplianceRecordUseCase, DeleteEntryUseCase, SnackbarController, Clock):
- State: `docType`, `referenceNo`, `provider`, `validFrom: LocalDate?`, `validUntil: LocalDate?`, `notes`, `errors: Map<Field, String>`, `mode` (CREATE/EDIT/READ_ONLY), `canDelete`, `isSaving`, `applicableTypes`, `createdByName`.
- **Load:** the vehicle, and if `recordId` is set, that record (`observeRecords(v).first()` → find).
  - Mode: EDIT if `Permissions.canEditEntry(role, record.createdByUid, uid)`, else READ_ONLY.
  - New records need `canAddEntries`, otherwise READ_ONLY with a snackbar.
- **Renew prefill:** when `docType` is given and a current record of that type exists:
  - `provider` = the previous provider
  - `validFrom` = previous `validUntil + 1 day`, but only if that's ≤ today + 30. Otherwise leave it empty.
  - `referenceNo` stays empty.
- **Quick chips:** "+6 months" (tag `CF_PLUS_6M`) and "+1 year" (tag `CF_PLUS_1Y`) set `validUntil = (validFrom ?: today).plusMonths(6 or 12).minusDays(1)`.
- `save()`: call the use case and map the errors. QUEUED → offline snackbar. Success → `Close`.
- `delete()`: owner only, behind a ConfirmDialog. Then `Close`.

**`ComplianceFormScreen`:**
- Top bar: "Add document" / "Edit document" / "Document". Overflow "Delete" (tag `CF_DELETE`) when `canDelete && EDIT`.
- Fields, 16 dp gaps:
  1. Label "Type", then `SegmentedPicker(applicableTypes)` (tags `cfType`). Disabled when editing.
  2. "Reference / policy number" (maxLength 40, tag `CF_REF`).
  3. "Provider / issuer", with supporting text "Insurer, testing centre or RTO" (maxLength 60, tag `CF_PROVIDER`).
  4. `DateField` "Valid from (optional)" (tag `CF_VALID_FROM`).
  5. `DateField` "Valid until" (tag `CF_VALID_UNTIL`), then the two `AssistChip`s.
  6. "Notes (optional)": multiline, minLines 3, maxLength 300, tag `CF_NOTES`.
- READ_ONLY: every field is disabled, there's no Save button, and a small line reads "Added by {createdByName}".
- Bottom: full-width "Save" `Button` (tag `CF_SAVE`).

## 5. Wire up `MainNavHost`
`VehicleDetailRoute` and `ComplianceFormRoute` get their real screens. Detail's `Close` effect → `popBackStack()`.

## 6. Tests
- **`VehicleDetailViewModelTest`:** flags for each role; null after a value → `Close`; `setStatus` updates the fake; delete as owner → `Close`.
- **`DocumentsViewModelTest`:** an electric vehicle has no PUCC item; statuses use `FixedClock`; `canAdd` is false for viewers.
- **`ComplianceFormViewModelTest`:**
  - the renew prefill rules
  - the +1 year chip math (from = 2026-04-01 → until = 2027-03-31)
  - a missing validUntil → error
  - a contributor opening the owner's record → READ_ONLY
  - an owner can delete

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true
```
Use the vehicles from task 08 if they still exist in the emulator (the data is lost if the emulators restarted; recreate "Test Swift" KL01AA0001 if needed). As Test user A:
1. Open Test Swift and screenshot `detail_documents_empty`.
2. Add Insurance: ref `POL-TEST-001`, provider `Test Insurer`, valid from today, "+1 year". → VALID.
3. Add PUCC with "Valid until" = today + 10 days (switch the picker to input mode with its pencil icon and type the date). → EXPIRING_SOON.
4. Add Road tax with "Valid until" = 5 days ago. → EXPIRED.
5. Screenshot `detail_documents_filled`.
6. Renew Insurance and screenshot the form `compliance_form_renew`. Cancel with back.
7. Open Test Nexon EV and screenshot `documents_electric` (no PUCC card).
8. Go back to the Garage and screenshot `garage_attention` (2 attention rows).
9. Change Test Swift's status to "In workshop" and screenshot `garage_status_pill`.

## Acceptance criteria
- [ ] The detail header, tabs and owner menu work. Status changes show in the Garage.
- [ ] Documents show the right status, colors, days text and history. Electric has no PUCC.
- [ ] Add, renew, edit and delete work. Read-only works for non-authors (unit test).
- [ ] Unit tests pass. The screenshots listed above are committed.
