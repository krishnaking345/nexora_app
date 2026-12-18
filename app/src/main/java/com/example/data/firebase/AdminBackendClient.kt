package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.security.UrlValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * HTTPS client for the trusted NEXORA Firebase Cloud Functions v2 (Firebase Admin SDK) backend.
 *
 * Security notes:
 * - Authenticates every request with the signed-in caller's Firebase ID token (`Authorization: Bearer`).
 * - Never logs the ID token or Authorization header.
 * - Disables HTTP redirects so Bearer tokens cannot be forwarded to unintended hosts.
 * - Base URL is baked in via the non-secret string resource `R.string.admin_api_base_url` and is
 *   never editable from the app UI (preventing token exfiltration to attacker-supplied servers).
 */
class AdminBackendClient(
    rawBaseUrl: String,
    private val auth: FirebaseAuth = Firebase.auth,
    private val httpClient: OkHttpClient = defaultHttpClient
) {
    constructor(context: Context) : this(
        rawBaseUrl = context.applicationContext.getString(R.string.admin_api_base_url)
    )

    val configuredBaseUrl: String = validateBaseUrl(rawBaseUrl)
    val isConfigured: Boolean = configuredBaseUrl.isNotEmpty()

    suspend fun bootstrapSuperAdmin(): Result<RoleChangeResult> {
        val result = postJsonObject(PATH_BOOTSTRAP, JSONObject()).map(::parseRoleChangeResult)
        result.onSuccess { res ->
            if (res.changed) {
                try {
                    auth.currentUser?.getIdToken(true)?.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "ID token refresh after bootstrap skipped", e)
                }
            }
        }
        return result
    }

    suspend fun setUserRole(
        targetUid: String,
        role: AdminRole,
        permissions: Set<AdminPermission>,
        reason: String?
    ): Result<RoleChangeResult> {
        val cleanUid = targetUid.trim()
        if (!UrlValidator.isValidDocumentId(cleanUid)) {
            return Result.failure(IllegalArgumentException("Invalid target user UID."))
        }
        val cleanReason = reason?.trim()?.take(200).orEmpty()
        val permArray = JSONArray()
        val effectivePerms = when (role) {
            AdminRole.SUPER_ADMIN -> AdminPermission.entries
            AdminRole.USER -> emptyList()
            else -> AdminPermission.assignableNonSuperAdmin.filter { it in permissions }
        }
        for (perm in effectivePerms) {
            permArray.put(perm.key)
        }
        val payload = JSONObject().apply {
            put("targetUid", cleanUid)
            put("role", role.key)
            put("permissions", permArray)
            if (cleanReason.isNotEmpty()) {
                put("reason", cleanReason)
            }
        }
        return postJsonObject(PATH_SET_ROLE, payload).map(::parseRoleChangeResult)
    }

    suspend fun revokeAdmin(
        targetUid: String,
        reason: String?
    ): Result<RoleChangeResult> {
        val cleanUid = targetUid.trim()
        if (!UrlValidator.isValidDocumentId(cleanUid)) {
            return Result.failure(IllegalArgumentException("Invalid target user UID."))
        }
        val cleanReason = reason?.trim()?.take(200).orEmpty()
        val payload = JSONObject().apply {
            put("targetUid", cleanUid)
            if (cleanReason.isNotEmpty()) {
                put("reason", cleanReason)
            }
        }
        return postJsonObject(PATH_REVOKE_ROLE, payload).map(::parseRoleChangeResult)
    }

    suspend fun notifyAppUpdate(updateId: String): Result<UpdateNotifyResult> {
        val cleanId = updateId.trim()
        if (!UrlValidator.isValidDocumentId(cleanId)) {
            return Result.failure(IllegalArgumentException("Invalid app update ID."))
        }
        val payload = JSONObject().apply {
            put("updateId", cleanId)
        }
        return postJsonObject(PATH_NOTIFY_UPDATE, payload).map(::parseUpdateNotifyResult)
    }

    private suspend fun postJsonObject(path: String, payload: JSONObject): Result<JSONObject> {
        if (!isConfigured) {
            return Result.failure(
                IllegalStateException(
                    "Trusted Admin backend is not configured yet. Deploy the Cloud Functions backend and set admin_api_base_url."
                )
            )
        }
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("You must be signed in to perform this admin action."))

        return try {
            val idToken = user.getIdToken(false).await().token
            if (idToken.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Could not obtain a valid Firebase ID token."))
            }
            val url = "$configuredBaseUrl$path"
            val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $idToken")
                .header("Accept", "application/json")
                .post(body)
                .build()

            withContext(Dispatchers.IO) {
                httpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    val json = runCatching {
                        if (rawBody.isNotBlank()) JSONObject(rawBody) else null
                    }.getOrNull()

                    if (!response.isSuccessful) {
                        val serverError = json?.optString("error")?.trim().orEmpty()
                        val message = serverError.ifEmpty {
                            when (response.code) {
                                401 -> "Your session expired or was revoked. Please sign in again."
                                403 -> "You do not have permission to perform this backend action."
                                404 -> "The requested record or backend endpoint was not found."
                                409 -> "This action conflicts with a protection rule."
                                in 300..399 -> "Backend endpoint returned an unexpected redirect. Verify admin_api_base_url."
                                else -> "Admin backend error (HTTP ${response.code})."
                            }
                        }
                        return@withContext Result.failure(IllegalStateException(message))
                    }

                    if (json == null || !json.optBoolean("ok", false)) {
                        val msg = json?.optString("error")?.trim().orEmpty()
                            .ifEmpty { "Unexpected response from the Admin backend." }
                        return@withContext Result.failure(IllegalStateException(msg))
                    }

                    Result.success(json)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "Network error calling admin backend endpoint $path: ${e.javaClass.simpleName}")
            Result.failure(
                IllegalStateException("Could not reach the Admin backend. Check your connection and deployed URL.")
            )
        } catch (e: Exception) {
            Log.w(TAG, "Admin backend request failed for $path: ${e.javaClass.simpleName}")
            Result.failure(
                IllegalStateException(e.message?.takeIf { it.isNotBlank() } ?: "Admin backend request failed.")
            )
        }
    }

    private fun parseRoleChangeResult(json: JSONObject): RoleChangeResult {
        val role = AdminRole.fromKey(json.optString("role"))
        val prevRaw = json.optString("previousRole", "").trim()
        val previousRole = if (prevRaw.isNotEmpty()) AdminRole.fromKey(prevRaw) else null
        val permKeys = buildList {
            val arr = json.optJSONArray("permissions")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "").trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
        val permissions = AdminPermission.fromKeys(permKeys, role)
        return RoleChangeResult(
            changed = json.optBoolean("changed", false),
            targetUid = json.optString("targetUid", ""),
            previousRole = previousRole,
            role = role,
            permissions = permissions,
            action = json.optString("action", ""),
            claimsSynced = json.optBoolean("claimsSynced", true),
            message = json.optString("message", "").trim()
                .ifEmpty { "Role updated to ${role.displayName}." }
        )
    }

    private fun parseUpdateNotifyResult(json: JSONObject): UpdateNotifyResult {
        val target = json.optInt("targetCount", 0)
        val sent = json.optInt("sentCount", 0)
        return UpdateNotifyResult(
            updateId = json.optString("updateId", ""),
            versionName = json.optString("versionName", ""),
            versionCode = json.optInt("versionCode", 0),
            targetCount = target,
            sentCount = sent,
            failureCount = json.optInt("failureCount", 0),
            invalidTokensRemoved = json.optInt("invalidTokensRemoved", 0),
            skippedDisabledCount = json.optInt("skippedDisabledCount", 0),
            uniqueUserCount = json.optInt("uniqueUserCount", 0),
            message = json.optString("message", "").trim()
                .ifEmpty { "Notification delivered to $sent of $target device(s)." }
        )
    }

    companion object {
        private const val TAG = "AdminBackendClient"
        private const val PATH_BOOTSTRAP = "/v1/admin/bootstrap"
        private const val PATH_SET_ROLE = "/v1/admin/roles/set"
        private const val PATH_REVOKE_ROLE = "/v1/admin/roles/revoke"
        private const val PATH_NOTIFY_UPDATE = "/v1/admin/updates/notify"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        }

        fun validateBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            if (!trimmed.startsWith("https://", ignoreCase = true)) return ""
            if (trimmed.contains('?') || trimmed.contains('#')) return ""
            return if (UrlValidator.isSafeOpenableHttps(trimmed)) trimmed else ""
        }
    }
}
