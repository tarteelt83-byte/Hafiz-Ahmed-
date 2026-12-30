const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_creator_1";
const ADMIN_EMAIL = "ma14326445@gmail.com";
const ALICE_UID = "alice_viewer_2";
const BOB_UID = "bob_viewer_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext(BOB_UID, {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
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
  await assertFails(unauthDb.collection("creatorProfiles").doc("main").get());
  await assertFails(
    unauthDb.collection("videos").where("published", "==", true).get()
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("playlists").where("creatorOfficial", "==", true).get()
  );
});

test("Users isolate PII and cannot self-escalate isAdmin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Regular user cannot self-assign isAdmin = true
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user creates normal account (isAdmin = false)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      isAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read denied (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // User cannot escalate isAdmin on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User can update displayName only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed unverified admin email cannot write creator profile
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(
    spoofDb.collection("creatorProfiles").doc("main").set({
      displayName: "Fake",
      bio: "Fake",
      profileImageKey: "avatar",
      followersCount: 0,
      totalLikesCount: 0,
      verified: true,
      updatedAt: now,
    })
  );
});

test("Admin can manage videos and creator profile; regular users cannot", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Admin creates creator profile
  await assertSucceeds(
    adminDb.collection("creatorProfiles").doc("main").set({
      displayName: "Marcus Vance",
      bio: "Cinematographer & night-street visualist.",
      profileImageKey: "avatar_default",
      followersCount: 128400,
      totalLikesCount: 2140000,
      verified: true,
      updatedByUid: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Regular user cannot edit creator profile bio
  await assertFails(
    aliceDb.collection("creatorProfiles").doc("main").update({
      bio: "Hijacked bio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin creates published video (no `id` field!)
  const videoPayload = {
    title: "Shinjuku Rain 2AM",
    caption: "Handheld anamorphic test",
    audioTitle: "Midnight Rain Tape",
    kind: "SHORT",
    gradePreset: "NATURAL",
    thumbnailKey: "neon_city",
    durationSeconds: 24,
    publishedLabel: "Just now",
    viewCount: 100,
    likeCount: 10,
    commentCount: 0,
    shareCount: 0,
    pinned: true,
    published: true,
    createdByUid: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(adminDb.collection("videos").doc("short_1").set(videoPayload));

  // Regular user cannot create or delete videos
  await assertFails(
    aliceDb.collection("videos").doc("hack_vid").set({
      ...videoPayload,
      createdByUid: ALICE_UID,
    })
  );
  await assertFails(aliceDb.collection("videos").doc("short_1").delete());

  // Aligned list query succeeds
  await assertSucceeds(
    aliceDb.collection("videos").where("published", "==", true).get()
  );

  // Unfiltered list query fails
  await assertFails(aliceDb.collection("videos").get());
});

test("Atomic like & follow batches succeed; spoofed counter changes fail", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("creatorProfiles").doc("main").set({
      displayName: "Marcus Vance",
      bio: "Creator",
      profileImageKey: "avatar_default",
      followersCount: 100,
      totalLikesCount: 500,
      verified: true,
      updatedAt: now,
    });
    await db.collection("videos").doc("v1").set({
      title: "Test Short",
      caption: "Caption",
      audioTitle: "Audio",
      kind: "SHORT",
      gradePreset: "NATURAL",
      thumbnailKey: "neon_city",
      durationSeconds: 20,
      publishedLabel: "Now",
      viewCount: 50,
      likeCount: 10,
      commentCount: 0,
      shareCount: 0,
      pinned: false,
      published: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Non-atomic counter bump (without like doc) MUST fail
  await assertFails(
    aliceDb.collection("videos").doc("v1").update({
      likeCount: 11,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Atomic like batch MUST succeed
  const likeBatch = aliceDb.batch();
  likeBatch.set(aliceDb.collection("videos").doc("v1").collection("likes").doc(ALICE_UID), {
    userId: ALICE_UID,
    createdAt: new Date(Date.now() - 1000),
  });
  likeBatch.update(aliceDb.collection("videos").doc("v1"), {
    likeCount: 11,
    updatedAt: new Date(Date.now() - 1000),
  });
  likeBatch.update(aliceDb.collection("creatorProfiles").doc("main"), {
    totalLikesCount: 501,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Atomic follow batch MUST succeed
  const followBatch = aliceDb.batch();
  followBatch.set(
    aliceDb.collection("creatorProfiles").doc("main").collection("followers").doc(ALICE_UID),
    { userId: ALICE_UID, createdAt: new Date(Date.now() - 1000) }
  );
  followBatch.update(aliceDb.collection("creatorProfiles").doc("main"), {
    followersCount: 101,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(followBatch.commit());
});

test("Comments enforce ownership, creatorBadge guard, and safe likes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Regular user cannot spoof creatorBadge = true
  await assertFails(
    aliceDb.collection("videos").doc("v1").collection("comments").doc("c1").set({
      videoId: "v1",
      userId: ALICE_UID,
      authorName: "Alice",
      text: "Fake creator badge",
      likeCount: 0,
      creatorBadge: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid comment succeeds
  await assertSucceeds(
    aliceDb.collection("videos").doc("v1").collection("comments").doc("c1").set({
      videoId: "v1",
      userId: ALICE_UID,
      authorName: "Alice",
      text: "Awesome video!",
      likeCount: 0,
      creatorBadge: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Aligned list query succeeds
  await assertSucceeds(
    bobDb.collection("videos").doc("v1").collection("comments").where("videoId", "==", "v1").get()
  );

  // Bob cannot delete Alice's comment
  await assertFails(
    bobDb.collection("videos").doc("v1").collection("comments").doc("c1").delete()
  );

  // Bob can like Alice's comment (+1)
  await assertSucceeds(
    bobDb.collection("videos").doc("v1").collection("comments").doc("c1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can delete her own comment
  await assertSucceeds(
    aliceDb.collection("videos").doc("v1").collection("comments").doc("c1").delete()
  );
});

test("Playlists keep creator official playlists public and personal playlists private", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Regular user cannot create official creator playlist
  await assertFails(
    aliceDb.collection("playlists").doc("p_bad").set({
      title: "Fake Official",
      description: "Nope",
      ownerUid: ALICE_UID,
      creatorOfficial: true,
      videoIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates her own personal playlist
  await assertSucceeds(
    aliceDb.collection("playlists").doc("p_alice").set({
      title: "Watch Later",
      description: "My queue",
      ownerUid: ALICE_UID,
      creatorOfficial: false,
      videoIds: ["v1"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or delete Alice's personal playlist
  await assertFails(bobDb.collection("playlists").doc("p_alice").get());
  await assertFails(bobDb.collection("playlists").doc("p_alice").delete());

  // Admin creates official playlist visible to all
  await assertSucceeds(
    adminDb.collection("playlists").doc("p_official").set({
      title: "Night Cinema",
      description: "Official picks",
      ownerUid: ADMIN_UID,
      creatorOfficial: true,
      videoIds: ["v1"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("playlists").where("creatorOfficial", "==", true).get()
  );
  await assertSucceeds(
    aliceDb.collection("playlists").where("ownerUid", "==", ALICE_UID).get()
  );
});

test("In-stream adConfig allows signed-in reads and restricts validated writes to Admin", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const validConfig = {
    adsEnabled: true,
    kahfAdsEnabled: true,
    muslimAdsEnabled: true,
    shortsAdInterval: 3,
    longVideoMidRollTimestampsSec: [120, 360],
    adSkipDelaySeconds: 5,
    kahfFeedUrl: "https://ads.example.com/kahf/vast.xml",
    kahfPlacementId: "kahf_shorts_01",
    muslimAdsFeedUrl: "https://ads.example.com/muslim/vast.xml",
    muslimAdsPlacementId: "muslim_midroll_01",
    updatedByUid: ADMIN_UID,
    updatedAt: now,
  };

  // Unauthenticated read denied
  await assertFails(unauthDb.collection("adConfig").doc("main").get());

  // Regular user cannot write adConfig
  await assertFails(
    aliceDb.collection("adConfig").doc("main").set({
      ...validConfig,
      updatedByUid: ALICE_UID,
    })
  );

  // Admin invalid HTTP (non-HTTPS) feed URL denied
  await assertFails(
    adminDb.collection("adConfig").doc("main").set({
      ...validConfig,
      kahfFeedUrl: "http://insecure.example.com/vast.xml",
    })
  );

  // Admin out-of-range interval denied
  await assertFails(
    adminDb.collection("adConfig").doc("main").set({
      ...validConfig,
      shortsAdInterval: 0,
    })
  );

  // Admin valid config write succeeds
  await assertSucceeds(adminDb.collection("adConfig").doc("main").set(validConfig));

  // Signed-in viewer can read active adConfig
  await assertSucceeds(aliceDb.collection("adConfig").doc("main").get());

  // Admin cannot delete adConfig
  await assertFails(adminDb.collection("adConfig").doc("main").delete());
});

test("Console-promoted users/{uid}.isAdmin == true grants Admin rights safely", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Bob starts as regular user (self-escalation on create is denied)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Project owner flips isAdmin = true in Firestore Console (admin SDK bypass)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Now Bob can publish creator videos & edit creatorProfile
  await assertSucceeds(
    bobDb.collection("creatorProfiles").doc("main").set({
      displayName: "Bob Studio",
      bio: "Uploader enabled from Console",
      profileImageKey: "avatar_default",
      followersCount: 0,
      totalLikesCount: 0,
      verified: true,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob still cannot mutate isAdmin via client update
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      isAdmin: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});


