# Task 01 — Project skeleton that builds and launches

**Goal:** a 3-module Gradle project (`:app`, `:core:domain`, `:core:data`) with Hilt, Compose, Firebase and the dark theme. It installs on the phone and shows a dark screen with the title "Vehicle Manager".
**Read first:** nothing else.
**Before you start:** `app/google-services.json` must exist. If it doesn't, STOP with `Status: BLOCKED` and tell the user to do USER_GUIDE.md part 3.

## 1. Gradle files

`gradle/libs.versions.toml`. Use exactly these versions. If one fails to resolve, use the nearest newer patch and record a Deviation.
```toml
[versions]
agp = "8.7.3"
kotlin = "2.1.0"
ksp = "2.1.0-1.0.29"
composeBom = "2024.12.01"
coreKtx = "1.15.0"
activityCompose = "1.9.3"
lifecycle = "2.8.7"
navigation = "2.8.5"
hilt = "2.55"
androidxHilt = "1.2.0"
coroutines = "1.9.0"
serialization = "1.7.3"
firebaseBom = "33.7.0"
googleServices = "4.4.2"
credentials = "1.3.0"
googleid = "1.1.1"
datastore = "1.1.1"
work = "2.10.0"
junit = "4.13.2"
turbine = "1.2.0"
androidxJunit = "1.2.1"
androidxTestRunner = "1.6.2"
javaxInject = "1"

[libraries]
androidx-core-ktx = { module = "androidx.core:core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime-compose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { module = "androidx.navigation:navigation-compose", version.ref = "navigation" }
compose-bom = { module = "androidx.compose:compose-bom", version.ref = "composeBom" }
compose-ui = { module = "androidx.compose.ui:ui" }
compose-ui-tooling = { module = "androidx.compose.ui:ui-tooling" }
compose-ui-tooling-preview = { module = "androidx.compose.ui:ui-tooling-preview" }
compose-material3 = { module = "androidx.compose.material3:material3" }
compose-icons-extended = { module = "androidx.compose.material:material-icons-extended" }
compose-ui-test-junit4 = { module = "androidx.compose.ui:ui-test-junit4" }
compose-ui-test-manifest = { module = "androidx.compose.ui:ui-test-manifest" }
hilt-android = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler = { module = "com.google.dagger:hilt-android-compiler", version.ref = "hilt" }
androidx-hilt-navigation-compose = { module = "androidx.hilt:hilt-navigation-compose", version.ref = "androidxHilt" }
androidx-hilt-work = { module = "androidx.hilt:hilt-work", version.ref = "androidxHilt" }
androidx-hilt-compiler = { module = "androidx.hilt:hilt-compiler", version.ref = "androidxHilt" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-play-services = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-play-services", version.ref = "coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }
firebase-bom = { module = "com.google.firebase:firebase-bom", version.ref = "firebaseBom" }
firebase-auth = { module = "com.google.firebase:firebase-auth" }
firebase-firestore = { module = "com.google.firebase:firebase-firestore" }
androidx-credentials = { module = "androidx.credentials:credentials", version.ref = "credentials" }
androidx-credentials-play-services = { module = "androidx.credentials:credentials-play-services-auth", version.ref = "credentials" }
googleid = { module = "com.google.android.libraries.identity.googleid:googleid", version.ref = "googleid" }
androidx-datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
androidx-work-runtime = { module = "androidx.work:work-runtime-ktx", version.ref = "work" }
javax-inject = { module = "javax.inject:javax.inject", version.ref = "javaxInject" }
junit = { module = "junit:junit", version.ref = "junit" }
turbine = { module = "app.cash.turbine:turbine", version.ref = "turbine" }
androidx-junit = { module = "androidx.test.ext:junit", version.ref = "androidxJunit" }
androidx-test-runner = { module = "androidx.test:runner", version.ref = "androidxTestRunner" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
google-services = { id = "com.google.gms.google-services", version.ref = "googleServices" }
```

