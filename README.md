# Vehicle Manager

A shared, text-only family vehicle management and service ledger for Android. Built with **Kotlin**, **Jetpack Compose** and **Firebase (Spark plan)** to help households track maintenance, care logs and compliance validity across multiple vehicles, at strictly **$0 cost**.

<p>
<img src="docs/screenshots/garage.png" width="160"> <img src="docs/screenshots/documents.png" width="160">
<img src="docs/screenshots/logs.png" width="160"> <img src="docs/screenshots/spend.png" width="160">
<img src="docs/screenshots/members.png" width="160">
</p>

## Project overview
Unlike solo mileage trackers or paid fleet apps, **Vehicle Manager** is built around **collaborative family ownership** of up to about 10 vehicles (cars and bikes, petrol to electric). An owner creates a vehicle and shares a 6-character invite code. Everyone who joins can see its status and log upkeep as it happens.

## Features
- **Shared family garage.** Invite family members with a 6-character code. Roles:
  - **Owner:** edit the vehicle, manage members and roles, see or regenerate the invite code, delete records. A vehicle can have several owners, but never zero.
  - **Contributor** (everyone who joins with a code): view everything, add documents and logs, edit their own entries.
  - **Viewer:** read only.
- **Compliance and validity tracking.** Insurance, Fitness (FC), PUCC and Road tax:
  - Each record has a reference number, provider and validity dates. Renewals keep their history.
  - Every record shows as **Valid**, **Expiring soon** (within 30 days) or **Expired**, with a "Needs attention" list on the home screen.
  - PUCC is hidden for electric vehicles.
- **Vehicle statuses:** Active, In workshop, Parked, Archived.
- **Care and service logs.** Categories: Service, Alignment, Wash and General. Each log has:
  - date, odometer reading (it raises the vehicle's odometer when higher), amount (₹) and shop
  - **logged by**, filled in automatically
- **Spend summary.** Yearly totals per vehicle by category and by month, and across the whole garage by vehicle. There's no "who paid" breakdown by design.
- **Expiry reminders.** On-device notifications 30, 7 and 1 day before a document expires, and on the day. No server needed.
- **Offline-first.** Everything is readable offline, and changes queue and sync automatically. Rows show a cloud icon until they've synced.
- **Clean dark UI** (Material 3).

## Explicit constraints
- **Text-only:** no photo, invoice or PDF uploads (no paid storage).
- **No GPS trip logging.**
- **Google Sign-In only** (no SMS/phone OTP).
- **No custom backend:** Android + Firebase Spark only. Security is enforced by Firestore rules.
- **Scale:** about 10 shared household vehicles, far below Spark quotas.

## Tech stack
| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose (Material 3), Navigation Compose (type-safe routes) |
| Architecture | MVVM + one-way data flow, pure-Kotlin domain layer, repositories, use cases, Coroutines & Flow |
| DI | Hilt |
| Auth | Firebase Authentication + Google Sign-In (Credential Manager) |
| Data | Cloud Firestore with persistent offline cache; DataStore for settings |
| Background | WorkManager (daily reminder check) |
| Tests | JUnit + Turbine, Firestore rules tests (Vitest + emulator), Compose UI end-to-end tests |

Read **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** for the module layout, data flow, security model and testing pyramid.

## Data model (Firestore)
```text
vehicles/{vehicleId}
├── name, regNumber, category (CAR | BIKE), fuelType (PETROL | DIESEL | CNG | ELECTRIC)
├── odometerKm, status (ACTIVE | IN_WORKSHOP | PARKED | ARCHIVED)
├── inviteCode (6 chars), memberIds: [uid], roles: { uid: OWNER | CONTRIBUTOR | VIEWER }, memberNames: { uid: name }
├── compliance/{recordId}
│   └── docType (INSURANCE | FITNESS | PUCC | TAX), referenceNo, provider, validFrom, validUntil, notes, createdBy…
└── logs/{logId}
    └── category (SERVICE | ALIGNMENT | WASH | GENERAL), title, performedAt, odometerKm, costPaise, vendor, notes, loggedBy…
invites/{code}
└── vehicleId, createdByUid
```
Dates are stored as `yyyy-MM-dd` strings and money as whole paise.

## Build and test
1. Put your Firebase `google-services.json` in `app/` (see `task/USER_GUIDE.md`).
2. Use JDK 17 for Gradle and Java 25+ for the Firebase CLI.
3. Run:
```bash
./gradlew assembleDebug                      # app against your real Firebase project
./gradlew test                               # 99 JVM unit tests
firebase emulators:exec --only firestore --project demo-vehiclemanager "npm --prefix firebase-tests test"  # 20 rules tests
scripts/emulators.sh                         # Firebase emulators + adb reverse for a connected device
./gradlew :core:data:connectedDebugAndroidTest :app:connectedDebugAndroidTest -PuseEmulator=true   # 7 + 7 device tests
./gradlew installDebug -PuseEmulator=true    # emulator build: test-user sign-in and "Load sample data" in Settings
```
`task/` holds the step-by-step setup and release tasks.
