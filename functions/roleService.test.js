"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  ALL_PERMISSIONS,
  ASSIGNABLE_PERMISSIONS,
  HttpError,
  createRoleService,
} = require("./roleService");

const OWNER_EMAIL = "sayamlalharvans@gmail.com";
const OWNER_UID = "owner_uid_1";
const ADMIN_UID = "admin_uid_2";
const MOD_UID = "mod_uid_3";
const SECOND_SUPER_UID = "super_uid_4";
const USER_UID = "user_uid_5";
const SUSPENDED_UID = "suspended_uid_6";
const LEGACY_UID = "legacy_uid_7";

function createFakeEnv() {
  const store = {
    admins: new Map(),
    users: new Map(),
    activity_logs: new Map(),
  };
  let logSeq = 1;

  const authUsers = new Map([
    [OWNER_UID, { uid: OWNER_UID, email: OWNER_EMAIL, displayName: "Founder", customClaims: {} }],
    [ADMIN_UID, { uid: ADMIN_UID, email: "admin@example.com", displayName: "Aarav", customClaims: {} }],
    [MOD_UID, { uid: MOD_UID, email: "mod@example.com", displayName: "Diya", customClaims: {} }],
    [SECOND_SUPER_UID, { uid: SECOND_SUPER_UID, email: "super2@example.com", displayName: "Kabir", customClaims: {} }],
    [USER_UID, { uid: USER_UID, email: "user@example.com", displayName: "Meera", customClaims: { tier: "gold" } }],
    [SUSPENDED_UID, { uid: SUSPENDED_UID, email: "blocked@example.com", displayName: "Blocked", customClaims: {} }],
    [LEGACY_UID, { uid: LEGACY_UID, email: "legacy@example.com", displayName: "Legacy", customClaims: {} }],
  ]);
  const revokedUids = [];

  store.users.set(USER_UID, { uid: USER_UID, email: "user@example.com", displayName: "Meera", accountStatus: "active" });
  store.users.set(SUSPENDED_UID, { uid: SUSPENDED_UID, email: "blocked@example.com", displayName: "Blocked", accountStatus: "suspended" });
  store.users.set(ADMIN_UID, { uid: ADMIN_UID, email: "admin@example.com", displayName: "Aarav", accountStatus: "active" });

  function makeRef(colName, id) {
    return { colName, id: id || `auto_${logSeq++}` };
  }

  function makeSnap(colName, id, snapshotMap) {
    const exists = snapshotMap.has(id);
    const val = exists ? structuredClone(snapshotMap.get(id)) : undefined;
    return { id, exists, data: () => val };
  }

  const db = {
    collection(colName) {
      return {
        doc: (id) => makeRef(colName, id),
        where: (field, op, value) => ({ kind: "query", colName, field, op, value }),
      };
    },
    async runTransaction(fn) {
      // Enforce Firestore rule: all reads must happen before any write.
      let writeStarted = false;
      const working = {
        admins: new Map(structuredClone([...store.admins.entries()])),
        users: new Map(structuredClone([...store.users.entries()])),
        activity_logs: new Map(structuredClone([...store.activity_logs.entries()])),
      };
      const tx = {
        async get(target) {
          assert.equal(writeStarted, false, "Firestore transaction read executed after write");
          if (target.kind === "query") {
            const docs = [];
            for (const [id, data] of working[target.colName].entries()) {
              if (target.op === "==" && data[target.field] === target.value) {
                docs.push(makeSnap(target.colName, id, working[target.colName]));
              }
            }
            return { size: docs.length, docs };
          }
          return makeSnap(target.colName, target.id, working[target.colName]);
        },
        set(ref, data) {
          writeStarted = true;
          working[ref.colName].set(ref.id, structuredClone(data));
        },
        update(ref, partial) {
          writeStarted = true;
          const prev = working[ref.colName].get(ref.id);
          assert.ok(prev, `Cannot update missing doc ${ref.colName}/${ref.id}`);
          working[ref.colName].set(ref.id, { ...prev, ...structuredClone(partial) });
        },
        delete(ref) {
          writeStarted = true;
          working[ref.colName].delete(ref.id);
        },
      };
      const result = await fn(tx);
      store.admins = working.admins;
      store.users = working.users;
      store.activity_logs = working.activity_logs;
      return result;
    },
  };

  const auth = {
    async getUser(uid) {
      const user = authUsers.get(uid);
      if (!user) {
        const err = new Error("Not found");
        err.code = "auth/user-not-found";
        throw err;
      }
      return structuredClone(user);
    },
    async setCustomUserClaims(uid, claims) {
      const user = authUsers.get(uid);
      user.customClaims = structuredClone(claims);
    },
    async revokeRefreshTokens(uid) {
      revokedUids.push(uid);
    },
  };

  let tick = 1000;
  const service = createRoleService({
    db,
    auth,
    serverTimestamp: () => new Date((tick += 1000)),
    bootstrapSuperAdminEmail: OWNER_EMAIL,
  });

  return { store, authUsers, revokedUids, service };
}

