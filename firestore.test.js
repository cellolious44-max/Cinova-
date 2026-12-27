const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner_1";
const ADMIN_EMAIL = "cellolious44@gmail.com";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

function unverifiedAdminSpoofContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 86400000) {
  return new Date(Date.now() + msAhead);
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

test("Unauthenticated users cannot read or write any Cinova collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("movies").where("published", "==", true).get());
  await assertFails(db.collection("subscription_plans").where("active", "==", true).get());
  await assertFails(db.collection("cinova_accounts").doc("alice").get());
  await assertFails(db.collection("payment_requests").get());
});

test("User registration enforces non-reserved username, USER role, NONE status, and blocks self-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  // Valid user registration
  await assertSucceeds(
    aliceDb.collection("cinova_accounts").doc("alice_np").set({
      username: "Alice_NP",
      usernameLower: "alice_np",
      ownerUid: ALICE_UID,
      role: "USER",
      passwordHash: "a".repeat(44),
      passwordSalt: "b".repeat(24),
      hashIterations: 100000,
      mustChangePassword: false,
      subscriptionStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reserved admin username rejected for regular user
  await assertFails(
    aliceDb.collection("cinova_accounts").doc("cinovaadmin").set({
      username: "cinovaadmin",
      usernameLower: "cinovaadmin",
      ownerUid: ALICE_UID,
      role: "USER",
      passwordHash: "a".repeat(44),
      passwordSalt: "b".repeat(24),
      hashIterations: 100000,
      mustChangePassword: false,
      subscriptionStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-assigned ADMIN role rejected
  await assertFails(
    aliceDb.collection("cinova_accounts").doc("hacker").set({
      username: "hacker",
      usernameLower: "hacker",
      ownerUid: ALICE_UID,
      role: "ADMIN",
      passwordHash: "a".repeat(44),
      passwordSalt: "b".repeat(24),
      hashIterations: 100000,
      mustChangePassword: false,
      subscriptionStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-assigned ACTIVE subscription rejected
  await assertFails(
    aliceDb.collection("cinova_accounts").doc("freeloader").set({
      username: "freeloader",
      usernameLower: "freeloader",
      ownerUid: ALICE_UID,
      role: "USER",
      passwordHash: "a".repeat(44),
      passwordSalt: "b".repeat(24),
      hashIterations: 100000,
      mustChangePassword: false,
      subscriptionStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered member list rejected for regular user, allowed for verified admin
  await assertFails(aliceDb.collection("cinova_accounts").get());
  await assertSucceeds(adminContext().firestore().collection("cinova_accounts").get());
});

test("Email spoofing with email_verified=false is denied admin access", async () => {
  const spoofDb = unverifiedAdminSpoofContext().firestore();
  await assertFails(spoofDb.collection("cinova_accounts").get());
  await assertFails(
    spoofDb.collection("movies").doc("m1").set({
      title: "Spoof",
      description: "Bad",
      releaseYear: 2025,
      genre: "Drama",
      duration: "2h",
      published: true,
      featured: false,
      createdByUid: "spoof_uid",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Single-device session updates allowed without letting user alter subscription or role", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("cinova_accounts").doc("alice_np").set({
      username: "Alice_NP",
      usernameLower: "alice_np",
      ownerUid: ALICE_UID,
      role: "USER",
      passwordHash: "a".repeat(44),
      passwordSalt: "b".repeat(24),
      hashIterations: 100000,
      mustChangePassword: false,
      subscriptionStatus: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid session claim
  await assertSucceeds(
    aliceDb.collection("cinova_accounts").doc("alice_np").update({
      activeSessionId: "sess_1",
      activeDeviceId: "dev_12345678",
      activeDeviceName: "Pixel 9",
      sessionExpiresAt: futureDate(),
      lastHeartbeatAt: now,
      updatedAt: now,
    })
  );

  // User cannot escalate subscriptionStatus during session update
  await assertFails(
    aliceDb.collection("cinova_accounts").doc("alice_np").update({
      activeSessionId: "sess_2",
      subscriptionStatus: "ACTIVE",
      updatedAt: now,
    })
  );
});

test("Admin creates movies; users only list published movies", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    adminDb.collection("movies").doc("mov_pub").set({
      title: "Himalaya Horizon",
      description: "Epic drama in Mustang.",
      releaseYear: 2025,
      genre: "Drama",
      duration: "2h 10m",
      rating: "8.9",
      posterUrl: "",
      posterAssetId: "",
      backdropUrl: "",
      backdropAssetId: "",
      videoUrl: "https://example.com/stream.m3u8",
      videoStoragePath: "movies/mov_pub/video_123.mp4",
      videoFileName: "himalaya_horizon.mp4",
      videoSizeBytes: 524288000,
      published: true,
      featured: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("movies").doc("mov_bad_size").set({
      title: "Bad Size",
      description: "Invalid negative size.",
      releaseYear: 2025,
      genre: "Drama",
      duration: "2h",
      videoSizeBytes: -10,
      published: false,
      featured: false,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("movies").doc("mov_draft").set({
      title: "Secret Draft",
      description: "Unpublished.",
      releaseYear: 2025,
      genre: "Thriller",
      duration: "1h 50m",
      published: false,
      featured: false,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("movies").where("published", "==", true).get());
  await assertFails(aliceDb.collection("movies").get());
  await assertFails(aliceDb.collection("movies").doc("mov_draft").get());
  await assertFails(aliceDb.collection("movies").doc("mov_pub").delete());
});

test("Admin creates series with episodes & merge flag; users only read published series", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    adminDb.collection("series").doc("ser_pub").set({
      title: "Mustang Chronicles",
      description: "Multi-season adventure.",
      releaseYear: 2025,
      genre: "Drama",
      rating: "9.1",
      posterUrl: "",
      posterAssetId: "",
      backdropUrl: "",
      backdropAssetId: "",
      mergeIntoSingleVideo: true,
      mergedVideoUrl: "https://example.com/merged.mp4",
      mergedVideoStoragePath: "series/ser_pub/merged_123.mp4",
      mergedVideoFileName: "mustang_merged.mp4",
      mergedVideoSizeBytes: 1048576000,
      episodes: [
        {
          id: "ep_1",
          seasonNumber: 1,
          episodeNumber: 1,
          title: "Pilot",
          description: "Start of journey.",
          duration: "45m",
          videoUrl: "",
          videoStoragePath: "",
          videoFileName: "",
          videoSizeBytes: 0,
          chapterStartMs: 0,
        },
      ],
      published: true,
      featured: true,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("series").doc("ser_draft").set({
      title: "Draft Series",
      description: "Hidden draft.",
      releaseYear: 2025,
      genre: "Thriller",
      mergeIntoSingleVideo: false,
      episodes: [],
      published: false,
      featured: false,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject negative mergedVideoSizeBytes
  await assertFails(
    adminDb.collection("series").doc("ser_bad").set({
      title: "Bad Size Series",
      description: "Invalid.",
      releaseYear: 2025,
      genre: "Drama",
      mergeIntoSingleVideo: true,
      mergedVideoSizeBytes: -5,
      episodes: [],
      published: false,
      featured: false,
      createdByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Users only read published series and cannot modify/delete
  await assertSucceeds(aliceDb.collection("series").where("published", "==", true).get());
  await assertFails(aliceDb.collection("series").get());
  await assertFails(aliceDb.collection("series").doc("ser_draft").get());
  await assertFails(aliceDb.collection("series").doc("ser_pub").delete());
});

test("Subscription plan tier rules enforce exact non-overlapping NPR boundaries", async () => {
  const adminDb = adminContext().firestore();
  const now = pastDate();

  const base = {
    durationAmount: 1,
    durationUnit: "MONTHS",
    description: "Unlimited HD streaming",
    paymentInstructions: "Scan QR via eSewa",
    active: true,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(adminDb.collection("subscription_plans").doc("p_norm").set({ ...base, name: "Normal", priceNpr: 500, tier: "NORMAL" }));
  await assertSucceeds(adminDb.collection("subscription_plans").doc("p_silv").set({ ...base, name: "Silver", priceNpr: 1000, tier: "SILVER" }));
  await assertSucceeds(adminDb.collection("subscription_plans").doc("p_gold").set({ ...base, name: "Golden", priceNpr: 3500, tier: "GOLDEN" }));

  // Mismatched tier rejected
  await assertFails(adminDb.collection("subscription_plans").doc("p_bad").set({ ...base, name: "Bad", priceNpr: 501, tier: "NORMAL" }));
  await assertFails(adminDb.collection("subscription_plans").doc("p_bad2").set({ ...base, name: "Bad2", priceNpr: 1001, tier: "SILVER" }));
});

test("Payment screenshots are strictly private to owner and admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const now = pastDate();

  // Seed plan
  await assertSucceeds(
    adminDb.collection("subscription_plans").doc("plan_1").set({
      name: "1 Month",
      priceNpr: 499,
      durationAmount: 1,
      durationUnit: "MONTHS",
      tier: "NORMAL",
      description: "Full access",
      paymentInstructions: "Scan eSewa QR",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice uploads private screenshot
  await assertSucceeds(
    aliceDb.collection("private_media").doc("pay_alice_1").set({
      ownerUid: ALICE_UID,
      usernameLower: "alice_np",
      base64Data: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAAB",
      mimeType: "image/jpeg",
      createdAt: now,
    })
  );

  // Bob CANNOT view Alice's private screenshot
  await assertFails(bobDb.collection("private_media").doc("pay_alice_1").get());
  await assertFails(bobDb.collection("private_media").where("ownerUid", "==", ALICE_UID).get());

  // Alice & Admin CAN view it
  await assertSucceeds(aliceDb.collection("private_media").doc("pay_alice_1").get());
  await assertSucceeds(adminDb.collection("private_media").doc("pay_alice_1").get());

  // Alice submits pending payment request
  await assertSucceeds(
    aliceDb.collection("payment_requests").doc("req_1").set({
      usernameLower: "alice_np",
      username: "Alice_NP",
      ownerUid: ALICE_UID,
      planId: "plan_1",
      planName: "1 Month",
      planTier: "NORMAL",
      planPriceNpr: 499,
      durationAmount: 1,
      durationUnit: "MONTHS",
      screenshotAssetId: "pay_alice_1",
      status: "PENDING",
      submittedAt: now,
      updatedAt: now,
    })
  );

  // Alice CANNOT approve her own request
  await assertFails(
    aliceDb.collection("payment_requests").doc("req_1").update({
      status: "APPROVED",
      updatedAt: now,
    })
  );

  // Admin CAN approve PENDING request; duplicate re-transition rejected
  await assertSucceeds(
    adminDb.collection("payment_requests").doc("req_1").update({
      status: "APPROVED",
      reviewedBy: "cinovaadmin",
      reviewedAt: now,
      approvedStartAt: now,
      approvedExpiresAt: futureDate(),
      updatedAt: now,
    })
  );
  await assertFails(
    adminDb.collection("payment_requests").doc("req_1").update({
      status: "REJECTED",
      updatedAt: now,
    })
  );
});

test("Verified owner can bootstrap cinovaadmin, rotate session, and create device_sessions record", async () => {
  const ownerDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();
  const exp = futureDate(7 * 86400000);

  await assertSucceeds(
    ownerDb.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      usernameLower: "cinovaadmin",
      grantedByUid: ADMIN_UID,
      createdAt: now,
    })
  );

  await assertSucceeds(
    ownerDb.collection("cinova_accounts").doc("cinovaadmin").set({
      username: "cinovaadmin",
      usernameLower: "cinovaadmin",
      ownerUid: ADMIN_UID,
      role: "ADMIN",
      passwordHash: "DhILNrVysEt6RapwJgXNN2xgLa5Cx09kr1JKQsKqMk4=",
      passwordSalt: "op0QyhUypJq3ZeHd2Qy9fw==",
      hashIterations: 100000,
      mustChangePassword: true,
      subscriptionStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin logs in on device 1
  await assertSucceeds(
    ownerDb.collection("cinova_accounts").doc("cinovaadmin").update({
      activeSessionId: "sess_admin_dev1",
      activeDeviceId: "dev_admin_device_1",
      activeDeviceName: "Android Phone",
      sessionExpiresAt: exp,
      lastHeartbeatAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("device_sessions").doc("sess_admin_dev1").set({
      usernameLower: "cinovaadmin",
      ownerUid: ADMIN_UID,
      deviceId: "dev_admin_device_1",
      deviceName: "Android Phone",
      status: "ACTIVE",
      createdAt: now,
      expiresAt: exp,
      lastSeenAt: now,
    })
  );

  // Admin rotates session to device 2 without lockout
  await assertSucceeds(
    ownerDb.collection("cinova_accounts").doc("cinovaadmin").update({
      activeSessionId: "sess_admin_dev2",
      activeDeviceId: "dev_admin_device_2",
      activeDeviceName: "Tablet",
      sessionExpiresAt: exp,
      lastHeartbeatAt: now,
      updatedAt: now,
    })
  );

  // Non-owner remains denied access to admin lists
  await assertFails(aliceDb.collection("cinova_accounts").get());
  await assertFails(aliceDb.collection("admin_audit_logs").get());
});

