const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_rider_01";
const BOB_UID = "bob_rider_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(userId, now) {
  return {
    userId,
    callsign: "APEX RIDER",
    credits: 1250,
    xp: 480,
    unlockedCourseIds: ["vesper_pass", "porto_sol"],
    framePaintId: "gloss_red",
    helmetColorId: "ink_black",
    gogglesColorId: "amber_iridium",
    jerseyColorId: "vermilion",
    glovesColorId: "cream_tan",
    frameLevel: 2,
    forkLevel: 1,
    shockLevel: 1,
    wheelsLevel: 2,
    createdAt: now,
    updatedAt: now,
  };
}

function validBestPayload(userId, now) {
  return {
    userId,
    courseId: "vesper_pass",
    assistLevel: "MANUAL",
    bestTimeMs: 68920,
    topSpeedKmh: 62.4,
    longestAirMs: 1270,
    recoveries: 0,
    createdAt: now,
    updatedAt: now,
  };
}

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

test("Unauthenticated users cannot read or write career profiles or personal bests", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("personalBests").get()
  );
  await assertFails(
    db
      .collection("users")
      .doc(ALICE_UID)
      .collection("personalBests")
      .doc("vesper_pass_MANUAL")
      .set(validBestPayload(ALICE_UID, now))
  );
});

test("Owner can create, read, and partially update career profile; rejects ghost/immutable/invalid edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID, created)));
  await assertSucceeds(profileRef.get());

  // Valid partial update
  await assertSucceeds(
    profileRef.update({
      credits: 1650,
      frameLevel: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-bounds upgrade level
  await assertFails(
    profileRef.update({
      frameLevel: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.update({
      credits: 1700,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject listing root users collection
  await assertFails(aliceDb.collection("users").get());
});

test("Cross-user access to career profile and personal bests is strictly denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, created));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("personalBests")
      .doc("vesper_pass_MANUAL")
      .set(validBestPayload(BOB_UID, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ credits: 99999, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("personalBests").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("personalBests")
      .doc("vesper_pass_MANUAL")
      .update({ bestTimeMs: 1000, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner can create, list, update, and delete personal bests; rejects invalid assist or extra id", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const pbCol = aliceDb.collection("users").doc(ALICE_UID).collection("personalBests");

  // Empty list allowed on user-scoped subcollection
  await assertSucceeds(pbCol.get());

  // Valid create (no `id` field)
  await assertSucceeds(
    pbCol.doc("vesper_pass_MANUAL").set(validBestPayload(ALICE_UID, created))
  );

  // Valid partial update
  await assertSucceeds(
    pbCol.doc("vesper_pass_MANUAL").update({
      bestTimeMs: 65400,
      topSpeedKmh: 65.1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra `id` field
  await assertFails(
    pbCol.doc("porto_sol_HIGH").set({
      id: "porto_sol_HIGH",
      ...validBestPayload(ALICE_UID, created),
      courseId: "porto_sol",
      assistLevel: "HIGH",
    })
  );

  // Reject invalid assistLevel enum
  await assertFails(
    pbCol.doc("porto_sol_PRO").set({
      ...validBestPayload(ALICE_UID, created),
      courseId: "porto_sol",
      assistLevel: "AUTO",
    })
  );

  // Valid delete
  await assertSucceeds(pbCol.doc("vesper_pass_MANUAL").delete());
});
