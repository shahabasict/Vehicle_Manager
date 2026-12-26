// Security-rules tests. Run with:
//   firebase emulators:exec --only firestore --project demo-vehiclemanager "npm --prefix firebase-tests test"
import { readFileSync } from "node:fs";
import { afterAll, beforeAll, beforeEach, describe, expect, it } from "vitest";
import { assertFails, assertSucceeds, initializeTestEnvironment } from "@firebase/rules-unit-testing";
import {
  arrayRemove, arrayUnion, collection, deleteDoc, deleteField, doc, getDoc, getDocs,
  query, serverTimestamp, setDoc, updateDoc, where, writeBatch,
} from "firebase/firestore";

let env;

const vehicle = (o = {}) => ({
  name: "Test Swift", regNumber: "KL01AA0001", category: "CAR", fuelType: "PETROL",
  odometerKm: 1000, status: "ACTIVE", inviteCode: "ABC234", memberIds: ["A"], roles: { A: "OWNER" },
  memberNames: { A: "Test User A" }, createdByUid: "A", ...o,
});
const log = (o = {}) => ({
  category: "SERVICE", title: "Periodic service", performedAt: "2026-06-15", odometerKm: null,
  costPaise: 450000, vendor: "", notes: "", loggedByUid: "A", loggedByName: "Test User A", ...o,
});
const record = (o = {}) => ({
  docType: "INSURANCE", referenceNo: "POL-TEST-001", provider: "", validFrom: null,
  validUntil: "2027-06-14", notes: "", createdByUid: "A", createdByName: "Test User A", ...o,
});
const withMembers = (members) => vehicle({
  memberIds: Object.keys(members),
  roles: members,
  memberNames: Object.fromEntries(Object.keys(members).map((u) => [u, `Test User ${u}`])),
});

const db = (uid) => env.authenticatedContext(uid).firestore();
const seed = (fn) => env.withSecurityRulesDisabled((ctx) => fn(ctx.firestore()));
const seedVehicle = (members = { A: "OWNER" }) => seed(async (f) => {
  await setDoc(doc(f, "vehicles/v1"), withMembers(members));
  await setDoc(doc(f, "invites/ABC234"), { vehicleId: "v1", createdByUid: "A" });
});

beforeAll(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-vehiclemanager",
    firestore: { host: "127.0.0.1", port: 8080, rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") },
  });
});
afterAll(() => env.cleanup());
beforeEach(() => env.clearFirestore());

describe("vehicles", () => {
  it("1. signed-out users cannot read or create", async () => {
    await seedVehicle();
    const anon = env.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(anon, "vehicles/v1")));
    await assertFails(setDoc(doc(anon, "vehicles/v2"), vehicle()));
  });

  it("2. owner creates vehicle and invite in one batch", async () => {
    const f = db("A");
    const b = writeBatch(f);
    b.set(doc(f, "vehicles/v1"), vehicle());
    b.set(doc(f, "invites/ABC234"), { vehicleId: "v1", createdByUid: "A", createdAt: serverTimestamp() });
    await assertSucceeds(b.commit());
  });

  it("3. create fails without invite or with extra members", async () => {
    await assertFails(setDoc(doc(db("A"), "vehicles/v1"), vehicle()));
    const f = db("A");
    const b = writeBatch(f);
    b.set(doc(f, "vehicles/v1"), withMembers({ A: "OWNER", B: "VIEWER" }));
    b.set(doc(f, "invites/ABC234"), { vehicleId: "v1", createdByUid: "A" });
    await assertFails(b.commit());
  });

  it("4. non-members can't read; member query works; unfiltered query fails", async () => {
    await seedVehicle();
    await assertFails(getDoc(doc(db("B"), "vehicles/v1")));
    const snap = await assertSucceeds(getDocs(query(collection(db("B"), "vehicles"), where("memberIds", "array-contains", "B"))));
    expect(snap.size).toBe(0);
    await assertFails(getDocs(collection(db("B"), "vehicles")));
  });

  it("5. invites can be fetched by code but not listed", async () => {
    await seedVehicle();
    await assertSucceeds(getDoc(doc(db("B"), "invites/ABC234")));
    await assertFails(getDocs(collection(db("B"), "invites")));
  });

  it("6. joining with the code adds you as contributor", async () => {
    await seedVehicle();
    await assertSucceeds(updateDoc(doc(db("B"), "vehicles/v1"), {
      memberIds: arrayUnion("B"), "roles.B": "CONTRIBUTOR", "memberNames.B": "Test User B", joinCode: "ABC234",
    }));
    await assertSucceeds(getDoc(doc(db("B"), "vehicles/v1")));
  });

  it("7. wrong code or self-promotion fails", async () => {
    await seedVehicle();
    await assertFails(updateDoc(doc(db("C"), "vehicles/v1"), {
      memberIds: arrayUnion("C"), "roles.C": "CONTRIBUTOR", "memberNames.C": "Test User C", joinCode: "ZZZ999",
    }));
    await assertFails(updateDoc(doc(db("C"), "vehicles/v1"), {
      memberIds: arrayUnion("C"), "roles.C": "OWNER", "memberNames.C": "Test User C", joinCode: "ABC234",
    }));
  });

  it("8. contributor may only raise the odometer", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    const ref = doc(db("B"), "vehicles/v1");
    await assertSucceeds(updateDoc(ref, { odometerKm: 1500 }));
    await assertFails(updateDoc(ref, { odometerKm: 500 }));
    await assertFails(updateDoc(ref, { name: "Hacked" }));
    await assertFails(updateDoc(ref, { status: "PARKED" }));
  });

  it("9. owner edits vehicle and roles but can't remove the last owner", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    const ref = doc(db("A"), "vehicles/v1");
    await assertSucceeds(updateDoc(ref, { status: "PARKED" }));
    await assertSucceeds(updateDoc(ref, { "roles.B": "VIEWER" }));
    await assertFails(updateDoc(ref, { "roles.A": "VIEWER" }));
  });

  it("15. members can leave but not remove others", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR", C: "VIEWER" });
    await assertFails(updateDoc(doc(db("B"), "vehicles/v1"), { memberIds: arrayRemove("C"), "roles.C": deleteField(), "memberNames.C": deleteField() }));
    await assertSucceeds(updateDoc(doc(db("B"), "vehicles/v1"), { memberIds: arrayRemove("B"), "roles.B": deleteField(), "memberNames.B": deleteField() }));
  });

  it("16. the only owner can't leave", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    await assertFails(updateDoc(doc(db("A"), "vehicles/v1"), { memberIds: arrayRemove("A"), "roles.A": deleteField(), "memberNames.A": deleteField() }));
  });

  it("17. owner regenerates the code; old code stops working", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    const regen = (f, uid) => {
      const b = writeBatch(f);
      b.set(doc(f, "invites/NEW234"), { vehicleId: "v1", createdByUid: uid, createdAt: serverTimestamp() });
      b.delete(doc(f, "invites/ABC234"));
      b.update(doc(f, "vehicles/v1"), { inviteCode: "NEW234" });
      return b.commit();
    };
    await assertFails(regen(db("B"), "B"));
    await assertSucceeds(regen(db("A"), "A"));
    await assertFails(updateDoc(doc(db("C"), "vehicles/v1"), {
      memberIds: arrayUnion("C"), "roles.C": "CONTRIBUTOR", "memberNames.C": "Test User C", joinCode: "ABC234",
    }));
  });

  it("18. only owners delete a vehicle", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    await seed((f) => setDoc(doc(f, "vehicles/v1/logs/l1"), log()));
    await assertFails(deleteDoc(doc(db("B"), "vehicles/v1")));
    const f = db("A");
    const b = writeBatch(f);
    b.delete(doc(f, "vehicles/v1/logs/l1"));
    b.delete(doc(f, "invites/ABC234"));
    b.delete(doc(f, "vehicles/v1"));
    await assertSucceeds(b.commit());
  });
});

