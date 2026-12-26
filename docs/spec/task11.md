# Task 11 — Invite code, join, members and roles

**Goal:** owners share the invite code, family members join with it, owners manage roles and remove members, and anyone can leave. Then prove the role rules with two users on the phone.
**Read first:** `app/.../ui/vehicle/VehicleDetailScreen.kt`, `ui/vehicle/VehicleDetailViewModel.kt`, `ui/vehicle/logs/LogsViewModel.kt` (for the pattern), `ui/TestTags.kt`, domain `usecase/JoinVehicleUseCase.kt`, `ManageMembersUseCase.kt`, `LeaveVehicleUseCase.kt`, `RegenerateInviteCodeUseCase.kt`, `logic/InviteCode.kt` (signatures).
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Test tags (add)
`MEMBERS_INVITE_CODE, MEMBERS_COPY, MEMBERS_SHARE, MEMBERS_REGENERATE, MEMBERS_MAKE_OWNER, MEMBERS_MAKE_CONTRIBUTOR, MEMBERS_MAKE_VIEWER, MEMBERS_REMOVE, MEMBERS_LEAVE, VD_MENU_LEAVE, JOIN_CODE, JOIN_SUBMIT, JOIN_ERROR`
plus `fun memberRow(name: String) = "member_row_$name"`, `fun memberMenu(name: String) = "member_menu_$name"`.

## 2. Members tab (`ui/vehicle/members/`)
**`MembersViewModel`** (SavedStateHandle → vehicleId, VehicleRepository, AuthRepository, ManageMembersUseCase, LeaveVehicleUseCase, RegenerateInviteCodeUseCase, SnackbarController):
- State `MembersUiState(isLoading, members: List<Member>, myUid, myRole, inviteCode: String?, isOwner, ownerCount, isBusy)`.
- `inviteCode` is only set when `canSeeInviteCode`.
- Functions:
  - `changeRole(uid, role)`
  - `remove(uid)`
  - `leave()`: on success, send `Close`
  - `regenerate()`: on success, snackbar "New code: XXXXXX. The old code no longer works."
- Failures show `e.message` in the snackbar. `NetworkRequired` from regenerate shows "You need to be online to change the code".

**UI** (`LazyColumn`, 16 dp padding):
1. **Invite card** (owners only): a VmCard with:
   - label "Invite code" (`labelLarge` `onSurfaceVariant`)
   - the code in a 28 sp monospace `SemiBold` `primary` text with letterSpacing 6.sp (tag `MEMBERS_INVITE_CODE`)
   - `bodySmall` "Family members enter this code in Add → Join with a code. They join as contributors."
   - a row of 3 buttons:
     - `FilledTonalButton` "Copy" (ContentCopy icon, tag `MEMBERS_COPY`): `ClipboardManager.setText`, then snackbar "Code copied"
     - `FilledTonalButton` "Share" (Share icon, tag `MEMBERS_SHARE`): `Intent.ACTION_SEND` text/plain, text "Join my vehicle \"{name}\" ({reg}) on Vehicle Manager. Open the app → Add → Join with a code → {CODE}", wrapped in `Intent.createChooser`
     - `TextButton` "New code" (tag `MEMBERS_REGENERATE`): ConfirmDialog("Create a new code?", "The current code will stop working. People who already joined are not affected.", "Create")
2. `SectionHeader("Members", trailing = "${members.size}")`, then a VmCard with **member rows** (tag `memberRow(name)`):
   - a 36 dp circle with initials (`primaryContainer` / `onPrimaryContainer`)
   - the name, plus " (you)" for me (`bodyLarge`)
   - a role `Pill` (Owner = primary, Contributor = secondary, Viewer = notAdded grey)
   - Owners only: a trailing `MoreVert` (tag `memberMenu(name)`) on every row except their own. The menu has "Make owner", "Make contributor" and "Make viewer" (hide the current role; tags `MEMBERS_MAKE_*`), then "Remove from vehicle" in error color (tag `MEMBERS_REMOVE`, behind ConfirmDialog).
3. **Role legend**, `bodySmall` `onSurfaceVariant`, 16 dp top:
   - "Owner: edit the vehicle, manage members, delete records."
   - "Contributor: add documents and logs, edit their own entries."
   - "Viewer: read only."
