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

test("1:1 Direct Message getOrCreate, sendMessage, and markRead match ChatRepository", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;
  const t1 = pastDate(10000);
  const t2 = pastDate(5000);

  // 1. Check non-existent DM doc before creating (ChatRepository.getOrCreateDirectConversation)
  const preSnap = await assertSucceeds(aliceDb.collection("conversations").doc(dmId).get());
  if (preSnap.exists) {
    throw new Error("Expected DM doc not to exist yet");
  }

  // 2. Create 1:1 DM conversation (exact payload from ChatRepository.getOrCreateDirectConversation)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      type: "DIRECT",
      title: "",
      createdBy: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // 3. Alice sends a TEXT message (exact payload from ChatRepository.sendMessage)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("msg_dm_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      type: "TEXT",
      text: "Hello Bob!",
      readBy: [ALICE_UID],
      edited: false,
      deleted: false,
      createdAt: t2,
      updatedAt: t2,
    })
  );

  // 4. Alice updates conversation lastMessage & unreadCounts (exact payload from ChatRepository.sendMessage)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).update({
      lastMessageText: "Hello Bob!",
      lastMessageType: "TEXT",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t2,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1 },
      updatedAt: t2,
    })
  );

  // 5. Bob reads messages and replies
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  const t3 = pastDate(2000);
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).collection("messages").doc("msg_dm_2").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      senderName: "Bob",
      type: "TEXT",
      text: "Hi Alice!",
      readBy: [BOB_UID],
      edited: false,
      deleted: false,
      createdAt: t3,
      updatedAt: t3,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).update({
      lastMessageText: "Hi Alice!",
      lastMessageType: "TEXT",
      lastMessageSenderId: BOB_UID,
      lastMessageAt: t3,
      unreadCounts: { [ALICE_UID]: 1, [BOB_UID]: 0 },
      updatedAt: t3,
    })
  );

  // 6. Non-participant Charlie cannot read the existing 1:1 DM conversation or messages
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(charlieDb.collection("conversations").doc(dmId).get());
  await assertFails(
    charlieDb.collection("conversations").doc(dmId).collection("messages").doc("msg_dm_1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(dmId).collection("messages").get()
  );
});

test("Free inline media and chunked media subcollection enforce participant isolation and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;
  const t1 = pastDate(10000);
  const t2 = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      type: "DIRECT",
      title: "",
      createdBy: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Inline photo data URI succeeds
  const sampleDataUri = "data:image/jpeg;base64," + "A".repeat(4096);
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("msg_photo").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      type: "IMAGE",
      text: "",
      mediaUrl: sampleDataUri,
      mediaName: "photo.jpg",
      mediaSize: 3072,
      mediaMimeType: "image/jpeg",
      readBy: [ALICE_UID],
      edited: false,
      deleted: false,
      createdAt: t2,
      updatedAt: t2,
    })
  );

  // Chunked video upload succeeds for participant
  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId)
      .collection("media").doc("vid123").collection("chunks").doc("0").set({
        participantUids: [ALICE_UID, BOB_UID],
        senderId: ALICE_UID,
        chunkIndex: 0,
        totalChunks: 2,
        data: "B".repeat(2048),
        mimeType: "video/mp4",
        fileName: "clip.mp4",
        createdAt: t2,
      })
  );

  // Bob (participant) can query chunks using participantUids filter
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId)
      .collection("media").doc("vid123").collection("chunks")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Non-participant Charlie cannot read or create chunks
  await assertFails(
    charlieDb.collection("conversations").doc(dmId)
      .collection("media").doc("vid123").collection("chunks").doc("0").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(dmId)
      .collection("media").doc("vid123").collection("chunks").doc("1").set({
        participantUids: [ALICE_UID, BOB_UID],
        senderId: CHARLIE_UID,
        chunkIndex: 1,
        totalChunks: 2,
        data: "C".repeat(512),
        mimeType: "video/mp4",
        fileName: "clip.mp4",
        createdAt: t2,
      })
  );
});