**`settings.gradle.kts`:**
- `pluginManagement` repos: `google()`, `mavenCentral()`, `gradlePluginPortal()`.
- `dependencyResolutionManagement` with `RepositoriesMode.FAIL_ON_PROJECT_REPOS`, repos `google()`, `mavenCentral()`.
- `rootProject.name = "VehicleManager"`
- `include(":app", ":core:domain", ":core:data")`

**Root `build.gradle.kts`:** every plugin above with `apply false`.

**`gradle.properties`:** `org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8`, `android.useAndroidX=true`, `kotlin.code.style=official`, `android.nonTransitiveRClass=true`.

**Wrapper:** `gradle wrapper --gradle-version 8.11.1`. Commit `gradlew`, `gradlew.bat` and `gradle/wrapper/*`.

**`core/domain/build.gradle.kts`:**
- Plugins: `kotlin-jvm` and `java-test-fixtures`.
- Java source/target 17. `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`
- `implementation`: kotlinx-coroutines-core, javax-inject.
- `testImplementation`: junit, kotlinx-coroutines-test, turbine, `kotlin("test")`.
- `testFixturesImplementation`: kotlinx-coroutines-core.

**`core/data/build.gradle.kts`:**
- Plugins: android-library, kotlin-android, ksp, hilt.
- `namespace = "com.vehiclemanager.data"`, compileSdk 35, minSdk 26, Java 17, jvmTarget 17.
- `buildFeatures { buildConfig = true }`
- `defaultConfig`: `buildConfigField("boolean", "USE_EMULATOR", (project.findProperty("useEmulator") ?: "false").toString())`, `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`.
- Dependencies:
  - `implementation`: `project(":core:domain")`, `platform(firebase-bom)`, firebase-auth, firebase-firestore, kotlinx-coroutines-play-services, androidx-datastore-preferences, hilt-android
  - `ksp(hilt-compiler)`
  - `testImplementation`: junit, kotlinx-coroutines-test
  - `androidTestImplementation`: androidx-junit, androidx-test-runner, kotlinx-coroutines-test

**`app/build.gradle.kts`:**
- Plugins: android-application, kotlin-android, kotlin-compose, kotlin-serialization, ksp, hilt, google-services.
- `namespace` and `applicationId` = `com.vehiclemanager.app`. compileSdk 35, minSdk 26, targetSdk 35, versionCode 1, versionName "0.1.0". Java 17, jvmTarget 17.
- `buildFeatures { compose = true; buildConfig = true }`
- The same `USE_EMULATOR` buildConfigField as data. `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`.
- Dependencies:
  - `implementation`: `project(":core:domain")`, `project(":core:data")`, `platform(compose-bom)`, compose-ui, compose-ui-tooling-preview, compose-material3, compose-icons-extended, androidx-core-ktx, androidx-activity-compose, androidx-lifecycle-runtime-compose, androidx-lifecycle-viewmodel-compose, androidx-navigation-compose, androidx-hilt-navigation-compose, kotlinx-serialization-json, hilt-android, androidx-credentials, androidx-credentials-play-services, googleid, androidx-work-runtime, androidx-hilt-work
  - `ksp`: hilt-compiler, androidx-hilt-compiler
  - `debugImplementation`: compose-ui-tooling, compose-ui-test-manifest
  - `testImplementation`: junit, kotlinx-coroutines-test, turbine, `testFixtures(project(":core:domain"))`
  - `androidTestImplementation`: `platform(compose-bom)`, compose-ui-test-junit4, androidx-junit, androidx-test-runner

**`.gitignore`:** `.gradle/`, `build/`, `**/build/`, `local.properties`, `.idea/`, `*.iml`, `.DS_Store`, `captures/`, `.kotlin/`, `app/google-services.json`, `*.jks`, `*.keystore`, `keystore.properties`, `firebase-tests/node_modules/`, `*-debug.log`. Then run `git rm --cached` on anything already tracked that matches.

