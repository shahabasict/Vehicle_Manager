# Task 03 — Signed release build and final report

**Goal:** a signed, shrunk release APK that works on the phone with real Firebase. Then the final report and the `v1.0.0` tag.
**The user is needed** in step 2 (Firebase console, backup) and step 4 (Google account tap).

## 1. Release keystore (secrets never go in git or in the result file)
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
`app/build.gradle.kts` already reads `keystore.properties`. Without that file, release builds fall back to the debug key, so never publish one built without it.

## 2. USER STEP
Tell the user:
> "Please follow USER_GUIDE.md part 4 (task 03): add this release SHA-1 and SHA-256 in Firebase: <values>. Then download google-services.json again and replace app/google-services.json. Also back up ~/keystores/vehiclemanager-release.jks and the keystore.properties file (it holds the password) somewhere safe. Tell me when done."

Wait for their confirmation.

## 3. Build and install
```bash
./gradlew clean test assembleRelease
ls -lh app/build/outputs/apk/release/app-release.apk
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk | grep -i "SHA-256"   # must match the release key, not the debug key
adb uninstall com.vehiclemanager.app || true
adb install app/build/outputs/apk/release/app-release.apk
adb logcat -c && adb shell am start -n com.vehiclemanager.app/.MainActivity
```
(`apksigner` is in `$ANDROID_HOME/build-tools/35.0.0/`.)

## 4. Release smoke test (real Firebase)
Take a screenshot after each step: `scripts/screenshot.sh task03 <name>`.
1. Sign in with Google. Ask the user to tap their account → `signed_in`.
2. Create "Release Test Car", `KL01ZZ9998`. Add Insurance with "+1 year". Add a Service log, 1200 km, ₹500 → `release_flow`.
3. Members tab shows the invite code. Spend tab shows ₹500 → `release_spend`.
4. Delete the vehicle, then sign out → `release_cleanup`.
5. `adb logcat -d -s AndroidRuntime:E | grep -c FATAL` must be 0.

If release behaves differently from debug (a crash about missing classes or serializers, or sign-in failing only in release), R8 removed something. Add a `-keep` rule to `app/proguard-rules.pro` for the class named in the stack trace, rebuild, and record it.

## 5. Final report: `task/task03_result.md`, with these extra sections
- **APK:** path, size, versionName (1.0.0), and the signing certificate SHA-256 (it's public, so it's fine to include).
- **Feature checklist** (✅/❌ plus the screenshot names from tasks 01–03):
  - shared garage with roles and invite code
  - documents (4 types, Valid/Expiring soon/Expired, no PUCC for electric)
  - vehicle statuses
  - logs (4 categories, odometer auto-update)
  - spend (vehicle and garage, by category and month)
  - offline-first sync
  - expiry reminders
  - dark UI
- **Tests:** unit / rules / repository device / end-to-end counts from task 01, plus `./gradlew test` from step 3.
- **Fixes made in tasks 01–03** (list).
- **How to install on another phone:**
  1. Send `app-release.apk`.
  2. On that phone, allow "Install unknown apps" for the app that opens it (Files, WhatsApp, and so on).
  3. Open the APK and install it.
  4. Sign in with Google.
  5. Add → Join with a code.

Then:
```bash
git add -A && git commit -m "task 03: release build and final report" && git push
git tag v1.0.0 && git push origin v1.0.0
```

## Checklist
- [ ] The release APK is signed with the release key (not debug) and is minified.
- [ ] The release SHA-1 is in Firebase, and Google sign-in works in the release build.
- [ ] The smoke test passes with no crashes. Screenshots committed.
- [ ] No secrets in git (`git log -p | grep -i storePassword` finds nothing).
- [ ] Final report complete. `v1.0.0` tagged and pushed.
