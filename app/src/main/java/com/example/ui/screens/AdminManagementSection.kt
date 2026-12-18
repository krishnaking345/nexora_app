package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AdminRole
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.RoleChangeRequest
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.extractHostLabel
import com.example.ui.state.AdminDashboardUiState
import com.example.ui.state.AdminDirectoryUser
import com.example.ui.state.AdminStaffEntry
import com.example.ui.theme.DeepSkyAction
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyRose
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent

@Composable
internal fun AdminManagementSection(
    state: AdminDashboardUiState,
    onSearchChange: (String) -> Unit,
    onRoleFilterChange: (String) -> Unit,
    onOpenRoleEditor: (RoleEditorTarget) -> Unit,
    onRequestQuickRevoke: (RoleChangeRequest) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    // Fail-closed UI guard (Firestore rules and Cloud Functions also enforce Super Admin).
    if (!state.currentRole.isSuperAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            SkyGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(26.dp),
                accentColor = SkyRose
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = SkyRose,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Super Admin Access Required",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Only verified Super Admins can view the administrator registry, promote or demote staff, or change permission levels.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAllLogs by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 640.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AdminSectionIntro(
                    title = "Admin Management",
                    subtitle = "Assign roles, configure granular permissions, and inspect audited privilege changes."
                )
            }

            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminMiniStat("Super Admins", "${state.superAdminCount}", SkyAmber, Modifier.weight(1f))
                        AdminMiniStat("Admins", "${state.adminCount}", SoftBlueAccent, Modifier.weight(1f))
                        AdminMiniStat("Moderators", "${state.moderatorCount}", SkyBluePrimary, Modifier.weight(1f))
                        AdminMiniStat("Total Users", "${state.totalUsers}", DeepSkyAction, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminMiniStat("Super Admins", "${state.superAdminCount}", SkyAmber, Modifier.weight(1f))
                            AdminMiniStat("Admins", "${state.adminCount}", SoftBlueAccent, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminMiniStat("Moderators", "${state.moderatorCount}", SkyBluePrimary, Modifier.weight(1f))
                            AdminMiniStat("Total Users", "${state.totalUsers}", DeepSkyAction, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                TrustedBackendStatusCard(
                    isConfigured = state.isRoleBackendConfigured,
                    backendUrl = state.roleBackendUrl,
                    onCopyMessage = onCopyMessage
                )
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf(
                        Triple(0, "Admins (${state.staffEntries.size})", "admin_mgmt_tab_admins"),
                        Triple(1, "All Users (${state.totalUsers})", "admin_mgmt_tab_users"),
                        Triple(2, "Audit (${state.roleChangeLogs.size})", "admin_mgmt_tab_logs")
                    )
                    tabs.forEachIndexed { idx, (tabIdx, label, tag) ->
                        SegmentedButton(
                            selected = selectedTab == tabIdx,
                            onClick = { selectedTab = tabIdx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            modifier = Modifier.testTag(tag)
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (state.staffEntries.isEmpty()) {
                        item {
                            AdminEmptyCard(
                                icon = Icons.Rounded.Shield,
                                title = "No administrators listed",
                                subtitle = "Switch to All Users to promote a registered member once the backend is deployed."
                            )
                        }
                    } else {
                        items(state.staffEntries, key = { "staff_${it.uid}" }) { entry ->
                            AdminStaffCard(
                                entry = entry,
                                backendConfigured = state.isRoleBackendConfigured,
                                isBusy = state.isBusy,
                                onManageRole = {
                                    onOpenRoleEditor(
                                        RoleEditorTarget(
                                            uid = entry.uid,
                                            displayName = entry.displayName,
                                            email = entry.email,
                                            currentRole = entry.role,
                                            currentPermissions = entry.permissions,
                                            initialSelectedRole = entry.role,
                                            isLastSuperAdmin = entry.isLastSuperAdmin
                                        )
                                    )
                                },
                                onDemoteToUser = {
                                    onRequestQuickRevoke(
                                        RoleChangeRequest(
                                            targetUid = entry.uid,
                                            targetDisplayName = entry.displayName,
                                            targetEmail = entry.email,
                                            previousRole = entry.role,
                                            previousPermissions = entry.permissions,
                                            newRole = AdminRole.USER,
                                            newPermissions = emptySet(),
                                            reason = null
                                        )
                                    )
                                },
                                onCopyMessage = onCopyMessage
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        OutlinedTextField(
                            value = state.adminMgmtSearchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Search by name, email, or UID…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.adminMgmtSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchChange("") },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_mgmt_user_search_input")
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val roleFilters = listOf(
                                "all" to "All (${state.totalUsers})",
                                AdminRole.SUPER_ADMIN.key to "Super Admin",
                                AdminRole.ADMIN.key to "Admin",
                                AdminRole.MODERATOR.key to "Moderator",
                                AdminRole.USER.key to "Normal User"
                            )
                            items(roleFilters) { (key, label) ->
                                FilterChip(
                                    selected = state.adminMgmtRoleFilter == key,
                                    onClick = { onRoleFilterChange(key) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    if (state.filteredAdminMgmtUsers.isEmpty()) {
                        item {
                            AdminEmptyCard(
                                icon = Icons.Rounded.PersonOff,
                                title = "No matching registered users",
                                subtitle = "Try clearing your search or selecting a different role filter."
                            )
                        }
                    } else {
                        items(state.filteredAdminMgmtUsers, key = { "dir_${it.profile.uid.ifBlank { it.profile.id }}" }) { entry ->
                            AdminDirectoryUserCard(
                                entry = entry,
                                backendConfigured = state.isRoleBackendConfigured,
                                isBusy = state.isBusy,
                                onEditOrPromote = {
                                    val uid = entry.profile.uid.ifBlank { entry.profile.id }
                                    onOpenRoleEditor(
                                        RoleEditorTarget(
                                            uid = uid,
                                            displayName = entry.profile.displayName,
                                            email = entry.profile.email,
                                            currentRole = entry.role,
                                            currentPermissions = entry.permissions,
                                            initialSelectedRole = if (entry.role == AdminRole.USER) {
                                                AdminRole.ADMIN
                                            } else {
                                                entry.role
                                            },
                                            isLastSuperAdmin = entry.isLastSuperAdmin
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                else -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !showAllLogs,
                                onClick = { showAllLogs = false },
                                label = { Text("Role Changes (${state.roleChangeLogs.size})") }
                            )
                            FilterChip(
                                selected = showAllLogs,
                                onClick = { showAllLogs = true },
                                label = { Text("All Admin Logs (${state.activityLogs.size})") }
                            )
                        }
                    }
                    val logs = if (showAllLogs) state.activityLogs else state.roleChangeLogs
                    if (logs.isEmpty()) {
                        item {
                            AdminEmptyCard(
                                icon = Icons.Rounded.History,
                                title = if (showAllLogs) "No admin activity logs yet" else "No role-change audit logs yet",
                                subtitle = "Every promotion, demotion, revocation, and permission change is recorded immutably by the trusted backend."
                            )
                        }
                    } else {
                        items(logs, key = { "audit_${it.id}" }) { log ->
                            AdminLogRowCard(log = log)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrustedBackendStatusCard(
    isConfigured: Boolean,
    backendUrl: String,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    if (isConfigured) {
        SkyGlassCard(
            shape = RoundedCornerShape(20.dp),
            accentColor = SkySuccess,
            modifier = Modifier.testTag("admin_backend_connected_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = SkySuccess,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trusted Backend Connected",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${extractHostLabel(backendUrl)} • Role changes verify Firebase ID tokens and write immutable audit logs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = SkySuccess,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        return
    }

    SkyGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentColor = SkyAmber,
        modifier = Modifier.testTag("admin_backend_required_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = SkyAmber,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trusted Backend Required for Role Changes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Live reads work now. Role mutations stay locked until Cloud Functions is deployed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "For security, Firestore blocks all direct client-side writes to administrator roles and role-change audit logs. Deploy the included Firebase Admin SDK backend in the functions folder to activate promote/demote controls:\n1. Run the deploy command below (requires Firebase CLI & Blaze plan).\n2. Optionally set ALLOWED_ORIGINS if connecting a separate Web Admin Dashboard.\n3. Add the deployed HTTPS URL to admin_api_base_url and rebuild.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = FirebaseConstants.DEPLOY_FUNCTIONS_COMMAND,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
            Button(
                onClick = {
                    copyTextToClipboard(context, "Deploy Command", FirebaseConstants.DEPLOY_FUNCTIONS_COMMAND)
                    onCopyMessage("Copied Firebase deploy command")
                },
                colors = ButtonDefaults.buttonColors(containerColor = SkyAmber, contentColor = PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_copy_deploy_cmd_button")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Copy Deploy Command")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminStaffCard(
    entry: AdminStaffEntry,
    backendConfigured: Boolean,
    isBusy: Boolean,
    onManageRole: () -> Unit,
    onDemoteToUser: () -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val accent = roleAccentColor(entry.role)
    val canEdit = backendConfigured && !entry.isSelf && !entry.isBootstrapOwner && !isBusy
    val canDemote = canEdit && !entry.isLastSuperAdmin

    SkyGlassCard(shape = RoundedCornerShape(20.dp), accentColor = accent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminUserAvatar(name = entry.displayName, photoUrl = entry.photoUrl, size = 46.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = entry.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AdminStatusPill(entry.role.displayName, accent)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (entry.isBootstrapOwner) AdminStatusPill("Bootstrap Owner • Protected", SkyAmber)
                if (entry.isSelf) AdminStatusPill("You", SoftBlueAccent)
                if (entry.isLastSuperAdmin) AdminStatusPill("Last Super Admin", SkyRose)
                if (entry.isPendingBackendRecord) AdminStatusPill("Pending Backend Sync", SkyBluePrimary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "UID: ${entry.uid}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        copyTextToClipboard(context, "Admin UID", entry.uid)
                        onCopyMessage("Copied UID")
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(16.dp))
                }
            }

            if (entry.permissions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.permissions.sortedBy { it.ordinal }.forEach { perm ->
                        AdminStatusPill(
                            label = perm.shortLabel,
                            accent = if (perm.superAdminOnly) SkyAmber else SoftBlueAccent
                        )
                    }
                }
            }

            val metaText = when {
                entry.isPendingBackendRecord -> "Verified via primary owner Google email"
                entry.updatedAt != null -> "Updated ${formatRelativeTime(entry.updatedAt)}"
                entry.createdAt != null -> "Granted ${formatTimestamp(entry.createdAt)}"
                else -> "Authorized administrator"
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (entry.isSelf || entry.isBootstrapOwner) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (entry.isBootstrapOwner) {
                            "Primary owner account cannot be demoted or removed."
                        } else {
                            "Admins cannot change or revoke their own role."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onManageRole,
                        enabled = canEdit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_manage_role_${entry.uid}")
                    ) {
                        Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Manage Role", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onDemoteToUser,
                        enabled = canDemote,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SkyRose),
                        border = BorderStroke(1.dp, if (canDemote) SkyRose.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_demote_${entry.uid}")
                    ) {
                        Icon(Icons.Rounded.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Demote", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminDirectoryUserCard(
    entry: AdminDirectoryUser,
    backendConfigured: Boolean,
    isBusy: Boolean,
    onEditOrPromote: () -> Unit
) {
    val user = entry.profile
    val uid = user.uid.ifBlank { user.id }
    val isSuspended = user.accountStatus == FirebaseConstants.STATUS_SUSPENDED
    val isStaff = entry.role.hasPanelAccess
    val roleAccent = roleAccentColor(entry.role)

    SkyGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentColor = if (isSuspended) SkyRose else if (isStaff) roleAccent else SkyBluePrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminUserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName.ifBlank { "NEXORA Member" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "UID: ${uid.take(20)}${if (uid.length > 20) "…" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                when {
                    entry.isSelf -> AdminStatusPill("You", SoftBlueAccent)
                    entry.isBootstrapOwner -> AdminStatusPill("Protected", SkyAmber)
                    isSuspended && !isStaff -> AdminStatusPill("Suspended", SkyRose)
                    isStaff -> OutlinedButton(
                        onClick = onEditOrPromote,
                        enabled = backendConfigured && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Edit Role")
                    }
                    else -> Button(
                        onClick = onEditOrPromote,
                        enabled = backendConfigured && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Promote")
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminStatusPill(entry.role.displayName, roleAccent)
                AdminStatusPill(
                    label = if (isSuspended) "Suspended" else "Active",
                    accent = if (isSuspended) SkyRose else SkySuccess
                )
                if (isSuspended && !isStaff) {
                    Text(
                        text = "Reactivate before promoting",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
        }
    }
}