test("Stories enforce friend-only visibility, author ownership, bounded list queries, and safe viewer tracking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(5000);
  const expires = new Date(Date.now() + 24 * 60 * 60 * 1000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_dev",
      mediaType: "IMAGE",
      mediaUrl: "data:image/jpeg;base64," + "A".repeat(1024),
      caption: "Sunset walk",
      gradientIndex: 0,
      viewerUids: [],
      visibleToUids: [ALICE_UID, BOB_UID],
      createdAt: created,
      expiresAt: expires,
    })
  );

  // Friend Bob can list friend-scoped stories; Charlie (stranger) cannot read or list
  await assertSucceeds(
    bobDb.collection("stories").where("visibleToUids", "array-contains", BOB_UID).limit(50).get()
  );
  await assertFails(bobDb.collection("stories").limit(50).get());
  await assertFails(charlieDb.collection("stories").doc("story_1").get());
  await assertFails(charlieDb.collection("stories").doc("story_1").update({ viewerUids: [CHARLIE_UID] }));

  // Bob can record his own view, but cannot spoof caption or remove viewers
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      viewerUids: [BOB_UID],
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("story_1").update({
      caption: "Hacked caption",
    })
  );
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());
});

test("Voice & Video calls and live audio frames enforce participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const callId = "call_alice_bob_1";
  const t1 = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      conversationId: `dm_${ALICE_UID}_${BOB_UID}`,
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VOICE",
      status: "RINGING",
      callerMuted: false,
      calleeMuted: false,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Bob answers the call
  const t2 = pastDate(2000);
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      status: "ACTIVE",
      startedAt: t2,
      updatedAt: t2,
    })
  );

  // Alice sends a compressed voice audio frame
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).collection("frames").doc("f_0").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      seq: 0,
      data: "AAAA",
      createdAt: t2,
    })
  );

  // Bob queries frames cleanly
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).collection("frames")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Alice sends and updates a live video frame doc
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).collection("videoFrames").doc(ALICE_UID).set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      seq: 1,
      data: "VVVV",
      createdAt: t2,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).collection("videoFrames").doc(ALICE_UID).set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      seq: 2,
      data: "WWWW",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).collection("videoFrames")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Non-participant Charlie cannot read, answer, or inject frames
  await assertFails(charlieDb.collection("calls").doc(callId).get());
  await assertFails(
    charlieDb.collection("calls").doc(callId).update({
      status: "ENDED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("frames").doc("f_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: CHARLIE_UID,
      seq: 1,
      data: "BBBB",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc(callId).collection("videoFrames").doc(CHARLIE_UID).set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: CHARLIE_UID,
      seq: 1,
      data: "BBBB",
      createdAt: pastDate(1000),
    })
  );
});

test("Conversation typingAt updates are restricted to participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;
  const t1 = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      type: "DIRECT",
      title: "",
      createdBy: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: t1,
      updatedAt: t1,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).update({
      [`typingAt.${BOB_UID}`]: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  await assertFails(
    charlieDb.collection("conversations").doc(dmId).update({
      [`typingAt.${CHARLIE_UID}`]: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Social Feed posts and comments enforce author ownership and bounded lists", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t1 = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_dev",
      category: "Travel",
      text: "Morning coffee by the hills.",
      photoUrls: ["data:image/jpeg;base64," + "A".repeat(256)],
      likedBy: [],
      commentCount: 0,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  await assertSucceeds(bobDb.collection("posts").limit(40).get());
  await assertFails(bobDb.collection("posts").get());

  // Bob likes Alice's post and comments
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likedBy: [BOB_UID],
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      authorUid: BOB_UID,
      authorName: "Bob",
      text: "Great shot!",
      upvotedBy: [],
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      commentCount: 1,
      updatedAt: pastDate(1400),
    })
  );

  // Alice replies to Bob's comment and upvotes it
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_2").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      text: "Thank you Bob!",
      parentCommentId: "c_1",
      replyToAuthorName: "Bob",
      upvotedBy: [],
      createdAt: pastDate(1200),
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_1").update({
      upvotedBy: [ALICE_UID],
      updatedAt: pastDate(1100),
    })
  );

  // Alice cannot spoof Charlie's vote or edit Bob's comment text
  await assertFails(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_1").update({
      upvotedBy: [ALICE_UID, CHARLIE_UID],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_1").collection("comments").doc("c_1").update({
      text: "Edited by someone else",
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").delete());
});

