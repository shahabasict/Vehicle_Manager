# Task 00 — Mac tools, phone connection, debug SHA-1

**Goal:** this Mac can build the app, talk to the phone over adb and run the Firebase emulators. Collect the debug SHA-1 and SHA-256 the user needs for Firebase.
**No code changes.** Only `task/task00_result.md` is committed.

## 1. Homebrew packages
`$(brew --prefix)` is `/opt/homebrew` on Apple Silicon and `/usr/local` on Intel.
```bash
brew update
brew install openjdk@17 openjdk gradle node python git
brew install --cask android-commandlinetools
npm install -g firebase-tools
```
- `openjdk@17` runs Gradle.
- `openjdk` (the newest version, must be **25 or higher**) is what the Firebase CLI needs.
- Check with `$(brew --prefix)/opt/openjdk/bin/java -version`. If it's below 25, run `brew install openjdk@25` and use `opt/openjdk@25` below.
- If brew asks for a password, ask the user to type it.

## 2. Environment
Append this block to `~/.zshrc` if it isn't there yet, then run `source ~/.zshrc`:
```bash
# >>> vehicle-manager >>>
export JAVA_HOME="$(brew --prefix)/opt/openjdk@17"                     # Gradle uses this
export ANDROID_HOME="$(brew --prefix)/share/android-commandlinetools"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
# Java 25 first on PATH: the Firebase CLI runs `java` from PATH.
export PATH="$(brew --prefix)/opt/openjdk/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
# <<< vehicle-manager <<<
```

## 3. Android SDK
```bash
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

## 4. Check versions
Record each of these in the result file:
- `$JAVA_HOME/bin/java -version` (must be 17)
- `java -version` (must be 25 or higher)
- `gradle -v | head -3`
- `adb version | head -1`
- `sdkmanager --list_installed`
- `node -v`
- `firebase --version`
- `python3 --version`

## 5. Phone
1. `adb devices` must show exactly one line ending in `device`.
   - `unauthorized`: ask the user to unlock the phone and accept "Allow USB debugging", then run it again.
   - nothing listed: ask the user to check the cable and USB debugging (USER_GUIDE.md part 1.1).
2. Record:
   ```bash
   adb shell getprop ro.product.manufacturer
   adb shell getprop ro.product.model
   adb shell getprop ro.build.version.release
   adb shell getprop ro.build.version.sdk
   ```
3. If the SDK is below 26, STOP with BLOCKED. The app needs Android 8.0+.

## 6. Debug keystore and fingerprints
```bash
mkdir -p ~/.android
[ -f ~/.android/debug.keystore ] || keytool -genkeypair -v -keystore ~/.android/debug.keystore \
  -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep -E "SHA1|SHA256"
```

## 7. Git
Check `git status`, `git branch` (must be `main`) and `git push --dry-run`. If push fails with an auth error, ask the user to run `gh auth login`.

## Checklist
- [ ] Gradle JDK is 17; `java` on PATH is 25+.
- [ ] SDK packages installed, `firebase --version` works.
- [ ] Phone connected and authorized, SDK ≥ 26. Model and Android version recorded.
- [ ] Debug SHA-1 and SHA-256 recorded.
- [ ] Result file committed and pushed.

## Extra section for the result file
```
## For the user
Debug SHA-1:   <value>
Debug SHA-256: <value>
Next: follow task/USER_GUIDE.md part 3 (Firebase setup), then run task 01.
```