**`local.properties`:** `sdk.dir=<value of $ANDROID_HOME>` (gitignored).

## 2. Code

**`core/domain/src/main/kotlin/com/vehiclemanager/domain/util/Clock.kt`:**
```kotlin
interface Clock { fun today(): java.time.LocalDate; fun now(): java.time.Instant }
class DefaultClock @javax.inject.Inject constructor() : Clock {
    override fun today(): java.time.LocalDate = java.time.LocalDate.now()
    override fun now(): java.time.Instant = java.time.Instant.now()
}
```

**`core/data/src/main/kotlin/com/vehiclemanager/data/di/DataModule.kt`:** `@Module @InstallIn(SingletonComponent::class) abstract class DataModule` (empty for now).

**App** (`app/src/main/kotlin/com/vehiclemanager/app/`):
- `VehicleManagerApp.kt`: `@HiltAndroidApp class VehicleManagerApp : Application()`
- `di/AppModule.kt`: Hilt module that binds `Clock` to `DefaultClock` (`@Binds @Singleton`).
- `MainActivity.kt`: `@AndroidEntryPoint`. Call `enableEdgeToEdge()`, then `setContent { VehicleManagerTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(contentAlignment = Center) { Text("Vehicle Manager", style = titleLarge, color = primary) } } } }`
- `ui/theme/Color.kt`, `Theme.kt`, `Type.kt`, `Shape.kt` (spec below).
- `AndroidManifest.xml`:
  - `INTERNET` and `ACCESS_NETWORK_STATE` permissions.
  - `<application android:name=".VehicleManagerApp" android:label="Vehicle Manager" android:theme="@style/Theme.VehicleManager" android:supportsRtl="true">`
  - `MainActivity` with `exported=true` and a MAIN/LAUNCHER intent filter.
- `res/values/themes.xml`: `Theme.VehicleManager`, parent `android:Theme.Material.NoActionBar`. Set `android:windowBackground` = `#0E1013`, `android:statusBarColor` and `android:navigationBarColor` = `@android:color/transparent`. This avoids a white flash at start.
- `res/values/colors.xml`: `vm_background` = `#0E1013`.

## 3. Theme spec (dark only, no dynamic color)
`Color.kt`: put these hex values in `darkColorScheme(...)`.

| Role | Hex |
|---|---|
| background | 0E1013 |
| onBackground, onSurface | E6E8EB |
| surface | 16191E |
| surfaceVariant | 1E2228 |
| onSurfaceVariant | 9AA3AE |
| surfaceContainerLowest | 0B0D10 |
| surfaceContainerLow | 14171B |
| surfaceContainer | 1A1E24 |
| surfaceContainerHigh | 1E2228 |
| surfaceContainerHighest | 252A31 |
| surfaceTint | 16191E (stops the teal tint on raised surfaces) |
| outline | 2A2F37 |
| outlineVariant | 22262D |
| primary | 2DD4BF |
| onPrimary | 04201C |
| primaryContainer | 123B37 |
| onPrimaryContainer | A7F3EA |
| secondary | 94A3B8 |
| onSecondary | 0E1013 |
| secondaryContainer | 232A33 |
| onSecondaryContainer | CBD5E1 |
| error | F87171 |
| onError | 2A0A0A |
| errorContainer | 3B1518 |
| onErrorContainer | FECACA |
| scrim | 000000 |

**Extra status colors:** `@Immutable data class VmColors(valid, expiringSoon, expired, notAdded, workshop, parked, archived, pending)`:
- valid `34D399`, expiringSoon `FBBF24`, expired `F87171`, notAdded `6B7280`
- workshop `FBBF24`, parked `94A3B8`, archived `6B7280`, pending `9AA3AE`

