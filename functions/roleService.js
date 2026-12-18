"use strict";

const VALID_ROLES = Object.freeze(["super_admin", "admin", "moderator", "user"]);
const STAFF_ROLES = new Set(["super_admin", "admin", "moderator"]);
const ROLE_RANK = Object.freeze({
  user: 0,
  moderator: 1,
  admin: 2,
  super_admin: 3,
});
const ROLE_LABELS = Object.freeze({
  super_admin: "Super Admin",
  admin: "Admin",
  moderator: "Moderator",
  user: "Normal User",
});

const ASSIGNABLE_PERMISSIONS = Object.freeze([
  "manage_users",
  "manage_content",
  "manage_notifications",
  "manage_settings",
  "view_logs",
]);
const ALL_PERMISSIONS = Object.freeze([...ASSIGNABLE_PERMISSIONS, "manage_admins"]);
const ASSIGNABLE_PERMISSION_SET = new Set(ASSIGNABLE_PERMISSIONS);

const DEFAULT_PERMISSIONS = Object.freeze({
  super_admin: ALL_PERMISSIONS,
  admin: Object.freeze(["manage_users", "manage_content", "manage_notifications", "view_logs"]),
  moderator: Object.freeze(["manage_content", "view_logs"]),
  user: Object.freeze([]),
});

const DOC_ID_REGEX = /^[a-zA-Z0-9_\-]{1,128}$/;

class HttpError extends Error {
  constructor(status, message, code = "ERROR") {
    super(message);
    this.name = "HttpError";
    this.status = status;
    this.code = code;
  }
}

function isValidId(value) {
  return typeof value === "string" && DOC_ID_REGEX.test(value);
}

function resolveStoredRole(data) {
  if (!data || typeof data !== "object") return "user";
  if (typeof data.role === "string" && STAFF_ROLES.has(data.role)) {
    return data.role;
  }
  if (!("role" in data) || data.role === "") {
    // Legacy /admins/{uid} record before RBAC upgrade; never elevate to super_admin.
    return "admin";
  }
  return "user";
}

function resolveStoredPermissions(data, role) {
  if (role === "super_admin") return [...ALL_PERMISSIONS];
  if (role === "user" || !data) return [];
  if (Array.isArray(data.permissions)) {
    return ALL_PERMISSIONS.filter(
      (perm) => perm !== "manage_admins" && data.permissions.includes(perm)
    );
  }
  if (!("role" in data) && !("permissions" in data)) {
    return [...ASSIGNABLE_PERMISSIONS];
  }
  return [];
}

function normalizeRequestedPermissions(role, requested) {
  if (role === "super_admin") {
    return [...ALL_PERMISSIONS];
  }
  if (role === "user") {
    return [];
  }
  if (requested === undefined || requested === null) {
    return [...DEFAULT_PERMISSIONS[role]];
  }
  if (!Array.isArray(requested) || requested.length > 12) {
    throw new HttpError(400, "permissions must be an array of valid permission keys.", "INVALID_PERMISSIONS");
  }
  const seen = new Set();
  for (const item of requested) {
    if (typeof item !== "string") {
      throw new HttpError(400, "Each permission key must be a string.", "INVALID_PERMISSIONS");
    }
    const key = item.trim();
    if (key === "manage_admins") {
      throw new HttpError(
        400,
        "Only Super Admin accounts can hold the manage_admins permission.",
        "FORBIDDEN_PERMISSION"
      );
    }
    if (!ASSIGNABLE_PERMISSION_SET.has(key)) {
      throw new HttpError(400, `Unknown permission key: ${key}`, "INVALID_PERMISSIONS");
    }
    seen.add(key);
  }
  return ASSIGNABLE_PERMISSIONS.filter((perm) => seen.has(perm));
}

function sameStringSet(a, b) {
  if (a.length !== b.length) return false;
  const setA = new Set(a);
  return b.every((item) => setA.has(item));
}

function sanitizeDisplayName(value, fallbackEmail) {
  const cleaned = typeof value === "string" ? value.trim() : "";
  if (cleaned.length >= 1) return cleaned.slice(0, 80);
  if (typeof fallbackEmail === "string" && fallbackEmail.includes("@")) {
    return fallbackEmail.split("@")[0].slice(0, 80) || "NEXORA Member";
  }
  return "NEXORA Member";
}

function sanitizeReason(value) {
  if (value === undefined || value === null) return null;
  if (typeof value !== "string") {
    throw new HttpError(400, "reason must be a string.", "INVALID_REASON");
  }
  const trimmed = value.trim();
  if (trimmed.length === 0) return null;
  if (trimmed.length > 200) {
    throw new HttpError(400, "reason must be 200 characters or fewer.", "INVALID_REASON");
  }
  return trimmed;
}

