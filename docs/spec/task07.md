# Task 07 — Sign-in, app shell, navigation, shared UI, settings

**Goal:** a user can sign in (real Google, or test users in emulator builds), reaches a placeholder Garage, opens Settings and signs out. All routes, shared components, labels and the snackbar system exist for later tasks.
**Read first:** `app/.../ui/theme/*.kt`, domain `repository/AuthRepository.kt`, `model/Enums.kt`, `model/AppUser.kt`, data `emulator/EmulatorAuth.kt`.
**Base path:** `app/src/main/kotlin/com/vehiclemanager/app/`

## 1. Routes (`navigation/Routes.kt`)
```kotlin
@Serializable object GarageRoute
@Serializable data class VehicleDetailRoute(val vehicleId: String, val tab: Int = 0)   // 0 Documents, 1 Logs, 2 Spend, 3 Members
@Serializable data class VehicleFormRoute(val vehicleId: String? = null)
@Serializable data class ComplianceFormRoute(val vehicleId: String, val recordId: String? = null, val docType: String? = null)
@Serializable data class LogFormRoute(val vehicleId: String, val logId: String? = null)
@Serializable object JoinVehicleRoute
@Serializable object GarageSpendRoute
@Serializable object SettingsRoute
```
**`navigation/MainNavHost.kt`:** `NavHost(startDestination = GarageRoute)` with a `composable<…>` for every route.
- `SettingsRoute` → the real Settings screen (section 6).
- Every other route → `PlaceholderScreen(title, onBack)`, a VmTopBar plus centered text "Coming soon".
- Placeholder Garage has top-bar actions **Settings** (tag `GARAGE_SETTINGS`) and **Join** (navigates to the Join placeholder).
- Later tasks replace one placeholder each.

## 2. App root
- **`AppRootViewModel`** (`@HiltViewModel`): `val user = authRepository.currentUser`, `val snackbar: SnackbarController` (injected).
- **`AppRoot.kt`:**
  - Root `Box(Modifier.fillMaxSize().background(background).semantics { testTagsAsResourceId = true })`.
  - Inside: `if (user == null) SignInRoute() else MainNavHost(navController)`.
  - A `SnackbarHost` aligned bottom-center with `navigationBarsPadding()` and 16 dp padding. Collect `snackbar.messages` in a `LaunchedEffect` and call `showSnackbar`.
  - Snackbar colors: container `surfaceContainerHighest`, content `onSurface`.
- **`MainActivity`:** `setContent { VehicleManagerTheme { AppRoot() } }`
- **`ui/SnackbarController.kt`:** `@Singleton class SnackbarController @Inject constructor() { private val ch = Channel<String>(Channel.BUFFERED); val messages = ch.receiveAsFlow(); fun show(m: String) { ch.trySend(m) } }`

## 3. Google sign-in (`auth/`)
**`GoogleSignInClient.kt`** (plain class, created in the composable with `remember`):
```kotlin
class GoogleSignInClient {
    /** Returns a Google ID token. Throws GetCredentialException on failure/cancel. */
    suspend fun getIdToken(activityContext: Context): String {
        val option = GetSignInWithGoogleOption.Builder(activityContext.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val cred = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
            return GoogleIdTokenCredential.createFrom(cred.data).idToken
        error("Unexpected credential type")
    }
}
```
`R.string.default_web_client_id` is generated from `google-services.json`. If it's missing, STOP with BLOCKED: the user must re-download the file after enabling Google sign-in.

**`SessionManager.kt`:**
- `interface SignOutAction { suspend fun signOut() }`
- `class SessionManager @Inject constructor(@ApplicationContext ctx, auth: AuthRepository) : SignOutAction`: `auth.signOut()`, then `CredentialManager.create(ctx).clearCredentialState(ClearCredentialStateRequest())` (ignore errors from that).
- Bind it in `di/AppModule.kt`.

**`TestSignIn.kt`:**
- `interface TestSignIn { val enabled: Boolean; suspend fun signIn(key: String) }`
- `class EmulatorTestSignIn @Inject constructor(e: EmulatorAuth) : TestSignIn` delegates to EmulatorAuth.
- Bind it in AppModule.
- The interface lets ViewModel tests use a fake.

## 4. Sign-in screen (`ui/signin/`)
**`SignInViewModel`** (AuthRepository, TestSignIn):
- State: `SignInUiState(isLoading: Boolean = false, error: String? = null, showTestUsers: Boolean)`.
- `fun onIdToken(token: String)`: loading; then `signInWithGoogleIdToken`. On failure: `error = e.message`.
- `fun onGoogleError(e: Throwable)`:
  - `GetCredentialCancellationException` → no error
  - `NoCredentialException` → "No Google account found on this phone. Add one in Settings → Accounts."
  - anything else → "Google sign-in failed. Please try again."
- `fun onTestUser(key)`.
- There is no navigation code: AppRoot switches automatically when the user changes.

**`SignInRoute`:** `val client = remember { GoogleSignInClient() }`. On the button tap: `scope.launch { runCatching { client.getIdToken(context) }.fold(vm::onIdToken, vm::onGoogleError) }`.