Provide them with `staticCompositionLocalOf { VmColors(...) }` named `LocalVmColors`. Access them as `VmTheme.colors.valid` (`object VmTheme { val colors: VmColors @Composable get() = LocalVmColors.current }`).

**Type.kt:** start from `Typography()` defaults and change:
- `displaySmall` 32sp SemiBold
- `titleLarge` 22sp SemiBold
- `titleMedium` 16sp SemiBold
- `labelLarge` 14sp Medium
- `labelMedium` 12sp Medium

Also add `val NumberStyle = TextStyle(fontFeatureSettings = "tnum")`. Merge it into any text that shows money, km or a count.

**Shape.kt:** `Shapes(extraSmall = 6.dp, small = 8.dp, medium = 12.dp, large = 16.dp, extraLarge = 24.dp)`, all `RoundedCornerShape`.

**Theme.kt:** `@Composable fun VehicleManagerTheme(content)` = `CompositionLocalProvider(LocalVmColors provides ...) { MaterialTheme(colorScheme = VmDarkColors, typography = VmTypography, shapes = VmShapes, content = content) }`. Ignore the system light/dark setting.

## 4. Helper scripts (`scripts/`, run `chmod +x` on each)
`scripts/screenshot.sh`:
```bash
#!/usr/bin/env bash
set -euo pipefail
dir="docs/screenshots/$1"; mkdir -p "$dir"
adb exec-out screencap -p > "$dir/$2.png" && echo "$dir/$2.png"
```
`scripts/tap.sh` (finds a node by resource-id, text or content-desc and taps its center):
```bash
#!/usr/bin/env bash
set -euo pipefail
target="$1"
adb shell uiautomator dump /sdcard/vm_ui.xml >/dev/null
adb pull /sdcard/vm_ui.xml /tmp/vm_ui.xml >/dev/null
coords=$(python3 - "$target" <<'EOF'
import sys, re, xml.etree.ElementTree as ET
t = sys.argv[1]
for n in ET.parse('/tmp/vm_ui.xml').getroot().iter('node'):
    if t in (n.get('resource-id'), n.get('text'), n.get('content-desc')):
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
        print((x1 + x2) // 2, (y1 + y2) // 2); break
EOF
)
[ -z "$coords" ] && { echo "NOT FOUND: $target"; exit 1; }
adb shell input tap $coords && echo "tapped $target at $coords"
```
`scripts/type.sh`:
```bash
#!/usr/bin/env bash
set -euo pipefail
adb shell input text "$(printf '%s' "$1" | sed 's/ /%s/g')"
```
`scripts/dump.sh` (prints the visible texts and ids, to find what to tap):
```bash
#!/usr/bin/env bash
adb shell uiautomator dump /sdcard/vm_ui.xml >/dev/null && adb pull /sdcard/vm_ui.xml /tmp/vm_ui.xml >/dev/null
python3 -c "import xml.etree.ElementTree as E;[print(repr(n.get('resource-id')),repr(n.get('text')),n.get('bounds')) for n in E.parse('/tmp/vm_ui.xml').getroot().iter('node') if n.get('resource-id') or n.get('text')]"
```

## Verify
```bash
./gradlew assembleDebug
./gradlew test
./gradlew installDebug && adb shell am start -n com.vehiclemanager.app/.MainActivity
sleep 3 && scripts/screenshot.sh task01 launch
adb logcat -d -s AndroidRuntime:E | tail -20      # must show no FATAL EXCEPTION
git status --short | grep google-services || echo "google-services.json not tracked: OK"
```

## Acceptance criteria
- [ ] `assembleDebug` and `test` pass.
- [ ] The app launches on the phone: dark background, teal "Vehicle Manager" text, no crash, no white flash.
- [ ] Screenshot `docs/screenshots/task01/launch.png` is committed.
- [ ] `app/google-services.json` and `local.properties` are NOT committed.
- [ ] No version numbers in any `build.gradle.kts`.