4. An `OutlinedButton` "Leave vehicle", error colors, full width, tag `MEMBERS_LEAVE`. ConfirmDialog("Leave {name}?", "You'll lose access until someone shares a code again.", "Leave", destructive).
   - A last-owner failure shows its message (from `DomainException`) in the snackbar.

Also add **"Leave vehicle"** (tag `VD_MENU_LEAVE`) to the `VehicleDetailScreen` overflow menu for **every** role (show the menu icon for non-owners too). It triggers the same leave flow: call `MembersViewModel.leave()` through a shared confirm, or move `leave()` into `VehicleDetailViewModel`. Pick one and keep it in one place.

## 3. Join screen (`ui/join/`) for `JoinVehicleRoute`
**`JoinVehicleViewModel`** (JoinVehicleUseCase):
- State `JoinUiState(code: String = "", isJoining: Boolean = false, error: String? = null)`, with `canSubmit = InviteCode.isValid(code) && !isJoining`.
- `onCodeChange(raw)`: uppercase, keep only ALPHABET characters, max 6, clear the error.
- `join()`:
  - Success → effect `Joined(vehicleId)`.
  - `InvalidInviteCode` → "No vehicle found for this code"
  - `NetworkRequired` → "You need to be online to join"
  - anything else → its message

**UI:**
- `VmTopBar("Join a vehicle", back)`, then a column with 24 dp padding:
  - `bodyLarge` "Ask the owner for the 6-character invite code. You'll join as a contributor."
  - 24 dp gap.
  - A large centered `OutlinedTextField` (tag `JOIN_CODE`): monospace 28 sp, letterSpacing 8.sp, centered text, `Characters` capitalization, ImeAction.Done → `join()`.
  - The error in error color (tag `JOIN_ERROR`).
  - A full-width Button "Join" (tag `JOIN_SUBMIT`, enabled by `canSubmit`, progress while joining).
- On `Joined`: `navigate(VehicleDetailRoute(id)) { popUpTo<JoinVehicleRoute> { inclusive = true } }`.

## 4. Wire up
- `MainNavHost`: `JoinVehicleRoute` → the real screen.
- `VehicleDetailScreen`: tab 3 → `MembersTab`.

## 5. Tests
- **`JoinVehicleViewModelTest`:** input filtering ("ab-c 1o2" → "ABC2"); each error message; success emits Joined.
- **`MembersViewModelTest`:**
  - the owner sees the code; a contributor doesn't
  - changeRole updates the fake
  - the last owner leaving → error snackbar
  - a contributor leaving → Close
  - regenerate changes the code

## Verify (two-user flow in the emulator build)
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true
```
1. **As A:** Test Swift → Members. Screenshot `members_owner`. Read the code with `scripts/dump.sh` (the text of `members_invite_code`).
2. Garage → Settings → Sign out. Sign in **Test user B**. Garage is empty (B has nothing yet).
3. **As B:** Add → Join with a code. Type a wrong code `ZZZZ22` → screenshot `join_error`. Type the real code → you land on Test Swift. Screenshot `joined_as_contributor`. The header says contributor and there's no Edit icon.
4. **As B:** Logs → add a log "Exterior wash", 250. Open A's Service log → screenshot `contributor_readonly_log` (fields disabled, no Save).
5. **As B:** Members → there's no invite card. Screenshot `members_contributor`.
6. Sign out. **As A:** Members → B's menu → Make viewer. Sign out. **As B:** Logs tab has no FAB → screenshot `viewer_no_fab`.
7. **As B:** overflow → Leave vehicle → confirm. Garage is empty.
8. **As A:** Members → Leave → you get the "only owner" message → screenshot `last_owner_blocked`.
9. **As A:** "New code" → confirm → the code changes → screenshot `code_regenerated`.

## Acceptance criteria
- [ ] Join works with the correct code and fails with a clear message for a wrong code.
- [ ] Contributor and viewer limits match the role rules (screenshots).
- [ ] Owners can change roles, remove members and regenerate the code. The last owner can't leave.
- [ ] Unit tests pass. The screenshots listed above are committed.
- [ ] The result file ends with: **"Checkpoint B: ready for planner review."**
