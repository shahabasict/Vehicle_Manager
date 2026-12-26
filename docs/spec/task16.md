# Task 16 — Release build and real-Firebase test on the phone

**Goal:** a signed, shrunk release APK that works against the **real** Firebase project on the phone. Run a full manual check with the user's Google account and write the final report.
**Read first:** `app/build.gradle.kts`, `.gitignore`, `README.md` (skim).
**The user is needed** in steps 2 and 5. Ask clearly and wait.

## 1. Release keystore (secrets stay out of git)
```bash
mkdir -p ~/keystores
PASS=$(openssl rand -base64 24 | tr -d '/+=' | cut -c1-24)
keytool -genkeypair -v -keystore ~/keystores/vehiclemanager-release.jks -alias vehiclemanager \
  -keyalg RSA -keysize 2048 -validity 10000 -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=Vehicle Manager,O=Family,C=IN"
cat > keystore.properties <<EOF
storeFile=$HOME/keystores/vehiclemanager-release.jks
storePassword=$PASS
keyAlias=vehiclemanager
keyPassword=$PASS
EOF
git check-ignore keystore.properties && echo "ignored: OK"
keytool -list -v -keystore ~/keystores/vehiclemanager-release.jks -alias vehiclemanager -storepass "$PASS" | grep -E "SHA1|SHA256"
```
**Never** write the password in the result file or any committed file.

## 2. USER STEP: register the release fingerprint
Tell the user:
> "Please follow USER_GUIDE.md part 5 (task 16), step 1. Add this release SHA-1 and SHA-256 in Firebase: <values>. Then download google-services.json again, replace app/google-services.json, and tell me when done. Also back up ~/keystores/vehiclemanager-release.jks and the keystore.properties file (it holds the password) somewhere safe."

Wait for confirmation.

## 3. Release build config (`app/build.gradle.kts`)
```kotlin
val keystoreProps = java.util.Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
android {
    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
```
Set `versionCode = 1` and `versionName = "1.0.0"`.

**`app/proguard-rules.pro`:**
```
# Type-safe navigation routes (kotlinx.serialization)
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.vehiclemanager.app.navigation.** { *** Companion; }
-keepclasseswithmembers class com.vehiclemanager.app.navigation.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.vehiclemanager.app.navigation.**$$serializer { *; }
# Credential Manager / Google ID
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
```
Make sure `USE_EMULATOR` is false in the release build (never pass `-PuseEmulator` for release).

## 4. Build and install
```bash
./gradlew clean assembleRelease
ls -lh app/build/outputs/apk/release/app-release.apk
firebase deploy --only firestore:rules,firestore:indexes      # latest rules on the real project
adb uninstall com.vehiclemanager.app || true                  # a different signature can't install over debug
adb install app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -n com.vehiclemanager.app/.MainActivity
```

## 5. Real-Firebase check (USER taps the Google account)
After each step, take a screenshot `docs/screenshots/task16/<name>.png` and check `adb logcat -d -s AndroidRuntime:E` shows no crash.
1. `signin`: tap `signin_google`. Ask the user: *"Please tap your Google account on the phone."* Wait for them. → `garage_empty_real`.
2. Add vehicle "Smoke Test Car", `KL01ZZ9999`, Car, Petrol, 1000. → `vehicle_created`.
3. Documents → Add Insurance, ref `POL-TEST-001`, valid from today, "+1 year". → `doc_added`.
4. Logs → Service, "Periodic service", 1500 km, ₹999. → `log_added` (the odometer shows 1,500 km).
5. Members → the invite code is visible. → `members_real`.
6. **Offline:** `adb shell svc wifi disable && adb shell svc data disable`. The banner appears. Add a Wash log, ₹200. → `offline_pending`. Then `adb shell svc wifi enable && adb shell svc data enable` and wait up to 60 s for the pending icon to clear. → `back_online_synced`.
7. **Offline cold start:** disable the network again, then `adb shell am force-stop com.vehiclemanager.app` and relaunch. The vehicle, documents and logs still show from the cache. → `offline_cold_start`. Re-enable the network.
8. Spend tab → `spend_real`. Garage spending → `garage_spend_real`.
9. Ask the user: *"Optional: open the Firebase console → Firestore Database → Data. Do you see vehicles/<id> with logs and compliance?"* Record the answer.
10. Delete "Smoke Test Car" (owner menu → Delete vehicle → confirm). The Garage is empty. → `deleted`.
11. Settings → Sign out → sign-in screen. → `signed_out`.
12. Optional (ask the user): a family member installs the APK (send the file; they allow "Install unknown apps"), signs in, and joins a vehicle with a code. Record the result.

## 6. Final report: `task/task16_result.md`, with these extra sections
- **APK:** path, size, versionName, minSdk/targetSdk.
- **Feature checklist:** each README feature marked ✅ or ❌ with its screenshot name:
  - shared garage with roles and invite code
  - compliance tracking (4 types, statuses, EV without PUCC)
  - vehicle statuses
  - care and service logs (4 categories, odometer auto-update)
  - spend summary (vehicle and garage, by category and month)
  - offline-first sync
  - expiry reminders
  - dark clean UI
- **Tests:** copy the table from task 15 and re-run `./gradlew test` for fresh JVM numbers.
- **Known limitations** (honest list, for example: invite-code collision when created offline is extremely unlikely but not checked; reminders depend on the phone's background-work limits; no data export).
- **How to install on another phone:** short steps.
- Finish with: **"Checkpoint C: ready for final planner review."**

Then:
```bash
git add -A && git commit -m "task 16: release build and real-Firebase test" && git push
git tag v1.0.0 && git push origin v1.0.0
```

## Acceptance criteria
- [ ] The release APK is signed with the release key, minified, and installs on the phone.
- [ ] Google sign-in works in release (release SHA-1 registered).
- [ ] Every step in part 5 passes with no crash. Screenshots committed.
- [ ] No secrets in git (`git log -p | grep -i storePassword` finds nothing).
- [ ] The final report is complete. `v1.0.0` is tagged.
