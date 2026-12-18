package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.auth.toSessionInfo
import com.example.data.firebase.AdminBackendClient
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AppUpdateModel
import com.example.data.firebase.AuthSessionInfo
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.GithubReleaseUrlValidator
import com.example.data.firebase.OperationType
import com.example.data.firebase.UpdateNotifyResult
import com.example.data.firebase.UpdateType
import com.example.data.firebase.findFirestoreException
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.toAppUpdateModel
import com.example.data.notifications.NexoraNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Manages shared `app_updates` releases, per-user `device_tokens` FCM registration,
 * and authenticated global push dispatch via the Cloud Functions backend.
 */
class NexoraUpdateRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val backendClient: AdminBackendClient = AdminBackendClient(rawBaseUrl = "", auth = auth)
) {
    val isBackendConfigured: Boolean
        get() = backendClient.isConfigured

    @Volatile
    private var currentActorRole: AdminRole? = null

    fun setCurrentActorRole(role: AdminRole) {
        currentActorRole = if (role.hasPanelAccess) role else null
    }

    private fun requireSession(): AuthSessionInfo =
        auth.currentUser?.toSessionInfo()
            ?: throw IllegalStateException("You must be signed in with Google first.")

    private fun <T> Flow<T>.logError(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsError = findFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeActiveAppUpdates(uid: String): Flow<List<AppUpdateModel>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = FirebaseConstants.COLLECTION_APP_UPDATES
        emitAll(
            db.collection(path)
                .whereEqualTo("isActive", true)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .map { it.toAppUpdateModel() }
                        .sortedWith(
                            compareByDescending<AppUpdateModel> { it.versionCode }
                                .thenByDescending { it.releaseDate?.seconds ?: 0L }
                        )
                }
                .logError(uid, OperationType.LIST, path)
        )
    }

    fun observeAllAppUpdates(adminUid: String): Flow<List<AppUpdateModel>> = flow {
        require(adminUid.isNotBlank()) { "Admin UID must not be blank" }
        val path = FirebaseConstants.COLLECTION_APP_UPDATES
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.documents
                        .map { it.toAppUpdateModel() }
                        .sortedWith(
                            compareByDescending<AppUpdateModel> { it.isActive }
                                .thenByDescending { it.versionCode }
                                .thenByDescending { it.releaseDate?.seconds ?: 0L }
                        )
                }
                .logError(adminUid, OperationType.LIST, path)
        )
    }

    suspend fun saveAppUpdate(
        id: String?,
        rawVersionName: String,
        versionCode: Int,
        rawReleaseNotes: String,
        rawDownloadUrl: String,
        updateType: UpdateType,
        isActive: Boolean
    ): Result<Unit> {
        val cleanVersion = GithubReleaseUrlValidator.validateVersionName(rawVersionName)
            .getOrElse { return Result.failure(it) }
        if (versionCode !in 1..1_000_000_000) {
            return Result.failure(IllegalArgumentException("Version code must be a positive integer."))
        }
        val cleanNotes = rawReleaseNotes.trim()
        if (cleanNotes.length !in 4..4000) {
            return Result.failure(IllegalArgumentException("Release notes must be 4 to 4000 characters."))
        }
        val validUrl = GithubReleaseUrlValidator.validateDownloadUrl(rawDownloadUrl)
            .getOrElse { return Result.failure(it) }

        var path = FirebaseConstants.COLLECTION_APP_UPDATES
        val isCreate = id.isNullOrBlank()
        return try {
            val session = requireSession()
            val col = db.collection(FirebaseConstants.COLLECTION_APP_UPDATES)
            val docRef = if (isCreate) col.document() else col.document(id!!)
            path = docRef.path
            val now = FieldValue.serverTimestamp()

            val batch = db.batch()
            if (isActive) {
                val activeSnap = col.whereEqualTo("isActive", true).get().await()
                for (doc in activeSnap.docsOrEmpty()) {
                    if (doc.id != docRef.id) {
                        batch.update(doc.reference, mapOf("isActive" to false, "updatedAt" to now))
                    }
                }
            }

            if (isCreate) {
                batch.set(
                    docRef,
                    mapOf(
                        "versionName" to cleanVersion,
                        "versionCode" to versionCode,
                        "releaseNotes" to cleanNotes,
                        "downloadUrl" to validUrl,
                        "releaseDate" to now,
                        "updateType" to updateType.key,
                        "isActive" to isActive,
                        "createdByUid" to session.uid,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            } else {
                batch.update(
                    docRef,
                    mapOf(
                        "versionName" to cleanVersion,
                        "versionCode" to versionCode,
                        "releaseNotes" to cleanNotes,
                        "downloadUrl" to validUrl,
                        "updateType" to updateType.key,
                        "isActive" to isActive,
                        "updatedAt" to now
                    )
                )
            }
            batch.commit().await()

            appendAuditLog(
                session = session,
                action = if (isCreate) "UPDATE_CREATED" else "UPDATE_UPDATED",
                targetId = docRef.id,
                summary = "${if (isCreate) "Published" else "Updated"} NEXORA v$cleanVersion (build $versionCode, ${updateType.shortLabel}, active=$isActive)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAppUpdateActive(update: AppUpdateModel, active: Boolean): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_APP_UPDATES}/${update.id}"
        return try {
            val session = requireSession()
            val col = db.collection(FirebaseConstants.COLLECTION_APP_UPDATES)
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            if (active) {
                val activeSnap = col.whereEqualTo("isActive", true).get().await()
                for (doc in activeSnap.docsOrEmpty()) {
                    if (doc.id != update.id) {
                        batch.update(doc.reference, mapOf("isActive" to false, "updatedAt" to now))
                    }
                }
            }
            batch.update(col.document(update.id), mapOf("isActive" to active, "updatedAt" to now))
            batch.commit().await()
            appendAuditLog(
                session = session,
                action = if (active) "UPDATE_ACTIVATED" else "UPDATE_DEACTIVATED",
                targetId = update.id,
                summary = "${if (active) "Activated" else "Deactivated"} NEXORA ${update.formattedVersion} (build ${update.versionCode})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAppUpdate(update: AppUpdateModel): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_APP_UPDATES}/${update.id}"
        return try {
            val session = requireSession()
            db.document(path).delete().await()
            appendAuditLog(
                session = session,
                action = "UPDATE_DELETED",
                targetId = update.id,
                summary = "Deleted release ${update.formattedVersion} (build ${update.versionCode})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun notifyAppUpdate(updateId: String): Result<UpdateNotifyResult> {
        if (!backendClient.isConfigured) {
            return Result.failure(
                IllegalStateException(
                    "Deploy the NEXORA Cloud Functions backend and set admin_api_base_url to send FCM push notifications."
                )
            )
        }
        return backendClient.notifyAppUpdate(updateId)
    }

    suspend fun registerDeviceFcmToken(context: Context): Result<Unit> {
        if (auth.currentUser == null) return Result.success(Unit)
        return try {
            val token = withTimeoutOrNull(8_000L) {
                FirebaseMessaging.getInstance().token.await()
            }?.trim().orEmpty()
            if (token.length !in 20..4096) return Result.success(Unit)
            saveRefreshedFcmToken(context.applicationContext, token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not crash or surface alarming errors on devices without Google Play Services.
            Log.w(TAG, "FCM token retrieval skipped: ${e.javaClass.simpleName}")
            Result.failure(e)
        }
    }

    suspend fun saveRefreshedFcmToken(context: Context, rawToken: String): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val token = rawToken.trim()
        if (token.length !in 20..4096 || token.any { it.isWhitespace() }) {
            return Result.success(Unit)
        }
        val tokenHash = NexoraNotificationHelper.hashToken(token)
        val ref = db.collection(FirebaseConstants.COLLECTION_USERS)
            .document(uid)
            .collection(FirebaseConstants.SUBCOLLECTION_DEVICE_TOKENS)
            .document(tokenHash)
        val enabled = NexoraNotificationHelper.areNotificationsEnabled(context)
        val now = FieldValue.serverTimestamp()
        val versionName = BuildConfig.VERSION_NAME.trim().ifBlank { "1.0" }.take(32)
        val versionCode = BuildConfig.VERSION_CODE.coerceAtLeast(1)

        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "token" to token,
                        "platform" to "android",
                        "appVersionCode" to versionCode,
                        "appVersionName" to versionName,
                        "notificationsEnabled" to enabled,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "token" to token,
                        "appVersionCode" to versionCode,
                        "appVersionName" to versionName,
                        "notificationsEnabled" to enabled,
                        "updatedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/${FirebaseConstants.SUBCOLLECTION_DEVICE_TOKENS}/[redacted]")
            Result.failure(e)
        }
    }

    suspend fun unregisterCurrentDeviceFcmToken() {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        withTimeoutOrNull(2_500L) {
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await().trim()
                if (token.length in 20..4096) {
                    val tokenHash = NexoraNotificationHelper.hashToken(token)
                    db.collection(FirebaseConstants.COLLECTION_USERS)
                        .document(uid)
                        .collection(FirebaseConstants.SUBCOLLECTION_DEVICE_TOKENS)
                        .document(tokenHash)
                        .delete()
                        .await()
                }
            }
        }
    }

    private suspend fun appendAuditLog(
        session: AuthSessionInfo,
        action: String,
        targetId: String,
        summary: String
    ) {
        if (action == "UPDATE_NOTIFICATION_SENT") return
        try {
            val payload = buildMap<String, Any> {
                put("adminUid", session.uid)
                put("adminEmail", session.email)
                val role = currentActorRole
                if (role != null && role.hasPanelAccess) {
                    put("adminRole", role.key)
                }
                put("action", action.take(60))
                put("targetType", FirebaseConstants.TARGET_APP_UPDATE)
                put("targetId", targetId.take(128))
                put("summary", summary.take(240))
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection(FirebaseConstants.COLLECTION_ACTIVITY_LOGS).document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Update audit log write skipped: ${e.javaClass.simpleName}")
        }
    }

    private fun com.google.firebase.firestore.QuerySnapshot.docsOrEmpty() = documents

    private companion object {
        const val TAG = "NexoraUpdateRepo"
    }
}