describe("logs and documents", () => {
  it("10. viewers can't add anything", async () => {
    await seedVehicle({ A: "OWNER", B: "VIEWER" });
    await assertFails(setDoc(doc(db("B"), "vehicles/v1/logs/l1"), log({ loggedByUid: "B" })));
    await assertFails(setDoc(doc(db("B"), "vehicles/v1/compliance/c1"), record({ createdByUid: "B" })));
  });

  it("11. contributors add logs only as themselves", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    await assertSucceeds(setDoc(doc(db("B"), "vehicles/v1/logs/l1"), log({ loggedByUid: "B" })));
    await assertFails(setDoc(doc(db("B"), "vehicles/v1/logs/l2"), log({ loggedByUid: "A" })));
  });

  it("12. contributors edit only their own logs and delete none", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    await seed(async (f) => {
      await setDoc(doc(f, "vehicles/v1/logs/mine"), log({ loggedByUid: "B" }));
      await setDoc(doc(f, "vehicles/v1/logs/theirs"), log());
    });
    await assertSucceeds(updateDoc(doc(db("B"), "vehicles/v1/logs/mine"), { title: "Oil change" }));
    await assertFails(updateDoc(doc(db("B"), "vehicles/v1/logs/theirs"), { title: "Oil change" }));
    await assertFails(deleteDoc(doc(db("B"), "vehicles/v1/logs/mine")));
  });

  it("13. owners edit and delete anyone's logs", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    await seed((f) => setDoc(doc(f, "vehicles/v1/logs/l1"), log({ loggedByUid: "B" })));
    await assertSucceeds(updateDoc(doc(db("A"), "vehicles/v1/logs/l1"), { costPaise: 100 }));
    await assertSucceeds(deleteDoc(doc(db("A"), "vehicles/v1/logs/l1")));
  });

  it("14. contributor log + odometer raise in one batch", async () => {
    await seedVehicle({ A: "OWNER", B: "CONTRIBUTOR" });
    const f = db("B");
    const b = writeBatch(f);
    b.set(doc(f, "vehicles/v1/logs/l1"), log({ loggedByUid: "B", odometerKm: 1500 }));
    b.update(doc(f, "vehicles/v1"), { odometerKm: 1500, updatedAt: serverTimestamp() });
    await assertSucceeds(b.commit());
  });

  it("19. log validation", async () => {
    await seedVehicle();
    const ref = (id) => doc(db("A"), `vehicles/v1/logs/${id}`);
    await assertFails(setDoc(ref("a"), log({ costPaise: -1 })));
    await assertFails(setDoc(ref("b"), log({ performedAt: "2026/01/01" })));
    await assertFails(setDoc(ref("c"), log({ title: "" })));
    await assertFails(setDoc(ref("d"), log({ costPaise: 10.5 })));
    await assertSucceeds(setDoc(ref("e"), log({ odometerKm: 1200 })));
  });

  it("20. compliance validation", async () => {
    await seedVehicle();
    const ref = (id) => doc(db("A"), `vehicles/v1/compliance/${id}`);
    await assertFails(setDoc(ref("a"), record({ docType: "PASSPORT" })));
    const { validUntil, ...missingUntil } = record();
    await assertFails(setDoc(ref("b"), missingUntil));
    await assertSucceeds(setDoc(ref("c"), record({ validFrom: null })));
    await assertSucceeds(setDoc(ref("d"), record({ validFrom: "2026-06-15" })));
  });
});
