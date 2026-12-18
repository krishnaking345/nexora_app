const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const BOOTSTRAP_ADMIN_EMAIL = "sayamlalharvans@gmail.com";
const OWNER_ADMIN_UID = "owner_admin_001";
const DELEGATED_ADMIN_UID = "delegated_admin_002";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function past(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function future(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function bootstrapAdminDb() {
  return testEnv
    .authenticatedContext(OWNER_ADMIN_UID, {
      email: BOOTSTRAP_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function userDb(uid, email = `${uid}@example.com`) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: true })
    .firestore();
}

async function seedCatalogAndDelegatedAdmin() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = past(10000);
    await db.collection("admins").doc(DELEGATED_ADMIN_UID).set({
      uid: DELEGATED_ADMIN_UID,
      email: "teamadmin@example.com",
      displayName: "Team Admin",
      roleLabel: "Admin",
      grantedByUid: OWNER_ADMIN_UID,
      createdAt: ts,
    });
    await db.collection("categories").doc("movies").set({
      name: "Movies",
      slug: "movies",
      iconKey: "movie",
      accentHex: 0xff0ea5e9,
      sortOrder: 1,
      defaultItem: true,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("categories").doc("draft_cat").set({
      name: "Hidden",
      slug: "hidden",
      iconKey: "star",
      accentHex: 0xff0284c7,
      sortOrder: 9,
      defaultItem: false,
      published: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("websites").doc("jiocinema").set({
      name: "JioCinema",
      description: "Official Indian streaming platform for movies and live sports.",
      url: "https://www.jiocinema.com",
      categoryId: "movies",
      accentHex: 0xff0ea5e9,
      featured: true,
      trending: true,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("websites").doc("hidden_site").set({
      name: "Draft Site",
      description: "Unpublished internal staging website entry for preview.",
      url: "https://example.org",
      categoryId: "movies",
      accentHex: 0xff0ea5e9,
      featured: false,
      trending: false,
      published: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("notifications").doc("notif_live").set({
      title: "Welcome to NEXORA",
      message: "Shared cloud directory is now live with real-time updates.",
      severity: "update",
      active: true,
      createdByUid: OWNER_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("notifications").doc("notif_archived").set({
      title: "Old Notice",
      message: "Archived announcement not visible to regular users.",
      severity: "info",
      active: false,
      createdByUid: OWNER_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("app_settings").doc("global").set({
      appName: "NEXORA",
      tagline: "Explore • Stream • Discover",
      welcomeMessage: "Welcome to NEXORA!",
      announcementBanner: "",
      announcementEnabled: false,
      maintenanceMode: false,
      maintenanceMessage: "Scheduled maintenance in progress.",
      updatedByUid: OWNER_ADMIN_UID,
      updatedAt: ts,
    });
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated client cannot read or write any collection", async () => {
  await seedCatalogAndDelegatedAdmin();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("categories").where("published", "==", true).get());
  await assertFails(db.collection("websites").where("published", "==", true).get());
  await assertFails(db.collection("notifications").where("active", "==", true).get());
  await assertFails(db.collection("app_settings").doc("global").get());
  await assertFails(db.collection("users").get());
  await assertFails(db.collection("admins").get());
  await assertFails(db.collection("activity_logs").get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  await seedCatalogAndDelegatedAdmin();
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: BOOTSTRAP_ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedDb.collection("users").get());
  await assertFails(spoofedDb.collection("activity_logs").get());
  await assertFails(
    spoofedDb.collection("admins").doc("spoof_uid").set({
      uid: "spoof_uid",
      email: BOOTSTRAP_ADMIN_EMAIL,
      displayName: "Spoof",
      roleLabel: "Admin",
      grantedByUid: "spoof_uid",
      createdAt: past(),
    })
  );
});

test("Regular user can read only published catalog/notifications and global settings", async () => {
  await seedCatalogAndDelegatedAdmin();
  const alice = userDb(ALICE_UID);

  // Aligned queries succeed
  await assertSucceeds(alice.collection("categories").where("published", "==", true).get());
  await assertSucceeds(alice.collection("websites").where("published", "==", true).get());
  await assertSucceeds(alice.collection("notifications").where("active", "==", true).get());
  await assertSucceeds(alice.collection("app_settings").doc("global").get());
  await assertSucceeds(alice.collection("websites").doc("jiocinema").get());

  // Unfiltered queries & unpublished docs fail
  await assertFails(alice.collection("categories").get());
  await assertFails(alice.collection("websites").get());
  await assertFails(alice.collection("notifications").get());
  await assertFails(alice.collection("categories").doc("draft_cat").get());
  await assertFails(alice.collection("websites").doc("hidden_site").get());
  await assertFails(alice.collection("notifications").doc("notif_archived").get());
  await assertFails(alice.collection("app_settings").get());
  await assertFails(alice.collection("app_settings").doc("internal").get());
  await assertFails(alice.collection("categories").doc("does_not_exist").get());
  await assertSucceeds(bootstrapAdminDb().collection("categories").doc("does_not_exist").get());
  await assertSucceeds(bootstrapAdminDb().collection("notifications").doc("does_not_exist").get());
});

test("Regular user cannot modify catalog, settings, notifications, admins, or activity logs", async () => {
  await seedCatalogAndDelegatedAdmin();
  const alice = userDb(ALICE_UID);
  const ts = past();

  await assertFails(
    alice.collection("websites").doc("evil").set({
      name: "Evil",
      description: "Unauthorized injection attempt into shared catalog.",
      url: "https://example.com",
      categoryId: "movies",
      accentHex: 0xff0ea5e9,
      featured: true,
      trending: true,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    alice.collection("websites").doc("jiocinema").update({ featured: false, updatedAt: ts })
  );
  await assertFails(
    alice.collection("app_settings").doc("global").update({ maintenanceMode: true, updatedByUid: ALICE_UID, updatedAt: ts })
  );
  await assertFails(
    alice.collection("admins").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      roleLabel: "Admin",
      grantedByUid: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("activity_logs").doc("log_1").set({
      adminUid: ALICE_UID,
      adminEmail: "alice@example.com",
      action: "FORGED",
      targetType: "system",
      targetId: "x",
      summary: "Forged log",
      createdAt: ts,
    })
  );
});

test("User profile lifecycle: create, self-update, block status/adminNotes/id escalation, isolate PII", async () => {
  await seedCatalogAndDelegatedAdmin();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const created = past(10000);

  // Reject ghost `id` field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      id: ALICE_UID,
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      accountStatus: "active",
      totalVisits: 0,
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject creating with adminNotes or suspended status or future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      accountStatus: "active",
      adminNotes: "self note",
      totalVisits: 0,
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      accountStatus: "suspended",
      totalVisits: 0,
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      accountStatus: "active",
      totalVisits: 0,
      lastActiveAt: created,
      createdAt: future(),
      updatedAt: created,
    })
  );

  // Valid create
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      accountStatus: "active",
      totalVisits: 0,
      lastActiveAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial self-update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice K.",
      totalVisits: 2,
      lastActiveAt: past(),
      updatedAt: past(),
    })
  );

  // Cannot mutate createdAt, accountStatus, adminNotes, or decrement totalVisits
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ createdAt: past(), updatedAt: past() })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ accountStatus: "suspended", updatedAt: past() })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ adminNotes: "VIP", updatedAt: past() })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ totalVisits: 1, updatedAt: past() })
  );

  // Bob cannot read Alice's profile or list users
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());
  await assertFails(alice.collection("users").get());

  // User cannot delete own doc
  await assertFails(alice.collection("users").doc(ALICE_UID).delete());
});

