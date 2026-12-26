# AGENTS.md — rules for the coding agent

You are building **Vehicle Manager**, an Android app, one task at a time. A planner wrote the tasks in `task/`. The user brings your results back to the planner. This file is loaded on every task: follow it every time.

## How to do a task
1. `git pull` before you start.
2. Read only: this file, `task/taskNN.md`, and the files that task lists under **Read first**. Do NOT read other task files or old result files (your context is small).
3. Do exactly what the task says. If a step is impossible or clearly wrong, do the smallest sensible thing and record it under **Deviations** in the result file. Never skip an acceptance check without recording it.
4. Run every command in the task's **Verify** section. Fix failures before you finish.
5. Write `task/taskNN_result.md` using the template below.
6. Commit everything (code, result file, screenshots): `git add -A && git commit -m "task NN: <title>"`, then `git push`.
7. Stop. Do not start the next task.

**Out of context or stuck?** Commit with message `task NN: WIP`, write the result file with `Status: PARTIAL` and an exact **Next steps** list, then push. The next session continues from it.

**Need the user?** (password prompt, phone dialog, Google account tap, Firebase console): stop and ask in plain words what they must do, then continue.

## Result file template (`task/taskNN_result.md`)
```
# Task NN result — <title>
Status: DONE | PARTIAL | BLOCKED
Commit: <short hash>   Pushed: yes/no
## Summary (3-6 lines)
## Files created / changed (paths only)
## Verify commands (command → PASS/FAIL, paste the last 15 lines of any failure)
## Acceptance criteria (copy each line from the task, mark [x] or [ ] + reason)
## Deviations (what differs from the task and why; "None" if none)
## Problems / questions for the planner
## Next steps (only if PARTIAL/BLOCKED)
## Screenshots (list of files under docs/screenshots/taskNN/)
```

## Project facts
- applicationId and app namespace: `com.vehiclemanager.app`
- Gradle modules (dependencies point one way: app → data → domain, and app → domain):
  - `:core:domain`: pure Kotlin/JVM. Package `com.vehiclemanager.domain`. **No Android or Firebase imports, ever.** Only kotlinx-coroutines-core and javax.inject.
  - `:core:data`: Android library. Package `com.vehiclemanager.data`. Firebase and DataStore code lives ONLY here.
  - `:app`: Compose UI, ViewModels, navigation, Hilt entry points, WorkManager. Package `com.vehiclemanager.app`.
- Sources live in `src/main/kotlin`, tests in `src/test/kotlin`, device tests in `src/androidTest/kotlin`.
- minSdk 26, targetSdk 35, compileSdk 35, Java/Kotlin bytecode target 17. Build machine: macOS with JDK 21.
- All versions are in `gradle/libs.versions.toml`. Never put a version number in a build.gradle.kts file.
- Dependency injection: Hilt. Navigation: Navigation Compose with type-safe `@Serializable` routes.

## Architecture rules
- **MVVM with one-way data flow.** Each screen has 3 parts:
  - `XxxRoute`: gets the ViewModel with `hiltViewModel()`, collects state with `collectAsStateWithLifecycle()`, handles effects.
  - `XxxScreen`: a stateless composable that takes `state` plus lambdas. Give it a `@Preview`.
  - `XxxViewModel`: exposes `val uiState: StateFlow<XxxUiState>`, takes user actions through public functions, and sends one-off effects (navigate, snackbar) through `Channel<XxxEffect>` exposed as `effects: Flow`.
- ViewModels use domain repository interfaces and use cases only. They never touch Firebase classes.
- Repository **interfaces** are in `domain/repository`. Firestore **implementations** are in `data/repository`, bound with `@Binds` in `data/di/DataModule.kt`.
- Use cases exist only where there is real logic. A ViewModel may call a repository directly for a plain read.
- Firestore maps and snapshots never leave `:core:data`: always map to domain models.
- Errors: repositories throw `DomainException` subclasses. Use cases return `Result<T>`. ViewModels turn failures into UI messages.
- Dates: `java.time.LocalDate` in domain, stored in Firestore as an ISO string `"yyyy-MM-dd"`. Created/updated times are Firestore server Timestamps.
- Money: `Long` **paise** (₹1 = 100 paise) in domain and Firestore. Field names end in `Paise`. Format only with domain `Money`.
- Time: never call `LocalDate.now()` in logic. Inject `com.vehiclemanager.domain.util.Clock`.
- **Offline-first:** Firestore writes must never wait forever. Use `awaitWrite()` from `data/firestore`, which returns `WriteOutcome.SYNCED` or `WriteOutcome.QUEUED`. Use batched writes (they work offline), never transactions. Only functions marked **online only** may wait for the server.

