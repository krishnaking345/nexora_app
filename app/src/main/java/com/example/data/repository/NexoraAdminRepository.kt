package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.auth.toSessionInfo
import com.example.data.firebase.ActivityLogModel
import com.example.data.firebase.AdminRecordModel
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.AuthSessionInfo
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
import com.example.data.local.SeedData
import com.example.data.security.UrlValidator
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NexoraAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminSession(): AuthSessionInfo {
        return auth.currentUser?.toSessionInfo()
            ?: throw IllegalStateException("Admin session is not signed in.")
    }

    private fun <T> Flow<T>.logAdminError(adminUid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsError = findFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == adminUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeAllCategories(adminUid: String): Flow<List<CategoryModel>> = flow {
        val path = FirebaseConstants.COLLECTION_CATEGORIES
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(CategoryModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<CategoryModel> { it.sortOrder }.thenBy { it.name.lowercase() })
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllWebsites(adminUid: String): Flow<List<WebsiteModel>> = flow {
        val path = FirebaseConstants.COLLECTION_WEBSITES
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(WebsiteModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllUsers(adminUid: String): Flow<List<UserProfileModel>> = flow {
        val path = FirebaseConstants.COLLECTION_USERS
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(UserProfileModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastActiveAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllAdmins(adminUid: String): Flow<List<AdminRecordModel>> = flow {
        val path = FirebaseConstants.COLLECTION_ADMINS
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(AdminRecordModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.email.lowercase() }
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeAllNotifications(adminUid: String): Flow<List<NotificationModel>> = flow {
        val path = FirebaseConstants.COLLECTION_NOTIFICATIONS
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(NotificationModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeActivityLogs(adminUid: String): Flow<List<ActivityLogModel>> = flow {
        val path = FirebaseConstants.COLLECTION_ACTIVITY_LOGS
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLogModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeUserFavourites(adminUid: String, targetUserId: String): Flow<List<UserFavouriteModel>> = flow {
        val path = "${FirebaseConstants.COLLECTION_USERS}/$targetUserId/${FirebaseConstants.SUBCOLLECTION_FAVOURITES}"
        emitAll(
            db.collection(path).snapshots()
                .map { it.toObjects(UserFavouriteModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    fun observeUserVisits(adminUid: String, targetUserId: String): Flow<List<UserVisitModel>> = flow {
        val path = "${FirebaseConstants.COLLECTION_USERS}/$targetUserId/${FirebaseConstants.SUBCOLLECTION_VISITS}"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(UserVisitModel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastVisitedAt ?: Timestamp(0, 0) }
                }
                .logAdminError(adminUid, OperationType.LIST, path)
        )
    }

    suspend fun ensureBootstrapAdminRecord(session: AuthSessionInfo): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_ADMINS}/${session.uid}"
        return try {
            val ref = db.document(path)
            if (!ref.get().await().exists()) {
                ref.set(
                    mapOf(
                        "uid" to session.uid,
                        "email" to session.email,
                        "displayName" to session.displayName,
                        "roleLabel" to "Owner Admin",
                        "grantedByUid" to session.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Seeds the curated official directory ONLY if no categories exist yet (never overwrites existing data).
     */
    suspend fun seedDefaultDirectoryIfEmpty(): Result<Boolean> {
        return try {
            requireAdminSession()
            val existing = db.collection(FirebaseConstants.COLLECTION_CATEGORIES).limit(1).get().await()
            if (!existing.isEmpty) return Result.success(false)
            restoreDefaultDirectoryInternal(includeWelcomeNotice = true, actionName = "DIRECTORY_INITIALIZED")
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, FirebaseConstants.COLLECTION_CATEGORIES)
            Result.failure(e)
        }
    }

    suspend fun restoreDefaultDirectory(): Result<Unit> {
        return try {
            requireAdminSession()
            restoreDefaultDirectoryInternal(includeWelcomeNotice = false, actionName = "DIRECTORY_RESTORED")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, FirebaseConstants.COLLECTION_CATEGORIES)
            Result.failure(e)
        }
    }

    private suspend fun restoreDefaultDirectoryInternal(includeWelcomeNotice: Boolean, actionName: String) {
        val session = requireAdminSession()
        val existingCatIds = db.collection(FirebaseConstants.COLLECTION_CATEGORIES).get().await()
            .documents.map { it.id }.toSet()
        val existingSiteIds = db.collection(FirebaseConstants.COLLECTION_WEBSITES).get().await()
            .documents.map { it.id }.toSet()
        val settingsRef = db.collection(FirebaseConstants.COLLECTION_APP_SETTINGS)
            .document(FirebaseConstants.DOC_SETTINGS_GLOBAL)
        val settingsExists = settingsRef.get().await().exists()

        val now = FieldValue.serverTimestamp()
        val batch = db.batch()

        for (cat in SeedData.defaultCategories) {
            val docRef = db.collection(FirebaseConstants.COLLECTION_CATEGORIES).document(cat.slug)
            val base = mapOf(
                "name" to cat.name,
                "slug" to cat.slug,
                "iconKey" to cat.iconKey,
                "accentHex" to cat.accentHex,
                "sortOrder" to cat.sortOrder,
                "defaultItem" to true,
                "published" to true,
                "updatedAt" to now
            )
            if (cat.slug in existingCatIds) {
                batch.update(docRef, base)
            } else {
                batch.set(docRef, base + ("createdAt" to now))
            }
        }

        for (site in SeedData.defaultWebsites) {
            val siteId = UrlValidator.sanitizeSlug(site.name, "site")
            val docRef = db.collection(FirebaseConstants.COLLECTION_WEBSITES).document(siteId)
            val base = mapOf(
                "name" to site.name,
                "description" to site.description,
                "url" to site.url,
                "categoryId" to site.categorySlug,
                "accentHex" to site.accentHex,
                "featured" to site.isFeatured,
                "trending" to site.isTrending,
                "published" to true,
                "updatedAt" to now
            )
            if (siteId in existingSiteIds) {
                batch.update(docRef, base)
            } else {
                batch.set(docRef, base + ("createdAt" to now))
            }
        }

        if (!settingsExists) {
            batch.set(
                settingsRef,
                mapOf(
                    "appName" to "NEXORA",
                    "tagline" to "Explore • Stream • Discover",
                    "welcomeMessage" to FirebaseConstants.DEFAULT_WELCOME_MESSAGE,
                    "announcementBanner" to "",
                    "announcementEnabled" to false,
                    "maintenanceMode" to false,
                    "maintenanceMessage" to FirebaseConstants.DEFAULT_MAINTENANCE_MESSAGE,
                    "updatedByUid" to session.uid,
                    "updatedAt" to now
                )
            )
        }

        if (includeWelcomeNotice) {
            val notifRef = db.collection(FirebaseConstants.COLLECTION_NOTIFICATIONS).document("welcome-nexora")
            if (!notifRef.get().await().exists()) {
                batch.set(
                    notifRef,
                    mapOf(
                        "title" to "NEXORA Cloud Sync Active",
                        "message" to "Your directory, favourites, and live announcements now sync in real time with Cloud Firestore.",
                        "severity" to FirebaseConstants.SEVERITY_UPDATE,
                        "active" to true,
                        "createdByUid" to session.uid,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                )
            }
        }

        batch.commit().await()
        appendActivityLog(
            session = session,
            action = actionName,
            targetType = "directory",
            targetId = "default",
            summary = "Loaded ${SeedData.defaultCategories.size} categories and ${SeedData.defaultWebsites.size} official platforms"
        )
    }

    suspend fun saveWebsite(
        id: String?,
        name: String,
        description: String,
        rawUrl: String,
        categoryId: String,
        rawLogoUrl: String?,
        accentHex: Long,
        featured: Boolean,
        trending: Boolean,
        published: Boolean
    ): Result<Unit> {
        val cleanName = name.trim()
        val cleanDesc = description.trim()
        if (cleanName.length !in 2..60) {
            return Result.failure(IllegalArgumentException("Name must be 2 to 60 characters."))
        }
        if (cleanDesc.length !in 8..240) {
            return Result.failure(IllegalArgumentException("Description must be 8 to 240 characters."))
        }
        if (!UrlValidator.isValidDocumentId(categoryId)) {
            return Result.failure(IllegalArgumentException("Please choose a valid category."))
        }
        val validUrl = UrlValidator.sanitizeAndValidateHttpsUrl(rawUrl).getOrElse {
            return Result.failure(it)
        }
        val trimmedLogo = rawLogoUrl?.trim().orEmpty()
        val validLogo = if (trimmedLogo.isBlank()) {
            null
        } else {
            UrlValidator.sanitizeAndValidateHttpsUrl(trimmedLogo).getOrElse {
                return Result.failure(IllegalArgumentException("Logo URL must be a valid HTTPS link."))
            }
        }

        var path = FirebaseConstants.COLLECTION_WEBSITES
        return try {
            val session = requireAdminSession()
            val now = FieldValue.serverTimestamp()
            val col = db.collection(FirebaseConstants.COLLECTION_WEBSITES)
            val isCreate = id.isNullOrBlank()
            val docRef = if (isCreate) col.document() else col.document(id!!)
            path = docRef.path
            if (isCreate) {
                val payload = buildMap<String, Any> {
                    put("name", cleanName)
                    put("description", cleanDesc)
                    put("url", validUrl)
                    put("categoryId", categoryId)
                    if (validLogo != null) put("logoUrl", validLogo)
                    put("accentHex", accentHex)
                    put("featured", featured)
                    put("trending", trending)
                    put("published", published)
                    put("createdAt", now)
                    put("updatedAt", now)
                }
                docRef.set(payload).await()
                appendActivityLog(session, "WEBSITE_CREATED", "website", docRef.id, "Added $cleanName")
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "url" to validUrl,
                    "categoryId" to categoryId,
                    "accentHex" to accentHex,
                    "featured" to featured,
                    "trending" to trending,
                    "published" to published,
                    "updatedAt" to now,
                    "logoUrl" to (validLogo ?: FieldValue.delete())
                )
                docRef.update(updates).await()
                appendActivityLog(session, "WEBSITE_UPDATED", "website", docRef.id, "Updated $cleanName")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleWebsiteFlag(website: WebsiteModel, field: String, newValue: Boolean): Result<Unit> {
        require(field in setOf("featured", "trending", "published")) { "Unsupported flag: $field" }
        val path = "${FirebaseConstants.COLLECTION_WEBSITES}/${website.id}"
        return try {
            val session = requireAdminSession()
            db.document(path).update(
                mapOf(field to newValue, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            appendActivityLog(
                session,
                "WEBSITE_${field.uppercase()}",
                "website",
                website.id,
                "Set $field=$newValue for ${website.name}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWebsite(website: WebsiteModel): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_WEBSITES}/${website.id}"
        return try {
            val session = requireAdminSession()
            db.document(path).delete().await()
            appendActivityLog(session, "WEBSITE_DELETED", "website", website.id, "Deleted ${website.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCategory(
        id: String?,
        name: String,
        iconKey: String,
        accentHex: Long,
        sortOrder: Int,
        published: Boolean,
        defaultItem: Boolean = false
    ): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.length !in 2..40) {
            return Result.failure(IllegalArgumentException("Category name must be 2 to 40 characters."))
        }
        val slug = UrlValidator.sanitizeSlug(cleanName, "cat")
        val boundedOrder = sortOrder.coerceIn(0, 9999)
        var path = FirebaseConstants.COLLECTION_CATEGORIES
        return try {
            val session = requireAdminSession()
            val now = FieldValue.serverTimestamp()
            val col = db.collection(FirebaseConstants.COLLECTION_CATEGORIES)
            val isCreate = id.isNullOrBlank()
            val docRef = if (isCreate) col.document(slug) else col.document(id!!)
            path = docRef.path
            if (isCreate) {
                if (docRef.get().await().exists()) {
                    return Result.failure(IllegalArgumentException("A category with slug '$slug' already exists."))
                }
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "slug" to slug,
                        "iconKey" to iconKey.trim().ifBlank { "language" }.take(32),
                        "accentHex" to accentHex,
                        "sortOrder" to boundedOrder,
                        "defaultItem" to defaultItem,
                        "published" to published,
                        "createdAt" to now,
                        "updatedAt" to now
                    )
                ).await()
                appendActivityLog(session, "CATEGORY_CREATED", "category", docRef.id, "Created category $cleanName")
            } else {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "slug" to slug,
                        "iconKey" to iconKey.trim().ifBlank { "language" }.take(32),
                        "accentHex" to accentHex,
                        "sortOrder" to boundedOrder,
                        "published" to published,
                        "updatedAt" to now
                    )
                ).await()
                appendActivityLog(session, "CATEGORY_UPDATED", "category", docRef.id, "Updated category $cleanName")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(category: CategoryModel, linkedWebsitesCount: Int): Result<Unit> {
        if (linkedWebsitesCount > 0) {
            return Result.failure(
                IllegalStateException("Move or delete the $linkedWebsitesCount website(s) in this category first.")
            )
        }
        val path = "${FirebaseConstants.COLLECTION_CATEGORIES}/${category.id}"
        return try {
            val session = requireAdminSession()
            db.document(path).delete().await()
            appendActivityLog(session, "CATEGORY_DELETED", "category", category.id, "Deleted category ${category.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAccount(
        user: UserProfileModel,
        newStatus: String,
        adminNotes: String?
    ): Result<Unit> {
        if (newStatus !in setOf(FirebaseConstants.STATUS_ACTIVE, FirebaseConstants.STATUS_SUSPENDED)) {
            return Result.failure(IllegalArgumentException("Invalid account status."))
        }
        val cleanNotes = adminNotes?.trim()?.take(500).orEmpty()
        val path = "${FirebaseConstants.COLLECTION_USERS}/${user.uid}"
        return try {
            val session = requireAdminSession()
            val updates = mapOf<String, Any>(
                "accountStatus" to newStatus,
                "adminNotes" to (if (cleanNotes.isBlank()) FieldValue.delete() else cleanNotes),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(updates).await()
            appendActivityLog(
                session,
                if (newStatus == FirebaseConstants.STATUS_SUSPENDED) "USER_SUSPENDED" else "USER_UPDATED",
                "user",
                user.uid,
                "Updated ${user.email} (status=$newStatus)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun grantAdminAccess(
        targetUid: String,
        email: String,
        displayName: String,
        roleLabel: String
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanEmail = email.trim()
        val cleanName = displayName.trim().ifBlank { "Administrator" }.take(80)
        val cleanRole = roleLabel.trim().ifBlank { "Admin" }.take(40)
        if (!UrlValidator.isValidDocumentId(cleanUid)) {
            return Result.failure(IllegalArgumentException("Invalid user UID format."))
        }
        if (cleanEmail.length !in 3..160 || !cleanEmail.contains('@')) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val path = "${FirebaseConstants.COLLECTION_ADMINS}/$cleanUid"
        return try {
            val session = requireAdminSession()
            val ref = db.document(path)
            if (ref.get().await().exists()) {
                ref.update(
                    mapOf(
                        "displayName" to cleanName,
                        "roleLabel" to cleanRole
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "uid" to cleanUid,
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "roleLabel" to cleanRole,
                        "grantedByUid" to session.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            appendActivityLog(session, "ADMIN_GRANTED", "admin", cleanUid, "Granted $cleanRole access to $cleanEmail")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAdminAccess(record: AdminRecordModel): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_ADMINS}/${record.uid}"
        return try {
            val session = requireAdminSession()
            if (record.uid == session.uid) {
                return Result.failure(IllegalStateException("You cannot revoke your own admin access."))
            }
            db.document(path).delete().await()
            appendActivityLog(session, "ADMIN_REVOKED", "admin", record.uid, "Revoked admin access for ${record.email}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNotification(
        id: String?,
        title: String,
        message: String,
        severity: String,
        rawActionUrl: String?,
        active: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.length !in 2..80) {
            return Result.failure(IllegalArgumentException("Title must be 2 to 80 characters."))
        }
        if (cleanMsg.length !in 4..400) {
            return Result.failure(IllegalArgumentException("Message must be 4 to 400 characters."))
        }
        if (severity !in setOf(FirebaseConstants.SEVERITY_INFO, FirebaseConstants.SEVERITY_UPDATE, FirebaseConstants.SEVERITY_ALERT)) {
            return Result.failure(IllegalArgumentException("Invalid severity level."))
        }
        val trimmedUrl = rawActionUrl?.trim().orEmpty()
        val validUrl = if (trimmedUrl.isBlank()) {
            null
        } else {
            UrlValidator.sanitizeAndValidateHttpsUrl(trimmedUrl).getOrElse {
                return Result.failure(IllegalArgumentException("Action URL must be a valid HTTPS link."))
            }
        }
        var path = FirebaseConstants.COLLECTION_NOTIFICATIONS
        return try {
            val session = requireAdminSession()
            val now = FieldValue.serverTimestamp()
            val col = db.collection(FirebaseConstants.COLLECTION_NOTIFICATIONS)
            val isCreate = id.isNullOrBlank()
            val docRef = if (isCreate) col.document() else col.document(id!!)
            path = docRef.path
            if (isCreate) {
                val payload = buildMap<String, Any> {
                    put("title", cleanTitle)
                    put("message", cleanMsg)
                    put("severity", severity)
                    if (validUrl != null) put("actionUrl", validUrl)
                    put("active", active)
                    put("createdByUid", session.uid)
                    put("createdAt", now)
                    put("updatedAt", now)
                }
                docRef.set(payload).await()
                appendActivityLog(session, "NOTIFICATION_CREATED", "notification", docRef.id, "Published '$cleanTitle'")
            } else {
                docRef.update(
                    mapOf<String, Any>(
                        "title" to cleanTitle,
                        "message" to cleanMsg,
                        "severity" to severity,
                        "actionUrl" to (validUrl ?: FieldValue.delete()),
                        "active" to active,
                        "updatedAt" to now
                    )
                ).await()
                appendActivityLog(session, "NOTIFICATION_UPDATED", "notification", docRef.id, "Updated '$cleanTitle'")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (id.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleNotificationActive(notification: NotificationModel, active: Boolean): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_NOTIFICATIONS}/${notification.id}"
        return try {
            val session = requireAdminSession()
            db.document(path).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            appendActivityLog(
                session,
                if (active) "NOTIFICATION_ACTIVATED" else "NOTIFICATION_ARCHIVED",
                "notification",
                notification.id,
                "${if (active) "Activated" else "Archived"} '${notification.title}'"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notification: NotificationModel): Result<Unit> {
        val path = "${FirebaseConstants.COLLECTION_NOTIFICATIONS}/${notification.id}"
        return try {
            val session = requireAdminSession()
            db.document(path).delete().await()
            appendActivityLog(session, "NOTIFICATION_DELETED", "notification", notification.id, "Deleted '${notification.title}'")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveGlobalSettings(settings: AppSettingsModel): Result<Unit> {
        val cleanName = settings.appName.trim()
        if (cleanName.length !in 1..40) {
            return Result.failure(IllegalArgumentException("App name must be 1 to 40 characters."))
        }
        val path = "${FirebaseConstants.COLLECTION_APP_SETTINGS}/${FirebaseConstants.DOC_SETTINGS_GLOBAL}"
        return try {
            val session = requireAdminSession()
            val ref = db.document(path)
            val payload = mapOf(
                "appName" to cleanName,
                "tagline" to settings.tagline.trim().take(120),
                "welcomeMessage" to settings.welcomeMessage.trim().take(320),
                "announcementBanner" to settings.announcementBanner.trim().take(200),
                "announcementEnabled" to settings.announcementEnabled,
                "maintenanceMode" to settings.maintenanceMode,
                "maintenanceMessage" to settings.maintenanceMessage.trim().take(300)
                    .ifBlank { FirebaseConstants.DEFAULT_MAINTENANCE_MESSAGE },
                "updatedByUid" to session.uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (ref.get().await().exists()) {
                ref.update(payload).await()
            } else {
                ref.set(payload).await()
            }
            appendActivityLog(session, "SETTINGS_UPDATED", "settings", FirebaseConstants.DOC_SETTINGS_GLOBAL, "Updated global app settings")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun appendActivityLog(
        session: AuthSessionInfo,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        val path = FirebaseConstants.COLLECTION_ACTIVITY_LOGS
        try {
            db.collection(path).document().set(
                mapOf(
                    "adminUid" to session.uid,
                    "adminEmail" to session.email,
                    "action" to action.take(60),
                    "targetType" to targetType.take(40),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(240),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }
}
