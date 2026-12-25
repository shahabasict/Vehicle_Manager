# Vehicle Manager

A shared, text-only family vehicle management and service ledger for Android. Built with **Kotlin**, **Jetpack Compose**, and **Firebase (Spark plan)** to help households track maintenance, care logs, and compliance validity across multiple vehicles—at strictly **$0 cost**.

---

## Project Overview

Unlike solo mileage trackers or paid commercial fleet apps, **Vehicle Manager** is built around **collaborative family ownership** for up to ~10 household vehicles (cars, EVs, and motorcycles). An owner creates a vehicle profile and invites family members using a 6-character invite code so everyone linked to the vehicle can view its status and log expenses whenever they pay for upkeep.

## Features

- **Shared Family Garage:** Create vehicle profiles and share access via a simple 6-character invite code with role-based permissions:
  - **Owner:** Edit vehicle details, manage members, and delete records.
  - **Contributor:** View everything and add new compliance or maintenance entries.
  - **Viewer:** Read-only access to validity dates and service history.
- **Compliance & Validity Tracking:** Track expiry dates and reference numbers for **Insurance**, **Fitness / FC**, **PUCC**, and **Tax**. Records are automatically surfaced as `Valid`, `Expiring Soon` (within 30 days), or `Expired`.
- **Vehicle Statuses:** Categorize each vehicle as `Active`, `In Workshop`, `Parked`, or `Archived`.
- **Structured Care & Service Logs:** Log **Service**, **Alignment**, **Wash**, and **General** entries with:
  - Date & odometer reading (auto-updates the vehicle's current odometer if higher)
  - Amount spent (₹) and shop/vendor name
  - **Logged by** (auto-filled from the signed-in user) and **Paid by** (selectable)
- **Spend Summary:** View total yearly spending per vehicle broken down by category and by who paid.
- **Offline-First Sync:** Built-in Firestore offline persistence queues entries added in low-signal areas and syncs automatically once connectivity returns.

## Explicit Constraints

To keep the app lightweight, maintainable, and **100% free (no credit card required)**, the project adheres to these boundaries:

- **Text-only logging:** No photo, invoice, or PDF receipt uploads (avoids paid cloud storage tiers).
- **No live GPS trip logging:** Focused purely on compliance, maintenance, and care records.
- **No paid authentication:** Uses Google Sign-In only (no SMS/Phone OTP).
- **No custom backend server:** Runs entirely on client-side Android + Firebase Spark plan.
- **Scale target:** Designed for ~10 shared household vehicles, staying comfortably below 1% of Firebase Spark daily quotas.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose (Material 3)
- **Architecture:** MVVM + Repository pattern with Kotlin Coroutines & Flow
- **Authentication:** Firebase Authentication + Google Sign-In (Android Credential Manager)
- **Database & Sync:** Cloud Firestore (with offline persistence)
- **Hosting / Cost Tier:** Firebase Spark Plan ($0)

## Data Model (Firestore)

```text
vehicles/{vehicleId}
├── name, regNumber, category (CAR | EV | BIKE)
├── odometerKm, status (ACTIVE | IN_WORKSHOP | PARKED | ARCHIVED)
├── inviteCode (6-char string)
├── memberIds: [uid1, uid2, ...]
├── roles: { uid1: "OWNER", uid2: "CONTRIBUTOR" }
│
├── compliance/{docId}
│   └── docType (INSURANCE | FITNESS | PUCC | TAX), referenceNo, validFrom, validUntil
│
└── logs/{logId}
    └── category (SERVICE | ALIGNMENT | WASH | OTHER), title, odometerKm, cost, vendor, performedAt, loggedByUid, paidByName