test("Profile Likes enforce deterministic IDs and participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const likeId = `${ALICE_UID}__${BOB_UID}`;
  const t1 = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("likes").doc(likeId).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      fromName: "Alice",
      fromUsername: "alice_dev",
      toName: "Bob",
      toUsername: "bob_dev",
      createdAt: t1,
    })
  );

  // Bob can read likes involving him
  await assertSucceeds(
    bobDb.collection("likes").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Charlie cannot read or delete Alice->Bob like
  await assertFails(charlieDb.collection("likes").doc(likeId).get());
  await assertFails(bobDb.collection("likes").doc(likeId).delete());
  await assertSucceeds(aliceDb.collection("likes").doc(likeId).delete());
});

test("Blue Verified Badge is strictly controlled by qr.siamsikder@gmail.com", async () => {
  const ADMIN_UID = "admin_siam_001";
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "qr.siamsikder@gmail.com" }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com" }).firestore();
  const t1 = pastDate(10000);

  // Alice cannot self-verify during profile creation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      usernameLower: "alice_dev",
      displayName: "Alice Dev",
      online: true,
      verified: true,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Alice creates a normal unverified profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      usernameLower: "alice_dev",
      displayName: "Alice Dev",
      online: true,
      verified: false,
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Neither Alice nor Bob can grant Alice verified = true
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: pastDate(5000),
    })
  );

  // Super admin qr.siamsikder@gmail.com can self-verify on create and verify/unverify Alice
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      username: "siamsikder",
      usernameLower: "siamsikder",
      displayName: "Siam Sikder",
      online: true,
      verified: true,
      createdAt: t1,
      updatedAt: t1,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      verified: false,
      updatedAt: pastDate(3000),
    })
  );

  // Super admin cannot alter Alice's displayName while verifying
  await assertFails(
    adminDb.collection("users").doc(ALICE_UID).update({
      displayName: "Renamed By Admin",
      verified: true,
      updatedAt: pastDate(2000),
    })
  );
});

test("Chat message reactions allow participants to react without altering message text", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;
  const t1 = pastDate(10000);
  const t2 = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).set({
      type: "DIRECT",
      title: "",
      createdBy: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      createdAt: t1,
      updatedAt: t1,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(dmId).collection("messages").doc("msg_react_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      type: "TEXT",
      text: "Hello!",
      readBy: [ALICE_UID],
      reactions: {},
      edited: false,
      deleted: false,
      createdAt: t2,
      updatedAt: t2,
    })
  );

  // Bob adds reaction to Alice's message
  await assertSucceeds(
    bobDb.collection("conversations").doc(dmId).collection("messages").doc("msg_react_1").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastDate(3000),
    })
  );

  // Bob cannot modify message text while reacting
  await assertFails(
    bobDb.collection("conversations").doc(dmId).collection("messages").doc("msg_react_1").update({
      reactions: { [BOB_UID]: "😂" },
      text: "Tampered",
      updatedAt: pastDate(2000),
    })
  );

  // Non-participant Charlie cannot react
  await assertFails(
    charlieDb.collection("conversations").doc(dmId).collection("messages").doc("msg_react_1").update({
      reactions: { [CHARLIE_UID]: "👍" },
      updatedAt: pastDate(1000),
    })
  );
});