test("User favourites and visits are strictly isolated to owner (readable by admin)", async () => {
  await seedCatalogAndDelegatedAdmin();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const admin = bootstrapAdminDb();
  const ts = past(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("favourites").doc("jiocinema").set({
      websiteId: "jiocinema",
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("favourites").doc("nonexistent").set({
      websiteId: "nonexistent",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("visits").doc("jiocinema").set({
      websiteId: "jiocinema",
      visitCount: 1,
      lastVisitedAt: ts,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("visits").doc("jiocinema").update({
      visitCount: 2,
      lastVisitedAt: past(),
    })
  );

  // Bob cannot read or modify Alice's subcollections
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favourites").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("visits").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favourites").doc("jiocinema").delete());

  // Admin can inspect Alice's favourites & visits in User Details
  await assertSucceeds(admin.collection("users").doc(ALICE_UID).collection("favourites").get());
  await assertSucceeds(admin.collection("users").doc(ALICE_UID).collection("visits").get());
  // Admin cannot delete user's favourite
  await assertFails(admin.collection("users").doc(ALICE_UID).collection("favourites").doc("jiocinema").delete());
});

test("Bootstrap & delegated admins can manage catalog, users, notifications, settings, logs, and batch seed", async () => {
  await seedCatalogAndDelegatedAdmin();
  const owner = bootstrapAdminDb();
  const delegated = userDb(DELEGATED_ADMIN_UID, "teamadmin@example.com");
  const ts = past(5000);

  // Seed Alice profile
  await assertSucceeds(
    userDb(ALICE_UID).collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      accountStatus: "active",
      totalVisits: 0,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin lists all users & unpublished content
  await assertSucceeds(owner.collection("users").get());
  await assertSucceeds(delegated.collection("categories").get());
  await assertSucceeds(delegated.collection("websites").get());
  await assertSucceeds(delegated.collection("notifications").get());

  // Admin suspends Alice and adds notes, but cannot overwrite Alice's email
  await assertSucceeds(
    owner.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      adminNotes: "Flagged for policy review",
      updatedAt: past(),
    })
  );
  await assertFails(
    owner.collection("users").doc(ALICE_UID).update({
      email: "hijacked@example.com",
      updatedAt: past(),
    })
  );

  // Batch create category + website atomically using existsAfter
  const batch = owner.batch();
  batch.set(owner.collection("categories").doc("tech"), {
    name: "Technology",
    slug: "technology",
    iconKey: "memory",
    accentHex: 0xff0369a1,
    sortOrder: 2,
    defaultItem: true,
    published: true,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(owner.collection("websites").doc("github"), {
    name: "GitHub",
    description: "Global developer platform for open-source hosting and code review.",
    url: "https://github.com",
    categoryId: "tech",
    accentHex: 0xff0284c7,
    featured: true,
    trending: true,
    published: true,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Reject HTTP (non-HTTPS) website URL and orphaned categoryId
  await assertFails(
    owner.collection("websites").doc("bad_http").set({
      name: "Insecure",
      description: "Plain HTTP URL must be rejected by rules.",
      url: "http://example.com",
      categoryId: "tech",
      accentHex: 0xff0284c7,
      featured: false,
      trending: false,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    owner.collection("websites").doc("orphan").set({
      name: "Orphan",
      description: "Missing category must be rejected by rules.",
      url: "https://example.com",
      categoryId: "missing_cat",
      accentHex: 0xff0284c7,
      featured: false,
      trending: false,
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Notifications CRUD
  await assertSucceeds(
    delegated.collection("notifications").doc("n2").set({
      title: "Maintenance Window",
      message: "Brief upgrade scheduled for Sunday 02:00 UTC.",
      severity: "alert",
      active: true,
      createdByUid: DELEGATED_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    delegated.collection("notifications").doc("n2").update({
      active: false,
      updatedAt: past(),
    })
  );

  // Global settings update succeeds; delete fails
  await assertSucceeds(
    owner.collection("app_settings").doc("global").update({
      announcementBanner: "New platforms added!",
      announcementEnabled: true,
      updatedByUid: OWNER_ADMIN_UID,
      updatedAt: past(),
    })
  );
  await assertFails(owner.collection("app_settings").doc("global").delete());

  // Activity logs are append-only (immutable)
  await assertSucceeds(
    owner.collection("activity_logs").doc("log_a").set({
      adminUid: OWNER_ADMIN_UID,
      adminEmail: BOOTSTRAP_ADMIN_EMAIL,
      action: "SETTINGS_UPDATED",
      targetType: "settings",
      targetId: "global",
      summary: "Enabled announcement banner",
      createdAt: ts,
    })
  );
  await assertSucceeds(owner.collection("activity_logs").orderBy("createdAt", "desc").limit(50).get());
  await assertFails(owner.collection("activity_logs").doc("log_a").update({ summary: "Tampered" }));
  await assertFails(owner.collection("activity_logs").doc("log_a").delete());

  // Admin cannot self-delete; owner can grant & revoke another admin
  await assertFails(owner.collection("admins").doc(OWNER_ADMIN_UID).delete());
  await assertSucceeds(
    owner.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob",
      roleLabel: "Moderator",
      grantedByUid: OWNER_ADMIN_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(owner.collection("admins").doc(BOB_UID).delete());
});
