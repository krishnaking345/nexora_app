package com.example.data.firebase

import androidx.compose.runtime.Immutable

enum class AdminRole(
    val key: String,
    val displayName: String,
    val rank: Int,
    val summary: String
) {
    SUPER_ADMIN(
        key = "super_admin",
        displayName = "Super Admin",
        rank = 3,
        summary = "Full access to all dashboard controls, admin management, and audit logs."
    ),
    ADMIN(
        key = "admin",
        displayName = "Admin",
        rank = 2,
        summary = "Manages users, directory content, notifications, and assigned permissions."
    ),
    MODERATOR(
        key = "moderator",
        displayName = "Moderator",
        rank = 1,
        summary = "Curates directory listings and reviews logs based on assigned permissions."
    ),
    USER(
        key = "user",
        displayName = "Normal User",
        rank = 0,
        summary = "Standard NEXORA member without admin dashboard privileges."
    );

    val hasPanelAccess: Boolean
        get() = rank >= MODERATOR.rank

    val isSuperAdmin: Boolean
        get() = this == SUPER_ADMIN

    companion object {
        fun fromKey(raw: String?): AdminRole {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: USER
        }

        fun fromAdminRecord(record: AdminRecordModel?, isBootstrapSuperAdmin: Boolean): AdminRole {
            if (isBootstrapSuperAdmin) return SUPER_ADMIN
            if (record == null) return USER
            val trimmed = record.role.trim().lowercase()
            if (trimmed.isEmpty()) {
                // Backward compatibility for legacy /admins/{uid} docs created before RBAC fields existed.
                // Never elevate legacy records to Super Admin.
                return ADMIN
            }
            return when (trimmed) {
                SUPER_ADMIN.key -> SUPER_ADMIN
                ADMIN.key -> ADMIN
                MODERATOR.key -> MODERATOR
                else -> USER
            }
        }
    }
}

enum class AdminPermission(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val superAdminOnly: Boolean = false
) {
    MANAGE_USERS(
        key = "manage_users",
        label = "Manage Users",
        shortLabel = "Users",
        description = "View registered accounts, inspect user activity, suspend/reactivate members, and add notes."
    ),
    MANAGE_CONTENT(
        key = "manage_content",
        label = "Manage Content",
        shortLabel = "Content",
        description = "Add, edit, publish, feature, and delete websites and categories."
    ),
    MANAGE_NOTIFICATIONS(
        key = "manage_notifications",
        label = "Manage Notifications",
        shortLabel = "Notifications",
        description = "Publish, update, archive, and remove live in-app announcements."
    ),
    MANAGE_SETTINGS(
        key = "manage_settings",
        label = "Manage App Settings",
        shortLabel = "Settings",
        description = "Edit global branding, welcome copy, banner text, and maintenance mode."
    ),
    VIEW_LOGS(
        key = "view_logs",
        label = "View Activity Logs",
        shortLabel = "Logs",
        description = "Inspect the administrative activity and role-change audit trail."
    ),
    MANAGE_ADMINS(
        key = "manage_admins",
        label = "Manage Admins",
        shortLabel = "Admins",
        description = "Promote or demote administrators and assign granular permission levels.",
        superAdminOnly = true
    );

    companion object {
        val assignableNonSuperAdmin: List<AdminPermission> =
            entries.filter { !it.superAdminOnly }

        private val byKey: Map<String, AdminPermission> =
            entries.associateBy { it.key }

        fun defaultFor(role: AdminRole): Set<AdminPermission> = when (role) {
            AdminRole.SUPER_ADMIN -> entries.toSet()
            AdminRole.ADMIN -> setOf(MANAGE_USERS, MANAGE_CONTENT, MANAGE_NOTIFICATIONS, VIEW_LOGS)
            AdminRole.MODERATOR -> setOf(MANAGE_CONTENT, VIEW_LOGS)
            AdminRole.USER -> emptySet()
        }

        fun fromKeys(keys: Collection<String>, role: AdminRole): Set<AdminPermission> {
            if (role == AdminRole.SUPER_ADMIN) return entries.toSet()
            if (role == AdminRole.USER) return emptySet()
            return keys.mapNotNull { byKey[it.trim()] }
                .filter { !it.superAdminOnly }
                .toSet()
        }

        fun resolve(record: AdminRecordModel?, isBootstrapSuperAdmin: Boolean): Set<AdminPermission> {
            val role = AdminRole.fromAdminRecord(record, isBootstrapSuperAdmin)
            if (role == AdminRole.SUPER_ADMIN) return entries.toSet()
            if (role == AdminRole.USER || record == null) return emptySet()
            if (record.role.isBlank() && record.permissions.isEmpty()) {
                // Legacy /admins/{uid} record before RBAC fields existed: all 5 assignable perms, never MANAGE_ADMINS.
                return assignableNonSuperAdmin.toSet()
            }
            return fromKeys(record.permissions, role)
        }
    }
}

@Immutable
data class RoleChangeRequest(
    val targetUid: String,
    val targetDisplayName: String,
    val targetEmail: String,
    val previousRole: AdminRole,
    val previousPermissions: Set<AdminPermission>,
    val newRole: AdminRole,
    val newPermissions: Set<AdminPermission>,
    val reason: String? = null
) {
    val isRevocation: Boolean
        get() = previousRole.hasPanelAccess && newRole == AdminRole.USER

    val isDemotion: Boolean
        get() = newRole.rank < previousRole.rank

    val removesPermissions: Boolean
        get() = previousPermissions.any { it !in newPermissions }

    val hasChanges: Boolean
        get() = previousRole != newRole || previousPermissions != newPermissions
}

@Immutable
data class RoleChangeResult(
    val changed: Boolean,
    val targetUid: String,
    val previousRole: AdminRole?,
    val role: AdminRole,
    val permissions: Set<AdminPermission>,
    val action: String,
    val claimsSynced: Boolean,
    val message: String
)

fun isBootstrapSuperAdminEmail(email: String?): Boolean {
    return email?.trim()?.equals(FirebaseConstants.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) == true
}

fun isRoleAuditLog(log: ActivityLogModel): Boolean {
    return log.targetType.equals(FirebaseConstants.TARGET_ADMIN, ignoreCase = true) ||
        log.action.startsWith("ROLE_") ||
        log.action.startsWith("ADMIN_") ||
        log.action == "PERMISSIONS_UPDATED" ||
        log.action == "SUPER_ADMIN_BOOTSTRAPPED"
}