test("bootstrapSuperAdmin accepts verified owner and rejects unverified or non-owner", async () => {
  const { store, authUsers, service } = createFakeEnv();

  await assert.rejects(
    () => service.bootstrapSuperAdmin({ caller: { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: false } }),
    (err) => err instanceof HttpError && err.status === 403
  );
  await assert.rejects(
    () => service.bootstrapSuperAdmin({ caller: { uid: USER_UID, email: "user@example.com", emailVerified: true } }),
    (err) => err instanceof HttpError && err.status === 403
  );

  const first = await service.bootstrapSuperAdmin({
    caller: { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: true, displayName: "Founder" },
  });
  assert.equal(first.changed, true);
  assert.equal(store.admins.get(OWNER_UID).role, "super_admin");
  assert.deepEqual(store.admins.get(OWNER_UID).permissions, [...ALL_PERMISSIONS]);
  assert.equal(authUsers.get(OWNER_UID).customClaims.role, "super_admin");
  assert.equal(store.activity_logs.size, 1);

  const second = await service.bootstrapSuperAdmin({
    caller: { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: true },
  });
  assert.equal(second.changed, false);
  assert.equal(store.activity_logs.size, 1);
});

test("only Super Admin can change roles and nobody can modify their own role", async () => {
  const { store, service } = createFakeEnv();
  const owner = { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: true };

  // Promote Aarav to Admin & Diya to Moderator
  await service.setUserRole({ caller: owner, targetUid: ADMIN_UID, role: "admin" });
  await service.setUserRole({ caller: owner, targetUid: MOD_UID, role: "moderator" });

  // Normal user, Moderator, Admin, and legacy Admin cannot change roles
  store.admins.set(LEGACY_UID, { uid: LEGACY_UID, email: "legacy@example.com", displayName: "Legacy", roleLabel: "Admin" });
  for (const [uid, email] of [
    [USER_UID, "user@example.com"],
    [MOD_UID, "mod@example.com"],
    [ADMIN_UID, "admin@example.com"],
    [LEGACY_UID, "legacy@example.com"],
  ]) {
    await assert.rejects(
      () => service.setUserRole({ caller: { uid, email, emailVerified: true }, targetUid: SECOND_SUPER_UID, role: "admin" }),
      (err) => err instanceof HttpError && err.status === 403
    );
  }

  // Self-promotion / self-modification rejected even for Admin and Super Admin
  await assert.rejects(
    () => service.setUserRole({ caller: { uid: ADMIN_UID, email: "admin@example.com", emailVerified: true }, targetUid: ADMIN_UID, role: "super_admin" }),
    (err) => err instanceof HttpError && err.status === 403 && err.code === "SELF_MODIFICATION"
  );
  await assert.rejects(
    () => service.setUserRole({ caller: owner, targetUid: OWNER_UID, role: "admin" }),
    (err) => err instanceof HttpError && err.status === 403 && err.code === "SELF_MODIFICATION"
  );
});