## Firestore data model (source of truth)
```
vehicles/{vehicleId}
  name: string 1..40            regNumber: string ^[A-Z0-9]{4,12}$ (uppercase, no spaces)
  category: CAR|BIKE            fuelType: PETROL|DIESEL|CNG|ELECTRIC
  odometerKm: int 0..2000000    status: ACTIVE|IN_WORKSHOP|PARKED|ARCHIVED
  inviteCode: 6 chars from ABCDEFGHJKLMNPQRSTUVWXYZ23456789
  memberIds: [uid]              roles: {uid: OWNER|CONTRIBUTOR|VIEWER}
  memberNames: {uid: string}    joinCode: string (only written by a joining user)
  createdByUid, createdAt, updatedAt
vehicles/{vehicleId}/compliance/{recordId}
  docType: INSURANCE|FITNESS|PUCC|TAX   referenceNo: string 0..40   provider: string 0..60
  validFrom: "yyyy-MM-dd"|null          validUntil: "yyyy-MM-dd"     notes: string 0..300
  createdByUid, createdByName, createdAt, updatedAt
vehicles/{vehicleId}/logs/{logId}
  category: SERVICE|ALIGNMENT|WASH|GENERAL   title: string 1..60   performedAt: "yyyy-MM-dd"
  odometerKm: int|null   costPaise: int >= 0   vendor: string 0..60   notes: string 0..500
  loggedByUid, loggedByName, createdAt, updatedAt
invites/{code}
  vehicleId, createdByUid, createdAt
```
**Roles:**
- **OWNER** can do everything.
- **CONTRIBUTOR** reads everything, adds documents and logs, edits only entries they created, and may raise `odometerKm`.
- **VIEWER** can only read.
- Only an OWNER edits the vehicle, manages members, sees or regenerates the invite code, or deletes anything.
- Joining with a code makes you a CONTRIBUTOR. A vehicle can have more than one OWNER, but the last OWNER cannot leave or be demoted.

**Document status:**
- `validUntil < today` → EXPIRED. 0 to 30 days left → EXPIRING_SOON. Otherwise VALID.
- The current record for each docType is the one with the latest `validUntil`.
- PUCC does not apply when `fuelType == ELECTRIC`.

There is **no "paid by" field anywhere**. Spend is shown by category, month and vehicle, never by person.

## UI rules (dark only, clean)
- Use the theme in `app/.../ui/theme` and the shared parts in `app/.../ui/components`. Never hardcode colors or restyle a component per screen.
- Spacing 4/8/12/16/24/32 dp. Screen side padding 16 dp. Cards: 16 dp corners, 1 dp outline border, no shadow.
- English only, sentence case ("Add vehicle", not "Add Vehicle"). Show ₹ and km. Dates display as `dd MMM yyyy` (05 Mar 2027). Numbers use tabular figures.
- Every element a task lists under **Test tags** needs `Modifier.testTag(TestTags.X)`. Tags are constants in `app/.../ui/TestTags.kt`. The root sets `testTagsAsResourceId = true`, so adb/uiautomator sees tags as resource-ids.
- Every icon-only button needs a `contentDescription`.

## Commands
- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew test`
- Install and launch: `./gradlew installDebug && adb shell am start -n com.vehiclemanager.app/.MainActivity`
- Emulator build (the app talks to the Firebase emulators on this Mac through `adb reverse`): add `-PuseEmulator=true` to the build/install command. Start the emulators first with `scripts/emulators.sh`.
- Screenshot: `scripts/screenshot.sh taskNN name` saves to `docs/screenshots/taskNN/name.png`
- Tap by test tag or visible text: `scripts/tap.sh <tag-or-text>`. Type text: `scripts/type.sh "text"`
- Crash log: `adb logcat -d -s VehicleManager:* AndroidRuntime:E | tail -80`. The app's log tag is `VehicleManager`.

## Never
- Never commit `app/google-services.json`, `local.properties`, `*.jks`, or `keystore.properties`.
- Never use real personal data in code or tests. Use fake names ("Test User A"), fake registration numbers (KL01AA0001) and fake reference numbers (POL-TEST-001).
- Never add a library a task does not list without recording a Deviation.
- Never use Firebase Storage, Cloud Functions, FCM, Analytics, or anything that needs billing.
