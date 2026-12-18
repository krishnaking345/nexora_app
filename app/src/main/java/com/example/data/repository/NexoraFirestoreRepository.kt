package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.auth.toSessionInfo
import com.example.data.firebase.AdminRecordModel
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.OperationType
import com.example.data.firebase.UserFavouriteModel
import com.example.data.firebase.UserProfileModel
import com.example.data.firebase.UserVisitModel
import com.example.data.firebase.WebsiteModel
import com.example.data.firebase.findFirestoreException
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.PreferencesManager
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexoraFirestoreRepository(
    private val db: FirebaseFirestore,
    private val preferencesManager: PreferencesManager,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, preferencesManager: PreferencesManager) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        preferencesManager = preferencesManager
    )

    val preferencesFlow: Flow<UserPreferences> = preferencesManager.preferencesFlow

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrow(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsError = findFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    /**
     * Creates or refreshes the signed-in user's profile under /users/{uid}.
     * Never writes RBAC fields; initial accountStatus is strictly "active".
     */
    suspend fun syncCurrentUserProfile(): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in."))
        val session = currentUser.toSessionInfo()
        val path = "${FirebaseConstants.COLLECTION_USERS}/${session.uid}"
        return try {
            val docRef = db.collection(FirebaseConstants.COLLECTION_USERS).document(session.uid)
            val snapshot = docRef.get().await()
            val now = FieldValue.serverTimestamp()
            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("uid", session.uid)
                    put("displayName", session.displayName)
                    put("email", session.email)
                    if (!session.photoUrl.isNullOrBlank()) put("photoUrl", session.photoUrl)
                    put("accountStatus", FirebaseConstants.STATUS_ACTIVE)
                    put("totalVisits", 0L)
                    put("lastActiveAt", now)
                    put("createdAt", now)
                    put("updatedAt", now)
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", session.displayName)
                    put("email", session.email)
                    if (!session.photoUrl.isNullOrBlank()) put("photoUrl", session.photoUrl)
                    put("lastActiveAt", now)
                    put("updatedAt", now)
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePublishedCategories(uid: String): Flow<List<CategoryModel>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = FirebaseConstants.COLLECTION_CATEGORIES
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CategoryModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<CategoryModel> { it.sortOrder }.thenBy { it.name.lowercase() })
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observePublishedWebsites(uid: String): Flow<List<WebsiteModel>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = FirebaseConstants.COLLECTION_WEBSITES
        emitAll(
            db.collection(path)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WebsiteModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeActiveNotifications(uid: String): Flow<List<NotificationModel>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = FirebaseConstants.COLLECTION_NOTIFICATIONS
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeGlobalSettings(uid: String): Flow<AppSettingsModel> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "${FirebaseConstants.COLLECTION_APP_SETTINGS}/${FirebaseConstants.DOC_SETTINGS_GLOBAL}"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppSettingsModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AppSettingsModel()
                    } else {
                        AppSettingsModel()
                    }
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfileModel?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "${FirebaseConstants.COLLECTION_USERS}/$uid"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfileModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observeOwnAdminRecord(uid: String): Flow<AdminRecordModel?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "${FirebaseConstants.COLLECTION_ADMINS}/$uid"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AdminRecordModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logAndRethrow(uid, OperationType.GET, path)
        )
    }

    fun observeUserFavourites(uid: String): Flow<Set<String>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "${FirebaseConstants.COLLECTION_USERS}/$uid/${FirebaseConstants.SUBCOLLECTION_FAVOURITES}"
        emitAll(
            db.collection(FirebaseConstants.COLLECTION_USERS)
                .document(uid)
                .collection(FirebaseConstants.SUBCOLLECTION_FAVOURITES)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserFavouriteModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { it.websiteId.ifBlank { it.id }.takeIf(String::isNotBlank) }
                        .toSet()
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    fun observeUserVisits(uid: String): Flow<Map<String, UserVisitModel>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "${FirebaseConstants.COLLECTION_USERS}/$uid/${FirebaseConstants.SUBCOLLECTION_VISITS}"
        emitAll(
            db.collection(FirebaseConstants.COLLECTION_USERS)
                .document(uid)
                .collection(FirebaseConstants.SUBCOLLECTION_VISITS)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserVisitModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associateBy { it.websiteId.ifBlank { it.id } }
                }
                .logAndRethrow(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleFavourite(websiteId: String, currentlyFavourite: Boolean): Result<Unit> {
        var path = "users/unknown/favourites/$websiteId"
        return try {
            val uid = requireUserId()
            require(websiteId.isNotBlank()) { "Website ID cannot be blank." }
            val ref = db.collection(FirebaseConstants.COLLECTION_USERS)
                .document(uid)
                .collection(FirebaseConstants.SUBCOLLECTION_FAVOURITES)
                .document(websiteId)
            path = ref.path
            if (currentlyFavourite) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "websiteId" to websiteId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyFavourite) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordVisit(websiteId: String): Result<Unit> {
        var path = "users/unknown/visits/$websiteId"
        return try {
            val uid = requireUserId()
            require(websiteId.isNotBlank()) { "Website ID cannot be blank." }
            val userRef = db.collection(FirebaseConstants.COLLECTION_USERS).document(uid)
            val visitRef = userRef.collection(FirebaseConstants.SUBCOLLECTION_VISITS).document(websiteId)
            path = visitRef.path
            val existingVisit = visitRef.get().await()
            val userExists = userRef.get().await().exists()
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            if (!existingVisit.exists()) {
                batch.set(
                    visitRef,
                    mapOf(
                        "websiteId" to websiteId,
                        "visitCount" to 1L,
                        "lastVisitedAt" to now,
                        "createdAt" to now
                    )
                )
            } else {
                batch.update(
                    visitRef,
                    mapOf(
                        "visitCount" to FieldValue.increment(1L),
                        "lastVisitedAt" to now
                    )
                )
            }
            if (userExists) {
                batch.update(
                    userRef,
                    mapOf(
                        "totalVisits" to FieldValue.increment(1L),
                        "lastActiveAt" to now,
                        "updatedAt" to now
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearRecentVisits(): Result<Unit> {
        var path = "users/unknown/visits"
        return try {
            val uid = requireUserId()
            val col = db.collection(FirebaseConstants.COLLECTION_USERS)
                .document(uid)
                .collection(FirebaseConstants.SUBCOLLECTION_VISITS)
            path = col.path
            val snap = col.get().await()
            if (snap.isEmpty) return Result.success(Unit)
            for (chunk in snap.documents.chunked(450)) {
                val batch = db.batch()
                for (doc in chunk) {
                    batch.delete(doc.reference)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferencesManager.setThemeMode(mode)

    suspend fun setLowEndPerformanceMode(enabled: Boolean) =
        preferencesManager.setLowEndPerformanceMode(enabled)

    suspend fun setDismissedUpdateVersionCode(versionCode: Int) =
        preferencesManager.setDismissedUpdateVersionCode(versionCode)

    suspend fun setNotificationPromptShown(shown: Boolean) =
        preferencesManager.setNotificationPromptShown(shown)

    suspend fun addSearchQuery(query: String) = preferencesManager.addSearchQuery(query)

    suspend fun clearSearchHistory() = preferencesManager.clearSearchHistory()
}
