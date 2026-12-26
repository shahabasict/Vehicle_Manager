# Task index

The plan is split into small, self-contained task files because the coding agent (OpenCode Go) has a small context window.

- **Coding agent:** read `AGENTS.md` (loaded automatically) and the one task file you were given. Nothing else.
- **You (the user):** read `USER_GUIDE.md`. It explains every step that needs you, click by click.

## Order
| # | Task | Who | Notes |
|---|------|-----|-------|
| 00 | Mac tools, phone connection, debug SHA-1 | agent (+ you for passwords) | no app code |
| — | **Firebase console setup** | **you** | USER_GUIDE.md, part 3 |
| 01 | Project skeleton that builds and launches | agent | needs `app/google-services.json` |
| 02 | Domain models and pure logic, with tests | agent | |
| 03 | Repository interfaces, use cases, fakes, tests | agent | |
| 04 | Firebase config, security rules, rules tests, deploy | agent (+ you: `firebase login`) | |
| 05 | Data layer 1: Firebase setup, auth, vehicles | agent | |
| 06 | Data layer 2: documents, logs, settings, device tests | agent | |
| 07 | Sign-in, app shell, navigation, shared UI, settings | agent (+ you: tap Google account once) | |
| **A** | **Checkpoint A: bring the code to Claude** | **you** | review of the foundations |
| 08 | Garage screen and add/edit vehicle | agent | |
| 09 | Vehicle detail and documents (compliance) | agent | |
| 10 | Service and care logs, odometer | agent | |
| 11 | Invite code, join, members and roles | agent | |
| **B** | **Checkpoint B: bring the code to Claude** | **you** | review of the features |
| 12 | Spend summary (vehicle and garage) | agent | |
| 13 | Expiry reminders and settings | agent | |
| 14 | Polish: offline banner, icon, states, consistency | agent | |
| 15 | End-to-end tests on the phone | agent | |
| 16 | Release build and real-Firebase test on the phone | agent + **you** | add release SHA-1 |
| **C** | **Checkpoint C: final review** | **you** | |

## Files
- `taskNN.md`: the task. Written by the planner (Claude). Do not edit.
- `taskNN_result.md`: the outcome. Written by the coding agent (template in `AGENTS.md`).
- `fixX.md`: written by the planner after a checkpoint, if something needs fixing. Do these before the next task.