**`SignInScreen` layout** (vertical, 24 dp padding, `systemBarsPadding`):
1. Top spacer (weight 1).
2. Logo: 72 dp box, `extraLarge` corners, `primaryContainer` background, `Icons.Outlined.DirectionsCar` 40 dp in `primary`.
3. 24 dp gap. "Vehicle Manager" in `headlineMedium` SemiBold. 8 dp gap. "Your family's shared garage" in `bodyLarge` `onSurfaceVariant`.
4. 32 dp gap. Three feature rows (20 dp primary icon, 12 dp gap, `bodyMedium`):
   - Shield: "Track insurance, PUCC, tax and fitness"
   - Build: "Log services, washes and repairs"
   - Group: "Share with family using a code"
5. Spacer (weight 1).
6. `Button` "Continue with Google": full width, 52 dp tall, `medium` corners, tag `SIGNIN_GOOGLE`. While loading it shows a small progress indicator.
7. If there's an error: error-colored `bodyMedium` text (tag `SIGNIN_ERROR`).
8. If `showTestUsers`: `labelMedium` "Emulator test users", then a Row of two `OutlinedButton`s, "Test user A" and "Test user B" (tags `SIGNIN_TEST_A`, `SIGNIN_TEST_B`).
9. 16 dp gap. Centered footer "Text-only records · Free forever" in `labelMedium` `onSurfaceVariant`.

## 5. Shared UI (`ui/components/`, `ui/format/`)
**Components:** one file each. All take `modifier: Modifier = Modifier`.
- **`VmTopBar(title, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {})`**
  - `TopAppBar` with `containerColor = background`, title in `titleLarge`.
  - Back button uses `Icons.AutoMirrored.Filled.ArrowBack`, contentDescription "Back", tag `BACK`.
- **`VmCard(onClick: (() -> Unit)? = null, content: ColumnScope)`**: `Surface` with `large` corners, `surfaceContainer` color, `BorderStroke(1.dp, outline)`, inner padding 16 dp.
- **`Pill(text, color)`**: `labelMedium` text in `color` on `color.copy(alpha = .14f)`, `small` corners, padding 8 × 3 dp.
- **`StatusDot(color, size = 8.dp)`**
- **`SectionHeader(title, trailing: String? = null)`**: `labelLarge` `onSurfaceVariant`, padding 24 dp top and 8 dp bottom. Trailing text at the end.
- **`EmptyState(icon, title, message, primary: Pair<String, () -> Unit>?, secondary: Pair<…>? = null)`**:
  - Centered column. The icon is 32 dp inside a 72 dp `surfaceContainerHigh` circle, tinted `primary`.
  - `titleMedium` title, then a centered `bodyMedium` `onSurfaceVariant` message.
  - A `Button` and an `OutlinedButton`.
- **`LoadingState()`** and **`ErrorState(message, onRetry)`**
- **`VmTextField(value, onValueChange, label, error: String? = null, supporting: String? = null, keyboardType = Text, capitalization = Sentences, singleLine = true, minLines = 1, maxLength: Int? = null, prefix: String? = null, suffix: String? = null, readOnly = false, enabled = true, imeAction = Next, tag: String? = null)`**
  - `OutlinedTextField` with `medium` corners. Focused border `primary`, unfocused border `outline`, transparent container.
  - Input longer than `maxLength` is ignored.
  - `error` text replaces `supporting` and sets `isError`.
- **`DateField(value: LocalDate?, onChange: (LocalDate) -> Unit, label, error: String? = null, allowFuture = true, enabled = true, tag: String)`**
  - A read-only VmTextField showing `UiFormat.date(value)` or "", with a trailing `CalendarMonth` icon.
  - A transparent clickable `Box(Modifier.matchParentSize())` on top (it carries `tag`) opens a `DatePickerDialog`.
  - Confirm button: "OK", tag `DATE_OK`. Dismiss: "Cancel".
  - Convert in UTC: `toUtcMillis() = toEpochDay() * 86_400_000L`, and `LocalDate.ofEpochDay(Math.floorDiv(ms, 86_400_000L))`.
  - When `!allowFuture`, use `SelectableDates` that blocks dates after today.
- **`ConfirmDialog(title, message, confirmLabel, destructive = false, onConfirm, onDismiss)`**: an `AlertDialog`. The confirm text is `error`-colored when `destructive`. Tags `CONFIRM_OK` and `CONFIRM_CANCEL`.
- **`SegmentedPicker<T>(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit, tagFor: (T) -> String)`**: `SingleChoiceSegmentedButtonRow`. Active segment: `primaryContainer` with `onPrimaryContainer`.
- **`PendingSyncIcon()`**: `Icons.Outlined.CloudUpload`, 16 dp, tinted `VmTheme.colors.pending`, contentDescription "Waiting to sync", tag `PENDING_SYNC`.

**`ui/format/Labels.kt`:** extension functions `label()` and `icon()`, all `Icons.Outlined.*`.

