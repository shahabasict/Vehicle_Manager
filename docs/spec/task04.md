# Task 04 — Firebase config, security rules, rules tests, deploy

**Goal:** the server enforces the roles. You add the emulator setup, the complete `firestore.rules` (given below, copy it exactly), Node tests that prove the rules work, and a deploy to the real project.
**Read first:** nothing else. Do not change the rules logic. If a test shows a rule is wrong, record it under Problems and keep the test (failing is OK if you explain it).

## 1. Config files (repo root)
**`firebase.json`:**
```json
{
  "firestore": { "rules": "firestore.rules", "indexes": "firestore.indexes.json" },
  "emulators": {
    "auth": { "host": "127.0.0.1", "port": 9099 },
    "firestore": { "host": "127.0.0.1", "port": 8080 },
    "ui": { "enabled": true, "host": "127.0.0.1", "port": 4000 },
    "singleProjectMode": false
  }
}
```
**`firestore.indexes.json`:** `{ "indexes": [], "fieldOverrides": [] }`. No composite indexes are needed: queries are simple and sorting happens on the client.

**`.firebaserc`:** `{ "projects": { "default": "<PROJECT_ID>" } }`. Read `<PROJECT_ID>` from `app/google-services.json` → `project_info.project_id`.

## 2. `firestore.rules` (copy exactly)
```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    function signedIn() { return request.auth != null; }
    function uid() { return request.auth.uid; }
    function vehiclePath(id) { return /databases/$(database)/documents/vehicles/$(id); }
    function invitePath(code) { return /databases/$(database)/documents/invites/$(code); }
    function vehicleData(id) { return get(vehiclePath(id)).data; }
    function roleIn(d) { return d.roles.get(uid(), null); }
    function isMemberOf(d) { return signedIn() && uid() in d.memberIds; }
    function isOwnerOf(d) { return signedIn() && roleIn(d) == 'OWNER'; }
    function canWriteEntries(d) { return signedIn() && roleIn(d) in ['OWNER', 'CONTRIBUTOR']; }
    function strLen(v, min, max) { return v is string && v.size() >= min && v.size() <= max; }
    function isDate(v) { return v is string && v.matches('^[0-9]{4}-[0-9]{2}-[0-9]{2}$'); }
    function onlyChanged(keys) { return request.resource.data.diff(resource.data).affectedKeys().hasOnly(keys); }

    function validMembers(d) {
      return d.memberIds is list && d.memberIds.size() >= 1 && d.memberIds.size() <= 20
        && d.memberIds.toSet().size() == d.memberIds.size()
        && d.roles is map && d.roles.keys().toSet() == d.memberIds.toSet()
        && d.roles.values().hasOnly(['OWNER', 'CONTRIBUTOR', 'VIEWER'])
        && d.roles.values().hasAny(['OWNER'])
        && d.memberNames is map && d.memberNames.keys().toSet() == d.memberIds.toSet();
    }
    function validVehicle(d) {
      return strLen(d.name, 1, 40)
        && d.regNumber is string && d.regNumber.matches('^[A-Z0-9]{4,12}$')
        && d.category in ['CAR', 'BIKE']
        && d.fuelType in ['PETROL', 'DIESEL', 'CNG', 'ELECTRIC']
        && d.odometerKm is int && d.odometerKm >= 0 && d.odometerKm <= 2000000
        && d.status in ['ACTIVE', 'IN_WORKSHOP', 'PARKED', 'ARCHIVED']
        && d.inviteCode is string && d.inviteCode.matches('^[A-HJ-NP-Z2-9]{6}$')
        && d.createdByUid is string
        && validMembers(d);
    }
    function validCompliance(d) {
      return d.docType in ['INSURANCE', 'FITNESS', 'PUCC', 'TAX']
        && strLen(d.referenceNo, 0, 40) && strLen(d.provider, 0, 60)
        && (d.get('validFrom', null) == null || isDate(d.validFrom))
        && isDate(d.validUntil) && strLen(d.notes, 0, 300)
        && d.createdByUid is string && strLen(d.createdByName, 0, 60);
    }
    function validLog(d) {
      return d.category in ['SERVICE', 'ALIGNMENT', 'WASH', 'GENERAL']
        && strLen(d.title, 1, 60) && isDate(d.performedAt)
        && (d.get('odometerKm', null) == null
            || (d.odometerKm is int && d.odometerKm >= 0 && d.odometerKm <= 2000000))
        && d.costPaise is int && d.costPaise >= 0 && d.costPaise <= 10000000000
        && strLen(d.vendor, 0, 60) && strLen(d.notes, 0, 500)
        && d.loggedByUid is string && strLen(d.loggedByName, 0, 60);
    }

    match /vehicles/{vehicleId} {
      allow read: if isMemberOf(resource.data);

      allow create: if signedIn()
        && validVehicle(request.resource.data)
        && request.resource.data.memberIds == [uid()]
        && request.resource.data.roles[uid()] == 'OWNER'
        && request.resource.data.createdByUid == uid()
        && getAfter(invitePath(request.resource.data.inviteCode)).data.vehicleId == vehicleId;

      // Owner: any valid change. A new invite code must point back to this vehicle.
      allow update: if isOwnerOf(resource.data)
        && validVehicle(request.resource.data)
        && request.resource.data.createdByUid == resource.data.createdByUid
        && (request.resource.data.inviteCode == resource.data.inviteCode
            || getAfter(invitePath(request.resource.data.inviteCode)).data.vehicleId == vehicleId);

      // Contributor: may only raise the odometer.
      allow update: if signedIn() && roleIn(resource.data) == 'CONTRIBUTOR'
        && onlyChanged(['odometerKm', 'updatedAt'])
        && request.resource.data.odometerKm is int
        && request.resource.data.odometerKm > resource.data.odometerKm
        && request.resource.data.odometerKm <= 2000000;

      // Join with the current invite code: adds exactly yourself as CONTRIBUTOR.
      allow update: if signedIn() && !(uid() in resource.data.memberIds)
        && onlyChanged(['memberIds', 'roles', 'memberNames', 'joinCode', 'updatedAt'])
        && request.resource.data.joinCode == resource.data.inviteCode
        && request.resource.data.memberIds.size() == resource.data.memberIds.size() + 1
        && request.resource.data.memberIds.size() <= 20
        && request.resource.data.memberIds.toSet() == resource.data.memberIds.toSet().union([uid()].toSet())
        && request.resource.data.roles.diff(resource.data.roles).affectedKeys() == [uid()].toSet()
        && request.resource.data.roles[uid()] == 'CONTRIBUTOR'
        && request.resource.data.memberNames.diff(resource.data.memberNames).affectedKeys() == [uid()].toSet()
        && strLen(request.resource.data.memberNames[uid()], 1, 60);

      // Leave: a non-owner removes exactly themselves.
      allow update: if signedIn() && roleIn(resource.data) in ['CONTRIBUTOR', 'VIEWER']
        && onlyChanged(['memberIds', 'roles', 'memberNames', 'updatedAt'])
        && request.resource.data.memberIds.toSet() == resource.data.memberIds.toSet().difference([uid()].toSet())
        && request.resource.data.roles.diff(resource.data.roles).affectedKeys() == [uid()].toSet()
        && !(uid() in request.resource.data.roles)
        && request.resource.data.memberNames.diff(resource.data.memberNames).affectedKeys() == [uid()].toSet()
        && !(uid() in request.resource.data.memberNames);

      allow delete: if isOwnerOf(resource.data);

      match /compliance/{recordId} {
        allow read: if isMemberOf(vehicleData(vehicleId));
        allow create: if canWriteEntries(vehicleData(vehicleId))
          && validCompliance(request.resource.data)
          && request.resource.data.createdByUid == uid();
        allow update: if validCompliance(request.resource.data)
          && request.resource.data.createdByUid == resource.data.createdByUid
          && (isOwnerOf(vehicleData(vehicleId))
              || (roleIn(vehicleData(vehicleId)) == 'CONTRIBUTOR' && resource.data.createdByUid == uid()));
        allow delete: if isOwnerOf(vehicleData(vehicleId));
      }

      match /logs/{logId} {
        allow read: if isMemberOf(vehicleData(vehicleId));
        allow create: if canWriteEntries(vehicleData(vehicleId))
          && validLog(request.resource.data)
          && request.resource.data.loggedByUid == uid();
        allow update: if validLog(request.resource.data)
          && request.resource.data.loggedByUid == resource.data.loggedByUid
          && (isOwnerOf(vehicleData(vehicleId))
              || (roleIn(vehicleData(vehicleId)) == 'CONTRIBUTOR' && resource.data.loggedByUid == uid()));
        allow delete: if isOwnerOf(vehicleData(vehicleId));
      }
    }

    match /invites/{code} {
      allow get: if signedIn();
      allow list: if false;
      allow create: if signedIn()
        && code.matches('^[A-HJ-NP-Z2-9]{6}$')
        && request.resource.data.keys().hasOnly(['vehicleId', 'createdByUid', 'createdAt'])
        && request.resource.data.createdByUid == uid()
        && getAfter(vehiclePath(request.resource.data.vehicleId)).data.roles.get(uid(), null) == 'OWNER'
        && getAfter(vehiclePath(request.resource.data.vehicleId)).data.inviteCode == code;
      allow update: if false;
      allow delete: if signedIn()
        && get(vehiclePath(resource.data.vehicleId)).data.roles.get(uid(), null) == 'OWNER';
    }
  }
}
```

