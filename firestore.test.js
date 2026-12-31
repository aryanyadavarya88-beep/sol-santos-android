const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Marcus Player",
    cash: 15000,
    respectXp: 0,
    activeCharacter: "MARCUS",
    armorLevel: 1,
    drivingLevel: 1,
    specialLevel: 1,
    bestWantedEscaped: 0,
    ownedVehicleIds: ["veloce_gt"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMission(uid, missionId, ts) {
  return {
    missionId,
    userId: uid,
    completed: true,
    bestMedal: "GOLD",
    bestTimeSeconds: 95,
    completions: 1,
    earnedCash: 250000,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write profiles or missionProgress", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("missionProgress").doc("m01_cold_escape").set(
      validMission(ALICE_UID, "m01_cold_escape", ts)
    )
  );
});

test("Owner can create, read, and partially update PlayerProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 42000,
      activeCharacter: "VINCENT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / invalid character / immutable createdAt tamper / future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 50000,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeCharacter: "INVALID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      cash: 50000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("missionProgress").doc("m01_cold_escape")
      .set(validMission(ALICE_UID, "m01_cold_escape", created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ cash: 0, updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("missionProgress").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missionProgress").doc("m01_cold_escape").get()
  );
});

test("Owner can list, create, and update missionProgress records with strict bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("missionProgress");

  // Empty subcollection list succeeds
  await assertSucceeds(col.get());

  // Valid mission create
  await assertSucceeds(col.doc("m01_cold_escape").set(validMission(ALICE_UID, "m01_cold_escape", created)));

  // Valid partial update
  await assertSucceeds(
    col.doc("m01_cold_escape").update({
      completions: 2,
      bestTimeSeconds: 80,
      earnedCash: 500000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mismatched missionId, invalid medal, or extra field
  await assertFails(col.doc("m02_repo_run").set(validMission(ALICE_UID, "wrong_id", created)));
  await assertFails(
    col.doc("m01_cold_escape").update({
      bestMedal: "PLATINUM",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    col.doc("m02_repo_run").set({
      ...validMission(ALICE_UID, "m02_repo_run", created),
      id: "m02_repo_run",
    })
  );
});
