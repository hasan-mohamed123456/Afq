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
const EVE_UID = "eve_uid_789";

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

test("Unauthenticated user: denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("handles").doc("alice_1").get());
  await assertFails(unauthDb.collection("chats").get());
  await assertFails(unauthDb.collection("statuses").get());
  await assertFails(unauthDb.collection("calls").get());
});

test("Users & PII isolation: owner can create/update/read, other user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      phoneNumber: "+9647701234567",
      handle: "alice_1",
      about: "مرحباً! أستخدم واتس شات",
      photoBase64: "AAAA",
      online: true,
      lastSeen: past,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update succeeds (including avatar update)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      about: "متاح للدردشة",
      photoBase64: "BBBB",
      online: false,
      lastSeen: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Oversized avatar rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoBase64: "A".repeat(65001),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read Alice's PII or modify her user doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" })
  );

  // Ghost field & createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public handles: exact get allowed, owner writes only, unfiltered list denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("handles").doc("alice_1").set({
      uid: ALICE_UID,
      handle: "alice_1",
      displayName: "Alice",
      about: "Hello",
      online: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob can look up exact handle
  await assertSucceeds(bobDb.collection("handles").doc("alice_1").get());
  // Bob cannot scrape all handles
  await assertFails(bobDb.collection("handles").get());
  // Bob cannot overwrite Alice's handle
  await assertFails(
    bobDb.collection("handles").doc("alice_1").update({ displayName: "Fake" })
  );
  // Invalid handle format rejected
  await assertFails(
    bobDb.collection("handles").doc("Bad-Handle!").set({
      uid: BOB_UID,
      handle: "Bad-Handle!",
      displayName: "Bob",
      about: "",
      online: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Contacts subcollection: owner-scoped list and create/update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc(BOB_UID)
      .set({
        contactUid: BOB_UID,
        handle: "bob_1",
        displayName: "Bob",
        about: "Hey",
        blocked: false,
        createdAt: past,
        updatedAt: past,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );
});

test("Chats & Messages: member isolation, denormalized memberUids, queries, reactions, delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const chatId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Non-existent chat get check succeeds with null snapshot (deterministic check)
  await assertSucceeds(aliceDb.collection("chats").doc(chatId).get());

  // Create chat matching Kotlin payload (NO @DocumentId `id` key)
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      chatType: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberPhotos: {},
      createdBy: ALICE_UID,
      lastMessageText: "بدأت المحادثة",
      lastMessageSenderId: ALICE_UID,
      lastMessageType: "system",
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      archivedBy: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered query matches Kotlin repository
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  // Unfiltered list fails
  await assertFails(aliceDb.collection("chats").get());
  // Outsider Eve cannot read or write chat
  await assertFails(eveDb.collection("chats").doc(chatId).get());

  // Alice sends message
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc("msg_1")
      .set({
        chatId,
        senderId: ALICE_UID,
        senderName: "Alice",
        memberUids: [ALICE_UID, BOB_UID],
        messageType: "text",
        text: "مرحباً بوب!",
        reactions: {},
        readBy: [ALICE_UID],
        starredBy: [],
        deleted: false,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Bob can query messages and add reaction/readBy
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc("msg_1")
      .update({
        reactions: { [BOB_UID]: "❤️" },
        readBy: [ALICE_UID, BOB_UID],
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Bob CANNOT delete/edit Alice's message text
  await assertFails(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc("msg_1")
      .update({
        text: "Tampered",
        deleted: true,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Eve cannot read or post messages
  await assertFails(
    eveDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});

test("Statuses: viewerUids access control & seenBy update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      text: "صباح الخير!",
      backgroundColorHex: "#008069",
      viewerUids: [ALICE_UID, BOB_UID],
      seenBy: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb
      .collection("statuses")
      .where("viewerUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_1").update({
      seenBy: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(eveDb.collection("statuses").doc("st_1").get());
  await assertFails(aliceDb.collection("statuses").get());
});

test("Calls: creation, active update, and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      receiverId: BOB_UID,
      receiverName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      callType: "voice",
      status: "connected",
      durationSeconds: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb
      .collection("calls")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(eveDb.collection("calls").doc("call_1").get());

  // End call
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      durationSeconds: 42,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: cannot update after ended
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "connected",
      durationSeconds: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Channels, Secret Chats, Polls, Stickers, Editing, Pinning & Video Statuses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 4000);

  // Create channel
  await assertSucceeds(
    aliceDb.collection("chats").doc("ch_news").set({
      chatType: "channel",
      title: "أخبار واتس غرام",
      description: "قناة رسمية",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberPhotos: {},
      createdBy: ALICE_UID,
      lastMessageText: "تم إنشاء القناة",
      lastMessageSenderId: ALICE_UID,
      lastMessageType: "system",
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      archivedBy: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Send poll & vote
  await assertSucceeds(
    aliceDb.collection("chats").doc("ch_news").collection("messages").doc("poll_1").set({
      chatId: "ch_news",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "poll",
      text: "",
      pollQuestion: "أفضل ميزة؟",
      pollOptions: ["القنوات", "الملصقات"],
      pollVotes: {},
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deleted: false,
      edited: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob can vote in poll
  await assertSucceeds(
    bobDb.collection("chats").doc("ch_news").collection("messages").doc("poll_1").update({
      pollVotes: { [BOB_UID]: 1 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can edit her message & pin it in chat
  await assertSucceeds(
    aliceDb.collection("chats").doc("ch_news").collection("messages").doc("poll_1").update({
      text: "تم التحديث",
      edited: true,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("ch_news").update({
      pinnedMessageId: "poll_1",
      pinnedMessageText: "📊 أفضل ميزة؟",
      disappearingSeconds: 3600,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Secret chat + Sticker message
  await assertSucceeds(
    aliceDb.collection("chats").doc("sec_1").set({
      chatType: "secret",
      title: "Bob",
      description: "محادثة سرية",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberPhotos: {},
      createdBy: ALICE_UID,
      lastMessageText: "🔒 سرية",
      lastMessageSenderId: ALICE_UID,
      lastMessageType: "system",
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      archivedBy: [],
      disappearingSeconds: 60,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("sec_1").collection("messages").doc("stk_1").set({
      chatId: "sec_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "sticker",
      text: "ملصق",
      imageBase64: "AAAA",
      expiresAtMillis: Date.now() + 60000,
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deleted: false,
      edited: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Video Status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vid_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      mediaType: "video",
      mediaBase64: "THUMB",
      videoUri: "content://media/external/video/media/42",
      text: "فيديو جديد",
      backgroundColorHex: "#008069",
      viewerUids: [ALICE_UID, BOB_UID],
      seenBy: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(eveDb.collection("statuses").doc("st_vid_1").get());
});

test("Smart Conversations: mood_delayed, multi_ending, sequence, key_locked, vaultHiddenBy & sub-threads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const past = new Date(Date.now() - 4000);
  const chatId = `dm_${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      chatType: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberPhotos: {},
      createdBy: ALICE_UID,
      lastMessageText: "بدأت المحادثة",
      lastMessageSenderId: ALICE_UID,
      lastMessageType: "system",
      lastMessageAt: past,
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedBy: [],
      mutedBy: [],
      archivedBy: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Mood-delayed message + unlock by Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("smart_mood_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "mood_delayed",
      text: "رسالة سعادة مخبأة لك!",
      moodCondition: "عندما تحتاج ابتسامة",
      unlockedBy: [ALICE_UID],
      vaultHiddenBy: [],
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deleted: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("smart_mood_1").update({
      unlockedBy: [ALICE_UID, BOB_UID],
      vaultHiddenBy: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Multi-ending message + choice by Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("smart_end_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "multi_ending",
      text: "أين نسافر هذا الصيف؟",
      endingOptions: ["الجبل", "البحر"],
      endingOutcomes: ["تخييم رائع", "غروب جميل"],
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deleted: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("smart_end_1").update({
      chosenEndingIndex: 1,
      chosenEndingBy: BOB_UID,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Sequence message + advance by Bob + Key-locked + sub-thread
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("smart_seq_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "sequence",
      text: "خطوات المشروع",
      sequenceSteps: ["الخطوة الأولى", "الخطوة الثانية", "الخطوة الثالثة"],
      sequenceUnlockedCount: 1,
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deleted: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("smart_seq_1").update({
      sequenceUnlockedCount: 2,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("smart_key_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "key_locked",
      text: "الرمز السري 4242",
      lockHint: "رقم الحظ",
      lockKeySalt: "abcd1234",
      lockKeyHash: "0123456789abcdef",
      isUrgentKey: true,
      parentThreadId: "smart_seq_1",
      unlockedBy: [ALICE_UID],
      reactions: {},
      readBy: [ALICE_UID],
      starredBy: [],
      deleted: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Outsider Eve still denied
  await assertFails(
    eveDb.collection("chats").doc(chatId).collection("messages").doc("smart_key_1").get()
  );
});

test("Unified Social Platform: posts, comments, stories, groups, and follows rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 4000);

  // Unauthenticated denied
  await assertFails(unauthDb.collection("social_posts").get());
  await assertFails(unauthDb.collection("social_groups").get());

  // Alice creates a community post
  await assertSucceeds(
    aliceDb.collection("social_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_1",
      sectionType: "community",
      caption: "مرحباً بمجتمع واتس غرام",
      mediaImagesBase64: [],
      categoryTag: "عام",
      likedBy: [],
      reactionCounts: {},
      savedBy: [],
      commentCount: 0,
      shareCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob can read, react, save, and comment on Alice's post
  await assertSucceeds(bobDb.collection("social_posts").get());
  await assertSucceeds(
    bobDb.collection("social_posts").doc("post_1").update({
      likedBy: [BOB_UID],
      reactionCounts: { "❤️": 1 },
      savedBy: [BOB_UID],
      commentCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("social_posts").doc("post_1").collection("comments").doc("cmt_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "bob_1",
      text: "منشور رائع!",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot edit Alice's caption or delete Alice's post
  await assertFails(
    bobDb.collection("social_posts").doc("post_1").update({
      caption: "Tampered caption",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("social_posts").doc("post_1").delete());

  // Social Stories
  await assertSucceeds(
    aliceDb.collection("social_stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "text",
      text: "قصة اليوم",
      backgroundHex: "#0B2559",
      seenBy: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("social_stories").doc("story_1").update({
      seenBy: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Social Groups
  await assertSucceeds(
    aliceDb.collection("social_groups").doc("grp_1").set({
      name: "مطورو أندرويد",
      description: "نادي كوتلن وCompose",
      category: "تقنية",
      coverHex: "#1D4ED8",
      creatorId: ALICE_UID,
      memberUids: [ALICE_UID],
      memberCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("social_groups").doc("grp_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Social Follows (deterministic edge ID)
  await assertSucceeds(
    bobDb.collection("social_follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerUid: BOB_UID,
      targetUid: ALICE_UID,
      followerName: "Bob",
      targetName: "Alice",
      targetHandle: "alice_1",
      createdAt: past,
      updatedAt: past,
    })
  );
  // Self-follow rejected
  await assertFails(
    bobDb.collection("social_follows").doc(`${BOB_UID}_${BOB_UID}`).set({
      followerUid: BOB_UID,
      targetUid: BOB_UID,
      followerName: "Bob",
      targetName: "Bob",
      targetHandle: "bob_1",
      createdAt: past,
      updatedAt: past,
    })
  );
});
