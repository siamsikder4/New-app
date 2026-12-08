const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").limit(10).get());
  await assertFails(unauthDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice",
      usernameLower: "alice",
      displayName: "Alice",
      online: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile & username reservation enforce ownership and search limits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Alice creates her own profile and username reservation
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_dev").set({
      uid: ALICE_UID,
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      usernameLower: "alice_dev",
      displayName: "Alice Dev",
      bio: "Hello SiamChat",
      online: true,
      lastSeen: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot overwrite Alice's profile or reservation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("usernames").doc("alice_dev").delete());

  // Bounded prefix search succeeds; unbounded list fails
  await assertSucceeds(
    bobDb.collection("users")
      .where("usernameLower", ">=", "ali")
      .where("usernameLower", "<=", "ali\uf8ff")
      .limit(25)
      .get()
  );
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").limit(50).get());
});

test("Private user settings isolate PII, FCM tokens, and blocked UIDs to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").set({
      email: "alice@example.com",
      fcmToken: "token_abc",
      notifyDirect: true,
      notifyGroup: true,
      blockedUids: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or write Alice's private settings
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").update({
      notifyDirect: false,
      updatedAt: pastDate(1000),
    })
  );
});

test("Conversations and messages enforce participant isolation, admin roles, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(10000);
  const convId = "group_123";

  // Alice creates a group conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      type: "GROUP",
      title: "Design Team",
      createdBy: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      lastMessageText: "Group created",
      lastMessageType: "SYSTEM",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: created,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-participant Charlie cannot read or list
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(charlieDb.collection("conversations").get());

  // Participant filtered query succeeds
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Non-admin Bob cannot change group title or participants
  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      title: "Hacked Title",
      updatedAt: pastDate(1000),
    })
  );

  // Admin Alice can add Charlie
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Alice sends a message matching parent participantUids
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      type: "TEXT",
      text: "Welcome!",
      readBy: [ALICE_UID],
      edited: false,
      deleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can query messages with participantUids filter and mark read
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      readBy: [ALICE_UID, BOB_UID],
    })
  );

  // Bob cannot edit Alice's message text
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      text: "Forged text",
      edited: true,
      updatedAt: pastDate(500),
    })
  );

  // Alice can edit her own message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      text: "Welcome everyone!",
      edited: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Reports enforce reporter ownership and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      reportedUserId: BOB_UID,
      reason: "Spam",
      details: "Unsolicited links",
      createdAt: pastDate(2000),
    })
  );

  await assertFails(
    aliceDb.collection("reports").doc("rep_1").update({ reason: "Changed" })
  );
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
});
