package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.ActivityLogModel
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.WebsiteModel
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.WebsiteLogo
import com.example.ui.components.categoryIconForKey
import com.example.ui.components.extractHostLabel
import com.example.ui.state.AdminDashboardUiState
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyRose
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent

@Composable
internal fun AdminContentSection(
    state: AdminDashboardUiState,
    onAddWebsite: () -> Unit,
    onEditWebsite: (WebsiteModel) -> Unit,
    onDeleteWebsite: (WebsiteModel) -> Unit,
    onToggleWebsiteFlag: (WebsiteModel, String, Boolean) -> Unit,
    onAddCategory: () -> Unit,
    onEditCategory: (CategoryModel) -> Unit,
    onDeleteCategory: (CategoryModel) -> Unit,
    onRestoreDefault: () -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var deleteWebsiteTarget by remember { mutableStateOf<WebsiteModel?>(null) }
    var deleteCategoryTarget by remember { mutableStateOf<CategoryModel?>(null) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    val catById = remember(state.categories) { state.categories.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AdminSectionIntro(
                        title = "Content Management",
                        subtitle = "Manage websites, categories, and homepage spotlights."
                    )
                }
                IconButton(
                    onClick = { showRestoreDialog = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Restore default curated directory", tint = SoftBlueAccent)
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    "Sites (${state.websites.size})",
                    "Categories (${state.categories.size})",
                    "Spotlights"
                )
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, tabs.size)
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (tab) {
            0 -> {
                item {
                    Button(
                        onClick = onAddWebsite,
                        enabled = state.categories.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_add_website_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.categories.isEmpty()) "Create a Category First" else "Add New Website")
                    }
                }
                if (state.websites.isEmpty()) {
                    item {
                        AdminEmptyCard(
                            icon = Icons.Rounded.Language,
                            title = "No websites published",
                            subtitle = "Add an official HTTPS platform or tap the restore button to load the curated directory."
                        )
                    }
                } else {
                    items(state.websites, key = { "site_${it.id}" }) { site ->
                        val cat = catById[site.categoryId]
                        AdminWebsiteRow(
                            site = site,
                            categoryName = cat?.name ?: site.categoryId,
                            iconKey = cat?.iconKey ?: "language",
                            onEdit = { onEditWebsite(site) },
                            onDelete = { deleteWebsiteTarget = site },
                            onToggleFlag = { field, value -> onToggleWebsiteFlag(site, field, value) }
                        )
                    }
                }
            }

            1 -> {
                item {
                    Button(
                        onClick = onAddCategory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_add_category_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add New Category")
                    }
                }
                if (state.categories.isEmpty()) {
                    item {
                        AdminEmptyCard(
                            icon = Icons.Rounded.Category,
                            title = "No categories yet",
                            subtitle = "Create a category or restore NEXORA's 8 default categories."
                        )
                    }
                } else {
                    items(state.categories, key = { "cat_${it.id}" }) { cat ->
                        val count = state.categoryCounts[cat.id] ?: 0
                        SkyGlassCard(shape = RoundedCornerShape(18.dp), accentColor = Color(cat.accentHex)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(categoryIconForKey(cat.iconKey), contentDescription = null, tint = Color(cat.accentHex))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        if (!cat.published) AdminStatusPill("Hidden", SkyAmber)
                                    }
                                    Text(
                                        "$count site${if (count == 1) "" else "s"} • order ${cat.sortOrder} • ${cat.slug}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onEditCategory(cat) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit category")
                                }
                                IconButton(onClick = { deleteCategoryTarget = cat }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdminMiniStat("Featured", "${state.featuredWebsitesCount}", SoftBlueAccent, Modifier.weight(1f))
                        AdminMiniStat("Trending", "${state.trendingWebsitesCount}", SkyAmber, Modifier.weight(1f))
                        AdminMiniStat("Hidden", "${state.hiddenWebsitesCount}", SkyRose, Modifier.weight(1f))
                    }
                }
                items(state.websites, key = { "spot_${it.id}" }) { site ->
                    SkyGlassCard(shape = RoundedCornerShape(18.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(site.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(extractHostLabel(site.url), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onToggleWebsiteFlag(site, "featured", !site.featured) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = "Toggle featured",
                                    tint = if (site.featured) SoftBlueAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleWebsiteFlag(site, "trending", !site.trending) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Toggle trending",
                                    tint = if (site.trending) SkyAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleWebsiteFlag(site, "published", !site.published) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    if (site.published) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = "Toggle published",
                                    tint = if (site.published) SkySuccess else SkyRose
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deleteWebsiteTarget?.let { site ->
        AlertDialog(
            onDismissRequest = { deleteWebsiteTarget = null },
            title = { Text("Delete ${site.name}?") },
            text = { Text("This removes the listing from Cloud Firestore for all users.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteWebsite(site); deleteWebsiteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteWebsiteTarget = null }) { Text("Cancel") } }
        )
    }

    deleteCategoryTarget?.let { cat ->
        AlertDialog(
            onDismissRequest = { deleteCategoryTarget = null },
            title = { Text("Delete ${cat.name}?") },
            text = { Text("Categories with linked websites must be emptied before deletion.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteCategory(cat); deleteCategoryTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteCategoryTarget = null }) { Text("Cancel") } }
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Restore Default Directory?") },
            text = { Text("Restores NEXORA's 8 curated categories and 33 official HTTPS websites in Cloud Firestore (custom extra items are kept).") },
            confirmButton = {
                Button(onClick = { showRestoreDialog = false; onRestoreDefault() }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminWebsiteRow(
    site: WebsiteModel,
    categoryName: String,
    iconKey: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleFlag: (String, Boolean) -> Unit
) {
    SkyGlassCard(shape = RoundedCornerShape(18.dp), accentColor = if (site.published) SkyBluePrimary else SkyAmber) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WebsiteLogo(
                    name = site.name,
                    logoPath = site.logoUrl,
                    accentHex = site.accentHex,
                    iconKey = iconKey,
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(site.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$categoryName • ${extractHostLabel(site.url)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${site.name}")
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${site.name}", tint = MaterialTheme.colorScheme.error)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (site.featured) AdminStatusPill("Featured", SoftBlueAccent)
                if (site.trending) AdminStatusPill("Trending", SkyAmber)
                AdminStatusPill(if (site.published) "Published" else "Hidden", if (site.published) SkySuccess else SkyRose)
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { onToggleFlag("published", !site.published) }) {
                    Text(if (site.published) "Hide" else "Publish")
                }
            }
        }
    }
}

@Composable
internal fun AdminNotificationsSection(
    state: AdminDashboardUiState,
    onAddNotification: () -> Unit,
    onEditNotification: (NotificationModel) -> Unit,
    onToggleActive: (NotificationModel, Boolean) -> Unit,
    onDeleteNotification: (NotificationModel) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<NotificationModel?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "In-App Notifications",
                subtitle = "Publish real-time notices delivered directly to every user's bell inbox."
            )
        }
        item {
            Button(
                onClick = onAddNotification,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_add_notification_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create Notification")
            }
        }
        if (state.notifications.isEmpty()) {
            item {
                AdminEmptyCard(
                    icon = Icons.Rounded.Campaign,
                    title = "No notifications created",
                    subtitle = "Create an announcement with info, update, or alert severity."
                )
            }
        } else {
            items(state.notifications, key = { "notif_${it.id}" }) { notif ->
                val accent = when (notif.severity) {
                    FirebaseConstants.SEVERITY_ALERT -> SkyRose
                    FirebaseConstants.SEVERITY_UPDATE -> SoftBlueAccent
                    else -> SkyAmber
                }
                SkyGlassCard(shape = RoundedCornerShape(18.dp), accentColor = accent) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AdminStatusPill(notif.severity.replaceFirstChar { it.uppercase() }, accent)
                                AdminStatusPill(if (notif.active) "Live" else "Archived", if (notif.active) SkySuccess else MaterialTheme.colorScheme.outline)
                            }
                            Text(formatRelativeTime(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(notif.title, style = MaterialTheme.typography.titleMedium)
                        Text(notif.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { onToggleActive(notif, !notif.active) }) {
                                Text(if (notif.active) "Archive" else "Activate")
                            }
                            IconButton(onClick = { onEditNotification(notif) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit notification")
                            }
                            IconButton(onClick = { deleteTarget = notif }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete notification", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Notification?") },
            text = { Text("Remove '${target.title}' permanently?") },
            confirmButton = {
                Button(
                    onClick = { onDeleteNotification(target); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun AdminSettingsSection(
    currentSettings: AppSettingsModel,
    isBusy: Boolean,
    onSaveSettings: (AppSettingsModel) -> Unit
) {
    var appName by remember(currentSettings) { mutableStateOf(currentSettings.appName) }
    var tagline by remember(currentSettings) { mutableStateOf(currentSettings.tagline) }
    var welcomeMessage by remember(currentSettings) { mutableStateOf(currentSettings.welcomeMessage) }
    var announcementBanner by remember(currentSettings) { mutableStateOf(currentSettings.announcementBanner) }
    var announcementEnabled by remember(currentSettings) { mutableStateOf(currentSettings.announcementEnabled) }
    var maintenanceMode by remember(currentSettings) { mutableStateOf(currentSettings.maintenanceMode) }
    var maintenanceMessage by remember(currentSettings) { mutableStateOf(currentSettings.maintenanceMessage) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "Global App Settings",
                subtitle = "Changes saved here update the live user home screen and maintenance gate in real time."
            )
        }
        item {
            SkyGlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Branding & Home Copy", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { appName = it.take(40) },
                        label = { Text("App Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it.take(120) },
                        label = { Text("Tagline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = welcomeMessage,
                        onValueChange = { welcomeMessage = it.take(320) },
                        label = { Text("Welcome Banner Message") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            SkyGlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Announcement Banner", style = MaterialTheme.typography.titleMedium)
                            Text("Displays a highlighted strip on the Home screen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = announcementEnabled, onCheckedChange = { announcementEnabled = it })
                    }
                    OutlinedTextField(
                        value = announcementBanner,
                        onValueChange = { announcementBanner = it.take(200) },
                        label = { Text("Banner Text") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            SkyGlassCard(shape = RoundedCornerShape(22.dp), accentColor = if (maintenanceMode) SkyRose else SkyBluePrimary) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Maintenance Mode", style = MaterialTheme.typography.titleMedium)
                            Text("Blocks non-admin users with the maintenance screen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                    }
                    OutlinedTextField(
                        value = maintenanceMessage,
                        onValueChange = { maintenanceMessage = it.take(300) },
                        label = { Text("Maintenance Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            Button(
                onClick = {
                    onSaveSettings(
                        currentSettings.copy(
                            appName = appName,
                            tagline = tagline,
                            welcomeMessage = welcomeMessage,
                            announcementBanner = announcementBanner,
                            announcementEnabled = announcementEnabled,
                            maintenanceMode = maintenanceMode,
                            maintenanceMessage = maintenanceMessage
                        )
                    )
                },
                enabled = !isBusy && appName.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_save_settings_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Global Settings")
            }
        }
    }
}

@Composable
internal fun AdminActivityLogsSection(
    state: AdminDashboardUiState,
    onFilterChange: (String) -> Unit
) {
    val filters = listOf(
        "all" to "All",
        "website" to "Websites",
        "category" to "Categories",
        "user" to "Users",
        "notification" to "Notices",
        "app_update" to "Updates",
        "settings" to "Settings",
        "admin" to "Admins",
        "directory" to "Directory"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "Activity Logs (${state.filteredLogs.size})",
                subtitle = "Append-only audit trail locked against edits or deletion by Firestore rules."
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = state.logTargetFilter == key,
                        onClick = { onFilterChange(key) },
                        label = { Text(label) }
                    )
                }
            }
        }
        if (state.filteredLogs.isEmpty()) {
            item {
                AdminEmptyCard(
                    icon = Icons.Rounded.History,
                    title = "No matching logs",
                    subtitle = "Admin actions recorded in this category will appear here."
                )
            }
        } else {
            items(state.filteredLogs, key = { "log_${it.id}" }) { log ->
                AdminLogRowCard(log = log)
            }
        }
    }
}

@Composable
internal fun AdminLogRowCard(log: ActivityLogModel) {
    val accent = when {
        log.action == "ROLE_PROMOTED" || log.action == "SUPER_ADMIN_BOOTSTRAPPED" ||
            log.action.contains("CREATE") || log.action.contains("GRANT") || log.action.contains("INIT") -> SkySuccess
        log.action == "ROLE_REVOKED" || log.action == "ROLE_DEMOTED" ||
            log.action.contains("DELETE") || log.action.contains("SUSPEND") || log.action.contains("REVOKE") -> SkyRose
        log.action == "PERMISSIONS_UPDATED" -> SoftBlueAccent
        else -> SoftBlueAccent
    }
    SkyGlassCard(shape = RoundedCornerShape(16.dp), accentColor = accent) {
        Column(modifier = Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AdminStatusPill(log.action, accent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatTimestamp(log.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!log.previousRole.isNullOrBlank() && !log.newRole.isNullOrBlank()) {
                val prevLabel = AdminRole.fromKey(log.previousRole).displayName
                val nextLabel = AdminRole.fromKey(log.newRole).displayName
                AdminStatusPill("$prevLabel → $nextLabel", accent)
            }
            Text(log.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (!log.reason.isNullOrBlank()) {
                Text(
                    text = "Reason: ${log.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val targetInfo = log.targetEmail?.takeIf { it.isNotBlank() }?.let { "Target $it" }
                ?: "${log.targetType}/${log.targetId}"
            Text(
                text = "By ${log.adminEmail} • $targetInfo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
