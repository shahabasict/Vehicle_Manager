# Tasks for the coding agent on the Mac

The app is complete. It was built and tested on a Windows PC, on a virtual Android phone, against the Firebase emulators. These tasks finish the job on the Mac with the user's real phone and real Firebase project.

- **Coding agent:** read `AGENTS.md` (loaded automatically) and the one task file you were given. For code questions, use `docs/ARCHITECTURE.md`.
- **You (the user):** read `USER_GUIDE.md`. It explains every step that needs you.

| # | Task | Who |
|---|------|-----|
| 00 | Mac tools, phone connection, debug SHA-1 | agent (+ you: Mac password) |
| — | **Firebase console setup** | **you** (USER_GUIDE.md part 3) |
| 01 | Gradle wrapper and scripts, real config, rules deploy, all tests on the phone, screenshots | agent (+ you: `firebase login`) |
| 02 | Real Google sign-in and a full check against real Firebase | agent + **you** (tap your account) |
| 03 | Signed release build, final report, `v1.0.0` tag | agent + **you** (release SHA-1, backups) |

Each task ends with a result file, `task/taskNN_result.md` (template in `AGENTS.md`).
