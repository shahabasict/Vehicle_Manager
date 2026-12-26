# AGENTS.md — rules for the coding agent on the Mac

**Vehicle Manager** is already written and tested. It was tested with 99 unit tests, 20 security-rule tests, 7 repository tests and 7 end-to-end tests on a virtual Android phone against the Firebase emulators.

Your job, one task file at a time (`task/`):
1. Set up this Mac and the user's phone.
2. Create the few files that couldn't be pushed from the planner's PC: the Gradle wrapper and the helper scripts.
3. Connect the real Firebase project.
4. Run every test on the real phone.
5. Fix anything that breaks on this phone.
6. Make the release build.

This file is loaded on every task. Follow it every time.

## How to do a task
1. `git pull` first. Work on branch `main`.
2. Read only: this file, `task/taskNN.md`, and the files that task lists. For code questions, start with `docs/ARCHITECTURE.md`. It says where everything lives, so you don't need to read the whole codebase.
3. Run every command in the task. When something fails:
   - Read the error.
   - Check the task's **Known problems** table.
   - Fix it with the **smallest change** that follows the rules below.
   - Re-run.
   - Record what you did under **Fixes** in the result file.
4. Never weaken a test or a security rule to make it pass. If you believe a test is wrong, explain why in the result file.
5. Write `task/taskNN_result.md` (template below).
6. `git add -A && git commit -m "task NN: <title>" && git push`. Then stop.

**Out of context?** Commit with `task NN: WIP`, write the result file with `Status: PARTIAL` and exact **Next steps**, push.
**Need the user?** (password, phone dialog, Google account tap, Firebase console) Stop and ask in plain words, then continue.

## Result file template (`task/taskNN_result.md`)
```
# Task NN result — <title>
Status: DONE | PARTIAL | BLOCKED
Commit: <short hash>   Pushed: yes/no
## Summary (3-6 lines)
## Commands (command → PASS/FAIL; paste the last 15 lines of any failure)
## Checklist (copy each line from the task, mark [x] or [ ] + reason)
## Fixes (file → what changed → why; "None" if none)
## Problems / notes
## Next steps (only if PARTIAL/BLOCKED)
## Screenshots (files under docs/screenshots/taskNN/)
```

## Project facts
- applicationId: `com.vehiclemanager.app`. minSdk 26, targetSdk/compileSdk 35, Java 17 bytecode.
- **Gradle runs on JDK 17** (`JAVA_HOME`). The **Firebase CLI needs Java 25** (`java` on `PATH`). Task 00 sets both up.
- Modules (dependencies point one way: app → data → domain):
  - `:core:domain`: pure Kotlin. Models, business rules, repository interfaces, use cases. **No Android or Firebase imports.**
  - `:core:data`: Firebase and DataStore implementations of the domain interfaces.
  - `:app`: Compose UI, ViewModels, navigation, Hilt, WorkManager reminders.
- Versions live only in `gradle/libs.versions.toml`.
- Build flag `-PuseEmulator=true` makes debug builds talk to the Firebase emulators on this Mac through `adb reverse`. Those builds also show **Test user A/B** sign-in buttons and a **Load sample data** button in Settings.

## Rules for any code change
- Keep the architecture:
  - ViewModels use domain interfaces and use cases only, never Firebase classes.
  - Firestore code stays in `:core:data`.
  - Business rules belong in `:core:domain/logic` and get a unit test.
- Writes must never wait forever offline. Use `awaitWrite()` / `awaitOnline()` from `core/data/.../firestore/Await.kt`. Use batches, never transactions.
- Dates are `LocalDate`, stored as `"yyyy-MM-dd"`. Money is `Long` paise. Never call `LocalDate.now()` in domain logic; inject `Clock`.
- UI:
  - Dark theme only. Use `ui/theme` and `ui/components`. Never hardcode colors.
  - Sentence case. Every icon-only button needs a `contentDescription`.
  - Tag elements with `Modifier.vmTag(TestTags.X)`, not plain `testTag`, so adb can see the tag even inside dialogs and sheets.
- `firestore.rules` is the server-side security. If you change it, run the rules tests and deploy it.
- After any code change: `./gradlew test`, plus the device tests that cover the area you changed.

## Commands
| What | Command |
|---|---|
| Unit tests | `./gradlew test` |
| Rules tests | `firebase emulators:exec --only firestore --project demo-vehiclemanager "npm --prefix firebase-tests test"` (emulators must be stopped first) |
| Start emulators and phone ports | `scripts/emulators.sh` |
| Device tests | `./gradlew :core:data:connectedDebugAndroidTest :app:connectedDebugAndroidTest -PuseEmulator=true` |
| Install emulator build | `./gradlew installDebug -PuseEmulator=true` |
| Install real-Firebase build | `./gradlew installDebug` |
| Screenshot | `scripts/screenshot.sh taskNN name` |
| Tap by tag or text | `scripts/tap.sh <tag-or-text>` |
| Type | `scripts/type.sh "text"` |
| List what's on screen | `scripts/dump.sh` |
| Crash log | `adb logcat -d -s VehicleManager:* AndroidRuntime:E \| tail -80` |

Switching between emulator and real builds on the phone: run `adb shell pm clear com.vehiclemanager.app` first. The two builds keep different sign-in sessions.

## Never
- Never commit `app/google-services.json`, `local.properties`, `*.jks` or `keystore.properties`.
- Never use real personal data in code or tests. Use fake names ("Test User A") and fake registration numbers (KL01AA0001).
- Never use Firebase Storage, Cloud Functions, FCM, Analytics, or anything that needs billing. The project must stay on the free Spark plan.
