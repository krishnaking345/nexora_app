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
const DELEGATED_SUPER_UID = "delegated_super_002";
const FULL_ADMIN_UID = "full_admin_003";
const CONTENT_MOD_UID = "content_mod_004";
const LEGACY_ADMIN_UID = "legacy_admin_005";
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

async function seedCatalogAndStaff() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = past(10000);

    await db.collection("admins").doc(DELEGATED_SUPER_UID).set({
      uid: DELEGATED_SUPER_UID,
      email: "super2@example.com",
      displayName: "Second Super",
      role: "super_admin",
      roleLabel: "Super Admin",
      permissions: ["manage_users", "manage_content", "manage_notifications", "manage_settings", "view_logs", "manage_admins"],
      grantedByUid: OWNER_ADMIN_UID,
      createdAt: ts,
    });
    await db.collection("admins").doc(FULL_ADMIN_UID).set({
      uid: FULL_ADMIN_UID,
      email: "teamadmin@example.com",
      displayName: "Team Admin",
      role: "admin",
      roleLabel: "Admin",
      permissions: ["manage_users", "manage_content", "manage_notifications", "manage_settings", "view_logs"],
      grantedByUid: OWNER_ADMIN_UID,
      createdAt: ts,
    });
    await db.collection("admins").doc(CONTENT_MOD_UID).set({
      uid: CONTENT_MOD_UID,
      email: "moderator@example.com",
      displayName: "Content Mod",
      role: "moderator",
      roleLabel: "Moderator",
      permissions: ["manage_content"],
      grantedByUid: OWNER_ADMIN_UID,
      createdAt: ts,
    });
    // Legacy record without `role` or `permissions`
    await db.collection("admins").doc(LEGACY_ADMIN_UID).set({
      uid: LEGACY_ADMIN_UID,
      email: "legacy@example.com",
      displayName: "Legacy Admin",
      roleLabel: "Admin",
      grantedByUid: OWNER_ADMIN_UID,
      createdAt: ts,
    });

    await db.collection("users").doc(OWNER_ADMIN_UID).set({
      uid: OWNER_ADMIN_UID,
      displayName: "Founder",
      email: BOOTSTRAP_ADMIN_EMAIL,
      accountStatus: "active",
      totalVisits: 1,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(FULL_ADMIN_UID).set({
      uid: FULL_ADMIN_UID,
      displayName: "Team Admin",
      email: "teamadmin@example.com",
      accountStatus: "active",
      totalVisits: 1,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(CONTENT_MOD_UID).set({
      uid: CONTENT_MOD_UID,
      displayName: "Content Mod",
      email: "moderator@example.com",
      accountStatus: "active",
      totalVisits: 1,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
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
  await seedCatalogAndStaff();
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
  await seedCatalogAndStaff();
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: BOOTSTRAP_ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedDb.collection("users").get());
  await assertFails(spoofedDb.collection("admins").get());
  await assertFails(spoofedDb.collection("activity_logs").get());
});

test("Regular user can read only published catalog/notifications and global settings", async () => {
  await seedCatalogAndStaff();
  const alice = userDb(ALICE_UID);

  await assertSucceeds(alice.collection("categories").where("published", "==", true).get());
  await assertSucceeds(alice.collection("websites").where("published", "==", true).get());
  await assertSucceeds(alice.collection("notifications").where("active", "==", true).get());
  await assertSucceeds(alice.collection("app_settings").doc("global").get());
  await assertSucceeds(alice.collection("websites").doc("jiocinema").get());
  await assertSucceeds(alice.collection("admins").doc(ALICE_UID).get()); // own missing check succeeds

  await assertFails(alice.collection("categories").get());
  await assertFails(alice.collection("websites").get());
  await assertFails(alice.collection("notifications").get());
  await assertFails(alice.collection("categories").doc("draft_cat").get());
  await assertFails(alice.collection("websites").doc("hidden_site").get());
  await assertFails(alice.collection("notifications").doc("notif_archived").get());
  await assertFails(alice.collection("app_settings").get());
  await assertFails(alice.collection("admins").doc(FULL_ADMIN_UID).get());
  await assertFails(alice.collection("admins").get());
  await assertFails(alice.collection("categories").doc("does_not_exist").get());
  await assertSucceeds(bootstrapAdminDb().collection("categories").doc("does_not_exist").get());
});

test("NO client (not even Super Admin) can write /admins directly or forge role-change audit logs", async () => {
  await seedCatalogAndStaff();
  const ts = past();
  const owner = bootstrapAdminDb();
  const super2 = userDb(DELEGATED_SUPER_UID, "super2@example.com");
  const admin = userDb(FULL_ADMIN_UID, "teamadmin@example.com");
  const mod = userDb(CONTENT_MOD_UID, "moderator@example.com");
  const legacy = userDb(LEGACY_ADMIN_UID, "legacy@example.com");
  const alice = userDb(ALICE_UID);

  for (const [uid, db] of [
    [OWNER_ADMIN_UID, owner],
    [DELEGATED_SUPER_UID, super2],
    [FULL_ADMIN_UID, admin],
    [CONTENT_MOD_UID, mod],
    [LEGACY_ADMIN_UID, legacy],
    [ALICE_UID, alice],
  ]) {
    await assertFails(
      db.collection("admins").doc(BOB_UID).set({
        uid: BOB_UID,
        email: "bob@example.com",
        displayName: "Bob",
        role: "admin",
        roleLabel: "Admin",
        permissions: ["manage_content"],
        grantedByUid: uid,
        createdAt: ts,
      })
    );
    await assertFails(
      db.collection("admins").doc(CONTENT_MOD_UID).update({ role: "super_admin" })
    );
    await assertFails(
      db.collection("admins").doc(CONTENT_MOD_UID).delete()
    );
    // Cannot forge role-change audit log
    await assertFails(
      db.collection("activity_logs").doc(`forged_${uid}`).set({
        adminUid: uid,
        adminEmail: "x@example.com",
        action: "ROLE_PROMOTED",
        targetType: "admin",
        targetId: BOB_UID,
        summary: "Forged promotion",
        createdAt: ts,
      })
    );
  }

  // Only Super Admins can list /admins or get another admin's record
  await assertSucceeds(owner.collection("admins").get());
  await assertSucceeds(super2.collection("admins").get());
  await assertFails(admin.collection("admins").get());
  await assertFails(admin.collection("admins").doc(CONTENT_MOD_UID).get());
  await assertFails(mod.collection("admins").get());
  await assertFails(legacy.collection("admins").get());
  // Each staff member can still read their own /admins/{uid}
  await assertSucceeds(admin.collection("admins").doc(FULL_ADMIN_UID).get());
  await assertSucceeds(mod.collection("admins").doc(CONTENT_MOD_UID).get());
  await assertSucceeds(legacy.collection("admins").doc(LEGACY_ADMIN_UID).get());
});

test("Granular RBAC permissions enforce least privilege for Moderator, Admin, Legacy Admin, and Super Admin", async () => {
  await seedCatalogAndStaff();
  const ts = past();
  const owner = bootstrapAdminDb();
  const admin = userDb(FULL_ADMIN_UID, "teamadmin@example.com");
  const mod = userDb(CONTENT_MOD_UID, "moderator@example.com");
  const legacy = userDb(LEGACY_ADMIN_UID, "legacy@example.com");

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

  // Content-only moderator CAN read catalog & update website, write website log
  await assertSucceeds(mod.collection("websites").get());
  await assertSucceeds(mod.collection("websites").doc("jiocinema").update({ featured: false, updatedAt: past() }));
  await assertSucceeds(
    mod.collection("activity_logs").doc("mod_log").set({
      adminUid: CONTENT_MOD_UID,
      adminEmail: "moderator@example.com",
      adminRole: "moderator",
      action: "WEBSITE_FEATURED",
      targetType: "website",
      targetId: "jiocinema",
      summary: "Unfeatured JioCinema",
      createdAt: ts,
    })
  );

  // Content-only moderator CANNOT list users, suspend users, manage notifications, edit settings, or view logs
  await assertFails(mod.collection("users").get());
  await assertFails(mod.collection("users").doc(ALICE_UID).update({ accountStatus: "suspended", updatedAt: past() }));
  await assertFails(mod.collection("notifications").doc("notif_live").update({ active: false, updatedAt: past() }));
  await assertFails(mod.collection("app_settings").doc("global").update({ maintenanceMode: true, updatedByUid: CONTENT_MOD_UID, updatedAt: past() }));
  await assertFails(mod.collection("activity_logs").get());

  // Full Admin CAN manage regular user, notifications, settings, logs — CANNOT suspend staff, owner, or self
  await assertSucceeds(admin.collection("users").get());
  await assertSucceeds(admin.collection("users").doc(ALICE_UID).update({ accountStatus: "suspended", adminNotes: "Review", updatedAt: past() }));
  await assertFails(admin.collection("users").doc(CONTENT_MOD_UID).update({ accountStatus: "suspended", updatedAt: past() }));
  await assertFails(admin.collection("users").doc(OWNER_ADMIN_UID).update({ accountStatus: "suspended", updatedAt: past() }));
  await assertFails(admin.collection("users").doc(FULL_ADMIN_UID).update({ accountStatus: "suspended", updatedAt: past() }));
  await assertSucceeds(admin.collection("notifications").doc("notif_live").update({ active: false, updatedAt: past() }));
  await assertSucceeds(admin.collection("app_settings").doc("global").update({ announcementEnabled: true, updatedByUid: FULL_ADMIN_UID, updatedAt: past() }));
  await assertSucceeds(admin.collection("activity_logs").get());

  // Super Admin CAN suspend non-owner staff, CANNOT suspend self
  await assertSucceeds(owner.collection("users").doc(CONTENT_MOD_UID).update({ accountStatus: "suspended", updatedAt: past() }));
  await assertFails(owner.collection("users").doc(OWNER_ADMIN_UID).update({ accountStatus: "suspended", updatedAt: past() }));

  // Legacy admin keeps normal admin permissions (not super_admin)
  await assertSucceeds(legacy.collection("users").get());
  await assertSucceeds(legacy.collection("websites").doc("jiocinema").update({ trending: false, updatedAt: past() }));
  await assertFails(legacy.collection("admins").get());

  // Tampered client activity log with role metadata rejected
  await assertFails(
    admin.collection("activity_logs").doc("bad_meta").set({
      adminUid: FULL_ADMIN_UID,
      adminEmail: "teamadmin@example.com",
      action: "WEBSITE_UPDATED",
      targetType: "website",
      targetId: "jiocinema",
      previousRole: "user",
      summary: "Sneaky role field",
      createdAt: ts,
    })
  );
  // Activity logs are immutable
  await assertFails(owner.collection("activity_logs").doc("mod_log").update({ summary: "Edited" }));
  await assertFails(owner.collection("activity_logs").doc("mod_log").delete());
});

test("User profile lifecycle: create, self-update, block status/role/id escalation, isolate PII", async () => {
  await seedCatalogAndStaff();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const created = past(10000);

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
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "super_admin",
      accountStatus: "active",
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
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice K.",
      totalVisits: 2,
      lastActiveAt: past(),
      updatedAt: past(),
    })
  );
  await assertFails(alice.collection("users").doc(ALICE_UID).update({ accountStatus: "suspended", updatedAt: past() }));
  await assertFails(alice.collection("users").doc(ALICE_UID).update({ adminNotes: "VIP", updatedAt: past() }));
  await assertFails(alice.collection("users").doc(ALICE_UID).update({ totalVisits: 1, updatedAt: past() }));
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(alice.collection("users").get());
  await assertFails(alice.collection("users").doc(ALICE_UID).delete());
});

