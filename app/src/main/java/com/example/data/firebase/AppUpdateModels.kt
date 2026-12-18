package com.example.data.firebase

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.net.URI

enum class UpdateType(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    NORMAL(
        key = FirebaseConstants.UPDATE_TYPE_NORMAL,
        label = "Normal Update",
        shortLabel = "Normal",
        description = "Recommended improvements and fixes. You can update whenever convenient."
    ),
    IMPORTANT(
        key = FirebaseConstants.UPDATE_TYPE_IMPORTANT,
        label = "Important Update",
        shortLabel = "Important",
        description = "Contains notable improvements or fixes. Updating soon is strongly recommended."
    ),
    CRITICAL(
        key = FirebaseConstants.UPDATE_TYPE_CRITICAL,
        label = "Critical Update",
        shortLabel = "Critical",
        description = "Important security or compatibility update. Please update promptly; your current version remains usable in the meantime."
    );

    companion object {
        fun fromKey(raw: String?): UpdateType =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

@Immutable
data class AppUpdateModel(
    val id: String = "",
    val versionName: String = "",
    val versionCode: Int = 0,
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val releaseDate: Timestamp? = null,
    val updateType: String = FirebaseConstants.UPDATE_TYPE_NORMAL,
    val isActive: Boolean = false,
    val createdByUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val notificationTargetCount: Int? = null,
    val notificationSentCount: Int? = null,
    val notificationFailureCount: Int? = null,
    val invalidTokensRemoved: Int? = null,
    val dispatchCount: Int = 0,
    val lastNotifiedAt: Timestamp? = null,
    val lastNotifiedByUid: String? = null,
    val lastNotifiedByEmail: String? = null
) {
    val parsedType: UpdateType
        get() = UpdateType.fromKey(updateType)

    val formattedVersion: String
        get() = "v${versionName.trim().removePrefix("v").removePrefix("V")}"

    val hasBeenNotified: Boolean
        get() = dispatchCount > 0 || lastNotifiedAt != null
}

@Immutable
data class UpdateNotifyResult(
    val updateId: String,
    val versionName: String,
    val versionCode: Int,
    val targetCount: Int,
    val sentCount: Int,
    val failureCount: Int,
    val invalidTokensRemoved: Int,
    val skippedDisabledCount: Int,
    val uniqueUserCount: Int,
    val message: String
)

/**
 * Explicit DocumentSnapshot mapping so the exact Firestore field name `isActive`
 * is never mangled to `active` by JVM/Kotlin `is`-prefix getter reflection.
 */
fun DocumentSnapshot.toAppUpdateModel(): AppUpdateModel {
    val behavior = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    return AppUpdateModel(
        id = id,
        versionName = getString("versionName").orEmpty(),
        versionCode = getLong("versionCode")?.toInt() ?: 0,
        releaseNotes = getString("releaseNotes").orEmpty(),
        downloadUrl = getString("downloadUrl").orEmpty(),
        releaseDate = getTimestamp("releaseDate", behavior),
        updateType = getString("updateType") ?: FirebaseConstants.UPDATE_TYPE_NORMAL,
        isActive = getBoolean("isActive") == true,
        createdByUid = getString("createdByUid").orEmpty(),
        createdAt = getTimestamp("createdAt", behavior),
        updatedAt = getTimestamp("updatedAt", behavior),
        notificationTargetCount = getLong("notificationTargetCount")?.toInt(),
        notificationSentCount = getLong("notificationSentCount")?.toInt(),
        notificationFailureCount = getLong("notificationFailureCount")?.toInt(),
        invalidTokensRemoved = getLong("invalidTokensRemoved")?.toInt(),
        dispatchCount = getLong("dispatchCount")?.toInt() ?: 0,
        lastNotifiedAt = getTimestamp("lastNotifiedAt", behavior),
        lastNotifiedByUid = getString("lastNotifiedByUid"),
        lastNotifiedByEmail = getString("lastNotifiedByEmail")
    )
}

object GithubReleaseUrlValidator {
    private val VERSION_NAME_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9._\\- +]*$")
    private val GITHUB_APK_REGEX = Regex(
        "^https://github\\.com/[a-zA-Z0-9][a-zA-Z0-9_\\.\\-]*/[a-zA-Z0-9][a-zA-Z0-9_\\.\\-]*/releases/(download/[^\\s?#\\\\/]+/[^\\s?#\\\\/]+|latest/download/[^\\s?#\\\\/]+)\\.apk$"
    )
    private val ENCODED_TRAVERSAL_REGEX = Regex("%2[eEfF]")

    fun validateDownloadUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("GitHub APK download URL is required."))
        }
        if (trimmed.length !in 40..500) {
            return Result.failure(
                IllegalArgumentException("Use a full HTTPS GitHub Release APK URL (40 to 500 characters).")
            )
        }
        if (!trimmed.startsWith("https://github.com/")) {
            return Result.failure(
                IllegalArgumentException("Download URL must start with https://github.com/.")
            )
        }
        if (trimmed.contains("..") || ENCODED_TRAVERSAL_REGEX.containsMatchIn(trimmed)) {
            return Result.failure(IllegalArgumentException("Download URL contains disallowed path characters."))
        }
        if (!GITHUB_APK_REGEX.matches(trimmed)) {
            return Result.failure(
                IllegalArgumentException(
                    "Use a direct GitHub Release APK link: https://github.com/<owner>/<repo>/releases/download/<tag>/<file>.apk"
                )
            )
        }
        return try {
            val uri = URI(trimmed)
            if (uri.scheme == "https" && uri.host == "github.com" && uri.userInfo == null && uri.port == -1) {
                Result.success(trimmed)
            } else {
                Result.failure(IllegalArgumentException("Only standard https://github.com release URLs are allowed."))
            }
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("Invalid GitHub Release URL format."))
        }
    }

    fun isValid(url: String): Boolean = validateDownloadUrl(url).isSuccess

    fun normalizeVersionName(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    fun validateVersionName(raw: String): Result<String> {
        val clean = normalizeVersionName(raw)
        if (clean.length !in 1..32) {
            return Result.failure(IllegalArgumentException("Version name must be 1 to 32 characters (e.g., 1.1.0)."))
        }
        if (!VERSION_NAME_REGEX.matches(clean)) {
            return Result.failure(
                IllegalArgumentException("Version name can only contain letters, digits, dots, dashes, underscores, or +.")
            )
        }
        return Result.success(clean)
    }

    fun isNewerThanInstalled(update: AppUpdateModel, installedVersionCode: Int): Boolean =
        update.isActive && update.versionCode > installedVersionCode && isValid(update.downloadUrl)

    fun extractRepoSlug(url: String): String {
        val parts = url.removePrefix("https://github.com/").split("/")
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else "github.com"
    }

    fun extractApkFileName(url: String): String =
        url.substringAfterLast('/').ifBlank { "nexora-release.apk" }
}
