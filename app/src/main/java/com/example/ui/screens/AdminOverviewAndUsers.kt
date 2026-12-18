package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.OnlinePrediction
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.firebase.AdminPermission
import com.example.data.firebase.AdminRole
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.UserProfileModel
import com.example.data.firebase.isBootstrapSuperAdminEmail
import com.example.data.security.UrlValidator
import com.example.ui.components.SkyGlassCard
import com.example.ui.state.AdminDashboardUiState
import com.example.ui.state.AdminSection
import com.example.ui.theme.DeepSkyAction
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyMistTint
import com.example.ui.theme.SkyRose
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent

private data class KpiMetric(
    val label: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val targetSection: AdminSection
)

@Composable
internal fun AdminOverviewSection(
    state: AdminDashboardUiState,
    onNavigate: (AdminSection) -> Unit,
    onOpenUser: (UserProfileModel) -> Unit
) {
    val isSuperAdmin = state.currentRole.isSuperAdmin
    val canManageUsers = state.hasPermission(AdminPermission.MANAGE_USERS)
    val canManageContent = state.hasPermission(AdminPermission.MANAGE_CONTENT)
    val canManageNotifications = state.hasPermission(AdminPermission.MANAGE_NOTIFICATIONS)
    val canManageSettings = state.hasPermission(AdminPermission.MANAGE_SETTINGS)
    val canViewLogs = state.hasPermission(AdminPermission.VIEW_LOGS)

    val metrics = remember(
        isSuperAdmin,
        canManageUsers,
        canManageContent,
        canManageNotifications,
        canManageSettings,
        state.totalUsers,
        state.activeUsers24h.size,
        state.activeUsers7d.size,
        state.suspendedUsersCount,
        state.staffEntries.size,
        state.superAdminCount,
        state.adminCount,
        state.publishedWebsitesCount,
        state.hiddenWebsitesCount,
        state.categories.size,
        state.featuredWebsitesCount,
        state.activeNotificationsCount,
        state.notifications.size,
        state.activeAppUpdate?.versionName,
        state.appUpdates.size
    ) {
        buildList {
            if (canManageUsers) {
                add(KpiMetric("Total Users", "${state.totalUsers}", "Registered accounts", Icons.Rounded.Group, SoftBlueAccent, AdminSection.TOTAL_USERS))
                add(KpiMetric("Active (24h)", "${state.activeUsers24h.size}", "${state.activeUsers7d.size} in last 7 days", Icons.Rounded.OnlinePrediction, SkySuccess, AdminSection.ACTIVE_USERS))
                add(KpiMetric("Suspended", "${state.suspendedUsersCount}", "Paused accounts", Icons.Rounded.Block, SkyRose, AdminSection.USER_MANAGEMENT))
            }
            if (isSuperAdmin) {
                add(
                    KpiMetric(
                        label = "Admins",
                        value = "${state.staffEntries.size}",
                        subtitle = "${state.superAdminCount} super • ${state.adminCount} admin",
                        icon = Icons.Rounded.Shield,
                        accent = SkyAmber,
                        targetSection = AdminSection.ADMIN_MANAGEMENT
                    )
                )
            }
            if (canManageContent) {
                add(KpiMetric("Websites", "${state.publishedWebsitesCount}", "${state.hiddenWebsitesCount} hidden", Icons.Rounded.Language, SkyBluePrimary, AdminSection.CONTENT))
                add(KpiMetric("Categories", "${state.categories.size}", "${state.featuredWebsitesCount} featured sites", Icons.Rounded.Category, DeepSkyAction, AdminSection.CONTENT))
            }
            if (canManageNotifications) {
                add(KpiMetric("Live Notices", "${state.activeNotificationsCount}", "${state.notifications.size} total", Icons.Rounded.Campaign, SkyAmber, AdminSection.NOTIFICATIONS))
            }
            if (canManageSettings) {
                add(
                    KpiMetric(
                        label = "App Updates",
                        value = state.activeAppUpdate?.formattedVersion?.take(10) ?: "None",
                        subtitle = "${state.appUpdates.size} release${if (state.appUpdates.size == 1) "" else "s"}",
                        icon = Icons.Rounded.SystemUpdate,
                        accent = SkyBluePrimary,
                        targetSection = AdminSection.APP_UPDATES
                    )
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val cols = when {
            maxWidth >= 820.dp -> 3
            maxWidth >= 420.dp -> 2
            else -> 1
        }
        val kpiRows = remember(metrics, cols) { metrics.chunked(cols) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AdminSectionIntro(
                    title = "Live System Overview",
                    subtitle = "Real-time metrics synced directly from Cloud Firestore."
                )
            }

            items(kpiRows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (i in 0 until cols) {
                        if (i < rowItems.size) {
                            val m = rowItems[i]
                            AdminKpiCard(
                                metric = m,
                                onClick = { onNavigate(m.targetSection) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (metrics.isEmpty()) {
                item {
                    AdminEmptyCard(
                        icon = Icons.Rounded.Security,
                        title = "Role: ${state.currentRole.displayName}",
                        subtitle = "Open the sidebar menu to access the dashboard sections assigned to your account."
                    )
                }
            }

            if (canManageUsers) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Users",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(onClick = { onNavigate(AdminSection.USER_MANAGEMENT) }) {
                            Text("Manage All")
                        }
                    }
                }

                val recentUsers = state.users.take(4)
                if (recentUsers.isEmpty()) {
                    item {
                        AdminEmptyCard(
                            icon = Icons.Rounded.Group,
                            title = "No users registered yet",
                            subtitle = "Users appear here automatically as soon as they sign in with Google."
                        )
                    }
                } else {
                    items(recentUsers, key = { it.uid.ifBlank { it.id } }) { user ->
                        val uid = user.uid.ifBlank { user.id }
                        AdminUserRowCard(
                            user = user,
                            roleBadge = state.userRolesByUid[uid]?.takeIf { it.hasPanelAccess },
                            onClick = { onOpenUser(user) }
                        )
                    }
                }
            }

            if (canViewLogs) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Admin Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(onClick = { onNavigate(AdminSection.ACTIVITY_LOGS) }) {
                            Text("View Logs")
                        }
                    }
                }

                val recentLogs = state.activityLogs.take(5)
                if (recentLogs.isEmpty()) {
                    item {
                        AdminEmptyCard(
                            icon = Icons.Rounded.Security,
                            title = "No audit logs yet",
                            subtitle = "Every admin change to content, users, notices, settings, or roles is logged immutably here."
                        )
                    }
                } else {
                    items(recentLogs, key = { it.id }) { log ->
                        AdminLogRowCard(log = log)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    metric: KpiMetric,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SkyGlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        accentColor = metric.accent,
        elevation = 4.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = metric.accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, metric.accent.copy(alpha = 0.4f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(metric.icon, contentDescription = null, tint = metric.accent, modifier = Modifier.size(20.dp))
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = metric.value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Column {
                Text(
                    text = metric.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metric.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun AdminTotalUsersSection(
    state: AdminDashboardUiState,
    onOpenUser: (UserProfileModel) -> Unit
) {
    val sortedByJoined = remember(state.users) {
        state.users.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }
    val activeCount = state.totalUsers - state.suspendedUsersCount
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "Total Registered Users (${state.totalUsers})",
                subtitle = "Sorted by newest sign-up. Tap any account to inspect details."
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMiniStat("Active", "$activeCount", SkySuccess, Modifier.weight(1f))
                AdminMiniStat("Suspended", "${state.suspendedUsersCount}", SkyRose, Modifier.weight(1f))
                if (state.currentRole.isSuperAdmin) {
                    AdminMiniStat("Admins", "${state.staffEntries.size}", SkyAmber, Modifier.weight(1f))
                }
            }
        }
        if (sortedByJoined.isEmpty()) {
            item {
                AdminEmptyCard(
                    icon = Icons.Rounded.Group,
                    title = "No registered users",
                    subtitle = "Accounts signed in via Google will list here with their join date."
                )
            }
        } else {
            items(sortedByJoined, key = { "total_${it.uid.ifBlank { it.id }}" }) { user ->
                AdminUserRowCard(
                    user = user,
                    metaOverride = "Joined ${formatTimestamp(user.createdAt)}",
                    onClick = { onOpenUser(user) }
                )
            }
        }
    }
}

@Composable
internal fun AdminActiveUsersSection(
    state: AdminDashboardUiState,
    onToggleWindow: (Boolean) -> Unit,
    onOpenUser: (UserProfileModel) -> Unit
) {
    val list = if (state.activeUserWindow24h) state.activeUsers24h else state.activeUsers7d
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "Active Users",
                subtitle = "Computed live from each account's server-verified lastActiveAt timestamp."
            )
        }
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.activeUserWindow24h,
                    onClick = { onToggleWindow(true) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("Last 24 Hours (${state.activeUsers24h.size})")
                }
                SegmentedButton(
                    selected = !state.activeUserWindow24h,
                    onClick = { onToggleWindow(false) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("Last 7 Days (${state.activeUsers7d.size})")
                }
            }
        }
        if (list.isEmpty()) {
            item {
                AdminEmptyCard(
                    icon = Icons.Rounded.OnlinePrediction,
                    title = "No active users in this window",
                    subtitle = "Activity updates whenever a signed-in member launches NEXORA or opens a platform."
                )
            }
        } else {
            items(list, key = { "active_${it.uid.ifBlank { it.id }}" }) { user ->
                AdminUserRowCard(
                    user = user,
                    metaOverride = "Active ${formatRelativeTime(user.lastActiveAt)} • ${user.totalVisits} visits",
                    onClick = { onOpenUser(user) }
                )
            }
        }
    }
}

@Composable
internal fun AdminUserManagementSection(
    state: AdminDashboardUiState,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (String) -> Unit,
    onOpenUser: (UserProfileModel) -> Unit,
    onOpenAdminManagement: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "User Management",
                subtitle = "Search registered accounts, inspect activity, and suspend or reactivate access."
            )
        }
        item {
            OutlinedTextField(
                value = state.userSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search by name, email, or UID…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_search_input")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    "all" to "All (${state.totalUsers})",
                    FirebaseConstants.STATUS_ACTIVE to "Active (${state.totalUsers - state.suspendedUsersCount})",
                    FirebaseConstants.STATUS_SUSPENDED to "Suspended (${state.suspendedUsersCount})"
                )
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = state.userStatusFilter == key,
                        onClick = { onStatusFilterChange(key) },
                        label = { Text(label) }
                    )
                }
            }
        }
        if (state.filteredUsers.isEmpty()) {
            item {
                AdminEmptyCard(
                    icon = Icons.Rounded.PersonOff,
                    title = "No matching users",
                    subtitle = "Try clearing your search or switching status filters."
                )
            }
        } else {
            items(state.filteredUsers, key = { "mgmt_${it.uid.ifBlank { it.id }}" }) { user ->
                val uid = user.uid.ifBlank { user.id }
                AdminUserRowCard(
                    user = user,
                    roleBadge = state.userRolesByUid[uid]?.takeIf { it.hasPanelAccess },
                    onClick = { onOpenUser(user) }
                )
            }
        }

        if (state.currentRole.isSuperAdmin) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                SkyGlassCard(
                    shape = RoundedCornerShape(20.dp),
                    accentColor = SkyAmber,
                    onClick = onOpenAdminManagement,
                    modifier = Modifier.testTag("open_admin_management_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SkyAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, SkyAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = SkyAmber)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Admin Management",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${state.staffEntries.size} administrator(s) • ${state.superAdminCount} Super Admin • Roles, permissions & audit logs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Admin Management",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminUserDetailsSection(
    state: AdminDashboardUiState,
    currentAdminUid: String,
    onPickUserClick: () -> Unit,
    onSaveUserAccount: (UserProfileModel, String, String?) -> Unit,
    onManageUserRole: (RoleEditorTarget) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val user = state.selectedUser
    val context = LocalContext.current
    if (user == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            SkyGlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("No user selected", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Choose any user from Total Users, Active Users, or User Management to inspect their live profile.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onPickUserClick) { Text("Browse Users") }
                }
            }
        }
        return
    }

    val userUid = user.uid.ifBlank { user.id }
    val isSelf = userUid == currentAdminUid
    val isBootstrapOwner = isBootstrapSuperAdminEmail(user.email)
    val targetStaff = remember(state.staffEntries, userUid) {
        state.staffEntries.firstOrNull { it.uid == userUid }
    }
    val targetRole = state.userRolesByUid[userUid]
        ?: if (isBootstrapOwner) AdminRole.SUPER_ADMIN else null
    val canModerateTarget = !isSelf && !isBootstrapOwner &&
        (state.currentRole.isSuperAdmin || targetRole == null || !targetRole.hasPanelAccess)

    val isSuspended = user.accountStatus == FirebaseConstants.STATUS_SUSPENDED
    var notesDraft by remember(user.uid, user.adminNotes) { mutableStateOf(user.adminNotes.orEmpty()) }
    val websiteNameById = remember(state.websites) { state.websites.associate { it.id to it.name } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SkyGlassCard(
                shape = RoundedCornerShape(24.dp),
                accentColor = if (isSuspended) SkyRose else SkyBluePrimary
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminUserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 58.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName.ifBlank { "NEXORA Member" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AdminStatusPill(
                                label = if (isSuspended) "Suspended" else "Active",
                                accent = if (isSuspended) SkyRose else SkySuccess
                            )
                            val visibleRole = targetRole?.takeIf {
                                it.hasPanelAccess || state.currentRole.isSuperAdmin
                            }
                            if (visibleRole != null) {
                                AdminStatusPill(
                                    label = visibleRole.displayName,
                                    accent = roleAccentColor(visibleRole)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "UID: ${user.uid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                copyTextToClipboard(context, "User UID", user.uid)
                                onCopyMessage("Copied user UID")
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminMiniStat("Visits", "${user.totalVisits}", SoftBlueAccent, Modifier.weight(1f))
                        AdminMiniStat("Favourites", "${state.selectedUserFavourites.size}", SkyBluePrimary, Modifier.weight(1f))
                        AdminMiniStat("Tracked Sites", "${state.selectedUserVisits.size}", DeepSkyAction, Modifier.weight(1f))
                    }
                    Text(
                        text = "Joined: ${formatTimestamp(user.createdAt)}  •  Last active: ${formatRelativeTime(user.lastActiveAt)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.currentRole.isSuperAdmin && !isSelf && !isBootstrapOwner) {
                        val effectiveRole = targetRole ?: AdminRole.USER
                        val canEditRole = state.isRoleBackendConfigured &&
                            !state.isBusy &&
                            (!isSuspended || effectiveRole.hasPanelAccess)
                        OutlinedButton(
                            onClick = {
                                onManageUserRole(
                                    RoleEditorTarget(
                                        uid = userUid,
                                        displayName = user.displayName,
                                        email = user.email,
                                        currentRole = effectiveRole,
                                        currentPermissions = targetStaff?.permissions
                                            ?: if (effectiveRole == AdminRole.USER) emptySet() else AdminPermission.defaultFor(effectiveRole),
                                        initialSelectedRole = if (effectiveRole == AdminRole.USER) AdminRole.ADMIN else effectiveRole,
                                        isLastSuperAdmin = targetStaff?.isLastSuperAdmin == true
                                    )
                                )
                            },
                            enabled = canEditRole,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("user_details_manage_role_button")
                        ) {
                            Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (effectiveRole == AdminRole.USER) "Promote / Assign Role" else "Manage Role & Permissions")
                        }
                        if (!state.isRoleBackendConfigured) {
                            Text(
                                text = "Deploy the Cloud Functions backend in Admin Management to modify roles.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (isSuspended && !effectiveRole.hasPanelAccess) {
                            Text(
                                text = "Reactivate this user before granting admin privileges.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            SkyGlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Admin Notes & Moderation", style = MaterialTheme.typography.titleMedium)
                    if (!canModerateTarget) {
                        Text(
                            text = when {
                                isBootstrapOwner -> "The primary bootstrap Super Admin account is protected from suspension and moderation edits."
                                isSelf -> "You cannot suspend or modify moderation notes on your own account."
                                else -> "Only a Super Admin can suspend another administrator account."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it.take(500) },
                        label = { Text("Internal admin notes (max 500 chars)") },
                        enabled = canModerateTarget && !state.isBusy,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onSaveUserAccount(user, user.accountStatus, notesDraft) },
                            enabled = canModerateTarget && !state.isBusy,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Save Notes")
                        }
                        OutlinedButton(
                            onClick = {
                                val next = if (isSuspended) FirebaseConstants.STATUS_ACTIVE else FirebaseConstants.STATUS_SUSPENDED
                                onSaveUserAccount(user, next, notesDraft)
                            },
                            enabled = canModerateTarget && !state.isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (isSuspended) SkySuccess else MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSuspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSuspended) "Reactivate" else "Suspend")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Favourites (${state.selectedUserFavourites.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (state.selectedUserFavourites.isEmpty()) {
            item {
                Text(
                    text = "This user has not favourited any websites yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.selectedUserFavourites, key = { "ufav_${it.id}" }) { fav ->
                val siteId = fav.websiteId.ifBlank { fav.id }
                SkyGlassCard(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(websiteNameById[siteId] ?: siteId, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            formatRelativeTime(fav.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent Visits (${state.selectedUserVisits.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (state.selectedUserVisits.isEmpty()) {
            item {
                Text(
                    text = "No website visits recorded for this user.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.selectedUserVisits.take(20), key = { "uvis_${it.id}" }) { visit ->
                val siteId = visit.websiteId.ifBlank { visit.id }
                SkyGlassCard(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(websiteNameById[siteId] ?: siteId, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Last visited ${formatRelativeTime(visit.lastVisitedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AdminStatusPill("${visit.visitCount}×", SoftBlueAccent)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminUserRowCard(
    user: UserProfileModel,
    onClick: () -> Unit,
    metaOverride: String? = null,
    roleBadge: AdminRole? = null
) {
    val isSuspended = user.accountStatus == FirebaseConstants.STATUS_SUSPENDED
    SkyGlassCard(
        shape = RoundedCornerShape(18.dp),
        accentColor = if (isSuspended) SkyRose else SkyBluePrimary,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdminUserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName.ifBlank { "NEXORA Member" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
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
                    text = metaOverride ?: "${user.totalVisits} visits • Active ${formatRelativeTime(user.lastActiveAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AdminStatusPill(
                    label = if (isSuspended) "Suspended" else "Active",
                    accent = if (isSuspended) SkyRose else SkySuccess
                )
                if (roleBadge != null) {
                    AdminStatusPill(
                        label = roleBadge.displayName,
                        accent = roleAccentColor(roleBadge)
                    )
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun AdminUserAvatar(name: String, photoUrl: String?, size: Dp) {
    val initials = remember(name) {
        name.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "N" }
    }
    Surface(
        shape = CircleShape,
        color = SkyMistTint,
        border = BorderStroke(1.dp, SkyBluePrimary),
        modifier = Modifier.size(size)
    ) {
        val safeUrl = photoUrl?.takeIf { UrlValidator.isSafeOpenableHttps(it) }
        if (safeUrl != null) {
            AsyncImage(
                model = safeUrl,
                contentDescription = "$name avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(SkyMistTint),
                contentAlignment = Alignment.Center
            ) {
                Text(initials, style = MaterialTheme.typography.titleSmall, color = SoftBlueAccent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun AdminStatusPill(label: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun AdminMiniStat(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    SkyGlassCard(modifier = modifier, shape = RoundedCornerShape(16.dp), accentColor = accent, elevation = 2.dp) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun AdminSectionIntro(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AdminEmptyCard(icon: ImageVector, title: String, subtitle: String) {
    SkyGlassCard(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
