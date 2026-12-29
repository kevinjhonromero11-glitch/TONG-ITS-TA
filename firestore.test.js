const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_tongits_1";
const BOB_UID = "bob_tongits_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, name = "AteJoy") {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: name,
    avatarKey: "ate",
    coins: 5000000,
    referralCode: "TAALIC1234",
    profileCompleted: true,
    gamesPlayed: 0,
    gamesWon: 0,
    tongitsWins: 0,
    invitesCompleted: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validRoom(hostUid, code = "ABCD23") {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode: code,
    hostUid,
    hostName: "AteJoy",
    tableId: "barkada",
    tableName: "Barkada Table",
    status: "WAITING",
    maxPlayers: 4,
    memberUids: [hostUid],
    potCoins: 2000000,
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

test("Unauthenticated users cannot read or write profiles or rooms", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauth.collection("rooms").doc("ABCD23").get());
  await assertFails(unauth.collection("rooms").get());
});

test("Owner can create, read, and partially update own profile; cross-user blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Valid partial update preserving immutable userId, referralCode, createdAt
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "KuyaAce",
      coins: 5500000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "FutureGuy",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid displayName length
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "X",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Referral records are isolated per user and lock once rewarded", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("referrals").doc("ref1").set({
      inviteeLabel: "Lola Nena",
      referralCode: "TAALIC1234",
      status: "PENDING",
      rewardCoins: 1000000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("referrals").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("referrals").get()
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("referrals").doc("ref1").update({
      status: "REWARDED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot re-update after REWARDED
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("referrals").doc("ref1").update({
      status: "PENDING",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Online rooms enforce filtered queries and valid join action", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("rooms").doc("ABCD23").set(validRoom(ALICE_UID, "ABCD23")));

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    alice.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered list fails
  await assertFails(alice.collection("rooms").get());

  // Bob can join while WAITING by adding only himself
  await assertSucceeds(
    bob.collection("rooms").doc("ABCD23").update({
      memberUids: [ALICE_UID, BOB_UID],
      potCoins: 4000000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot hijack hostUid or status
  await assertFails(
    bob.collection("rooms").doc("ABCD23").update({
      status: "FINISHED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