test("Story VIDEO media and storyMedia chunks enforce friend-only visibility and ring-buffer audio updates work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const t1 = pastDate(8000);
  const expires = new Date(Date.now() + 24 * 60 * 60 * 1000);

  // Story video chunk upload
  await assertSucceeds(
    aliceDb.collection("storyMedia").doc("story_vid_1").collection("chunks").doc("0").set({
      visibleToUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      chunkIndex: 0,
      totalChunks: 1,
      data: "AAAA",
      mimeType: "video/mp4",
      fileName: "story.mp4",
      createdAt: t1,
    })
  );

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_vid_doc_1").set({
      authorUid: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_dev",
      mediaType: "VIDEO",
      mediaUrl: "siamchat-media://storyMedia/story_vid_1",
      caption: "Fun video clip",
      gradientIndex: 1,
      viewerUids: [],
      visibleToUids: [ALICE_UID, BOB_UID],
      createdAt: t1,
      expiresAt: expires,
    })
  );

  // Bob (friend) can read story media chunk; Charlie (stranger) cannot
  await assertSucceeds(
    bobDb.collection("storyMedia").doc("story_vid_1").collection("chunks")
      .where("visibleToUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("storyMedia").doc("story_vid_1").collection("chunks").doc("0").get()
  );

  // Ring-buffer call audio frame overwrite (create + update)
  const callId = "call_ring_buf_1";
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      conversationId: `dm_${ALICE_UID}_${BOB_UID}`,
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VOICE",
      status: "ACTIVE",
      callerMuted: false,
      calleeMuted: false,
      createdAt: t1,
      updatedAt: t1,
    })
  );
  const frameRef = aliceDb.collection("calls").doc(callId).collection("frames").doc(`${ALICE_UID}_0`);
  await assertSucceeds(
    frameRef.set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      seq: 0,
      data: "AAAA",
      createdAt: pastDate(4000),
    })
  );
  // Overwrite slot 0 at seq 24
  await assertSucceeds(
    frameRef.set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      seq: 24,
      data: "BBBB",
      createdAt: pastDate(2000),
    })
  );
  // Bob cannot overwrite Alice's frame slot
  await assertFails(
    bobDb.collection("calls").doc(callId).collection("frames").doc(`${ALICE_UID}_0`).set({
      participantUids: [ALICE_UID, BOB_UID],
      senderId: BOB_UID,
      seq: 25,
      data: "CCCC",
      createdAt: pastDate(1000),
    })
  );
});

test("Secret reveal messages, message pinning, chat list pin/mute, and group calls follow security rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const groupId = "group_features_1";
  const t1 = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).set({
      type: "GROUP",
      title: "VIP Lounge",
      createdBy: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      adminUids: [ALICE_UID],
      lastMessageText: "Group started",
      lastMessageType: "SYSTEM",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: t1,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0, [CHARLIE_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      createdAt: t1,
      updatedAt: t1,
    })
  );

  // Secret & forwarded message creation
  await assertSucceeds(
    aliceDb.collection("conversations").doc(groupId).collection("messages").doc("msg_secret_1").set({
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      senderId: ALICE_UID,
      senderName: "Alice",
      type: "TEXT",
      text: "Top secret surprise!",
      readBy: [ALICE_UID],
      reactions: {},
      secret: true,
      revealedBy: [ALICE_UID],
      forwarded: true,
      edited: false,
      deleted: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Bob reveals the secret message for himself
  await assertSucceeds(
    bobDb.collection("conversations").doc(groupId).collection("messages").doc("msg_secret_1").update({
      revealedBy: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(4000),
    })
  );

  // Bob cannot alter text while revealing or strip Alice from revealedBy
  await assertFails(
    bobDb.collection("conversations").doc(groupId).collection("messages").doc("msg_secret_1").update({
      revealedBy: [BOB_UID],
      updatedAt: pastDate(3500),
    })
  );

  // Participant pins a message & toggles chat list pin/mute
  await assertSucceeds(
    bobDb.collection("conversations").doc(groupId).update({
      pinnedMessageId: "msg_secret_1",
      pinnedMessagePreview: "Top secret surprise!",
      pinnedMessageSender: "Alice",
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(groupId).update({
      pinnedBy: [BOB_UID],
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    charlieDb.collection("conversations").doc(groupId).update({
      mutedBy: [CHARLIE_UID],
      updatedAt: pastDate(2000),
    })
  );

  // Group Call session with 3 participants
  const groupCallId = "gcall_1";
  await assertSucceeds(
    aliceDb.collection("calls").doc(groupCallId).set({
      conversationId: groupId,
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: groupId,
      calleeName: "VIP Lounge",
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      callType: "VIDEO",
      status: "RINGING",
      callerMuted: false,
      calleeMuted: false,
      groupCall: true,
      groupTitle: "VIP Lounge",
      mutedUids: [],
      activeParticipantUids: [ALICE_UID],
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Bob & Charlie join and mute themselves
  await assertSucceeds(
    bobDb.collection("calls").doc(groupCallId).update({
      status: "ACTIVE",
      activeParticipantUids: [ALICE_UID, BOB_UID],
      mutedUids: [BOB_UID],
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    charlieDb.collection("calls").doc(groupCallId).collection("videoFrames").doc(CHARLIE_UID).set({
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      senderId: CHARLIE_UID,
      seq: 1,
      data: "GGGG",
      createdAt: pastDate(500),
    })
  );
});



