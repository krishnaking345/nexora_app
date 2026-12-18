# NEXORA Trusted Admin Management Backend

Firebase Cloud Functions (2nd gen) service using the **Firebase Admin SDK** for all privileged role and permission changes across the shared NEXORA Android App and any separate Admin Web Dashboard.

Direct client-side Firestore writes to `/admins/{uid}` and role-change audit entries in `/activity_logs` are strictly blocked by `firestore.rules`.

## Shared Firebase Identifiers
- **Firebase Project ID:** `gen-lang-client-0773615650`
- **Firestore Database ID:** `ai-studio-android-novaindi-a76a397a-8066-4ed4-8888-0df49cab73ed`
- **Bootstrap Super Admin:** `sayamlalharvans@gmail.com`

## Deploy Steps (requires Firebase CLI & Blaze plan)
1. Install dependencies:
   ```bash
   cd functions && npm install && cd ..
   ```
2. Optional — if connecting a separate Admin Web Dashboard, copy `functions/.env.example` to `functions/.env` and set `ALLOWED_ORIGINS` to your exact HTTPS dashboard origin(s) (comma-separated, never `*`).
3. Deploy the function:
   ```bash
   firebase login
   firebase deploy --only functions --project gen-lang-client-0773615650
   ```
4. Copy the deployed HTTPS URL of `nexoraAdminApi` into `admin_api_base_url` in `app/src/main/res/values/strings.xml` and rebuild NEXORA.

## HTTPS API Contract
Every endpoint requires:
- `POST`
- `Content-Type: application/json`
- `Authorization: Bearer <Firebase ID Token>` (verified with `checkRevoked = true`)

| Endpoint | Body | Description |
| --- | --- | --- |
| `/v1/admin/bootstrap` | `{}` | Initializes or upgrades the verified bootstrap Super Admin's `/admins/{uid}` record and custom claims (idempotent). |
| `/v1/admin/roles/set` | `{ "targetUid": "...", "role": "super_admin" \| "admin" \| "moderator" \| "user", "permissions"?: ["..."], "reason"?: "..." }` | Atomically updates role and permissions in a Firestore transaction, protects the last Super Admin and primary owner, blocks self-modification, writes an immutable audit log, and syncs Auth custom claims (revoking refresh tokens on demotion or permission removal). |
| `/v1/admin/roles/revoke` | `{ "targetUid": "...", "reason"?: "..." }` | Convenience alias to demote a staff member back to `user` and remove their `/admins/{uid}` record. |
| `/v1/admin/updates/notify` | `{ "updateId": "..." }` | Requires Super Admin or `manage_settings`. Sends an FCM push notification to all registered Android device tokens (with notifications enabled) for an active `app_updates/{updateId}` release, deduplicates tokens, prunes stale registrations, records delivery stats on the update document, and writes an `UPDATE_NOTIFICATION_SENT` audit log. |

### Valid Permission Keys
- `manage_users`
- `manage_content`
- `manage_notifications`
- `manage_settings`
- `view_logs`
- `manage_admins` *(assigned automatically to `super_admin` only; rejected for `admin` and `moderator`)*
