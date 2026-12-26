# Architecture

Vehicle Manager is a small, real app built to show a clean Android architecture: **MVVM with one-way data flow, a pure-Kotlin domain layer, repositories, and an offline-first Firebase backend**. Everything runs client-side on the free Firebase Spark plan.

## Modules
```
:app ───────────────► :core:data ───────────────► :core:domain
Compose UI            Firebase Auth, Firestore     Pure Kotlin (JVM). No Android.
ViewModels            DataStore settings           Models, business rules,
Navigation, Hilt      Mappers (Map ⇄ model)        repository interfaces,
WorkManager           Hilt bindings                use cases, test fakes
```
- Dependencies point one way. `:core:domain` is a plain Kotlin/JVM module, so the compiler itself stops Android or Firebase code from leaking into business rules.
- `:core:domain` publishes **test fixtures** (in-memory fake repositories). The app's ViewModel tests reuse them through `testFixtures(project(":core:domain"))`.

## How data flows
```
Screen (Compose) ──events──► ViewModel ──► UseCase (if real logic) ──► Repository interface (domain)
     ▲                          │                                          │
     └──── StateFlow<UiState> ◄─┘◄──────────── Flow<Model> ◄──── Firestore listener (data, offline cache)
```
- **Reads** are live Flows. A Firestore snapshot listener → `callbackFlow` → mapper → domain model → `combine` in a use case or ViewModel → `StateFlow<UiState>` → `collectAsStateWithLifecycle()` in the screen.
- **Writes** go through use cases. They check permissions, validate and normalize, then call repositories.
  - Repositories use batched writes plus `awaitWrite()`. That returns `SYNCED`, or `QUEUED` when offline, so the UI never hangs offline. Firestore's cache syncs the write later.
- **Effects** (navigate, close, snackbar) are one-off. They go through a `Channel` (`effects`), or through the app-wide `SnackbarController`.
- **Errors**: repositories throw `DomainException`, use cases return `Result`, and ViewModels turn failures into UI text.

## Where things live
| Area | Path |
|---|---|
| Models, errors | `core/domain/.../model/` |
| Business rules (status, money, odometer, invite codes, permissions, validation, spend, reminders) | `core/domain/.../logic/` |
| Repository interfaces | `core/domain/.../repository/` |
| Use cases | `core/domain/.../usecase/` |
| Test fakes and builders | `core/domain/src/testFixtures/.../fake/` |
| Firebase setup (emulator wiring, cache) | `core/data/.../di/FirebaseModule.kt` |
| Offline-safe writes, listener Flows, error mapping | `core/data/.../firestore/` |
| Map ⇄ model | `core/data/.../mapper/` |
| Repository implementations | `core/data/.../repository/` |
| Emulator-only test sign-in and sample data | `core/data/.../emulator/` |
| Theme (dark only) | `app/.../ui/theme/` |
| Shared UI parts | `app/.../ui/components/` |
| Labels, icons, date text | `app/.../ui/format/` |
| Screens (one folder each, with its ViewModel) | `app/.../ui/<screen>/` |
| Vehicle detail tabs (each tab has its own ViewModel) | `app/.../ui/vehicle/{documents,logs,spend,members}/` |
| Routes and navigation graph | `app/.../navigation/` |
| Google sign-in, sign-out | `app/.../auth/` |
| Daily expiry reminders | `app/.../reminders/` |
| Test tags | `app/.../ui/TestTags.kt` |

## Security model
`firestore.rules` is the real security. The app's `Permissions` object only mirrors it, to hide buttons the user can't use.

| Role | Can |
|---|---|
| Owner | Everything: edit the vehicle, manage members, see and regenerate the invite code, delete anything. A vehicle can have several owners, but never zero. |
| Contributor | Read everything, add documents and logs, edit only their own entries, raise the odometer. |
| Viewer | Read only. |

**Joining:**
- Owners create an `invites/{code}` doc next to each vehicle.
- A joiner can `get` an invite by its exact code. They can never list invites.
- Then they may update the vehicle to add **only themselves, only as Contributor, only with the current code**.
- Regenerating the code deletes the old invite.

All of this is covered by `firebase-tests/rules.test.js`.

## Offline-first details
- Firestore's persistent cache (100 MB) keeps everything readable offline.
- Writes are applied locally at once and synced later. Rows show a "waiting to sync" cloud icon until the server confirms (`hasPendingWrites`).
- With nothing cached yet, Firestore first reports "empty" from the cache. `settleCachedEmpty()` holds that back for 1.5 s, so screens don't flash "empty" or "no access" before the server answers.
- **Online only**: joining with a code, regenerating a code and deleting a vehicle. These need the server to check things.

## Testing pyramid
| Layer | Where | Runs on |
|---|---|---|
| Business rules and use cases (52) | `core/domain/src/test` | JVM |
| Mappers (9) | `core/data/src/test` | JVM |
| ViewModels and UI logic (38) | `app/src/test` | JVM, with domain test fakes |
| Security rules (20) | `firebase-tests/` | Firestore emulator |
| Repositories against Firebase (7) | `core/data/src/androidTest` | Phone + emulators |
| End-to-end user journeys (7) | `app/src/androidTest/.../e2e` | Phone + emulators |

The end-to-end tests arrange data through the app's own repositories (`E2EEntryPoint`, debug builds only) and act through the UI.