## 3. Emulator scripts
**`scripts/emulators.sh`:**
```bash
#!/usr/bin/env bash
# Starts the Auth and Firestore emulators in the background (if not running) and maps the phone's ports to this Mac.
set -euo pipefail
cd "$(dirname "$0")/.."
PROJECT_ID=$(python3 -c "import json;print(json.load(open('app/google-services.json'))['project_info']['project_id'])")
if ! nc -z 127.0.0.1 8080 2>/dev/null; then
  nohup firebase emulators:start --only auth,firestore --project "$PROJECT_ID" > /tmp/vm-emulators.log 2>&1 &
  for i in $(seq 1 90); do nc -z 127.0.0.1 8080 2>/dev/null && nc -z 127.0.0.1 9099 2>/dev/null && break; sleep 1; done
fi
nc -z 127.0.0.1 8080 && nc -z 127.0.0.1 9099 || { echo "Emulators did not start; see /tmp/vm-emulators.log"; exit 1; }
adb reverse tcp:8080 tcp:8080 && adb reverse tcp:9099 tcp:9099
echo "Emulators running for $PROJECT_ID. UI: http://127.0.0.1:4000"
```
**`scripts/emulators-stop.sh`:** `pkill -f "emulators:start" || true; pkill -f "cloud-firestore-emulator" || true`

