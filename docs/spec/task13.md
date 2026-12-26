# Task 13 — Expiry reminders (local notifications) and settings

**Goal:** a daily background check posts a notification when a document reaches 30, 7 or 1 day before expiry, or the day it expires. The same reminder never repeats. Everything is on the phone (WorkManager). No server, no FCM. Settings gets a reminders switch.
**Read first:** `app/.../VehicleManagerApp.kt`, `MainActivity.kt`, `AppRoot.kt`, `navigation/MainNavHost.kt`, `ui/settings/*.kt`, `ui/TestTags.kt`, `di/AppModule.kt`, domain `usecase/PlanRemindersUseCase.kt`, `logic/ReminderPlanner.kt` (signatures).
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Test tags (add)
`SETTINGS_REMINDERS, SETTINGS_RUN_REMINDERS, SETTINGS_NOTIF_BLOCKED`

## 2. Pure text helper (`reminders/ReminderText.kt`, unit-tested)
```kotlin
object ReminderText {
    fun title(docLabel: String, daysLeft: Long): String = when {
        daysLeft > 1 -> "$docLabel expires in $daysLeft days"
        daysLeft == 1L -> "$docLabel expires tomorrow"
        daysLeft == 0L -> "$docLabel expires today"
        daysLeft == -1L -> "$docLabel expired yesterday"
        else -> "$docLabel expired ${-daysLeft} days ago"
    }
    fun body(vehicleName: String, regNumber: String, validUntil: LocalDate) =
        "$vehicleName · $regNumber · valid until ${UiFormat.date(validUntil)}"
}
```
Doc labels come from `DocType.label()`. If that's `@Composable`, add a plain non-composable `labelText()` to Labels.kt and use it everywhere.

## 3. Notifications (`reminders/ReminderNotifier.kt`)
- Channel id `expiry_reminders`, name "Document expiry reminders", `IMPORTANCE_DEFAULT`. Create it in `VehicleManagerApp.onCreate()`.
- `fun show(r: Reminder)`:
  - `NotificationCompat` with small icon `R.drawable.ic_notification` (a white 24 dp vector car using the Material `directions_car` path), color `#2DD4BF`, `ReminderText` title and body, `setAutoCancel(true)`.
  - Content intent: a `PendingIntent.getActivity` to MainActivity with extra `"vehicleId"`, `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`, request code `r.key.hashCode()`.
  - Notification id `r.key.hashCode()`.
  - Do nothing when `NotificationManagerCompat.areNotificationsEnabled()` is false.
- `AndroidManifest`: add `<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>`.

## 4. Worker (`reminders/ReminderWorker.kt`)
```kotlin
@HiltWorker class ReminderWorker @AssistedInject constructor(
    @Assisted ctx: Context, @Assisted params: WorkerParameters,
    private val planReminders: PlanRemindersUseCase, private val notifier: ReminderNotifier,
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        planReminders().forEach { notifier.show(it); planReminders.markNotified(it) }
        Result.success()
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("VehicleManager", "Reminder check failed", e); Result.retry() }
}
```
**`reminders/ReminderScheduler.kt`:**
- `fun schedule(context)`: `PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)` with an initial delay to the next 09:00 local time, then `enqueueUniquePeriodicWork("expiry_reminders", ExistingPeriodicWorkPolicy.UPDATE, req)`.
- `fun runNow(context)`: a `OneTimeWorkRequest`, unique name `"expiry_reminders_now"` with REPLACE.

**Hilt + WorkManager setup:**
- `VehicleManagerApp` implements `Configuration.Provider`, injects `HiltWorkerFactory`, and sets `override val workManagerConfiguration = Configuration.Builder().setWorkerFactory(workerFactory).build()`.
- Disable the default initializer in the manifest:
```xml
<provider android:name="androidx.startup.InitializationProvider" android:authorities="${applicationId}.androidx-startup"
    android:exported="false" tools:node="merge">
    <meta-data android:name="androidx.work.WorkManagerInitializer" android:value="androidx.startup" tools:node="remove" />
</provider>
```
- In `VehicleManagerApp.onCreate()`: create the channel, then `ReminderScheduler.schedule(this)`.

## 5. Open the vehicle from a notification
- `MainActivity`: read `intent.getStringExtra("vehicleId")` in `onCreate` and in `onNewIntent` (`launchMode="singleTop"` in the manifest). Store it in a `MutableStateFlow<String?>` and pass it to `AppRoot`.
- `MainNavHost`: when the value isn't null and the user is signed in, `navigate(VehicleDetailRoute(id))` once, then clear it.

## 6. Settings: Reminders section
**`SettingsViewModel`**: add `remindersEnabled` from `SettingsRepository` and `fun setReminders(enabled)`.

**UI**, between Account and About: `SectionHeader("Reminders")`, then a VmCard with:
- A row: title "Expiry reminders" (`bodyLarge`), subtitle "Notify 30, 7 and 1 day before a document expires, and on the day." (`bodySmall` `onSurfaceVariant`), and a `Switch` (tag `SETTINGS_REMINDERS`).
- **Turning it on** on Android 13+ without permission: launch `rememberLauncherForActivityResult(RequestPermission())` for `POST_NOTIFICATIONS`. Granted → enable. Denied → stay off and show the blocked row.
- **Blocked row** (tag `SETTINGS_NOTIF_BLOCKED`), shown if `!areNotificationsEnabled()`: error-colored `bodySmall` "Notifications are blocked for this app.", plus a `TextButton` "Open settings" → `Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)`.
- **Debug builds only** (`BuildConfig.DEBUG`): `TextButton` "Run reminder check now" (tag `SETTINGS_RUN_REMINDERS`) → `ReminderScheduler.runNow(context)`, then snackbar "Reminder check started".

## 7. Tests
- **`ReminderTextTest`:** every branch of `title`, plus `body`.
- **`SettingsViewModelTest`:** the reminders toggle persists through `FakeSettingsRepository`.

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh && ./gradlew installDebug -PuseEmulator=true
adb shell pm grant com.vehiclemanager.app android.permission.POST_NOTIFICATIONS   # Android 13+; ignore the error on older phones
```
As Test user A, Test Swift should have documents expiring in about 10 days and expired 5 days ago (task 09). Add an Insurance record on Test Activa valid until **today + 7 days**.
1. Settings → screenshot `settings_reminders`. Tap "Run reminder check now". Wait 10 s.
2. `adb shell cmd statusbar expand-notifications`, then screenshot `notifications`. Expect 3 notifications: expires in 7 days, expired 5 days ago, and the PUCC at 10 days (bucket D30).
3. `adb shell dumpsys notification --noredact | grep -c "com.vehiclemanager.app"`. Write the output in the result file.
4. Tap the Activa notification. The app opens Test Activa's detail → screenshot `opened_from_notification`.
5. `adb shell cmd statusbar collapse`. Run the check again → **no new notifications** (dumpsys count unchanged).
6. `adb shell dumpsys jobscheduler | grep -A2 vehiclemanager | head`. This shows the periodic job is scheduled; paste it.
7. Turn the reminders switch off and run the check. Still no new notifications.

## Acceptance criteria
- [ ] Notifications appear with the correct text. Tapping one opens the right vehicle.
- [ ] No repeated notifications for the same record and bucket.
- [ ] The periodic work is scheduled. The switch disables reminders. Permission denial is handled.
- [ ] Unit tests pass. The screenshots listed above are committed.
