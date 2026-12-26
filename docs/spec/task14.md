# Task 14 — Polish: offline banner, app icon, states, consistency

**Goal:** make the app feel finished. Add an offline banner, the app icon and splash, consistent loading/error/empty states, keyboard and accessibility details, and a screenshot pass over every screen.
**Read first:** `app/.../AppRoot.kt`, `ui/components/*.kt` (signatures), `ui/TestTags.kt`, `AndroidManifest.xml`, `res/values/themes.xml`. Open other files only when you change them.
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Offline banner
- **`connectivity/ConnectivityObserver.kt`:** `@Singleton class ConnectivityObserver @Inject constructor(@ApplicationContext ctx)` with `val isOnline: StateFlow<Boolean>`.
  - Use `ConnectivityManager.registerDefaultNetworkCallback`, with `onAvailable`/`onLost`/`onCapabilitiesChanged` checking `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`.
  - Initial value from `activeNetwork` capabilities.
  - Expose it through a `callbackFlow` + `stateIn(appScope, Eagerly, initial)`. Provide `@ApplicationScope CoroutineScope` (`SupervisorJob() + Dispatchers.Default`) in AppModule.
- **`ui/components/OfflineBanner.kt`:** `AnimatedVisibility(!online)`. Inside, a full-width row with `surfaceContainerHigh` background, 8 × 16 dp padding, a `CloudOff` icon in 16 dp `onSurfaceVariant`, and `bodySmall` "You're offline. Changes will sync when you're back online." Tag `OFFLINE_BANNER` (add to TestTags).
- Show the banner at the top of the content area (under the top bar) on Garage, Vehicle detail, the Log form and the Document form. Pass `isOnline` from AppRootViewModel through a `CompositionLocal` `LocalIsOnline`, so each screen doesn't need a new ViewModel dependency.
- When online, **Join** and **Delete vehicle** stay enabled; they show the existing "needs internet" message on failure. When offline, disable the Join button and show the banner.

## 2. App icon, notification icon, splash
- `res/drawable/ic_launcher_foreground.xml`: viewport 108×108 with a group `scaleX/scaleY = 2.5`, `translateX/translateY = 24`, holding this path in fill `#2DD4BF`:
  `M18.92,6.01C18.72,5.42 18.16,5 17.5,5h-11c-0.66,0 -1.21,0.42 -1.42,1.01L3,12v8c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-1h12v1c0,0.55 0.45,1 1,1h1c0.55,0 1,-0.45 1,-1v-8l-2.08,-5.99zM6.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5S5.67,13 6.5,13s1.5,0.67 1.5,1.5S7.33,16 6.5,16zM17.5,16c-0.83,0 -1.5,-0.67 -1.5,-1.5s0.67,-1.5 1.5,-1.5 1.5,0.67 1.5,1.5 -0.67,1.5 -1.5,1.5zM5,11l1.5,-4.5h11L19,11L5,11z`
- `res/drawable/ic_launcher_monochrome.xml`: the same with fill `#FFFFFF`.
- `res/values/ic_launcher_background.xml`: color `#0E1013`.
- `res/mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`: `<adaptive-icon>` with background, foreground and monochrome.
- Manifest: `android:icon="@mipmap/ic_launcher"`, `android:roundIcon="@mipmap/ic_launcher_round"`.
- `res/drawable/ic_notification.xml`: if task 13 didn't already create it, make it 24 dp with the same path in white.
- `res/values-v31/themes.xml`: same theme plus `android:windowSplashScreenBackground` = `#0E1013`, `android:windowSplashScreenAnimatedIcon` = `@drawable/ic_launcher_foreground`.

## 3. Consistency pass (check each screen; fix what doesn't match)
- **Top bars:** every screen uses `VmTopBar`. Every non-root screen has Back. Titles are sentence case.
- **Loading:** `LoadingState()` while the first data loads. No blank screens.
- **Errors:** listener failures show `ErrorState(message, retry)` instead of crashing. Check that every ViewModel flow has `.catch`.
- **Forms:**
  - Correct keyboard types: Number for odometer, Decimal for amount, Characters for reg number and code.
  - `ImeAction.Next` between fields; `Done` on the last field closes the keyboard.
  - The Save button is visible above the keyboard (`imePadding`).
  - Saving is disabled while `isSaving`.
- **Accessibility:**
  - Every icon-only button has a contentDescription.
  - Touch targets are ≥ 48 dp.
  - Status is never shown by color alone (there's always a text label).
- **Spacing:** 16 dp side padding everywhere, 12 dp between cards, and section headers as specified.
- **Back stack:** after creating a vehicle or joining, Back from the detail goes to the Garage, not to the form.
- **Dates:** the log date can't be in the future. DatePicker conversions use UTC (check by picking the 1st of a month and confirming it doesn't show the day before).
- **Large lists:** add 25 logs to a vehicle (quick loop in a debug-only helper, or by hand) and check that scrolling is smooth with no jank. Remove the helper afterwards.
- **Rotation:** rotate the phone on the Log form with typed values. The values survive (state lives in the ViewModel).
- **Process death:** `adb shell am kill com.vehiclemanager.app` while it's in the background, then reopen. No crash.

## 4. README
Replace the root `README.md` "Tech Stack" and add sections:
- **Architecture:** a module diagram as text, the layers, the data flow ("Screen → ViewModel → UseCase → Repository → Firestore (offline cache)"), and a short note on the role rules enforced by `firestore.rules`.
- **Build & run:** a debug build, an emulator build with `scripts/emulators.sh`, and the test commands.
- **Screenshots:** link 4 images from `docs/screenshots/task14/`.
Update the data-model block to match AGENTS.md (no paid-by; category + fuelType; costPaise; invites).

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true
```
Take a final screenshot of **every** screen into `docs/screenshots/task14/`:
`signin`, `garage`, `garage_add_sheet`, `vehicle_form`, `detail_documents`, `compliance_form`, `detail_logs`, `log_form`, `detail_spend`, `detail_members`, `join`, `garage_spend`, `settings`, `offline_banner` (turn off Wi-Fi and mobile data: `adb shell svc wifi disable && adb shell svc data disable`; turn them back on afterwards), and `launcher_icon` (press Home with `adb shell input keyevent 3` and screenshot the app drawer or home screen showing the icon).

## Acceptance criteria
- [ ] The offline banner shows and hides with connectivity.
- [ ] The adaptive app icon, themed icon and dark splash are in place.
- [ ] Every item in the consistency checklist is checked. List what you fixed.
- [ ] README updated.
- [ ] All screenshots committed. Unit tests pass.
