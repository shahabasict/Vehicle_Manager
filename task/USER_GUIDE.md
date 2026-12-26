# User guide: everything that needs you

The coding agent does the coding and testing. A few steps need you, because they need your Google account, your phone or your Mac password. This guide explains each one in order.

---

## Part 1 — One-time preparation

### 1.1 Phone: turn on USB debugging
1. Open **Settings → About phone**.
   - Samsung: **Settings → About phone → Software information**.
   - Xiaomi/Redmi/POCO: **Settings → About phone**, then tap **MIUI/OS version**.
2. Tap **Build number** 7 times. Enter your PIN if asked. You'll see "You are now a developer".
3. Go back to **Settings → System → Developer options** (Samsung: Settings → Developer options).
4. Turn on **USB debugging**.
   - Xiaomi only: also turn on **Install via USB** and **USB debugging (Security settings)**. This needs a Mi account and a SIM.
5. Recommended in Developer options:
   - Turn on **Stay awake** so the screen stays on while charging.
   - Set **Window animation scale**, **Transition animation scale** and **Animator duration scale** to **Off**. Tests run faster and more reliably. You can turn them back on later.
6. Plug the phone into the Mac with a **data** cable (some cables only charge).
7. A dialog "**Allow USB debugging?**" appears on the phone. Tick **Always allow from this computer** and tap **Allow**. If you miss it, unplug and plug in again.
8. While testing, keep the phone **unlocked**. Make sure a Google account is added to the phone (Settings → Accounts).

### 1.2 Mac: get the repository
Open **Terminal** and run:
```bash
brew install gh
gh auth login          # choose GitHub.com → HTTPS → login with a web browser
gh repo clone shahabasict/Vehicle_Manager ~/Projects/Vehicle_Manager
cd ~/Projects/Vehicle_Manager
git config user.name "Your Name"
git config user.email "you@example.com"
```
Start OpenCode **inside this folder**, so it finds `AGENTS.md`.

### 1.3 Mac password
In task 00 the agent installs tools with Homebrew. Some installers ask for your **Mac login password** in the terminal. Type it when asked. Nothing shows as you type; that's normal.

---

## Part 2 — How to run each task with OpenCode

1. **Start a new OpenCode session for every task** (`/new`). Old sessions fill the small context.
2. Paste this prompt, changing the number:
   ```
   Do task 05. Read task/task05.md and follow AGENTS.md. Do not read other task files.
   ```
3. When it finishes, open `task/task05_result.md` and check the **Status** line:
   - **DONE**: start the next task in a new session.
   - **PARTIAL**: start a new session and paste:
     ```
     Continue task 05. Read task/task05.md and task/task05_result.md (Next steps), then finish it.
     ```
   - **BLOCKED**: read "Problems / questions". If it's something you can do (a password, a phone dialog, a console click), do it and say "continue". If not, bring it to Claude.
4. If the agent asks you to do something (tap a dialog on the phone, type a password), do it and tell it "done".
5. Every task ends with `git push`. Check with `git log origin/main --oneline -3`.

---

## Part 3 — Firebase setup (do this after task 00, before task 01)

You need the **SHA-1** and **SHA-256** lines from `task/task00_result.md`.

### 3.1 Create the project
1. Open https://console.firebase.google.com and sign in with your Google account.
2. Click **Create a project** (or **Add project**).
3. Name: `Vehicle Manager`. Firebase suggests a **Project ID** under the name, like `vehicle-manager-1a2b3`. **Write it down.**
4. **Google Analytics**: switch it **off** (not needed). Click **Create project** and wait, then **Continue**.
5. **Never click "Upgrade"** or add billing. The project must stay on the free **Spark** plan, which cannot charge you.

