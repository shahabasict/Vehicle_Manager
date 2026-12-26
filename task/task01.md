# Task 01 — Wrapper and scripts, real Firebase config, all tests on the phone

**Goal:**
- Add the files the planner's PC couldn't push (its network filter blocks script and jar files).
- Connect the real Firebase project and deploy the security rules.
- Run every automated test on the user's phone.
- Take a screenshot of every screen on the real phone.

**Before you start:**
- `app/google-services.json` must exist (USER_GUIDE.md part 3). If it doesn't, STOP with BLOCKED.
- Run `grep -c '"client_type": 3' app/google-services.json`. It must be ≥ 1. If not, the user must download it again after enabling Google sign-in.

## 1. Gradle wrapper
Generate it in an empty folder, so a newer system Gradle never touches the project:
```bash
W=$(mktemp -d) && (cd "$W" && touch settings.gradle && gradle wrapper --gradle-version 8.11.1 -q)
cp "$W/gradlew" "$W/gradlew.bat" . && cp "$W/gradle/wrapper/gradle-wrapper.jar" gradle/wrapper/
chmod +x gradlew && git update-index --add --chmod=+x gradlew
cat gradle/wrapper/gradle-wrapper.properties | grep distributionUrl   # must say gradle-8.11.1-bin.zip
```

## 2. Helper scripts
Create these files exactly, then run `chmod +x scripts/*.sh`.

`scripts/emulators.sh`:
```bash
#!/usr/bin/env bash
# Starts the Firebase Auth and Firestore emulators (if not running) and maps the phone's ports to this Mac.
set -euo pipefail
cd "$(dirname "$0")/.."
PROJECT_ID=$(python3 -c "import json;print(json.load(open('app/google-services.json'))['project_info']['project_id'])")
if ! nc -z 127.0.0.1 8080 2>/dev/null; then
  nohup firebase emulators:start --only auth,firestore --project "$PROJECT_ID" > /tmp/vm-emulators.log 2>&1 &
  for i in $(seq 1 90); do nc -z 127.0.0.1 8080 2>/dev/null && nc -z 127.0.0.1 9099 2>/dev/null && break; sleep 1; done
fi
nc -z 127.0.0.1 8080 && nc -z 127.0.0.1 9099 || { echo "Emulators did not start; see /tmp/vm-emulators.log"; exit 1; }
adb reverse tcp:8080 tcp:8080 && adb reverse tcp:9099 tcp:9099
echo "Emulators running for $PROJECT_ID (UI: http://127.0.0.1:4000)"
```
`scripts/emulators-stop.sh`:
```bash
#!/usr/bin/env bash
pkill -f "emulators:start" || true; pkill -f "cloud-firestore-emulator" || true
```
`scripts/screenshot.sh`:
```bash
#!/usr/bin/env bash
set -euo pipefail
dir="docs/screenshots/$1"; mkdir -p "$dir"
adb exec-out screencap -p > "$dir/$2.png" && echo "$dir/$2.png"
```
`scripts/ui.py` (shared by the next three scripts):
```python
import re, subprocess, sys, time, xml.etree.ElementTree as ET
def nodes():
    for _ in range(5):
        subprocess.run(["adb", "shell", "rm", "-f", "/sdcard/vm_ui.xml"], capture_output=True)
        subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/vm_ui.xml"], capture_output=True)
        xml = subprocess.run(["adb", "exec-out", "cat", "/sdcard/vm_ui.xml"], capture_output=True).stdout.decode("utf8", "ignore")
        try:
            return list(ET.fromstring(xml[xml.find("<"):]).iter("node"))
        except ET.ParseError:
            time.sleep(1)
    return []
def find(t):
    return next((n for n in nodes() if t in (n.get("resource-id"), n.get("text"), n.get("content-desc"))), None)
cmd = sys.argv[1]
if cmd == "tap":
    for _ in range(20):
        n = find(sys.argv[2])
        if n is not None:
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            subprocess.run(["adb", "shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)]); print("tapped", sys.argv[2]); sys.exit(0)
        time.sleep(0.5)
    print("NOT FOUND:", sys.argv[2]); sys.exit(1)
if cmd == "dump":
    for n in nodes():
        if n.get("resource-id") or n.get("text"): print(repr(n.get("resource-id")), repr(n.get("text")), n.get("bounds"))
```
`scripts/tap.sh`: `#!/usr/bin/env bash` then `python3 "$(dirname "$0")/ui.py" tap "$1"`
`scripts/dump.sh`: `#!/usr/bin/env bash` then `python3 "$(dirname "$0")/ui.py" dump`
`scripts/type.sh`: `#!/usr/bin/env bash` then `adb shell input text "$(printf '%s' "$1" | sed 's/ /%s/g')"`

