import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-sitenote-5df6901d-5995-4baf-8b9e-5080917547a2";
let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

const pastTs = () => new Date(Date.now() - 1000);

function validProject(uid) {
  return {
    userId: uid,
    projectCode: "AD-183",
    name: "Al Wasl Villa",
    location: "Dubai",
    archived: false,
    createdAt: pastTs(),
    updatedAt: pastTs(),
  };
}

function validReport(uid, projectId, status = "DRAFT") {
  return {
    userId: uid,
    projectId,
    docType: "SVR",
    status,
    referenceCode: "AD-183-SVR-001",
    revisionNumber: 0,
    outputLanguage: "EN",
    eventDateDubai: "2026-12-21 10:30",
    sampleFlag: false,
    itemsCount: 1,
    createdAt: pastTs(),
    updatedAt: pastTs(),
  };
}

test("unauthenticated user is denied reads and writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  await assertFails(unauth.collection("users").doc("eng1").collection("projects").doc("p1").get());
  await assertFails(unauth.collection("users").doc("eng1").collection("projects").doc("p1").set(validProject("eng1")));
});

test("owner can CRUD their own project and report, and issued reports are locked", async () => {
  const eng1 = testEnv.authenticatedContext("eng1").firestore(DATABASE_ID);
  const pRef = eng1.collection("users").doc("eng1").collection("projects").doc("p1");
  await assertSucceeds(pRef.set(validProject("eng1")));
  await assertSucceeds(pRef.get());
  await assertSucceeds(eng1.collection("users").doc("eng1").collection("projects").get());
  await assertSucceeds(pRef.update({ name: "Al Wasl Villa - Phase 2", updatedAt: pastTs() }));

  const rRef = eng1.collection("users").doc("eng1").collection("reports").doc("r1");
  await assertSucceeds(rRef.set(validReport("eng1", "p1")));
  const itemRef = rRef.collection("items").doc("i1");
  await assertSucceeds(itemRef.set({
    userId: "eng1",
    reportId: "r1",
    stableNumber: 1,
    orderIndex: 0,
    itemType: "OBSERVATION",
    titleEn: "Hollow plaster",
    aiApproved: false,
    createdAt: pastTs(),
    updatedAt: pastTs(),
  }));
  await assertSucceeds(rRef.update({ status: "ISSUED", issuedAtIso: "2026-12-21T10:30:00+04:00", updatedAt: pastTs() }));
  await assertFails(rRef.update({ referenceCode: "MUTATED", updatedAt: pastTs() }));
  await assertFails(rRef.delete());
  await assertFails(itemRef.update({ titleEn: "Tampered", updatedAt: pastTs() }));
  await assertFails(itemRef.delete());
});

test("cross-account engineer cannot read, list, write, or delete another user's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore(DATABASE_ID);
    await adminDb.collection("users").doc("eng1").collection("projects").doc("p1").set(validProject("eng1"));
    await adminDb.collection("users").doc("eng1").collection("reports").doc("r1").set(validReport("eng1", "p1"));
  });

  const eng2 = testEnv.authenticatedContext("eng2").firestore(DATABASE_ID);
  await assertFails(eng2.collection("users").doc("eng1").collection("projects").doc("p1").get());
  await assertFails(eng2.collection("users").doc("eng1").collection("projects").get());
  await assertFails(eng2.collection("users").doc("eng1").collection("projects").doc("p2").set(validProject("eng2")));
  await assertFails(eng2.collection("users").doc("eng1").collection("reports").doc("r1").update({ summaryEn: "Hacked", updatedAt: pastTs() }));
  await assertFails(eng2.collection("users").doc("eng1").collection("reports").doc("r1").delete());
});

test("shadow field and immutable field change are rejected", async () => {
  const eng1 = testEnv.authenticatedContext("eng1").firestore(DATABASE_ID);
  const pRef = eng1.collection("users").doc("eng1").collection("projects").doc("p1");
  await assertFails(pRef.set({ ...validProject("eng1"), isAdmin: true }));
  await assertSucceeds(pRef.set(validProject("eng1")));
  await assertFails(pRef.update({ userId: "eng2", updatedAt: pastTs() }));
});

test("counter only increments forward", async () => {
  const eng1 = testEnv.authenticatedContext("eng1").firestore(DATABASE_ID);
  const cRef = eng1.collection("users").doc("eng1").collection("counters").doc("AD-183_SVR");
  await assertSucceeds(cRef.set({ userId: "eng1", nextSequence: 1, updatedAt: pastTs() }));
  await assertSucceeds(cRef.update({ nextSequence: 2, updatedAt: pastTs() }));
  await assertFails(cRef.update({ nextSequence: 2, updatedAt: pastTs() }));
  await assertFails(cRef.update({ nextSequence: 1, updatedAt: pastTs() }));
});

test("future tampered timestamp is rejected", async () => {
  const eng1 = testEnv.authenticatedContext("eng1").firestore(DATABASE_ID);
  const pRef = eng1.collection("users").doc("eng1").collection("projects").doc("p_future");
  await assertFails(pRef.set({ ...validProject("eng1"), updatedAt: new Date(Date.now() + 120000) }));
});