### 3.2 Register the Android app
1. On the project home page, click the **Android** icon ("Add app").
2. **Android package name**: `com.vehiclemanager.app`. It must match exactly.
3. **App nickname**: `Vehicle Manager`.
4. **Debug signing certificate SHA-1**: paste the SHA-1 from `task00_result.md` (looks like `AB:CD:12:...`).
5. Click **Register app**. On the next screens, **skip downloading the file for now**: click **Next**, **Next**, **Continue to console**.
6. Click the **gear icon → Project settings → General**. Scroll to **Your apps**, then the Android app. Click **Add fingerprint**, paste the **SHA-256** from `task00_result.md`, and click **Save**.

### 3.3 Turn on Google sign-in
1. Left menu: **Build → Authentication → Get started**.
2. Tab **Sign-in method** → **Google** → turn on **Enable**.
3. **Support email for project**: pick your email. Click **Save**.

### 3.4 Create the database
1. Left menu: **Build → Firestore Database → Create database**.
2. **Location**: `asia-south1 (Mumbai)`. This cannot be changed later.
3. Choose **Start in production mode** and click **Create**. (Everything is locked until task 04 uploads the real security rules.)

### 3.5 Download google-services.json
Do this **after** 3.3, so the file includes the Google sign-in settings.
1. Click the **gear icon → Project settings → General → Your apps → Android app**.
2. Click **google-services.json** to download it.
3. Open it in TextEdit and search for `"client_type": 3`. If it's not there, wait a minute and download again.
4. Put it on the Mac at `~/Projects/Vehicle_Manager/app/google-services.json`. Create the `app` folder if it doesn't exist.
5. **Do not commit this file.** Task 01 adds it to `.gitignore`.
6. Also send a copy to the Windows PC at `C:\Projects\Vehicle_Manager\app\google-services.json`, so Claude can build the app during reviews.

### 3.6 Log the Firebase CLI in (needed in task 04)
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

## Part 4 — Checkpoints (A after task 07, B after task 11, C after task 16)

1. Make sure the last task is pushed: `git log origin/main --oneline -3`.
2. Come back to Claude and say **"Checkpoint A ready"** (or B / C).
3. Claude pulls the code, reads the result files, builds, runs the tests and looks at the screenshots. Then Claude either:
   - says "continue with task 08", or
   - writes `task/fixA.md`. Run it like a normal task ("Do task fixA. Read task/fixA.md …"), then continue.

You can also come to Claude between checkpoints if a task is BLOCKED or something looks wrong.

---

## Part 5 — Steps for you in task 07 and task 16

**Task 07 (Google sign-in test):** the agent opens the app on your phone and taps "Continue with Google". When the Google account sheet appears, **tap your account**. The agent takes it from there.

**Task 16 (release build):**
1. The agent makes a **release key** and shows you a new **release SHA-1**. In Firebase: **gear → Project settings → Your apps → Android app → Add fingerprint**, paste it, then **Save**. Download `google-services.json` again and replace the old one (on the Mac and on the PC).
2. The agent creates `~/keystores/vehiclemanager-release.jks` and a `keystore.properties` file holding its passwords. **Back up both** (password manager, or an encrypted drive). If you lose them, you can never publish an update over the installed app.
3. During the real-Firebase test, tap your Google account when asked.
4. Optional: install the APK on a family member's phone and let them join with the invite code.

---

## Part 6 — Troubleshooting
| Problem | Fix |
|---|---|
| `adb devices` shows `unauthorized` | Unplug, plug in, and accept the dialog on the phone |
| `adb devices` shows nothing | Try another cable or port. Check USB debugging is on |
| Google sign-in fails with error **10** / DEVELOPER_ERROR | SHA-1 is missing or wrong in Firebase (3.2), or `google-services.json` is old (3.5) |
| "No credentials available" | Add a Google account on the phone (Settings → Accounts) |
| The app can't reach the emulators | Run `scripts/emulators.sh` again. Replugging the phone resets `adb reverse` |
| Phone screen turned off during a test | Turn on **Stay awake** (1.1, step 5) |