## 4. Rules tests (`firebase-tests/`)
`package.json`: `"type": "module"`, script `"test": "vitest run"`, devDependencies `@firebase/rules-unit-testing` `^4.0.0`, `firebase` `^11.0.0`, `vitest` `^2.1.0`.
`vitest.config.js`: `export default { test: { testTimeout: 20000, hookTimeout: 20000, fileParallelism: false } }`

`rules.test.js`:
- `initializeTestEnvironment({ projectId: "demo-vehiclemanager", firestore: { host: "127.0.0.1", port: 8080, rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") } })`
- `clearFirestore()` in `beforeEach`.
- Seed data with `withSecurityRulesDisabled`.
- Users: `A` (owner), `B`, `C`. Vehicle `v1` with code `ABC234`. A valid vehicle doc is:
```js
const vehicle = (o = {}) => ({ name: "Test Swift", regNumber: "KL01AA0001", category: "CAR", fuelType: "PETROL",
  odometerKm: 1000, status: "ACTIVE", inviteCode: "ABC234", memberIds: ["A"], roles: { A: "OWNER" },
  memberNames: { A: "Test User A" }, createdByUid: "A", ...o });
```

Write one `it(...)` per line below. Use `assertSucceeds`/`assertFails`, batches through `writeBatch`, and `arrayUnion`, `arrayRemove`, `deleteField` and `serverTimestamp` from `firebase/firestore`.
1. Signed-out: cannot read or create a vehicle.
2. A creates vehicle `v1` plus `invites/ABC234 {vehicleId:"v1", createdByUid:"A", createdAt}` in one batch: succeeds.
3. A creates a vehicle without the invite doc: fails. A creates with `memberIds:["A","B"]`: fails.
4. B cannot `get` v1. B's query `where("memberIds","array-contains","B")` succeeds and returns 0 docs. A query with no filter fails.
5. B can `get` `invites/ABC234`. B cannot list `invites`.
6. B joins (`update`: memberIds arrayUnion B, `roles.B`="CONTRIBUTOR", `memberNames.B`="Test User B", `joinCode`="ABC234"): succeeds, and then B can read v1.
7. C joins with `joinCode:"ZZZ999"`: fails. C joins with `roles.C:"OWNER"`: fails.
8. Contributor B raises the odometer to 1500: succeeds. Lowers it to 500: fails. Changes `name` or `status`: fails.
9. Owner A changes status to PARKED: succeeds. A sets B to VIEWER: succeeds. A demotes themselves when they are the only owner: fails.
10. Viewer B cannot create a log or a compliance doc.
11. Contributor B creates a log with `loggedByUid:"B"`: succeeds. With `loggedByUid:"A"`: fails.
12. B edits their own log: succeeds. Edits A's log: fails. Deletes their own log: fails.
13. A edits and deletes B's log: succeeds.
14. A batch of B's log create + vehicle odometer raise: succeeds.
15. B leaves (arrayRemove B, `roles.B` deleteField, `memberNames.B` deleteField): succeeds. B removes C: fails.
16. The only owner A removing themselves: fails.
17. A regenerates (one batch: set `invites/NEW234`, delete `invites/ABC234`, update vehicle `inviteCode:"NEW234"`): succeeds. Contributor B tries the same: fails. After regenerating, joining with the old code fails.
18. A deletes v1 (batch: delete its logs, delete the invite, delete the vehicle): succeeds. B (contributor) deleting v1: fails.
19. Log validation: `costPaise:-1`, `performedAt:"2026/01/01"`, `title:""` and `costPaise:10.5` each fail.
20. Compliance validation: `docType:"PASSPORT"` fails. A missing `validUntil` fails. `validFrom:null` succeeds.

Run with (the emulator must not already be running; run `scripts/emulators-stop.sh` first):
```bash
(cd firebase-tests && npm install)
firebase emulators:exec --only firestore --project demo-vehiclemanager "npm --prefix firebase-tests test"
```

## 5. Deploy to the real project
```bash
firebase projects:list   # if not logged in: ask the user to do USER_GUIDE.md part 3.6, then continue
firebase deploy --only firestore:rules,firestore:indexes
```

## Verify
- The rules tests: all 20+ pass.
- `scripts/emulators.sh` starts the emulators and prints "Emulators running". Then run `scripts/emulators-stop.sh`.
- Deploy prints `Deploy complete!`.
- `./gradlew assembleDebug` still passes.

## Acceptance criteria
- [ ] `firebase.json`, `.firebaserc`, `firestore.rules`, `firestore.indexes.json` and both scripts are committed.
- [ ] `firestore.rules` matches this task exactly.
- [ ] All rules tests pass (paste the vitest summary line).
- [ ] Rules deployed to the real project.
- [ ] `firebase-tests/node_modules` is not committed.
