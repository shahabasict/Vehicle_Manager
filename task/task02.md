# Task 02 — Real Google sign-in and a full check against real Firebase

**Goal:** the debug app, connected to the user's **real** Firebase project, works on the phone. That means real Google sign-in, saving and syncing, offline use, and reminders. Every step gets a screenshot.
**The user is needed** for the Google account tap (step 1) and the optional family test (step 10). Ask clearly and wait.

## Setup
```bash
scripts/emulators-stop.sh                      # the real build doesn't use them
adb uninstall com.vehiclemanager.app || true   # leave no emulator-build session behind
./gradlew installDebug                         # no -PuseEmulator: real Firebase
adb shell pm grant com.vehiclemanager.app android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am start -n com.vehiclemanager.app/.MainActivity
```
After every step: `scripts/screenshot.sh task02 <name>`, and check `adb logcat -d -s AndroidRuntime:E` shows no `FATAL`.

## Steps
1. **Sign in.** `scripts/tap.sh signin_google`. Ask the user: *"Please tap your Google account on the phone, then tell me when done."* → `signed_in`. (The Garage is empty, or shows their vehicles if they used the app before.)
2. **Create a vehicle.** Add → Add a vehicle: "Smoke Test Car", `KL01ZZ9999`, Car, Petrol, 1000 → `vehicle_created`.
3. **Documents.**
   - Insurance: ref `POL-TEST-001`, valid from today, then the "+1 year" chip.
   - PUCC: "+6 months".
   - Road tax: valid until (input mode in the date picker) a date 10 days from now.
   - → `documents` (Valid / Valid / Expiring soon).
4. **Logs.** Logs tab → Add log: Service, "Periodic service", odometer 1500, amount 999. The header odometer shows **1,500 km** → `log_added`.
5. **Members.** The invite code is shown. Tap Copy → `members`.
6. **Offline.**
   - `adb shell svc wifi disable && adb shell svc data disable`. The offline banner appears.
   - Add a Wash log of ₹200. It shows the "waiting to sync" cloud icon → `offline_pending`.
   - `adb shell svc wifi enable && adb shell svc data enable`. Within about 60 s the icon disappears → `back_online_synced`.
7. **Offline cold start.**
   - Turn the network off again, `adb shell am force-stop com.vehiclemanager.app`, and relaunch.
   - The vehicle, documents and logs still show from the cache → `offline_cold_start`.
   - Turn the network back on.
8. **Spend.** Spend tab → `spend`. Garage → spending icon → `garage_spend`.
9. **Reminders.**
   - Settings → "Run reminder check now". Expand the shade (`adb shell cmd statusbar expand-notifications`) → `notification` (Road tax expiring).
   - Tap the notification. The app opens Smoke Test Car → `opened_from_notification`.
10. **Optional, ask the user:** *"Do you want to test with a second Google account now (another phone, or another account on this phone)?"*
    - If yes: on the second account, Add → Join with a code, enter the code from step 5. They see the vehicle as a contributor and can add a log, but can't edit the vehicle → `second_user`.
11. **Clean up.** As the owner: overflow menu → Delete vehicle → confirm. The Garage is empty → `deleted`. Settings → Sign out → `signed_out`.
12. **Optional, ask the user:** *"In the Firebase console → Firestore Database → Data, do you see a `vehicles` collection (empty after the delete) and an `invites` collection?"* Record the answer.

## Known problems
| Symptom | Fix |
|---|---|
| Sign-in error mentioning code **10** or DEVELOPER_ERROR | The debug SHA-1 is missing or wrong in Firebase, or `google-services.json` is older than that change. Ask the user to check USER_GUIDE part 3.2 and download the file again |
| "No Google account found on this phone" | The user must add a Google account in phone Settings → Accounts |
| Saving fails with "You don't have permission" | Rules not deployed to this project: `firebase deploy --only firestore:rules` |
| Join says "You need to be online" while online | The phone can't reach Firestore. Check Wi-Fi/data. Joining is online-only by design |
| No notification | Settings → Expiry reminders must be on; check notification permission; run the check again |
| Anything else that looks wrong | Check logcat, read `docs/ARCHITECTURE.md`, fix it with a small change plus a test, and record it |

## Checklist
- [ ] Real Google sign-in works.
- [ ] Create, documents, logs and odometer update all work against real Firebase.
- [ ] Offline save is queued, shows the pending icon and syncs. Offline cold start shows cached data.
- [ ] A reminder notification appears and opens the right vehicle.
- [ ] Test data deleted. Signed out. No crashes in logcat.
- [ ] All screenshots committed under `docs/screenshots/task02/`.