test("promote, reject manage_admins on non-super-admin, update permissions, revoke to user", async () => {
  const { store, authUsers, revokedUids, service } = createFakeEnv();
  const owner = { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: true };

  await assert.rejects(
    () => service.setUserRole({ caller: owner, targetUid: USER_UID, role: "admin", permissions: ["manage_content", "manage_admins"] }),
    (err) => err instanceof HttpError && err.status === 400 && err.code === "FORBIDDEN_PERMISSION"
  );

  const promoted = await service.setUserRole({
    caller: owner,
    targetUid: USER_UID,
    role: "admin",
    permissions: ["manage_content", "manage_users"],
    reason: "Joined moderation team",
  });
  assert.equal(promoted.action, "ROLE_PROMOTED");
  assert.deepEqual(promoted.permissions, ["manage_users", "manage_content"]);
  assert.equal(authUsers.get(USER_UID).customClaims.tier, "gold");
  assert.equal(authUsers.get(USER_UID).customClaims.role, "admin");
  assert.equal(revokedUids.length, 0);

  const createdAt = store.admins.get(USER_UID).createdAt;

  // No-op returns changed: false
  const noop = await service.setUserRole({
    caller: owner,
    targetUid: USER_UID,
    role: "admin",
    permissions: ["manage_content", "manage_users"],
  });
  assert.equal(noop.changed, false);

  // Removing a permission triggers token revocation and preserves createdAt
  const updated = await service.setUserRole({
    caller: owner,
    targetUid: USER_UID,
    role: "admin",
    permissions: ["manage_content"],
  });
  assert.equal(updated.action, "PERMISSIONS_UPDATED");
  assert.deepEqual(store.admins.get(USER_UID).createdAt, createdAt);
  assert.deepEqual(revokedUids, [USER_UID]);

  // Demote back to Normal User deletes /admins doc and revokes claims
  const revoked = await service.setUserRole({
    caller: owner,
    targetUid: USER_UID,
    role: "user",
    reason: "Role ended",
  });
  assert.equal(revoked.action, "ROLE_REVOKED");
  assert.equal(store.admins.has(USER_UID), false);
  assert.equal(authUsers.get(USER_UID).customClaims.admin, false);
  assert.equal(authUsers.get(USER_UID).customClaims.role, "user");
  assert.equal(revokedUids.length, 2);
});

