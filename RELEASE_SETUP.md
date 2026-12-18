# NEXORA Release, FCM & GitHub APK Setup Guide

## Preserved App & Firebase Identifiers
- **Android Package (`applicationId`):** `com.aistudio.novaindia.krmpvx`
- **Release Key Alias:** `upload` *(keep this exact alias to preserve update signing compatibility)*
- **Firebase Project ID:** `gen-lang-client-0773615650`
- **Firestore Database ID:** `ai-studio-android-novaindi-a76a397a-8066-4ed4-8888-0df49cab73ed`

> Never commit `.jks`, `.keystore`, `.p12`, `.env`, or Firebase service account JSON files to GitHub.

---

## 1. Enable Firebase Cloud Messaging (FCM API V1)
1. Open the Firebase Console for project `gen-lang-client-0773615650`.
2. Go to **Project Settings -> Cloud Messaging**.
3. Confirm **Firebase Cloud Messaging API (V1)** is enabled (no legacy Server Key is needed or used).

## 2. Deploy the Cloud Functions Push Backend
Publishing releases in **Admin Dashboard -> App Updates** and showing in-app banners work immediately using Cloud Firestore. To activate **Send Push to All Users** (and Admin Management role changes):
1. Ensure the Firebase project is on the **Blaze** plan.
2. Run:
   ```bash
   cd functions && npm install && cd ..
   firebase login
   firebase deploy --only functions --project gen-lang-client-0773615650
   ```
3. Paste the deployed `nexoraAdminApi` HTTPS URL into `admin_api_base_url` in `app/src/main/res/values/strings.xml`.

## 3. Configure Release Signing for GitHub Actions
If you already have a NEXORA release keystore, **reuse it** so existing users can install updates over their current app without uninstalling. Otherwise, create one once with alias `upload` and back it up securely:

```bash
keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

Encode the keystore to base64:
```bash
base64 -w 0 my-upload-key.jks
```

Add these secrets under **GitHub Repository -> Settings -> Secrets and variables -> Actions**:

| Secret Name | Required | Description |
| --- | --- | --- |
| `KEYSTORE_BASE64` | Yes | Base64-encoded `.jks` keystore containing key alias `upload`. |
| `STORE_PASSWORD` | Yes | Keystore password. |
| `KEY_PASSWORD` | Yes | Key password for alias `upload`. |
| `GOOGLE_SERVICES_JSON_BASE64` | Only if excluded from git | Base64-encoded `app/google-services.json` (used only when the file is absent in the checkout). |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Optional | Raw JSON of a Firebase service account with **Cloud Datastore User** access to automatically insert/update `app_updates` after a GitHub Release is created. If omitted, copy the APK URL from the GitHub Release and paste it in **Admin Dashboard -> App Updates**. |

## 4. Register Release SHA-1 & SHA-256 for Google Sign-In
Extract fingerprints from your release keystore:
```bash
keytool -list -v -keystore my-upload-key.jks -alias upload
```
Add both the **SHA-1** and **SHA-256** fingerprints to the Android app `com.aistudio.novaindia.krmpvx` inside **Firebase Console -> Project Settings -> Your apps**, then download the updated `app/google-services.json` before releasing (or update `GOOGLE_SERVICES_JSON_BASE64`).

## 5. Ship a New Update
1. Increment `versionCode` (e.g., `1` -> `2`) and `versionName` (e.g., `"1.0"` -> `"1.1.0"`) in `app/build.gradle.kts`.
2. Commit and push a matching tag (e.g., `git tag v1.1.0 && git push origin v1.1.0`) — or run **Build & Publish Signed NEXORA APK** manually from the GitHub **Actions** tab.
3. Open **NEXORA -> Admin Dashboard -> App Updates**:
   - Paste the GitHub Release APK URL (`https://github.com/<owner>/<repo>/releases/download/<tag>/<file>.apk`), version info, release notes, and update type (`Normal`, `Important`, or `Critical`) — or confirm the record auto-created by GitHub Actions.
   - Tap **Send Push** to notify all registered Android users and review delivery statistics.
