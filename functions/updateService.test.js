"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const { createUpdateService, isValidGithubReleaseApkUrl } = require("./updateService");

const BOOTSTRAP_EMAIL = "sayamlalharvans@gmail.com";
const VALID_URL = "https://github.com/nexora-org/nexora/releases/download/v1.2.0/nexora-v1.2.0.apk";

function createFakeDb({ admins = {}, updates = {}, deviceTokens = [] } = {}) {
  const store = {
    admins: new Map(Object.entries(admins).map(([k, v]) => [k, { ...v }])),
    app_updates: new Map(Object.entries(updates).map(([k, v]) => [k, { ...v }])),
    activity_logs: new Map(),
  };
  const deletedTokenPaths = [];
  let autoId = 1;

  function makeDocRef(collectionName, id) {
    return {
      id,
      path: `${collectionName}/${id}`,
      async get() {
        const data = store[collectionName].get(id);
        return { id, exists: data !== undefined, data: () => (data ? { ...data } : undefined) };
      },
      async set(data) {
        store[collectionName].set(id, { ...data });
      },
      async update(patch) {
        const current = store[collectionName].get(id) || {};
        const next = { ...current };
        for (const [k, v] of Object.entries(patch)) {
          if (v && typeof v === "object" && v.__inc !== undefined) {
            next[k] = Number(current[k] || 0) + v.__inc;
          } else {
            next[k] = v;
          }
        }
        store[collectionName].set(id, next);
      },
    };
  }

  return {
    store,
    deletedTokenPaths,
    collection(name) {
      return {
        doc(id) {
          return makeDocRef(name, id || `auto_${autoId++}`);
        },
      };
    },
    collectionGroup(name) {
      assert.equal(name, "device_tokens");
      return {
        async get() {
          return {
            docs: deviceTokens.map((entry) => ({
              id: entry.id,
              ref: {
                id: entry.id,
                path: `users/${entry.uid}/device_tokens/${entry.id}`,
                parent: { parent: { id: entry.uid } },
              },
              data: () => ({ ...entry.data }),
            })),
          };
        },
      };
    },
    batch() {
      const ops = [];
      return {
        delete(ref) {
          ops.push(ref.path);
        },
        async commit() {
          deletedTokenPaths.push(...ops);
        },
      };
    },
  };
}

test("isValidGithubReleaseApkUrl accepts official GitHub release APK links and rejects unsafe URLs", () => {
  assert.equal(isValidGithubReleaseApkUrl(VALID_URL), true);
  assert.equal(
    isValidGithubReleaseApkUrl("https://github.com/owner/repo.android/releases/latest/download/app.apk"),
    true
  );
  assert.equal(isValidGithubReleaseApkUrl("http://github.com/owner/repo/releases/download/v1/app.apk"), false);
  assert.equal(isValidGithubReleaseApkUrl("https://evil.com/owner/repo/releases/download/v1/app.apk"), false);
  assert.equal(isValidGithubReleaseApkUrl("https://github.com/owner/repo/releases/download/v1/app.zip"), false);
  assert.equal(isValidGithubReleaseApkUrl("https://github.com/owner/repo/releases/download/../app.apk"), false);
  assert.equal(isValidGithubReleaseApkUrl("https://github.com/owner/repo/releases/download/v1/app.apk?a=1"), false);
});

test("notifyAppUpdate enforces manage_settings / Super Admin authorization", async () => {
  const db = createFakeDb({
    admins: {
      mod1: { role: "moderator", email: "mod@example.com", permissions: ["manage_content"] },
    },
    updates: {
      rel1: { versionName: "1.2.0", versionCode: 2, releaseNotes: "Fixes.", downloadUrl: VALID_URL, updateType: "normal", isActive: true },
    },
  });
  const service = createUpdateService({
    db,
    messaging: { async sendEachForMulticast() { throw new Error("should not send"); } },
    serverTimestamp: () => "TS",
    increment: (n) => ({ __inc: n }),
    bootstrapSuperAdminEmail: BOOTSTRAP_EMAIL,
  });

  await assert.rejects(
    () => service.notifyAppUpdate({ caller: { uid: "user1", email: "u@example.com", emailVerified: true }, updateId: "rel1" }),
    (err) => err.status === 403
  );
  await assert.rejects(
    () => service.notifyAppUpdate({ caller: { uid: "mod1", email: "mod@example.com", emailVerified: true }, updateId: "rel1" }),
    (err) => err.status === 403
  );
  await assert.rejects(
    () => service.notifyAppUpdate({ caller: { uid: "spoof", email: BOOTSTRAP_EMAIL, emailVerified: false }, updateId: "rel1" }),
    (err) => err.status === 403
  );
});

