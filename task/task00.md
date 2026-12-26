# Task 00 — Mac tools, phone connection, debug SHA-1

**Goal:** this Mac can build Android apps, talk to the phone over adb and run Firebase emulators. Collect the debug SHA-1/SHA-256 the user needs for Firebase.
**No app code in this task.** Only `task/task00_result.md` is committed.
**Read first:** nothing else.

## Steps

### 1. Homebrew packages
Use `$(brew --prefix)`: it is `/opt/homebrew` on Apple Silicon and `/usr/local` on Intel.
```bash
brew update
brew install openjdk@21 gradle node python git
brew install --cask android-commandlinetools
npm install -g firebase-tools
```
If brew asks for a password, ask the user to type it.

### 2. Environment variables
Append this block to `~/.zshrc` only if it isn't there yet. Then run `source ~/.zshrc`.
```bash
# >>> vehicle-manager android env >>>
export JAVA_HOME="$(brew --prefix)/opt/openjdk@21"
export ANDROID_HOME="$(brew --prefix)/share/android-commandlinetools"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
# <<< vehicle-manager android env <<<
```

### 3. Android SDK packages
```bash
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

### 4. Check versions
Run these and record each output line:
`java -version` (must say 21), `gradle -v | head -3`, `adb version | head -1`, `sdkmanager --list_installed`, `node -v`, `npm -v`, `firebase --version`, `python3 --version`, `git --version`.

### 5. Phone
1. Run `adb devices`. You need exactly one line ending in `device`.
   - `unauthorized`: ask the user to unlock the phone and accept "Allow USB debugging", then re-run.
   - empty: ask the user to check the cable and USB debugging (USER_GUIDE.md part 1.1).
2. Record:
   ```bash
   adb shell getprop ro.product.manufacturer
   adb shell getprop ro.product.model
   adb shell getprop ro.build.version.release
   adb shell getprop ro.build.version.sdk
   ```
3. If SDK < 26: STOP with `Status: BLOCKED`. The app needs Android 8.0+.

### 6. Debug keystore and fingerprints
```bash
mkdir -p ~/.android
[ -f ~/.android/debug.keystore ] || keytool -genkeypair -v -keystore ~/.android/debug.keystore \
  -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep -E "SHA1|SHA256"
```
Put both full fingerprint lines in the result file. They are not secret.

### 7. Git
`git remote -v`, `git status`, `git push --dry-run`. If push fails with an auth error, ask the user to run `gh auth login`.

## Verify
- `java -version` reports 21
- `adb devices` lists one device in state `device`
- `sdkmanager --list_installed` includes platform-tools, platforms;android-35, build-tools;35.0.0
- `firebase --version` prints a version
- `git push --dry-run` succeeds

## Acceptance criteria
- [ ] All tools installed. Versions are in the result file.
- [ ] Phone connected and authorized. Model and Android version are in the result file.
- [ ] Phone SDK is 26 or higher.
- [ ] SHA-1 and SHA-256 debug fingerprints are in the result file.
- [ ] Result file committed and pushed.

## Extra for the result file
Add a section **For the user** with these exact lines:
```
Debug SHA-1:   <value>
Debug SHA-256: <value>
Next: follow task/USER_GUIDE.md part 3 (Firebase setup), put app/google-services.json in place, then run task 01.
```