Make sure every script has Unix line endings: `file scripts/*` must not say "CRLF".

## 3. Local config
- `local.properties`: `sdk.dir=<value of $ANDROID_HOME>` (it's gitignored).
- `.firebaserc`: set `default` to the real project id from `app/google-services.json` (`project_info.project_id`). Commit this change.

## 4. Deploy the security rules to the real project
```bash
firebase projects:list   # if not logged in: ask the user to do USER_GUIDE.md part 3.6, then continue
firebase deploy --only firestore:rules,firestore:indexes
```

## 5. Run every test
```bash
./gradlew test                                                         # expect 99 tests, 0 failures
(cd firebase-tests && npm ci)
scripts/emulators-stop.sh
firebase emulators:exec --only firestore --project demo-vehiclemanager "npm --prefix firebase-tests test"   # expect 20 passed
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
scripts/emulators.sh
./gradlew :core:data:connectedDebugAndroidTest :app:connectedDebugAndroidTest -PuseEmulator=true   # expect 7 + 7 passed
adb shell settings put global window_animation_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global animator_duration_scale 1
```
- Count the tests from `*/build/test-results` and `*/build/outputs/androidTest-results/connected` (XML files).
- If a device test fails, re-run it once. If it fails twice, treat it as a real problem. Read `docs/ARCHITECTURE.md`, fix it, and record the fix.

## 6. Screenshots of every screen (emulator build, sample data)
```bash
./gradlew installDebug -PuseEmulator=true && adb shell pm clear com.vehiclemanager.app
adb shell pm grant com.vehiclemanager.app android.permission.POST_NOTIFICATIONS
adb shell am start -n com.vehiclemanager.app/.MainActivity
```
1. `scripts/tap.sh signin_test_a`
2. `scripts/tap.sh garage_settings`
3. `scripts/tap.sh settings_sample_data`. Wait about 10 s. Loading switches users, so the app returns to the Garage.

Then use `scripts/tap.sh` (tags or visible text), `scripts/dump.sh` and `scripts/screenshot.sh task01 <name>` to capture:
`signin`, `garage`, `garage_add_sheet`, `vehicle_form` (Add → Add a vehicle), `detail_documents` (tap Family Swift), `document_renew` (Renew on PUCC), `detail_logs`, `log_form`, `detail_spend`, `detail_members`, `join` (Add → Join with a code), `garage_spend`, `settings`.

Then:
- `scripts/tap.sh settings_run_reminders`
- `adb shell cmd statusbar expand-notifications`
- `scripts/screenshot.sh task01 notifications`. Expect "PUCC expires in 12 days" and "Insurance expired 6 days ago".
- `adb shell cmd statusbar collapse`

Look at each screenshot. Note anything cut off, overlapping or unreadable on this phone, and fix it if it's clearly a layout problem.

## 7. Commit
`git add -A`. Check that `git status` doesn't list `google-services.json` or `local.properties`. Commit `task 01: wrapper, scripts, tests on phone` and push.

## Known problems
| Symptom | Fix |
|---|---|
| `SDK location not found` | `local.properties` is missing or wrong (step 3) |
| `Unsupported class file major version` / Gradle won't start | `JAVA_HOME` must be JDK 17 (task 00) |
| Firebase CLI: "no longer supports Java version before 25" | `java` on PATH must be 25+ (task 00, step 2) |
| `default_web_client_id` not found | `google-services.json` was downloaded before Google sign-in was enabled; download it again |
| Device tests can't connect / time out | Run `scripts/emulators.sh` again. Replugging the phone clears `adb reverse` |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | `adb uninstall com.vehiclemanager.app`, then install again |
| A reset in device tests fails with HTTP 499 | Already retried in code. Re-run the test |
| `tap.sh` says NOT FOUND | Run `scripts/dump.sh` to see the real ids and texts. The screen may still be loading |

## Checklist
- [ ] `gradlew`, the wrapper jar and `scripts/*` are committed (executable, LF line endings).
- [ ] `.firebaserc` points to the real project. Rules deployed.
- [ ] Unit 99/99, rules 20/20, repository device 7/7, end-to-end 7/7 (paste the counts).
- [ ] All screenshots committed under `docs/screenshots/task01/`. Layout issues noted or fixed.
- [ ] Reminder notifications appeared.
