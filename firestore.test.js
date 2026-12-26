const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin";
const BOB_UID = "bob_friend";
const EVE_UID = "eve_outsider";
const CIRCLE_ID = "circle_hostel_1";
const INVITE_CODE = "CAMP42";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const SAMPLE_PUB_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF";
const SAMPLE_WRAPPED_KEY = "WRAPPED_AES_KEY_BASE64_SAMPLE_CONTENT_0123456789ABCDEF";
const SAMPLE_FP = "A1:B2:C3:D4:E5:F6:07:08";

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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

async function seedCircleWithAdmin() {
  const ts = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("circles").doc(CIRCLE_ID).set({
      name: "Hostel Wing B",
      description: "Late night chai",
      adminUid: ALICE_UID,
      inviteCode: INVITE_CODE,
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("inviteCodes").doc(INVITE_CODE).set({
      code: INVITE_CODE,
      circleId: CIRCLE_ID,
      circleName: "Hostel Wing B",
      adminUid: ALICE_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("circles").doc(CIRCLE_ID).collection("members").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      role: "ADMIN",
      status: "APPROVED",
      publicKeyBase64: SAMPLE_PUB_KEY,
      keyFingerprint: SAMPLE_FP,
      wrappedGroupKeyBase64: SAMPLE_WRAPPED_KEY,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write any data", async () => {
  await seedCircleWithAdmin();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("circles").doc(CIRCLE_ID).get());
  await assertFails(db.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(db.collection("circles").doc(CIRCLE_ID).collection("messages").get());
});

test("User profile PII is strictly owner-only", async () => {
  const ts = pastDate(2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@college.edu",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Invite codes allow exact lookup but forbid listing/enumeration", async () => {
  await seedCircleWithAdmin();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(bobDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(bobDb.collection("inviteCodes").get());
});

test("Invite-only join request prevents self-approval; admin approves with wrapped E2E key", async () => {
  await seedCircleWithAdmin();
  const ts = pastDate(1500);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Bob CANNOT self-approve
  await assertFails(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      role: "MEMBER",
      status: "APPROVED",
      inviteCodeUsed: INVITE_CODE,
      publicKeyBase64: SAMPLE_PUB_KEY,
      keyFingerprint: SAMPLE_FP,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob submits valid PENDING request with active invite code
  await assertSucceeds(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      role: "MEMBER",
      status: "PENDING",
      inviteCodeUsed: INVITE_CODE,
      publicKeyBase64: SAMPLE_PUB_KEY,
      keyFingerprint: SAMPLE_FP,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Pending Bob CANNOT read encrypted messages yet
  await assertFails(bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").get());

  // Admin Alice approves Bob and shares wrapped AES group key
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("members").doc(BOB_UID).update({
      status: "APPROVED",
      wrappedGroupKeyBase64: SAMPLE_WRAPPED_KEY,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  // Now approved Bob CAN send E2E encrypted messages & list messages
  await assertSucceeds(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_1").set({
      senderId: BOB_UID,
      senderName: "Bob",
      ciphertext: "ENCRYPTED_PAYLOAD_BASE64",
      iv: "RANDOM_IV_1234",
      messageType: "TEXT",
      encryptionVersion: 1,
      createdAt: pastDate(200),
    })
  );
  await assertSucceeds(bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").get());

  // Large encrypted GIF/sticker payload within 920 KB limit succeeds; oversized payload fails
  await assertSucceeds(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_gif_ok").set({
      senderId: BOB_UID,
      senderName: "Bob",
      ciphertext: "A".repeat(850000),
      iv: "RANDOM_IV_GIF1",
      messageType: "TEXT",
      encryptionVersion: 1,
      createdAt: pastDate(150),
    })
  );
  await assertFails(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_gif_huge").set({
      senderId: BOB_UID,
      senderName: "Bob",
      ciphertext: "A".repeat(930000),
      iv: "RANDOM_IV_GIF2",
      messageType: "TEXT",
      encryptionVersion: 1,
      createdAt: pastDate(100),
    })
  );

  // Outsider Eve is still blocked
  await assertFails(eveDb.collection("circles").doc(CIRCLE_ID).collection("messages").get());
  await assertFails(eveDb.collection("circles").doc(CIRCLE_ID).get());
});

test("Posts, comments, and Instagram Reels enforce schema and member-only access", async () => {
  await seedCircleWithAdmin();
  const ts = pastDate(1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Valid 24h expiring post
  const expires24h = new Date(Date.now() + 24 * 60 * 60 * 1000);
  const expires48h = new Date(Date.now() + 48 * 60 * 60 * 1000);
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Canteen samosas are fresh right now!",
      tag: "Campus",
      likesCount: 0,
      commentsCount: 0,
      likedByUids: [],
      createdAt: ts,
      updatedAt: ts,
      expiresAt: expires24h,
    })
  );
  // Reject post lasting longer than 25 hours
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("posts").doc("post_too_long").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Should fail 48h expiry",
      tag: "Campus",
      likesCount: 0,
      commentsCount: 0,
      likedByUids: [],
      createdAt: ts,
      updatedAt: ts,
      expiresAt: expires48h,
    })
  );
  await assertFails(eveDb.collection("circles").doc(CIRCLE_ID).collection("posts").get());

  // Valid Instagram Reel
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("reels").doc("reel_1").set({
      sharedByUid: ALICE_UID,
      sharedByName: "Alice",
      reelUrl: "https://www.instagram.com/reel/C8xYz123AbC/",
      shortcode: "C8xYz123AbC",
      title: "Hostel Exam Night",
      authorHandle: "college_memes",
      likesCount: 0,
      commentsCount: 0,
      likedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member can comment on a Reel under their own UID and increment commentsCount
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("reels").doc("reel_1").collection("comments").doc("rc_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      text: "Literally us before finals!",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("reels").doc("reel_1").update({
      commentsCount: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    eveDb.collection("circles").doc(CIRCLE_ID).collection("reels").doc("reel_1").collection("comments").get()
  );
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("reels").doc("reel_1").collection("comments").doc("rc_spoof").set({
      authorId: BOB_UID,
      authorName: "Bob",
      text: "Spoofed comment",
      createdAt: ts,
    })
  );

  // Reject non-Instagram URL injection (e.g. javascript: or phishing domain)
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("reels").doc("reel_bad").set({
      sharedByUid: ALICE_UID,
      sharedByName: "Alice",
      reelUrl: "https://evil.example.com/reel/C8xYz123AbC/",
      shortcode: "C8xYz123AbC",
      title: "Bad link",
      authorHandle: "evil",
      likesCount: 0,
      likedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Circle list query must filter by memberUids arrayContains", async () => {
  await seedCircleWithAdmin();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("circles").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("circles").get());
});

test("24-hour Snaps enforce expiry window, view tracking, and member-only access", async () => {
  await seedCircleWithAdmin();
  const created = pastDate(1000);
  const expires24h = new Date(Date.now() + 24 * 60 * 60 * 1000);
  const expires48h = new Date(Date.now() + 48 * 60 * 60 * 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Valid 24h snap succeeds
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      imageBase64: "SAMPLE_JPEG_BASE64_DATA",
      caption: "Chai break!",
      viewedByUids: [],
      createdAt: created,
      updatedAt: created,
      expiresAt: expires24h,
    })
  );

  // Member can mark snap viewed
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_1").update({
      viewedByUids: [ALICE_UID],
      updatedAt: pastDate(200),
    })
  );

  // Reject snap lasting longer than 25 hours
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_permanent").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      imageBase64: "SAMPLE_JPEG_BASE64_DATA",
      viewedByUids: [],
      createdAt: created,
      updatedAt: created,
      expiresAt: expires48h,
    })
  );

  // Valid 24h video snap with thumbnail succeeds
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_video_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "VIDEO",
      imageBase64: "THUMBNAIL_JPEG_BASE64",
      videoBase64: "COMPACT_MP4_BASE64_DATA",
      caption: "Hold snap video!",
      viewedByUids: [],
      createdAt: created,
      updatedAt: created,
      expiresAt: expires24h,
    })
  );

  // Reject video snap missing videoBase64
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_video_empty").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "VIDEO",
      imageBase64: "THUMBNAIL_JPEG_BASE64",
      viewedByUids: [],
      createdAt: created,
      updatedAt: created,
      expiresAt: expires24h,
    })
  );

  // Reject oversized combined image + video snap payload (> 920 KB)
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_video_huge").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "VIDEO",
      imageBase64: "A".repeat(100000),
      videoBase64: "B".repeat(850000),
      viewedByUids: [],
      createdAt: created,
      updatedAt: created,
      expiresAt: expires24h,
    })
  );

  // Reject invalid mediaType
  await assertFails(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("snaps").doc("snap_bad_type").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      mediaType: "GIF",
      imageBase64: "SAMPLE_JPEG_BASE64_DATA",
      viewedByUids: [],
      createdAt: created,
      updatedAt: created,
      expiresAt: expires24h,
    })
  );

  // Outsider Eve cannot read snaps
  await assertFails(eveDb.collection("circles").doc(CIRCLE_ID).collection("snaps").get());
});

