const { test, describe, before, after, beforeEach } = require("node:test");
const { readFileSync } = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const firebaseCompat = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/app");
require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/firestore");

const FieldValue = firebaseCompat.firestore.FieldValue;
const Timestamp = firebaseCompat.firestore.Timestamp;

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-badminto-77f93f7b-fc7e-4788-a272-d64071ba5848";

let testEnv;

function validRecord(overrides = {}) {
  return {
    entityId: "2026-12-30:Alex",
    date: "2026-12-30",
    recordType: "participation",
    name: "Alex",
    value: 1,
    amount: 0,
    sponsor: null,
    person: null,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    ...overrides,
  };
}

function validPlayer(overrides = {}) {
  return {
    name: "Alex",
    sortOrder: 0,
    nickname: "A",
    preferredRole: "Doubles",
    skillLevel: "Club",
    phone: "",
    notes: "",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    ...overrides,
  };
}

function validMatch(overrides = {}) {
  return {
    entityId: "match:2026-12-30:abcd1234",
    date: "2026-12-30",
    timeLabel: "06:30 AM",
    courtLabel: "Court 01",
    matchType: "Doubles",
    teamA: "Alex / Sam",
    teamB: "Jordan / Lee",
    set1Score: "21-18",
    set2Score: "19-21",
    set3Score: "21-16",
    winner: "Alex / Sam",
    upcoming: false,
    notes: "",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    ...overrides,
  };
}

describe("Courtroll Firestore security rules", () => {
  before(async () => {
    const rules = readFileSync("firestore.rules", "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        rules,
        host: "127.0.0.1",
        port: 8085,
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    if (testEnv) await testEnv.cleanup();
  });

  test("unauthenticated users cannot read or write any collection", async () => {
    const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
    await assertFails(unauthDb.doc("users/u1/records/r1").get());
    await assertFails(unauthDb.collection("users/u1/records").get());
    await assertFails(unauthDb.doc("users/u1/records/r1").set(validRecord()));
    await assertFails(unauthDb.doc("users/u1/players/p1").get());
    await assertFails(unauthDb.doc("users/u1/matches/m1").get());
  });

  test("default deny blocks root and unknown paths", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    await assertFails(aliceDb.doc("public/test").set({ foo: "bar" }));
    await assertFails(aliceDb.doc("users/alice/unknown/x1").set({ foo: "bar" }));
    await assertFails(aliceDb.doc("users/alice").set({ foo: "bar" }));
  });

  test("users cannot access another user's records, players, or matches", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DATABASE_ID);

    await assertSucceeds(aliceDb.doc("users/alice/records/r1").set(validRecord()));
    await assertSucceeds(aliceDb.doc("users/alice/players/p1").set(validPlayer()));
    await assertSucceeds(aliceDb.doc("users/alice/matches/m1").set(validMatch()));

    await assertFails(bobDb.doc("users/alice/records/r1").get());
    await assertFails(bobDb.collection("users/alice/records").get());
    await assertFails(bobDb.doc("users/alice/records/r1").delete());
    await assertFails(bobDb.doc("users/alice/players/p1").get());
    await assertFails(bobDb.doc("users/alice/players/p2").set(validPlayer()));
    await assertFails(bobDb.doc("users/alice/matches/m1").get());
  });

  test("owner can create, read, list, update (keeping createdAt), and delete records", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    const ref = aliceDb.doc("users/alice/records/rec_1a2b");

    // Optional fields omitted (matches Kotlin .filterValues { it != null })
    const sparseCreate = {
      entityId: "expense:2026-12-30:Alex",
      date: "2026-12-30",
      recordType: "expense",
      value: 1,
      amount: 600.5,
      sponsor: "Alex",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    };
    await assertSucceeds(ref.set(sparseCreate));
    await assertSucceeds(ref.get());
    await assertSucceeds(aliceDb.collection("users/alice/records").get());

    await assertSucceeds(ref.update({ amount: 750, updatedAt: FieldValue.serverTimestamp() }));
    await assertFails(
      ref.update({
        createdAt: Timestamp.fromMillis(Date.now() - 60000),
        updatedAt: FieldValue.serverTimestamp(),
      })
    );
    await assertFails(
      ref.update({ entityId: "different-id", updatedAt: FieldValue.serverTimestamp() })
    );
    await assertSucceeds(ref.delete());
  });

  test("records reject invalid types, negative amounts, bad dates, and extra fields", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    await assertFails(
      aliceDb.doc("users/alice/records/bad1").set(validRecord({ recordType: "invalid" }))
    );
    await assertFails(
      aliceDb.doc("users/alice/records/bad2").set(validRecord({ amount: -10 }))
    );
    await assertFails(
      aliceDb.doc("users/alice/records/bad3").set(validRecord({ date: "12/30/2026" }))
    );
    await assertFails(
      aliceDb.doc("users/alice/records/bad4").set(validRecord({ extraField: "nope" }))
    );
    await assertFails(
      aliceDb
        .doc("users/alice/records/bad5")
        .set(validRecord({ createdAt: Timestamp.fromMillis(Date.now() + 3600 * 1000) }))
    );
  });

  test("owner can CRUD players and matches with strict validation", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    const pRef = aliceDb.doc("users/alice/players/pl_abc123");
    await assertSucceeds(pRef.set(validPlayer()));
    await assertSucceeds(
      pRef.update({ nickname: "Lex", skillLevel: "Advanced", updatedAt: FieldValue.serverTimestamp() })
    );
    await assertFails(pRef.update({ name: "Renamed", updatedAt: FieldValue.serverTimestamp() }));
    await assertFails(
      aliceDb.doc("users/alice/players/pl_bad").set(validPlayer({ skillLevel: "Pro" }))
    );
    await assertSucceeds(pRef.delete());

    const mRef = aliceDb.doc("users/alice/matches/mt_abc123");
    await assertSucceeds(mRef.set(validMatch()));
    await assertSucceeds(mRef.update({ upcoming: true, updatedAt: FieldValue.serverTimestamp() }));
    await assertFails(
      aliceDb.doc("users/alice/matches/mt_bad").set(validMatch({ isUpcoming: true }))
    );
    await assertSucceeds(mRef.delete());
  });
});
