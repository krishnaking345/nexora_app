"use strict";

/**
 * Optional CI helper invoked by .github/workflows/release-apk.yml when the
 * FIREBASE_SERVICE_ACCOUNT_JSON secret is configured.
 *
 * Reads all parameters from environment variables (never shell-interpolated flags)
 * and writes/updates a release record in the shared named Firestore database.
 */
const fs = require("node:fs");
const { initializeApp, cert } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { isValidGithubReleaseApkUrl, VALID_UPDATE_TYPES } = require("./updateService");

const DEFAULT_DATABASE_ID = "ai-studio-android-novaindi-a76a397a-8066-4ed4-8888-0df49cab73ed";

async function main() {
  const credPath = (process.env.GOOGLE_APPLICATION_CREDENTIALS || "").trim();
  if (!credPath || !fs.existsSync(credPath)) {
    throw new Error("GOOGLE_APPLICATION_CREDENTIALS file not found.");
  }
  const serviceAccount = JSON.parse(fs.readFileSync(credPath, "utf8"));
  const databaseId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID).trim();

  const rawVersionName = (process.env.RELEASE_VERSION_NAME || "").trim().replace(/^[vV]/, "");
  const versionCode = Number.parseInt((process.env.RELEASE_VERSION_CODE || "").trim(), 10);
  const downloadUrl = (process.env.RELEASE_DOWNLOAD_URL || "").trim();
  const updateType = (process.env.RELEASE_UPDATE_TYPE || "normal").trim().toLowerCase();
  const isActive = (process.env.RELEASE_IS_ACTIVE || "true").trim().toLowerCase() === "true";
  const releaseNotes = (process.env.RELEASE_NOTES || "").trim() || `NEXORA v${rawVersionName} release.`;

  if (!rawVersionName || rawVersionName.length > 32) {
    throw new Error("RELEASE_VERSION_NAME must be 1 to 32 characters.");
  }
  if (!Number.isInteger(versionCode) || versionCode < 1) {
    throw new Error("RELEASE_VERSION_CODE must be a positive integer.");
  }
  if (!isValidGithubReleaseApkUrl(downloadUrl)) {
    throw new Error("RELEASE_DOWNLOAD_URL must be a verified HTTPS GitHub Release .apk URL.");
  }
  if (!VALID_UPDATE_TYPES.has(updateType)) {
    throw new Error(`RELEASE_UPDATE_TYPE must be one of: ${[...VALID_UPDATE_TYPES].join(", ")}`);
  }

  const app = initializeApp({ credential: cert(serviceAccount) });
  const db = getFirestore(app, databaseId);

  const safeSlug = rawVersionName.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
  const docId = `v${safeSlug}-b${versionCode}`.slice(0, 120);
  const col = db.collection("app_updates");
  const docRef = col.doc(docId);
  const existing = await docRef.get();
  const now = FieldValue.serverTimestamp();

  const batch = db.batch();
  if (isActive) {
    const activeSnap = await col.where("isActive", "==", true).get();
    for (const activeDoc of activeSnap.docs) {
      if (activeDoc.id !== docId) {
        batch.update(activeDoc.ref, { isActive: false, updatedAt: now });
      }
    }
  }

  if (existing.exists) {
    batch.update(docRef, {
      versionName: rawVersionName,
      versionCode,
      releaseNotes: releaseNotes.slice(0, 4000),
      downloadUrl,
      updateType,
      isActive,
      updatedAt: now,
    });
  } else {
    batch.set(docRef, {
      versionName: rawVersionName,
      versionCode,
      releaseNotes: releaseNotes.slice(0, 4000),
      downloadUrl,
      releaseDate: now,
      updateType,
      isActive,
      createdByUid: "github-actions",
      createdAt: now,
      updatedAt: now,
    });
  }

  batch.set(db.collection("activity_logs").doc(), {
    adminUid: "github-actions",
    adminEmail: "github-actions@ci.local",
    action: existing.exists ? "UPDATE_UPDATED" : "UPDATE_CREATED",
    targetType: "app_update",
    targetId: docId,
    summary: `GitHub Actions published NEXORA v${rawVersionName} (build ${versionCode}, active=${isActive})`.slice(0, 240),
    createdAt: now,
  });

  await batch.commit();
  console.log(`Saved app_updates/${docId} (v${rawVersionName}, build ${versionCode}, active=${isActive}).`);
}

main().catch((err) => {
  console.error("Failed to publish release to Firestore:", err && err.message ? err.message : err);
  process.exit(1);
});
