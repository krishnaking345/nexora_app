"use strict";

const {
  HttpError,
  isValidId,
  resolveStoredPermissions,
  resolveStoredRole,
} = require("./roleService");

const VALID_UPDATE_TYPES = new Set(["normal", "important", "critical"]);
const GITHUB_APK_URL_REGEX =
  /^https:\/\/github\.com\/[a-zA-Z0-9][a-zA-Z0-9_.\-]*\/[a-zA-Z0-9][a-zA-Z0-9_.\-]*\/releases\/(download\/[^\s?#\\/]+\/[^\s?#\\/]+|latest\/download\/[^\s?#\\/]+)\.apk$/;
const MULTICAST_BATCH_SIZE = 500;
const WRITE_BATCH_SIZE = 450;
const UPDATE_CHANNEL_ID = "nexora_app_updates";
const STALE_TOKEN_ERROR_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

function isValidGithubReleaseApkUrl(value) {
  if (typeof value !== "string") return false;
  if (value.length < 40 || value.length > 500) return false;
  if (value.includes("..") || /%2[eEfF]/.test(value)) return false;
  return GITHUB_APK_URL_REGEX.test(value);
}

function buildNotificationCopy(update) {
  const versionName = String(update.versionName || "").trim();
  const updateType = VALID_UPDATE_TYPES.has(update.updateType) ? update.updateType : "normal";
  const prefix =
    updateType === "critical"
      ? "Critical Update: "
      : updateType === "important"
        ? "Important Update: "
        : "";
  const title = `${prefix}NEXORA v${versionName} is available`.slice(0, 100);
  const firstLine = String(update.releaseNotes || "")
    .replace(/\r/g, "")
    .split("\n")
    .map((line) => line.replace(/^[-*•]\s*/, "").trim())
    .find((line) => line.length > 0);
  const body = (
    firstLine || "Tap to view release notes and download the latest official NEXORA APK from GitHub."
  ).slice(0, 180);
  return { title, body, updateType };
}

function extractOwnerUidFromTokenRef(ref) {
  try {
    return ref && ref.parent && ref.parent.parent ? ref.parent.parent.id : null;
  } catch (_err) {
    return null;
  }
}

function createUpdateService({
  db,
  messaging,
  serverTimestamp,
  increment,
  bootstrapSuperAdminEmail,
}) {
  const bootstrapEmail = String(bootstrapSuperAdminEmail || "").trim().toLowerCase();
  if (!bootstrapEmail || !bootstrapEmail.includes("@")) {
    throw new Error("bootstrapSuperAdminEmail must be configured with a valid email.");
  }

  function isBootstrapCaller(caller) {
    return (
      caller &&
      caller.emailVerified === true &&
      typeof caller.email === "string" &&
      caller.email.trim().toLowerCase() === bootstrapEmail
    );
  }

  async function resolveAuthorizedCaller(caller) {
    if (!caller || !isValidId(caller.uid)) {
      throw new HttpError(401, "Valid authenticated user is required.", "UNAUTHENTICATED");
    }
    const callerEmail = (caller.email || "").trim();
    if (isBootstrapCaller(caller)) {
      return {
        uid: caller.uid,
        email: callerEmail || bootstrapEmail,
        role: "super_admin",
      };
    }
    const adminSnap = await db.collection("admins").doc(caller.uid).get();
    if (!adminSnap.exists) {
      throw new HttpError(
        403,
        "Only verified administrators with manage_settings permission can send update notifications.",
        "FORBIDDEN"
      );
    }
    const data = adminSnap.data();
    const role = resolveStoredRole(data);
    const permissions = resolveStoredPermissions(data, role);
    if (role !== "super_admin" && !permissions.includes("manage_settings")) {
      throw new HttpError(
        403,
        "Your administrator role requires the manage_settings permission to broadcast app updates.",
        "FORBIDDEN"
      );
    }
    return {
      uid: caller.uid,
      email: callerEmail || String((data && data.email) || "").trim() || `${caller.uid}@admins.local`,
      role,
    };
  }

  async function deleteStaleTokenRefs(refs) {
    if (!refs.length) return 0;
    let removed = 0;
    for (let i = 0; i < refs.length; i += WRITE_BATCH_SIZE) {
      const chunk = refs.slice(i, i + WRITE_BATCH_SIZE);
      const batch = db.batch();
      for (const ref of chunk) {
        batch.delete(ref);
      }
      await batch.commit();
      removed += chunk.length;
    }
    return removed;
  }

  async function notifyAppUpdate({ caller, updateId }) {
    const actor = await resolveAuthorizedCaller(caller);
    if (!isValidId(updateId)) {
      throw new HttpError(400, "updateId must be a valid Firestore document ID.", "INVALID_UPDATE_ID");
    }

    const updateRef = db.collection("app_updates").doc(updateId);
    const updateSnap = await updateRef.get();
    if (!updateSnap.exists) {
      throw new HttpError(404, "App update release was not found.", "UPDATE_NOT_FOUND");
    }
    const update = updateSnap.data() || {};
    if (update.isActive !== true) {
      throw new HttpError(
        409,
        "Activate this release before sending a global update notification.",
        "UPDATE_INACTIVE"
      );
    }
    const versionName = String(update.versionName || "").trim();
    const versionCode = Number(update.versionCode);
    if (!versionName || !Number.isInteger(versionCode) || versionCode < 1) {
      throw new HttpError(400, "App update record is missing a valid version.", "INVALID_UPDATE");
    }
    if (!isValidGithubReleaseApkUrl(update.downloadUrl)) {
      throw new HttpError(
        400,
        "App update does not contain a verified HTTPS GitHub Release APK URL.",
        "INVALID_DOWNLOAD_URL"
      );
    }

    // Query collectionGroup without a where() clause so no manual Firestore single-field
    // collection-group index override is required; filter platform and opt-in state in memory.
    const tokensSnap = await db.collectionGroup("device_tokens").get();
    const tokenEntries = [];
    const seenTokens = new Set();
    const uniqueUsers = new Set();
    const duplicateRefsToPrune = [];
    let skippedDisabledCount = 0;

    for (const doc of tokensSnap.docs) {
      const data = doc.data() || {};
      if (data.platform !== "android") continue;
      if (data.notificationsEnabled === false) {
        skippedDisabledCount += 1;
        continue;
      }
      const token = typeof data.token === "string" ? data.token.trim() : "";
      if (token.length < 20 || token.length > 4096 || /\s/.test(token)) continue;
      if (seenTokens.has(token)) {
        duplicateRefsToPrune.push(doc.ref);
        continue;
      }
      seenTokens.add(token);
      tokenEntries.push({ token, ref: doc.ref });
      const ownerUid = extractOwnerUidFromTokenRef(doc.ref);
      if (ownerUid) uniqueUsers.add(ownerUid);
    }

    const { title, body, updateType } = buildNotificationCopy(update);
    const targetCount = tokenEntries.length;
    let sentCount = 0;
    let failureCount = 0;
    const staleRefs = [...duplicateRefsToPrune];

    for (let i = 0; i < tokenEntries.length; i += MULTICAST_BATCH_SIZE) {
      const batchEntries = tokenEntries.slice(i, i + MULTICAST_BATCH_SIZE);
      const tokens = batchEntries.map((entry) => entry.token);
      const response = await messaging.sendEachForMulticast({
        tokens,
        notification: { title, body },
        data: {
          type: "app_update",
          updateId,
          versionName,
          versionCode: String(versionCode),
          updateType,
        },
        android: {
          priority: updateType === "normal" ? "normal" : "high",
          notification: {
            channelId: UPDATE_CHANNEL_ID,
            tag: "nexora_app_update",
            icon: "ic_stat_nexora",
            color: "#0EA5E9",
          },
        },
      });
      sentCount += Number(response.successCount || 0);
      failureCount += Number(response.failureCount || 0);
      if (Array.isArray(response.responses)) {
        response.responses.forEach((item, idx) => {
          if (!item.success && item.error && STALE_TOKEN_ERROR_CODES.has(item.error.code)) {
            const entry = batchEntries[idx];
            if (entry && entry.ref) staleRefs.push(entry.ref);
          }
        });
      }
    }

    const invalidTokensRemoved = await deleteStaleTokenRefs(staleRefs);
    const now = serverTimestamp();

    await updateRef.update({
      notificationTargetCount: targetCount,
      notificationSentCount: sentCount,
      notificationFailureCount: failureCount,
      invalidTokensRemoved,
      dispatchCount: increment(1),
      lastNotifiedAt: now,
      lastNotifiedByUid: actor.uid,
      lastNotifiedByEmail: actor.email,
      updatedAt: now,
    });

    const summary =
      targetCount === 0
        ? `Triggered v${versionName} (build ${versionCode}) push broadcast — 0 eligible Android devices registered`
        : `Sent v${versionName} (build ${versionCode}) push to ${sentCount}/${targetCount} device(s) (${failureCount} failed, ${invalidTokensRemoved} stale removed)`;

    await db.collection("activity_logs").doc().set({
      adminUid: actor.uid,
      adminEmail: actor.email,
      adminRole: actor.role,
      action: "UPDATE_NOTIFICATION_SENT",
      targetType: "app_update",
      targetId: updateId,
      summary: summary.slice(0, 240),
      createdAt: now,
    });

    return {
      ok: true,
      updateId,
      versionName,
      versionCode,
      targetCount,
      sentCount,
      failureCount,
      invalidTokensRemoved,
      skippedDisabledCount,
      uniqueUserCount: uniqueUsers.size,
      message:
        targetCount === 0
          ? "No registered Android devices with notifications enabled yet."
          : `Notification delivered to ${sentCount} of ${targetCount} device(s).`,
    };
  }

  return {
    notifyAppUpdate,
  };
}

module.exports = {
  UPDATE_CHANNEL_ID,
  VALID_UPDATE_TYPES,
  buildNotificationCopy,
  createUpdateService,
  isValidGithubReleaseApkUrl,
};