test("Only app creator can create new circles; members can customize avatar, name, and bio", async () => {
  await seedCircleWithAdmin();
  const ts = pastDate(1000);
  const creatorDb = testEnv.authenticatedContext("creator_uid", { email: "jangidgaurav184@gmail.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@college.edu" }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Regular user CANNOT create a new circle
  await assertFails(
    bobDb.collection("circles").doc("circle_bob_hack").set({
      name: "Unauthorized Group",
      description: "Should fail",
      adminUid: BOB_UID,
      inviteCode: "BOB123",
      memberUids: [BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // App creator CAN create a new circle
  await assertSucceeds(
    creatorDb.collection("circles").doc("circle_creator_ok").set({
      name: "Official Squad",
      description: "Invite only",
      adminUid: "creator_uid",
      inviteCode: "OFF123",
      memberUids: ["creator_uid"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member can update their own displayName, avatarBase64, and bio
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("members").doc(ALICE_UID).update({
      displayName: "Alice Pro",
      avatarBase64: "AVATAR_JPEG_BASE64",
      bio: "CS final year · Coffee lover",
      updatedAt: pastDate(200),
    })
  );

  // Admin/creator can toggle circle Reels access and push a Watch-Together Reel
  await assertSucceeds(
    creatorDb.collection("circles").doc(CIRCLE_ID).update({
      reelsEnabled: false,
      activeBroadcastReelId: "reel_1",
      activeBroadcastTitle: "Hostel Exam Night",
      updatedAt: pastDate(150),
    })
  );

  // Regular member Bob cannot unblock Reels or push broadcast
  await assertFails(
    bobDb.collection("circles").doc(CIRCLE_ID).update({
      reelsEnabled: true,
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("members").doc(ALICE_UID).update({
      canWatchReels: false,
      updatedAt: pastDate(100),
    })
  );
});

test("Chat message soft-delete replaces payload for sender/admin and blocks un-delete or hijacking", async () => {
  await seedCircleWithAdmin();
  const ts = pastDate(1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();

  // Add Bob as approved member
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("circles").doc(CIRCLE_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
    });
    await db.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_bob").set({
      senderId: BOB_UID,
      senderName: "Bob",
      ciphertext: "ORIGINAL_SECRET",
      iv: "RANDOM_IV_1234",
      messageType: "TEXT",
      encryptionVersion: 1,
      createdAt: ts,
    });
    await db.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_alice").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      ciphertext: "ADMIN_SECRET",
      iv: "RANDOM_IV_5678",
      messageType: "TEXT",
      encryptionVersion: 1,
      createdAt: ts,
    });
  });

  // Outsider or non-admin peer CANNOT soft-delete Alice's message
  await assertFails(
    eveDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_alice").update({
      deleted: true,
      ciphertext: "DELETED",
      iv: "00000000",
      messageType: "TEXT",
      deletedAt: pastDate(200),
    })
  );
  await assertFails(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_alice").update({
      deleted: true,
      ciphertext: "DELETED",
      iv: "00000000",
      messageType: "TEXT",
      deletedAt: pastDate(200),
    })
  );

  // Sender Bob CANNOT edit message without setting deleted: true
  await assertFails(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_bob").update({
      ciphertext: "TAMPERED_TEXT",
      deletedAt: pastDate(200),
    })
  );

  // Sender Bob CAN soft-delete their own message
  await assertSucceeds(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_bob").update({
      deleted: true,
      ciphertext: "DELETED",
      iv: "00000000",
      messageType: "TEXT",
      deletedAt: pastDate(200),
    })
  );

  // Nobody can un-delete an already soft-deleted message
  await assertFails(
    bobDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_bob").update({
      deleted: false,
      ciphertext: "RESTORED",
      iv: "00000000",
      messageType: "TEXT",
      deletedAt: pastDate(100),
    })
  );

  // Circle admin Alice can soft-delete another message
  await assertSucceeds(
    aliceDb.collection("circles").doc(CIRCLE_ID).collection("messages").doc("msg_alice").update({
      deleted: true,
      ciphertext: "DELETED",
      iv: "00000000",
      messageType: "TEXT",
      deletedAt: pastDate(100),
    })
  );
});

test("App update config is readable by signed-in users and writable only by app creator", async () => {
  const creatorDb = testEnv.authenticatedContext("creator_uid", { email: "jangidgaurav184@gmail.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@college.edu" }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Regular member cannot publish app updates
  await assertFails(
    bobDb.collection("appConfig").doc("update").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      apkUrl: "https://example.com/app.apk",
      updatedAt: pastDate(500),
    })
  );

  // Reject insecure http:// apkUrl
  await assertFails(
    creatorDb.collection("appConfig").doc("update").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      apkUrl: "http://insecure.example.com/app.apk",
      updatedAt: pastDate(500),
    })
  );

  // App creator can publish valid update config
  await assertSucceeds(
    creatorDb.collection("appConfig").doc("update").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      apkUrl: "https://github.com/gaurav/loopin/releases/latest",
      releaseNotes: "Fixes and improvements",
      githubRepo: "gaurav/loopin",
      updatedAt: pastDate(500),
    })
  );

  // Signed-in users can read appConfig/update; unauthenticated users and listing are blocked
  await assertSucceeds(bobDb.collection("appConfig").doc("update").get());
  await assertFails(unauthDb.collection("appConfig").doc("update").get());
  await assertFails(bobDb.collection("appConfig").get());
});