test("User favourites and visits stay isolated to owner; batch category+website seed works", async () => {
  await seedCatalogAndStaff();
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const owner = bootstrapAdminDb();
  const ts = past(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("favourites").doc("jiocinema").set({
      websiteId: "jiocinema",
      createdAt: ts,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("favourites").doc("missing").set({
      websiteId: "missing",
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
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favourites").get());
  await assertSucceeds(owner.collection("users").doc(ALICE_UID).collection("favourites").get());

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
});

test("App updates enforce strict GitHub APK URLs, manage_settings RBAC, and server-only delivery stats", async () => {
  await seedCatalogAndStaff();
  const ts = past(5000);
  const anon = testEnv.unauthenticatedContext().firestore();
  const alice = userDb(ALICE_UID);
  const mod = userDb(CONTENT_MOD_UID, "moderator@example.com");
  const admin = userDb(FULL_ADMIN_UID, "teamadmin@example.com");
  const owner = bootstrapAdminDb();

  const validApkUrl = "https://github.com/nexora-org/nexora-android/releases/download/v1.1.0/nexora-v1.1.0.apk";
  const latestApkUrl = "https://github.com/nexora-org/nexora-android/releases/latest/download/nexora.apk";

  // Seed one active update (with server-written delivery stats) and one inactive draft
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("app_updates").doc("rel_active").set({
      versionName: "1.1.0",
      versionCode: 2,
      releaseNotes: "Performance improvements and security updates.",
      downloadUrl: validApkUrl,
      releaseDate: ts,
      updateType: "important",
      isActive: true,
      createdByUid: OWNER_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
      notificationTargetCount: 10,
      notificationSentCount: 9,
      notificationFailureCount: 1,
      invalidTokensRemoved: 0,
      dispatchCount: 1,
      lastNotifiedAt: ts,
      lastNotifiedByUid: OWNER_ADMIN_UID,
      lastNotifiedByEmail: BOOTSTRAP_ADMIN_EMAIL,
    });
    await db.collection("app_updates").doc("rel_draft").set({
      versionName: "1.2.0",
      versionCode: 3,
      releaseNotes: "Upcoming staging build draft.",
      downloadUrl: latestApkUrl,
      releaseDate: ts,
      updateType: "normal",
      isActive: false,
      createdByUid: OWNER_ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Unauthenticated cannot read
  await assertFails(anon.collection("app_updates").where("isActive", "==", true).get());
  await assertFails(anon.collection("app_updates").doc("rel_active").get());

  // Regular user can read ONLY active updates
  await assertSucceeds(alice.collection("app_updates").where("isActive", "==", true).get());
  await assertSucceeds(alice.collection("app_updates").doc("rel_active").get());
  await assertFails(alice.collection("app_updates").get());
  await assertFails(alice.collection("app_updates").doc("rel_draft").get());

  const makePayload = (uid, overrides = {}) => ({
    versionName: "1.3.0",
    versionCode: 4,
    releaseNotes: "Added new discovery improvements and bug fixes.",
    downloadUrl: validApkUrl,
    releaseDate: ts,
    updateType: "normal",
    isActive: true,
    createdByUid: uid,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  });

  // Regular user and content-only moderator cannot create/update/delete updates
  await assertFails(alice.collection("app_updates").doc("u1").set(makePayload(ALICE_UID)));
  await assertFails(mod.collection("app_updates").doc("u2").set(makePayload(CONTENT_MOD_UID)));
  await assertFails(mod.collection("app_updates").doc("rel_active").update({ isActive: false, updatedAt: past() }));
  await assertFails(mod.collection("app_updates").doc("rel_draft").delete());

  // Invalid download URLs rejected even for Super Admin
  for (const badUrl of [
    "http://github.com/nexora-org/nexora/releases/download/v1.0/app.apk",
    "https://evil.example.com/nexora-org/nexora/releases/download/v1.0/app.apk",
    "https://github.com/nexora-org/nexora/releases/download/v1.0/app.zip",
    "https://github.com/nexora-org/nexora/releases/download/v1.0/app.apk?token=abc",
    "https://github.com/nexora-org/nexora/releases/download/../app.apk",
    "https://github.com/nexora-org/nexora/releases/download/v1.0/%2e%2e/app.apk",
    "https://github.com/nexora-org/nexora/raw/main/app.apk",
  ]) {
    await assertFails(owner.collection("app_updates").doc("bad_url").set(makePayload(OWNER_ADMIN_UID, { downloadUrl: badUrl })));
  }

  // Invalid updateType / versionCode / forged delivery stats rejected
  await assertFails(owner.collection("app_updates").doc("bad_type").set(makePayload(OWNER_ADMIN_UID, { updateType: "forced" })));
  await assertFails(owner.collection("app_updates").doc("bad_code").set(makePayload(OWNER_ADMIN_UID, { versionCode: 0 })));
  await assertFails(owner.collection("app_updates").doc("forged_stats").set(makePayload(OWNER_ADMIN_UID, { notificationSentCount: 999 })));

  // Valid create by Super Admin and admin with manage_settings succeeds
  await assertSucceeds(owner.collection("app_updates").doc("rel_new").set(makePayload(OWNER_ADMIN_UID, { downloadUrl: latestApkUrl, updateType: "critical" })));
  await assertSucceeds(admin.collection("app_updates").doc("rel_admin").set(makePayload(FULL_ADMIN_UID, { versionName: "1.3.1", versionCode: 5 })));

  // Updating release metadata on an already-notified release preserves server stats and succeeds
  await assertSucceeds(owner.collection("app_updates").doc("rel_active").update({ isActive: false, updatedAt: past() }));
  // Mutating server-only delivery stats from client SDK is strictly rejected
  await assertFails(owner.collection("app_updates").doc("rel_active").update({ notificationSentCount: 500, updatedAt: past() }));
  await assertFails(owner.collection("app_updates").doc("rel_active").update({ dispatchCount: 2, updatedAt: past() }));
  await assertFails(owner.collection("app_updates").doc("rel_active").update({ lastNotifiedAt: past(), updatedAt: past() }));
  await assertFails(owner.collection("app_updates").doc("rel_active").update({ releaseDate: past(), updatedAt: past() }));

  // Client can write app_update CRUD log, but CANNOT forge UPDATE_NOTIFICATION_SENT
  await assertSucceeds(
    owner.collection("activity_logs").doc("upd_created").set({
      adminUid: OWNER_ADMIN_UID,
      adminEmail: BOOTSTRAP_ADMIN_EMAIL,
      adminRole: "super_admin",
      action: "UPDATE_CREATED",
      targetType: "app_update",
      targetId: "rel_new",
      summary: "Published v1.3.0 (build 4)",
      createdAt: ts,
    })
  );
  await assertFails(
    owner.collection("activity_logs").doc("forged_push").set({
      adminUid: OWNER_ADMIN_UID,
      adminEmail: BOOTSTRAP_ADMIN_EMAIL,
      adminRole: "super_admin",
      action: "UPDATE_NOTIFICATION_SENT",
      targetType: "app_update",
      targetId: "rel_new",
      summary: "Forged push broadcast",
      createdAt: ts,
    })
  );

  // Admin with manage_settings can delete
  await assertSucceeds(admin.collection("app_updates").doc("rel_draft").delete());
});

test("FCM device_tokens are strictly isolated to the owning user (even Super Admins cannot read/write)", async () => {
  await seedCatalogAndStaff();
  const ts = past(5000);
  const alice = userDb(ALICE_UID);
  const bob = userDb(BOB_UID);
  const owner = bootstrapAdminDb();
  const tokenId = "a1b2c3d4e5f60718293a4b5c6d7e8f901234567890abcdef1234567890abcdef";
  const tokenDoc = {
    token: "fcm_sample_registration_token_1234567890abcdef",
    platform: "android",
    appVersionCode: 1,
    appVersionName: "1.0",
    notificationsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };

  // Owner can register, read, list, refresh, and remove own token
  const aliceRef = alice.collection("users").doc(ALICE_UID).collection("device_tokens").doc(tokenId);
  await assertSucceeds(aliceRef.set(tokenDoc));
  await assertSucceeds(aliceRef.get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("device_tokens").get());
  await assertSucceeds(aliceRef.update({ notificationsEnabled: false, appVersionCode: 2, updatedAt: past() }));

  // Invalid platform / ghost field / short token / platform mutation rejected
  await assertFails(aliceRef.update({ platform: "web", updatedAt: past() }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("device_tokens").doc("bad1").set({ ...tokenDoc, platform: "ios" }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("device_tokens").doc("bad2").set({ ...tokenDoc, token: "short" }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("device_tokens").doc("bad3").set({ ...tokenDoc, extra: true }));

  // Other users AND even Super Admin cannot get, list, update, or delete Alice's token
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("device_tokens").doc(tokenId).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("device_tokens").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("device_tokens").doc("bob_tok").set(tokenDoc));
  await assertFails(owner.collection("users").doc(ALICE_UID).collection("device_tokens").doc(tokenId).get());
  await assertFails(owner.collection("users").doc(ALICE_UID).collection("device_tokens").get());
  await assertFails(owner.collection("users").doc(ALICE_UID).collection("device_tokens").doc(tokenId).delete());

  // Owner can delete on sign-out
  await assertSucceeds(aliceRef.delete());
});

