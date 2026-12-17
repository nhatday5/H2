const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write user profiles or gameLinks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      gamerTag: "AnonGamer",
      email: "anon@example.com",
      autoConnectGames: true,
      syncCloudSaves: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("gameLinks").get()
  );
});

test("Owner can create and partially update PlayAccountProfile; shadow fields & immutable changes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      gamerTag: "GemNPlayer",
      email: "alice@gmail.com",
      autoConnectGames: true,
      syncCloudSaves: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed keys
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamerTag: "GemNProVN",
      autoConnectGames: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gamerTag: "FutureMan",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can create, list, update, and delete LinkedGameProfile; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const linkRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("gameLinks")
    .doc("game_link_1");

  await assertSucceeds(
    linkRef.set({
      userId: ALICE_UID,
      gameName: "Arena Valor",
      packageName: "com.garena.game.kgvn",
      status: "CONNECTED",
      autoLinkEnabled: true,
      sessionCount: 1,
      notes: "Tu dong ket noi CH Play khi mo game",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own subcollection succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("gameLinks").get()
  );

  // Partial update allowed keys succeeds
  await assertSucceeds(
    linkRef.update({
      status: "PAUSED",
      sessionCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid status enum
  await assertFails(
    linkRef.update({
      status: "HACKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating immutable packageName
  await assertFails(
    linkRef.update({
      packageName: "com.other.game",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject injecting @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameLinks")
      .doc("game_link_bad")
      .set({
        id: "game_link_bad",
        userId: ALICE_UID,
        gameName: "Bad Game",
        packageName: "com.bad.game",
        status: "CONNECTED",
        autoLinkEnabled: true,
        sessionCount: 0,
        notes: "",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user isolation: Bob cannot read or mutate Alice's profile or gameLinks
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("gameLinks").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("gameLinks")
      .doc("game_link_1")
      .update({ status: "PAUSED", updatedAt: new Date(Date.now() - 500) })
  );

  // Owner delete succeeds
  await assertSucceeds(linkRef.delete());
});