function buildUpdatedCustomClaims(existingClaims, role, permissions) {
  const next = {};
  if (existingClaims && typeof existingClaims === "object") {
    for (const [k, v] of Object.entries(existingClaims)) {
      if (k !== "role" && k !== "permissions" && k !== "admin") {
        next[k] = v;
      }
    }
  }
  next.role = role;
  next.admin = STAFF_ROLES.has(role);
  next.permissions = permissions;
  return next;
}

function createRoleService({ db, auth, serverTimestamp, bootstrapSuperAdminEmail }) {
  const bootstrapEmail = String(bootstrapSuperAdminEmail || "").trim().toLowerCase();
  if (!bootstrapEmail || !bootstrapEmail.includes("@")) {
    throw new Error("bootstrapSuperAdminEmail must be configured with a valid email.");
  }

  const adminsCol = () => db.collection("admins");
  const usersCol = () => db.collection("users");
  const logsCol = () => db.collection("activity_logs");

  function isBootstrapCaller(caller) {
    return (
      caller &&
      caller.emailVerified === true &&
      typeof caller.email === "string" &&
      caller.email.trim().toLowerCase() === bootstrapEmail
    );
  }

  function validateCaller(caller) {
    if (!caller || !isValidId(caller.uid)) {
      throw new HttpError(401, "Valid authenticated user is required.", "UNAUTHENTICATED");
    }
  }

  async function syncCustomClaims(uid, existingClaims, role, permissions, revokeTokens) {
    try {
      const merged = buildUpdatedCustomClaims(existingClaims, role, permissions);
      await auth.setCustomUserClaims(uid, merged);
      if (revokeTokens) {
        await auth.revokeRefreshTokens(uid);
      }
      return true;
    } catch (_err) {
      return false;
    }
  }

  async function bootstrapSuperAdmin({ caller }) {
    validateCaller(caller);
    if (!isBootstrapCaller(caller)) {
      throw new HttpError(
        403,
        "Only the verified primary owner account can bootstrap Super Admin.",
        "FORBIDDEN"
      );
    }

    const authUser = await auth.getUser(caller.uid);
    const email = (authUser.email || caller.email || bootstrapEmail).trim();
    const displayName = sanitizeDisplayName(authUser.displayName || caller.displayName, email);

    const txResult = await db.runTransaction(async (tx) => {
      const ref = adminsCol().doc(caller.uid);
      const snap = await tx.get(ref);
      const now = serverTimestamp();

      if (snap.exists) {
        const data = snap.data();
        const currentRole = resolveStoredRole(data);
        const currentPerms = resolveStoredPermissions(data, currentRole);
        if (currentRole === "super_admin" && sameStringSet(currentPerms, ALL_PERMISSIONS)) {
          return { changed: false, role: "super_admin", permissions: [...ALL_PERMISSIONS] };
        }
        tx.update(ref, {
          email,
          displayName,
          role: "super_admin",
          roleLabel: ROLE_LABELS.super_admin,
          permissions: [...ALL_PERMISSIONS],
          updatedByUid: caller.uid,
          updatedAt: now,
        });
      } else {
        tx.set(ref, {
          uid: caller.uid,
          email,
          displayName,
          role: "super_admin",
          roleLabel: ROLE_LABELS.super_admin,
          permissions: [...ALL_PERMISSIONS],
          grantedByUid: caller.uid,
          updatedByUid: caller.uid,
          createdAt: now,
          updatedAt: now,
        });
      }

      tx.set(logsCol().doc(), {
        adminUid: caller.uid,
        adminEmail: email,
        adminRole: "super_admin",
        action: "SUPER_ADMIN_BOOTSTRAPPED",
        targetType: "admin",
        targetId: caller.uid,
        targetEmail: email,
        previousRole: snap.exists ? resolveStoredRole(snap.data()) : "user",
        newRole: "super_admin",
        summary: `Initialized primary Super Admin record for ${email}`.slice(0, 240),
        createdAt: now,
      });

      return { changed: true, role: "super_admin", permissions: [...ALL_PERMISSIONS] };
    });

    const claimsSynced = await syncCustomClaims(
      caller.uid,
      authUser.customClaims,
      "super_admin",
      ALL_PERMISSIONS,
      false
    );

    return {
      ok: true,
      changed: txResult.changed,
      targetUid: caller.uid,
      role: "super_admin",
      permissions: txResult.permissions,
      claimsSynced,
      message: txResult.changed
        ? "Super Admin record initialized."
        : "Super Admin record is already up to date.",
    };
  }

  async function setUserRole({ caller, targetUid, role, permissions, reason }) {
    validateCaller(caller);

    if (!isValidId(targetUid)) {
      throw new HttpError(400, "targetUid must be a valid Firebase UID.", "INVALID_TARGET");
    }
    if (targetUid === caller.uid) {
      throw new HttpError(403, "You cannot change your own role or permissions.", "SELF_MODIFICATION");
    }
    if (typeof role !== "string" || !VALID_ROLES.includes(role.trim())) {
      throw new HttpError(
        400,
        `role must be one of: ${VALID_ROLES.join(", ")}.`,
        "INVALID_ROLE"
      );
    }
    const nextRole = role.trim();
    const nextPermissions = normalizeRequestedPermissions(nextRole, permissions);
    const cleanReason = sanitizeReason(reason);

    let targetAuthUser;
    try {
      targetAuthUser = await auth.getUser(targetUid);
    } catch (err) {
      if (err && err.code === "auth/user-not-found") {
        throw new HttpError(404, "Target user was not found in Firebase Authentication.", "USER_NOT_FOUND");
      }
      throw new HttpError(500, "Unable to verify target user in Firebase Authentication.", "AUTH_LOOKUP_FAILED");
    }

    const txResult = await db.runTransaction(async (tx) => {
      const callerAdminRef = adminsCol().doc(caller.uid);
      const targetUserRef = usersCol().doc(targetUid);
      const targetAdminRef = adminsCol().doc(targetUid);

      // All transactional reads first
      const [callerAdminSnap, targetUserSnap, targetAdminSnap] = await Promise.all([
        tx.get(callerAdminRef),
        tx.get(targetUserRef),
        tx.get(targetAdminRef),
      ]);

      const callerIsBootstrap = isBootstrapCaller(caller);
      const callerStoredRole = callerAdminSnap.exists
        ? resolveStoredRole(callerAdminSnap.data())
        : "user";

      if (!callerIsBootstrap && callerStoredRole !== "super_admin") {
        throw new HttpError(
          403,
          "Only a Super Admin can grant, change, or revoke administrator privileges.",
          "FORBIDDEN"
        );
      }

      const targetUserData = targetUserSnap.exists ? targetUserSnap.data() : null;
      const targetAdminData = targetAdminSnap.exists ? targetAdminSnap.data() : null;

      const targetEmail = (
        targetAuthUser.email ||
        (targetUserData && targetUserData.email) ||
        (targetAdminData && targetAdminData.email) ||
        ""
      ).trim();

      if (targetEmail.toLowerCase() === bootstrapEmail && nextRole !== "super_admin") {
        throw new HttpError(
          403,
          "The primary bootstrap Super Admin account cannot be demoted or revoked.",
          "PROTECTED_OWNER"
        );
      }

      const previousRole = targetAdminSnap.exists ? resolveStoredRole(targetAdminData) : "user";
      const previousPermissions = resolveStoredPermissions(targetAdminData, previousRole);

      if (previousRole === "super_admin" && nextRole !== "super_admin") {
        const superAdminsSnap = await tx.get(adminsCol().where("role", "==", "super_admin"));
        const callerAlreadyCounted = callerAdminSnap.exists && callerStoredRole === "super_admin";
        const effectiveCount = superAdminsSnap.size + (callerIsBootstrap && !callerAlreadyCounted ? 1 : 0);
        if (effectiveCount <= 1) {
          throw new HttpError(
            409,
            "Cannot demote or remove the last Super Admin. Promote another Super Admin first.",
            "LAST_SUPER_ADMIN"
          );
        }
      }

      if (nextRole !== "user") {
        if (targetUserData && targetUserData.accountStatus === "suspended") {
          throw new HttpError(
            409,
            "Cannot grant admin privileges to a suspended user. Reactivate the account first.",
            "TARGET_SUSPENDED"
          );
        }
        if (targetEmail.length < 3 || !targetEmail.includes("@")) {
          throw new HttpError(
            400,
            "Target user does not have a valid email address.",
            "INVALID_TARGET_EMAIL"
          );
        }
      }

      if (
        previousRole === nextRole &&
        sameStringSet(previousPermissions, nextPermissions)
      ) {
        return {
          changed: false,
          previousRole,
          newRole: nextRole,
          permissions: nextPermissions,
          targetEmail,
          action: "NO_CHANGE",
          needsTokenRevocation: false,
        };
      }

      const now = serverTimestamp();
      const callerEmail = (caller.email || bootstrapEmail).trim();
      const callerName = sanitizeDisplayName(caller.displayName, callerEmail);

      // Ensure bootstrap Super Admin has an authoritative doc when acting for the first time
      if (callerIsBootstrap && callerStoredRole !== "super_admin") {
        if (callerAdminSnap.exists) {
          tx.update(callerAdminRef, {
            email: callerEmail,
            displayName: callerName,
            role: "super_admin",
            roleLabel: ROLE_LABELS.super_admin,
            permissions: [...ALL_PERMISSIONS],
            updatedByUid: caller.uid,
            updatedAt: now,
          });
        } else {
          tx.set(callerAdminRef, {
            uid: caller.uid,
            email: callerEmail,
            displayName: callerName,
            role: "super_admin",
            roleLabel: ROLE_LABELS.super_admin,
            permissions: [...ALL_PERMISSIONS],
            grantedByUid: caller.uid,
            updatedByUid: caller.uid,
            createdAt: now,
            updatedAt: now,
          });
        }
      }

      const targetDisplayName = sanitizeDisplayName(
        (targetUserData && targetUserData.displayName) ||
          targetAuthUser.displayName ||
          (targetAdminData && targetAdminData.displayName),
        targetEmail
      );

      if (nextRole === "user") {
        if (targetAdminSnap.exists) {
          tx.delete(targetAdminRef);
        }
      } else if (targetAdminSnap.exists) {
        tx.update(targetAdminRef, {
          email: targetEmail,
          displayName: targetDisplayName,
          role: nextRole,
          roleLabel: ROLE_LABELS[nextRole],
          permissions: nextPermissions,
          updatedByUid: caller.uid,
          updatedAt: now,
        });
      } else {
        tx.set(targetAdminRef, {
          uid: targetUid,
          email: targetEmail,
          displayName: targetDisplayName,
          role: nextRole,
          roleLabel: ROLE_LABELS[nextRole],
          permissions: nextPermissions,
          grantedByUid: caller.uid,
          updatedByUid: caller.uid,
          createdAt: now,
          updatedAt: now,
        });
      }

      let action;
      if (previousRole !== "user" && nextRole === "user") {
        action = "ROLE_REVOKED";
      } else if (ROLE_RANK[nextRole] > ROLE_RANK[previousRole]) {
        action = "ROLE_PROMOTED";
      } else if (ROLE_RANK[nextRole] < ROLE_RANK[previousRole]) {
        action = "ROLE_DEMOTED";
      } else {
        action = "PERMISSIONS_UPDATED";
      }

      const summary =
        action === "PERMISSIONS_UPDATED"
          ? `Updated ${ROLE_LABELS[nextRole]} permissions for ${targetEmail || targetUid} (${nextPermissions.length} active)`
          : action === "ROLE_REVOKED"
            ? `Revoked ${ROLE_LABELS[previousRole]} access for ${targetEmail || targetUid} (now Normal User)`
            : `Changed ${targetEmail || targetUid} from ${ROLE_LABELS[previousRole]} to ${ROLE_LABELS[nextRole]}`;

      const logDoc = {
        adminUid: caller.uid,
        adminEmail: callerEmail,
        adminRole: "super_admin",
        action,
        targetType: "admin",
        targetId: targetUid,
        previousRole,
        newRole: nextRole,
        summary: summary.slice(0, 240),
        createdAt: now,
      };
      if (targetEmail) logDoc.targetEmail = targetEmail;
      if (cleanReason) logDoc.reason = cleanReason;
      tx.set(logsCol().doc(), logDoc);

      const permissionsRemoved = previousPermissions.some((p) => !nextPermissions.includes(p));
      const needsTokenRevocation = ROLE_RANK[nextRole] < ROLE_RANK[previousRole] || permissionsRemoved;

      return {
        changed: true,
        previousRole,
        newRole: nextRole,
        permissions: nextPermissions,
        targetEmail,
        action,
        needsTokenRevocation,
        summary: logDoc.summary,
      };
    });

    let claimsSynced = true;
    if (txResult.changed) {
      claimsSynced = await syncCustomClaims(
        targetUid,
        targetAuthUser.customClaims,
        txResult.newRole,
        txResult.permissions,
        txResult.needsTokenRevocation
      );
    }

    return {
      ok: true,
      changed: txResult.changed,
      targetUid,
      targetEmail: txResult.targetEmail,
      previousRole: txResult.previousRole,
      role: txResult.newRole,
      permissions: txResult.permissions,
      action: txResult.action,
      claimsSynced,
      message: txResult.changed
        ? txResult.summary
        : "No role or permission changes were needed.",
    };
  }

  return {
    bootstrapSuperAdmin,
    setUserRole,
  };
}

module.exports = {
  ALL_PERMISSIONS,
  ASSIGNABLE_PERMISSIONS,
  DEFAULT_PERMISSIONS,
  ROLE_LABELS,
  ROLE_RANK,
  VALID_ROLES,
  HttpError,
  createRoleService,
  isValidId,
  normalizeRequestedPermissions,
  resolveStoredPermissions,
  resolveStoredRole,
};
