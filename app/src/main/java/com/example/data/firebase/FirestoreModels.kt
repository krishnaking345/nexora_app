package com.example.data.firebase

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object FirebaseConstants {
    const val FIREBASE_PROJECT_ID = "gen-lang-client-0773615650"
    const val BOOTSTRAP_ADMIN_EMAIL = "sayamlalharvans@gmail.com"
    const val DEPLOY_FUNCTIONS_COMMAND =
        "firebase deploy --only functions --project gen-lang-client-0773615650"
    const val TARGET_ADMIN = "admin"
    const val TARGET_APP_UPDATE = "app_update"

    const val COLLECTION_CATEGORIES = "categories"
    const val COLLECTION_WEBSITES = "websites"
    const val COLLECTION_USERS = "users"
    const val SUBCOLLECTION_FAVOURITES = "favourites"
    const val SUBCOLLECTION_VISITS = "visits"
    const val SUBCOLLECTION_DEVICE_TOKENS = "device_tokens"
    const val COLLECTION_ADMINS = "admins"
    const val COLLECTION_NOTIFICATIONS = "notifications"
    const val COLLECTION_APP_SETTINGS = "app_settings"
    const val COLLECTION_APP_UPDATES = "app_updates"
    const val COLLECTION_ACTIVITY_LOGS = "activity_logs"

    const val DOC_SETTINGS_GLOBAL = "global"

    const val STATUS_ACTIVE = "active"
    const val STATUS_SUSPENDED = "suspended"

    const val SEVERITY_INFO = "info"
    const val SEVERITY_UPDATE = "update"
    const val SEVERITY_ALERT = "alert"

    const val UPDATE_TYPE_NORMAL = "normal"
    const val UPDATE_TYPE_IMPORTANT = "important"
    const val UPDATE_TYPE_CRITICAL = "critical"

    const val ACTIVE_WINDOW_24H_MS = 24L * 60L * 60L * 1000L
    const val ACTIVE_WINDOW_7D_MS = 7L * 24L * 60L * 60L * 1000L

    const val DEFAULT_WELCOME_MESSAGE =
        "Welcome to NEXORA — Your sky-light glass gateway to verified streaming, anime, manga, gaming, education & tech."
    const val DEFAULT_MAINTENANCE_MESSAGE =
        "NEXORA is currently undergoing scheduled maintenance. Please check back shortly."
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@Immutable
@IgnoreExtraProperties
data class CategoryModel(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val iconKey: String = "language",
    val accentHex: Long = 0xFF0EA5E9L,
    val sortOrder: Int = 0,
    val defaultItem: Boolean = false,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class WebsiteModel(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val url: String = "",
    val categoryId: String = "",
    val logoUrl: String? = null,
    val accentHex: Long = 0xFF0EA5E9L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class UserProfileModel(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val accountStatus: String = FirebaseConstants.STATUS_ACTIVE,
    val adminNotes: String? = null,
    val totalVisits: Long = 0L,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class UserFavouriteModel(
    @DocumentId val id: String = "",
    val websiteId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class UserVisitModel(
    @DocumentId val id: String = "",
    val websiteId: String = "",
    val visitCount: Long = 1L,
    @ServerTimestamp val lastVisitedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class AdminRecordModel(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "",
    val roleLabel: String = "Admin",
    val permissions: List<String> = emptyList(),
    val grantedByUid: String = "",
    val updatedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class NotificationModel(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = FirebaseConstants.SEVERITY_INFO,
    val actionUrl: String? = null,
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class AppSettingsModel(
    @DocumentId val id: String = FirebaseConstants.DOC_SETTINGS_GLOBAL,
    val appName: String = "NEXORA",
    val tagline: String = "Explore • Stream • Discover",
    val welcomeMessage: String = FirebaseConstants.DEFAULT_WELCOME_MESSAGE,
    val announcementBanner: String = "",
    val announcementEnabled: Boolean = false,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = FirebaseConstants.DEFAULT_MAINTENANCE_MESSAGE,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@Immutable
@IgnoreExtraProperties
data class ActivityLogModel(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val adminRole: String? = null,
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val targetEmail: String? = null,
    val previousRole: String? = null,
    val newRole: String? = null,
    val reason: String? = null,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Immutable
data class AuthSessionInfo(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val emailVerified: Boolean
)