| Enum | Values: label (icon) |
|---|---|
| VehicleCategory | CAR: Car (DirectionsCar), BIKE: Bike (TwoWheeler) |
| FuelType | Petrol, Diesel, CNG, Electric |
| VehicleStatus | Active, In workshop, Parked, Archived. Also `@Composable color()`: Active=primary, workshop/parked/archived from VmTheme.colors |
| Role | Owner, Contributor, Viewer |
| DocType | INSURANCE: Insurance (Shield), PUCC: PUCC (Air), TAX: Road tax (AccountBalance), FITNESS: Fitness (FC) (FactCheck) |
| LogCategory | SERVICE: Service (Build), ALIGNMENT: Alignment (TireRepair), WASH: Wash (LocalCarWash), GENERAL: General (ReceiptLong) |
| ComplianceStatus? | VALID: Valid, EXPIRING_SOON: Expiring soon, EXPIRED: Expired, null: Not added. `@Composable statusColor()` from VmTheme.colors |

**`ui/format/UiFormat.kt`:**
- `date(d)` → "05 Mar 2027" (`"dd MMM yyyy"`, `Locale.ENGLISH`)
- `monthYear(YearMonth)` → "March 2027"
- `relativeExpiry(daysLeft)`: >1 "Expires in N days", 1 "Expires tomorrow", 0 "Expires today", -1 "Expired yesterday", < -1 "Expired N days ago"

**`ui/TestTags.kt`:** `object TestTags` with these constants (the value is the lowercase name):
`SIGNIN_GOOGLE, SIGNIN_TEST_A, SIGNIN_TEST_B, SIGNIN_ERROR, BACK, CONFIRM_OK, CONFIRM_CANCEL, DATE_OK, PENDING_SYNC, GARAGE_SETTINGS, SETTINGS_ACCOUNT, SETTINGS_SIGN_OUT`.
Later tasks add their own tags to this file.

## 6. Settings (`ui/settings/`)
**`SettingsViewModel`** (AuthRepository, SignOutAction): state is the user. `fun signOut()`.

**Screen:** `VmTopBar("Settings", onBack)`, then a scrolling column:
- "Account" section header, then a VmCard (tag `SETTINGS_ACCOUNT`) with:
  - a 40 dp `primaryContainer` circle showing initials,
  - the name (`titleMedium`) and email (`bodyMedium` `onSurfaceVariant`).
- "About" section header, then a VmCard: "Version ${BuildConfig.VERSION_NAME}", plus "Connected to Firebase emulators" when `BuildConfig.USE_EMULATOR`.
- An `OutlinedButton` "Sign out": full width, error-colored text, tag `SETTINGS_SIGN_OUT`. It opens `ConfirmDialog("Sign out?", "Your data stays safe in the cloud.", "Sign out")`.

Task 13 adds a Reminders section here.

## 7. Tests (`app/src/test/kotlin/com/vehiclemanager/app/`)
- `testutil/MainDispatcherRule.kt` (the standard `TestWatcher` that sets `Dispatchers.Main` to an `UnconfinedTestDispatcher`).
- `SignInViewModelTest`, using `FakeAuthRepository` and a `FakeTestSignIn`:
  - a token signs in
  - a repository failure sets an error
  - cancellation sets no error
  - `NoCredentialException` gives its message
  - `showTestUsers` follows `enabled`
- `UiFormatTest`: `date` and every `relativeExpiry` branch.
- `SettingsViewModelTest`: `signOut()` calls the action.

## Verify
```bash
./gradlew test assembleDebug
scripts/emulators.sh
./gradlew installDebug -PuseEmulator=true && adb shell pm clear com.vehiclemanager.app
adb shell am start -n com.vehiclemanager.app/.MainActivity && sleep 3
scripts/screenshot.sh task07 signin_emulator
scripts/tap.sh signin_test_a && sleep 3 && scripts/screenshot.sh task07 garage_placeholder
scripts/tap.sh garage_settings && sleep 1 && scripts/screenshot.sh task07 settings
scripts/tap.sh settings_sign_out && sleep 1 && scripts/tap.sh confirm_ok && sleep 2 && scripts/screenshot.sh task07 signed_out
# Real Google sign-in (the user taps their account on the phone):
./gradlew installDebug && adb shell pm clear com.vehiclemanager.app && adb shell am start -n com.vehiclemanager.app/.MainActivity && sleep 3
scripts/tap.sh signin_google
```
Then tell the user: *"Please tap your Google account on the phone, then tell me when done."* When they confirm, run `scripts/screenshot.sh task07 real_google_signed_in`.

## Acceptance criteria
- [ ] Emulator build: Test user A signs in → Garage placeholder → Settings shows "Test User A" → Sign out returns to sign-in.
- [ ] Real build: Google sign-in works on the phone (screenshot `real_google_signed_in`).
- [ ] The sign-in screen matches the layout above and looks clean on the phone (screenshots committed).
- [ ] All routes exist. Placeholders render.
- [ ] The unit tests pass.
- [ ] `grep -rn "import com.google.firebase" app/src/main` finds nothing. The app reaches Firebase only through `:core:data`.
- [ ] The result file ends with a line: **"Checkpoint A: ready for planner review."**
