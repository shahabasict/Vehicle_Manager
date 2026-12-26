# User guide: everything that needs you

The app is already written and tested. The coding agent on your Mac does the setup, testing on your phone, any small fixes, and the release build. A few steps need you, because they need your Google account, your phone or your Mac password. This guide explains each one in order.

**Order:** Part 1 → task 00 → Part 3 (Firebase) → task 01 → task 02 → task 03. Part 2 explains how to run a task.

---

## Part 1 — One-time preparation

### 1.1 Phone: turn on USB debugging
1. Open **Settings → About phone**.
   - Samsung: **Settings → About phone → Software information**.
   - Xiaomi/Redmi/POCO: **Settings → About phone**, then tap **MIUI/OS version**.
2. Tap **Build number** 7 times. Enter your PIN if asked. You'll see "You are now a developer".
3. Go back to **Settings → System → Developer options** (Samsung: Settings → Developer options).
4. Turn on **USB debugging**.
   - Xiaomi only: also turn on **Install via USB** and **USB debugging (Security settings)**.
5. Recommended: turn on **Stay awake**, so the screen stays on while charging.
6. Plug the phone into the Mac with a **data** cable (some cables only charge).
7. A dialog "**Allow USB debugging?**" appears on the phone. Tick **Always allow from this computer** and tap **Allow**. If you miss it, unplug and plug in again.
8. While the agent is testing, keep the phone **unlocked**, and make sure a Google account is on the phone (Settings → Accounts).

### 1.2 Mac: get the code
In **Terminal**:
```bash
brew install gh
gh auth login          # choose GitHub.com → HTTPS → login with a web browser
gh repo clone shahabasict/Vehicle_Manager ~/Projects/Vehicle_Manager
cd ~/Projects/Vehicle_Manager
git checkout main
git config user.name "Your Name"
git config user.email "you@example.com"
```
Start OpenCode **inside this folder**, so it reads `AGENTS.md`.

### 1.3 Mac password
In task 00 the agent installs tools with Homebrew. If the Terminal asks for your **Mac login password**, type it. Nothing shows as you type; that's normal.

---

## Part 2 — How to run each task

1. **Start a new OpenCode session for each task** (`/new`). The agent's memory is small.
2. Paste this prompt, changing the number:
   ```
   Do task 01. Read task/task01.md and follow AGENTS.md.
   ```
3. When it finishes, open `task/task01_result.md` and look at **Status**:
   - **DONE**: start the next task.
   - **PARTIAL**: start a new session and paste:
     ```
     Continue task 01. Read task/task01.md and task/task01_result.md (Next steps), then finish it.
     ```
   - **BLOCKED**: read "Problems / notes". It's usually something only you can do (a password, a phone dialog, a Firebase console step). Do it, then say "continue".
4. When the agent asks you to do something, do it and reply "done".

You can always bring a result file back to Claude if something looks wrong, but you shouldn't need to.

---

## Part 3 — Firebase setup (after task 00, before task 01)

You need the **SHA-1** and **SHA-256** lines from `task/task00_result.md`.

### 3.1 Create the project
1. Open https://console.firebase.google.com and sign in with your Google account.
2. Click **Create a project** (or **Add project**).
3. Name it `Vehicle Manager`. Firebase suggests a **Project ID** under the name, like `vehicle-manager-1a2b3`.
4. **Google Analytics**: switch it **off**. Click **Create project**, wait, then click **Continue**.
5. **Never click "Upgrade"** or add billing. The free **Spark** plan can't charge you.

### 3.2 Register the Android app
1. On the project home page, click the **Android** icon ("Add app").
2. **Android package name**: `com.vehiclemanager.app`. It must match exactly.
3. **App nickname**: `Vehicle Manager`.
4. **Debug signing certificate SHA-1**: paste the SHA-1 from `task00_result.md`.
5. Click **Register app**. Skip the file download for now: click **Next**, **Next**, **Continue to console**.
6. Click the **gear icon → Project settings → General**. Scroll to **Your apps**, then the Android app. Click **Add fingerprint**, paste the **SHA-256**, and click **Save**.

### 3.3 Turn on Google sign-in
1. Left menu: **Build → Authentication → Get started**.
2. **Sign-in method** tab → **Google** → turn on **Enable**.
3. **Support email**: pick your email. Click **Save**.

### 3.4 Create the database
1. Left menu: **Build → Firestore Database → Create database**.
2. **Location**: `asia-south1 (Mumbai)`. It can't be changed later.
3. **Start in production mode** → **Create**. Task 01 uploads the real security rules.

### 3.5 Download google-services.json
Do this **after** 3.3.
1. **Gear icon → Project settings → General → Your apps → Android app → google-services.json**.
2. Open it in TextEdit and check it contains `"client_type": 3`. If not, wait a minute and download again.
3. Save it on the Mac as `~/Projects/Vehicle_Manager/app/google-services.json`.
4. **Never commit this file.** It's already ignored by git.

### 3.6 Log the Firebase CLI in (needed in task 01)
In Mac Terminal:
```bash
firebase login
```
A browser opens. Choose your Google account and click **Allow**. Then check:
```bash
firebase projects:list
```
Your project should be in the list.

---

## Part 4 — Steps for you during tasks 02 and 03

**Task 02 (real Google sign-in):**
- When the agent asks, **tap your Google account** on the phone.
- Optionally, test with a second Google account (another phone, or another account on this phone) by joining with the invite code the agent shows you.

**Task 03 (release build):**
1. The agent shows a **release SHA-1** and **SHA-256**. In Firebase: **gear → Project settings → Your apps → Android app → Add fingerprint**. Add both, then **Save**.
2. Download `google-services.json` again (3.5) and replace the old one.
3. The agent creates `~/keystores/vehiclemanager-release.jks` and a `keystore.properties` file holding its password. **Back up both** (a password manager, or an encrypted drive). If you lose them, you can't update the installed app later; you'd have to uninstall and reinstall.
4. Tap your Google account when asked.

---

## Part 5 — Troubleshooting
| Problem | Fix |
|---|---|
| `adb devices` shows `unauthorized` | Unplug, plug in, and accept the dialog on the phone |
| `adb devices` shows nothing | Try another cable or port. Check USB debugging is on |
| Google sign-in fails with error **10** / DEVELOPER_ERROR | The SHA-1 is missing or wrong in Firebase (3.2, or Part 4 for release), or `google-services.json` is older than that change (3.5) |
| "No Google account found on this phone" | Add a Google account: phone Settings → Accounts |
| Tests can't reach the emulators | Ask the agent to run `scripts/emulators.sh` again. Replugging the phone resets the connection |
| The phone screen turns off during tests | Turn on **Stay awake** (1.1, step 5) |