test("last Super Admin and primary bootstrap owner are protected", async () => {
  const { store, service } = createFakeEnv();
  const owner = { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: true };
  const secondSuper = { uid: SECOND_SUPER_UID, email: "super2@example.com", emailVerified: true };

  // Promote Kabir to Super Admin (now 2 Super Admins: owner + Kabir)
  await service.setUserRole({ caller: owner, targetUid: SECOND_SUPER_UID, role: "super_admin" });
  assert.deepEqual(store.admins.get(SECOND_SUPER_UID).permissions, [...ALL_PERMISSIONS]);

  // Kabir cannot demote primary bootstrap owner
  await assert.rejects(
    () => service.setUserRole({ caller: secondSuper, targetUid: OWNER_UID, role: "admin" }),
    (err) => err instanceof HttpError && err.status === 403 && err.code === "PROTECTED_OWNER"
  );

  // Owner CAN demote Kabir while 2 Super Admins exist
  const demoted = await service.setUserRole({ caller: owner, targetUid: SECOND_SUPER_UID, role: "moderator" });
  assert.equal(demoted.action, "ROLE_DEMOTED");

  // Simulate Kabir as the ONLY super_admin doc in Firestore while a separate non-bootstrap super admin check fires:
  store.admins.delete(OWNER_UID);
  store.admins.set(SECOND_SUPER_UID, {
    uid: SECOND_SUPER_UID,
    email: "super2@example.com",
    displayName: "Kabir",
    role: "super_admin",
    roleLabel: "Super Admin",
    permissions: [...ALL_PERMISSIONS],
    grantedByUid: OWNER_UID,
    createdAt: new Date(100),
  });
  // Even if owner doc is absent, bootstrap owner counts as a super admin, so let's verify count=1 protection:
  // If owner calls demote on Kabir when owner doc isn't there, owner auto-bootstraps so count is 2 (owner remains!).
  // Use a separate service instance with a different bootstrap email that has 0 docs so only SECOND_SUPER_UID exists,
  // and verify owner trying to demote LAST super admin via a non-bootstrap caller:
  const { store: s2, service: svc2 } = createFakeEnv();
  s2.admins.set(ADMIN_UID, {
    uid: ADMIN_UID,
    email: "admin@example.com",
    displayName: "Aarav",
    role: "super_admin",
    roleLabel: "Super Admin",
    permissions: [...ALL_PERMISSIONS],
  });
  // Directly verify last-super-admin rule: with only 1 super_admin doc, remove via non-owner caller
  s2.admins.set(SECOND_SUPER_UID, {
    uid: SECOND_SUPER_UID,
    email: "super2@example.com",
    displayName: "Kabir",
    role: "super_admin",
    roleLabel: "Super Admin",
    permissions: [...ALL_PERMISSIONS],
  });
  // Delete ADMIN_UID inside a custom db query count = 1 check
  const env3 = createFakeEnv();
  env3.store.admins.set(ADMIN_UID, {
    uid: ADMIN_UID,
    email: "admin@example.com",
    displayName: "Aarav",
    role: "super_admin",
    permissions: [...ALL_PERMISSIONS],
  });
  // Override service with bootstrap email matching ADMIN_UID? No, test exact 1-doc case:
  await assert.rejects(
    async () => {
      // Suppose Aarav is the sole super_admin doc and a second non-doc caller can't bypass:
      const { createRoleService: crs } = require("./roleService");
      const fakeDb = {
        collection: (c) => ({
          doc: (id) => ({ c, id: id || "log1" }),
          where: () => ({ kind: "q" }),
        }),
        async runTransaction(fn) {
          const tx = {
            async get(t) {
              if (t.kind === "q") return { size: 1, docs: [{ id: SECOND_SUPER_UID }] };
              if (t.c === "admins" && t.id === ADMIN_UID) return { exists: true, data: () => ({ role: "super_admin", permissions: [...ALL_PERMISSIONS] }) };
              if (t.c === "admins" && t.id === SECOND_SUPER_UID) return { exists: true, data: () => ({ role: "super_admin", email: "super2@example.com", permissions: [...ALL_PERMISSIONS] }) };
              return { exists: false, data: () => undefined };
            },
            set() {},
            update() {},
            delete() {},
          };
          return fn(tx);
        },
      };
      const fakeAuth = {
        async getUser() { return { uid: SECOND_SUPER_UID, email: "super2@example.com", displayName: "Kabir", customClaims: {} }; },
        async setCustomUserClaims() {},
        async revokeRefreshTokens() {},
      };
      const s = crs({ db: fakeDb, auth: fakeAuth, serverTimestamp: () => new Date(), bootstrapSuperAdminEmail: OWNER_EMAIL });
      await s.setUserRole({ caller: { uid: ADMIN_UID, email: "admin@example.com", emailVerified: true }, targetUid: SECOND_SUPER_UID, role: "user" });
    },
    (err) => err instanceof HttpError && err.status === 409 && err.code === "LAST_SUPER_ADMIN"
  );
  // Silence unused lint hint on helper import
  assert.ok(svc2 && ASSIGNABLE_PERMISSIONS.length === 5);
});

test("rejects promoting suspended user or unknown Firebase Auth UID", async () => {
  const { service } = createFakeEnv();
  const owner = { uid: OWNER_UID, email: OWNER_EMAIL, emailVerified: true };

  await assert.rejects(
    () => service.setUserRole({ caller: owner, targetUid: SUSPENDED_UID, role: "admin" }),
    (err) => err instanceof HttpError && err.status === 409 && err.code === "TARGET_SUSPENDED"
  );
  await assert.rejects(
    () => service.setUserRole({ caller: owner, targetUid: "nonexistent_uid_999", role: "moderator" }),
    (err) => err instanceof HttpError && err.status === 404 && err.code === "USER_NOT_FOUND"
  );
});
