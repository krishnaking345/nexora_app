"use strict";

const { onRequest } = require("firebase-functions/v2/https");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { HttpError, createRoleService } = require("./roleService");
const { createUpdateService } = require("./updateService");

const DEFAULT_DATABASE_ID = "ai-studio-android-novaindi-a76a397a-8066-4ed4-8888-0df49cab73ed";
const DEFAULT_BOOTSTRAP_EMAIL = "sayamlalharvans@gmail.com";

const app = getApps().length > 0 ? getApps()[0] : initializeApp();
const auth = getAuth(app);
const messaging = getMessaging(app);
const databaseId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID).trim();
const db = getFirestore(app, databaseId);
const bootstrapEmail = process.env.BOOTSTRAP_SUPER_ADMIN_EMAIL || DEFAULT_BOOTSTRAP_EMAIL;

const roleService = createRoleService({
  db,
  auth,
  serverTimestamp: () => FieldValue.serverTimestamp(),
  bootstrapSuperAdminEmail: bootstrapEmail,
});

const updateService = createUpdateService({
  db,
  messaging,
  serverTimestamp: () => FieldValue.serverTimestamp(),
  increment: (n) => FieldValue.increment(n),
  bootstrapSuperAdminEmail: bootstrapEmail,
});

function getAllowedOrigins() {
  const raw = process.env.ALLOWED_ORIGINS || "";
  return new Set(
    raw
      .split(",")
      .map((s) => s.trim())
      .filter((s) => s.startsWith("https://") && s.length <= 200)
  );
}

function applySecurityAndCorsHeaders(req, res) {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("Vary", "Origin");

  const origin = req.headers.origin;
  if (!origin) {
    // Native Android / server-to-server requests do not send an Origin header.
    return true;
  }
  const allowed = getAllowedOrigins();
  if (!allowed.has(origin)) {
    return false;
  }
  res.setHeader("Access-Control-Allow-Origin", origin);
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
  res.setHeader("Access-Control-Max-Age", "3600");
  return true;
}

function normalizeRoutePath(rawPath) {
  const trimmed = String(rawPath || "/").replace(/\/+$/, "");
  const withoutFnPrefix = trimmed.replace(/^\/nexoraAdminApi(?=\/|$)/, "");
  return withoutFnPrefix || "/";
}

function assertAllowedKeys(body, allowedKeys) {
  if (!body || typeof body !== "object" || Array.isArray(body)) {
    throw new HttpError(400, "Request body must be a JSON object.", "INVALID_BODY");
  }
  const allowed = new Set(allowedKeys);
  for (const key of Object.keys(body)) {
    if (!allowed.has(key)) {
      throw new HttpError(400, `Unexpected field in request body: ${key}`, "UNEXPECTED_FIELD");
    }
  }
}

async function authenticateRequest(req) {
  const header = req.headers.authorization;
  if (typeof header !== "string" || !header.startsWith("Bearer ")) {
    throw new HttpError(401, "Missing Bearer Authorization header.", "UNAUTHENTICATED");
  }
  const idToken = header.slice("Bearer ".length).trim();
  if (!idToken || idToken.length > 8192) {
    throw new HttpError(401, "Invalid Firebase ID token.", "UNAUTHENTICATED");
  }
  try {
    const decoded = await auth.verifyIdToken(idToken, true);
    return {
      uid: decoded.uid,
      email: decoded.email || "",
      emailVerified: decoded.email_verified === true,
      displayName: decoded.name || "",
    };
  } catch (err) {
    const revoked = err && err.code === "auth/id-token-revoked";
    throw new HttpError(
      401,
      revoked ? "Session has been revoked. Please sign in again." : "Invalid or expired Firebase ID token.",
      revoked ? "TOKEN_REVOKED" : "UNAUTHENTICATED"
    );
  }
}

exports.nexoraAdminApi = onRequest(
  {
    region: "asia-south1",
    maxInstances: 20,
    timeoutSeconds: 60,
    // Handle CORS explicitly using the ALLOWED_ORIGINS allowlist (never wildcard '*').
    cors: false,
  },
  async (req, res) => {
    const originAllowed = applySecurityAndCorsHeaders(req, res);

    if (req.method === "OPTIONS") {
      res.status(originAllowed ? 204 : 403).end();
      return;
    }

    if (!originAllowed) {
      res.status(403).json({ ok: false, code: "ORIGIN_NOT_ALLOWED", error: "Origin is not allowed." });
      return;
    }

    if (req.method !== "POST") {
      res.status(405).json({ ok: false, code: "METHOD_NOT_ALLOWED", error: "Only POST requests are supported." });
      return;
    }

    const contentType = String(req.headers["content-type"] || "").toLowerCase();
    if (!contentType.includes("application/json")) {
      res.status(415).json({ ok: false, code: "UNSUPPORTED_MEDIA_TYPE", error: "Content-Type must be application/json." });
      return;
    }

    try {
      const caller = await authenticateRequest(req);
      const route = normalizeRoutePath(req.path);
      const body = req.body && typeof req.body === "object" ? req.body : {};

      if (route === "/v1/admin/bootstrap") {
        assertAllowedKeys(body, []);
        const result = await roleService.bootstrapSuperAdmin({ caller });
        res.status(200).json(result);
        return;
      }

      if (route === "/v1/admin/roles/set") {
        assertAllowedKeys(body, ["targetUid", "role", "permissions", "reason"]);
        const result = await roleService.setUserRole({
          caller,
          targetUid: body.targetUid,
          role: body.role,
          permissions: body.permissions,
          reason: body.reason,
        });
        res.status(200).json(result);
        return;
      }

      if (route === "/v1/admin/roles/revoke") {
        assertAllowedKeys(body, ["targetUid", "reason"]);
        const result = await roleService.setUserRole({
          caller,
          targetUid: body.targetUid,
          role: "user",
          permissions: [],
          reason: body.reason,
        });
        res.status(200).json(result);
        return;
      }

      if (route === "/v1/admin/updates/notify") {
        assertAllowedKeys(body, ["updateId"]);
        const result = await updateService.notifyAppUpdate({
          caller,
          updateId: body.updateId,
        });
        res.status(200).json(result);
        return;
      }

      res.status(404).json({ ok: false, code: "NOT_FOUND", error: "Endpoint not found." });
    } catch (err) {
      if (err instanceof HttpError) {
        res.status(err.status).json({ ok: false, code: err.code, error: err.message });
        return;
      }
      console.error("nexoraAdminApi unexpected error:", err && err.message ? err.message : "unknown");
      res.status(500).json({ ok: false, code: "INTERNAL_ERROR", error: "Internal server error." });
    }
  }
);