test("notifyAppUpdate rejects inactive releases and invalid URLs", async () => {
  const db = createFakeDb({
    updates: {
      draft: { versionName: "1.2.0", versionCode: 2, releaseNotes: "Draft.", downloadUrl: VALID_URL, updateType: "normal", isActive: false },
      bad: { versionName: "1.2.0", versionCode: 2, releaseNotes: "Bad.", downloadUrl: "https://evil.com/a.apk", updateType: "normal", isActive: true },
    },
  });
  const service = createUpdateService({
    db,
    messaging: { async sendEachForMulticast() { throw new Error("should not send"); } },
    serverTimestamp: () => "TS",
    increment: (n) => ({ __inc: n }),
    bootstrapSuperAdminEmail: BOOTSTRAP_EMAIL,
  });
  const owner = { uid: "owner1", email: BOOTSTRAP_EMAIL, emailVerified: true };

  await assert.rejects(() => service.notifyAppUpdate({ caller: owner, updateId: "draft" }), (err) => err.status === 409);
  await assert.rejects(() => service.notifyAppUpdate({ caller: owner, updateId: "bad" }), (err) => err.status === 400);
  await assert.rejects(() => service.notifyAppUpdate({ caller: owner, updateId: "missing" }), (err) => err.status === 404);
});

test("notifyAppUpdate deduplicates tokens, skips disabled/non-android, prunes stale tokens, updates stats, and logs audit", async () => {
  const db = createFakeDb({
    admins: {
      settingsAdmin: { role: "admin", email: "ops@example.com", permissions: ["manage_settings"] },
    },
    updates: {
      rel1: {
        versionName: "1.2.0",
        versionCode: 3,
        releaseNotes: "- Faster startup\n- Bug fixes",
        downloadUrl: VALID_URL,
        updateType: "critical",
        isActive: true,
        dispatchCount: 1,
      },
    },
    deviceTokens: [
      { id: "t1", uid: "u1", data: { token: "tok_valid_1_1234567890", platform: "android", notificationsEnabled: true } },
      { id: "t1_dup", uid: "u1", data: { token: "tok_valid_1_1234567890", platform: "android", notificationsEnabled: true } },
      { id: "t2", uid: "u2", data: { token: "tok_stale_2_1234567890", platform: "android", notificationsEnabled: true } },
      { id: "t3", uid: "u3", data: { token: "tok_muted_3_1234567890", platform: "android", notificationsEnabled: false } },
      { id: "t4", uid: "u4", data: { token: "tok_other_4_1234567890", platform: "web", notificationsEnabled: true } },
    ],
  });

  const sentPayloads = [];
  const service = createUpdateService({
    db,
    messaging: {
      async sendEachForMulticast(payload) {
        sentPayloads.push(payload);
        return {
          successCount: 1,
          failureCount: 1,
          responses: [
            { success: true },
            { success: false, error: { code: "messaging/registration-token-not-registered" } },
          ],
        };
      },
    },
    serverTimestamp: () => "TS",
    increment: (n) => ({ __inc: n }),
    bootstrapSuperAdminEmail: BOOTSTRAP_EMAIL,
  });

  const result = await service.notifyAppUpdate({
    caller: { uid: "settingsAdmin", email: "ops@example.com", emailVerified: true },
    updateId: "rel1",
  });

  assert.equal(result.ok, true);
  assert.equal(result.targetCount, 2);
  assert.equal(result.sentCount, 1);
  assert.equal(result.failureCount, 1);
  assert.equal(result.invalidTokensRemoved, 2); // 1 duplicate + 1 stale
  assert.equal(result.skippedDisabledCount, 1);
  assert.equal(result.uniqueUserCount, 2);

  assert.equal(sentPayloads.length, 1);
  assert.deepEqual(sentPayloads[0].tokens, ["tok_valid_1_1234567890", "tok_stale_2_1234567890"]);
  assert.equal(sentPayloads[0].notification.title, "Critical Update: NEXORA v1.2.0 is available");
  assert.equal(sentPayloads[0].notification.body, "Faster startup");
  assert.equal(sentPayloads[0].data.type, "app_update");
  assert.equal(sentPayloads[0].android.priority, "high");

  assert.deepEqual(db.deletedTokenPaths.sort(), [
    "users/u1/device_tokens/t1_dup",
    "users/u2/device_tokens/t2",
  ]);

  const updated = db.store.app_updates.get("rel1");
  assert.equal(updated.dispatchCount, 2);
  assert.equal(updated.notificationSentCount, 1);
  assert.equal(updated.notificationFailureCount, 1);
  assert.equal(updated.invalidTokensRemoved, 2);
  assert.equal(updated.lastNotifiedByEmail, "ops@example.com");

  const logs = [...db.store.activity_logs.values()];
  assert.equal(logs.length, 1);
  assert.equal(logs[0].action, "UPDATE_NOTIFICATION_SENT");
  assert.equal(logs[0].targetType, "app_update");
});
