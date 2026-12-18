package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.AdminRecordModel
import com.example.data.firebase.AuthSessionInfo
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.UserProfileModel
import com.example.data.firebase.WebsiteModel
import com.example.data.local.ThemeMode
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.WebsiteLogo
import com.example.ui.components.categoryIconForKey
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private val adminAccentSwatches = listOf(
    0xFF0EA5E9L, 0xFF38BDF8L, 0xFF0284C7L, 0xFF2563EBL,
    0xFF10B981L, 0xFF06B6D4L, 0xFFF59E0BL, 0xFFEF4444L
)

private val adminIconKeys = listOf(
    "movie", "live_tv", "menu_book", "sports_esports",
    "apps", "language", "school", "memory",
    "music_note", "shopping_bag", "code", "star"
)

internal fun copyTextToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}

internal fun formatTimestamp(ts: Timestamp?): String {
    if (ts == null) return "Just now"
    return SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(ts.toDate())
}

internal fun formatRelativeTime(ts: Timestamp?): String {
    val millis = ts?.toDate()?.time ?: return "Just now"
    val diffSec = ((System.currentTimeMillis() - millis) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        diffSec < 604800L -> "${diffSec / 86400L}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(ts.toDate())
    }
}

@Composable
internal fun AdminProfileSection(
    session: AuthSessionInfo,
    ownAdminRecord: AdminRecordModel?,
    isBootstrapAdmin: Boolean,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onCopyMessage: (String) -> Unit,
    onLogoutClick: () -> Unit
) {
    val context = LocalContext.current
    val databaseId = stringResource(R.string.firestore_database_id)
    val roleLabel = ownAdminRecord?.roleLabel ?: if (isBootstrapAdmin) "Owner Admin" else "Admin"
    val roleSource = if (isBootstrapAdmin) "Verified Bootstrap Email & Admin Registry" else "Authorized Admin Registry"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "Admin Profile",
                subtitle = "Your verified session and shared Firebase backend identifiers."
            )
        }
        item {
            SkyGlassCard(shape = RoundedCornerShape(24.dp), accentColor = SoftBlueAccent) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        AdminUserAvatar(name = session.displayName, photoUrl = session.photoUrl, size = 60.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(session.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            AdminStatusPill(roleLabel, SoftBlueAccent)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CopyableIdRow(
                        label = "Admin UID",
                        value = session.uid,
                        onCopy = {
                            copyTextToClipboard(context, "Admin UID", session.uid)
                            onCopyMessage("Copied Admin UID")
                        }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = SkySuccess, modifier = Modifier.size(18.dp))
                        Text(roleSource, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            SkyGlassCard(shape = RoundedCornerShape(24.dp), accentColor = SkyBluePrimary) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = SoftBlueAccent)
                        Text("Shared Firebase Connection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "Use these exact IDs if you later connect a separate Web Admin App in Google AI Studio to share the exact same live Firestore database and user accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CopyableIdRow(
                        label = "Firebase Project ID",
                        value = FirebaseConstants.FIREBASE_PROJECT_ID,
                        onCopy = {
                            copyTextToClipboard(context, "Firebase Project ID", FirebaseConstants.FIREBASE_PROJECT_ID)
                            onCopyMessage("Copied Firebase Project ID")
                        }
                    )
                    CopyableIdRow(
                        label = "Firestore Database ID",
                        value = databaseId,
                        onCopy = {
                            copyTextToClipboard(context, "Firestore Database ID", databaseId)
                            onCopyMessage("Copied Firestore Database ID")
                        }
                    )
                }
            }
        }
        item {
            SkyGlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dashboard Theme", style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onLogoutClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_profile_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}

@Composable
private fun CopyableIdRow(label: String, value: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun AdminWebsiteEditorDialog(
    initial: WebsiteModel?,
    categories: List<CategoryModel>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String?, Long, Boolean, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember { mutableStateOf(initial?.url.orEmpty()) }
    var logoUrl by remember { mutableStateOf(initial?.logoUrl.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var selectedCatId by remember { mutableStateOf(initial?.categoryId?.ifBlank { null } ?: categories.firstOrNull()?.id.orEmpty()) }
    var accentHex by remember { mutableLongStateOf(initial?.accentHex ?: 0xFF0EA5E9L) }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }
    var trending by remember { mutableStateOf(initial?.trending ?: false) }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    var catMenuExpanded by remember { mutableStateOf(false) }

    val selectedCat = categories.firstOrNull { it.id == selectedCatId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Website" else "Edit Website") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WebsiteLogo(
                        name = name.ifBlank { "NX" },
                        logoPath = logoUrl.takeIf { it.isNotBlank() },
                        accentHex = accentHex,
                        iconKey = selectedCat?.iconKey ?: "language",
                        size = 50.dp
                    )
                    Text(
                        text = "Logo preview (optional HTTPS image URL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Name (2–60 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(500) },
                    label = { Text("Official HTTPS URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = logoUrl,
                    onValueChange = { logoUrl = it.take(600) },
                    label = { Text("Logo HTTPS URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { catMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(selectedCat?.name ?: "Select category", modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = catMenuExpanded, onDismissRequest = { catMenuExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCatId = cat.id
                                    catMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(240) },
                    label = { Text("Description (8–240 chars)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                AccentSwatchRow(selected = accentHex, onSelect = { accentHex = it })
                DialogSwitchRow("Featured", featured) { featured = it }
                DialogSwitchRow("Trending", trending) { trending = it }
                DialogSwitchRow("Published (visible to users)", published) { published = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, description, url, selectedCatId, logoUrl.ifBlank { null }, accentHex, featured, trending, published)
                },
                enabled = !isBusy
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun AdminCategoryEditorDialog(
    initial: CategoryModel?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Int, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var sortOrderText by remember { mutableStateOf((initial?.sortOrder ?: 10).toString()) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "language") }
    var accentHex by remember { mutableLongStateOf(initial?.accentHex ?: 0xFF0EA5E9L) }
    var published by remember { mutableStateOf(initial?.published ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Category" else "Edit Category") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Category Name (2–40 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { sortOrderText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Sort Order (0–9999)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Icon", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(adminIconKeys) { key ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = { Icon(categoryIconForKey(key), contentDescription = key, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
                AccentSwatchRow(selected = accentHex, onSelect = { accentHex = it })
                DialogSwitchRow("Published", published) { published = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, iconKey, accentHex, sortOrderText.toIntOrNull() ?: 0, published) },
                enabled = !isBusy
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun AdminNotificationEditorDialog(
    initial: NotificationModel?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var message by remember { mutableStateOf(initial?.message.orEmpty()) }
    var severity by remember { mutableStateOf(initial?.severity ?: FirebaseConstants.SEVERITY_INFO) }
    var actionUrl by remember { mutableStateOf(initial?.actionUrl.orEmpty()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Notification" else "Edit Notification") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Title (2–80 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(400) },
                    label = { Text("Message (4–400 chars)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Severity", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FirebaseConstants.SEVERITY_INFO to "Info",
                        FirebaseConstants.SEVERITY_UPDATE to "Update",
                        FirebaseConstants.SEVERITY_ALERT to "Alert"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = severity == key,
                            onClick = { severity = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = actionUrl,
                    onValueChange = { actionUrl = it.take(500) },
                    label = { Text("Optional HTTPS Action URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogSwitchRow("Active (visible in inbox)", active) { active = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, message, severity, actionUrl.ifBlank { null }, active) },
                enabled = !isBusy
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun GrantAdminDialog(
    users: List<UserProfileModel>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onGrant: (String, String, String, String) -> Unit
) {
    var uid by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var roleLabel by remember { mutableStateOf("Admin") }
    var pickerExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Grant Admin Access") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (users.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { pickerExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Pick from registered users", modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = pickerExpanded, onDismissRequest = { pickerExpanded = false }) {
                            users.take(20).forEach { u ->
                                DropdownMenuItem(
                                    text = { Text("${u.displayName} (${u.email})") },
                                    onClick = {
                                        uid = u.uid.ifBlank { u.id }
                                        email = u.email
                                        displayName = u.displayName
                                        pickerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = uid,
                    onValueChange = { uid = it.trim().take(128) },
                    label = { Text("Firebase User UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(160) },
                    label = { Text("Google Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = roleLabel,
                    onValueChange = { roleLabel = it.take(40) },
                    label = { Text("Role Label (e.g., Admin, Moderator)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGrant(uid, email, displayName, roleLabel) },
                enabled = !isBusy && uid.isNotBlank() && email.contains('@')
            ) { Text("Grant") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AccentSwatchRow(selected: Long, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Accent Color", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(adminAccentSwatches) { hex ->
                val isSelected = hex == selected
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.7f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) }
                )
            }
        }
    }
}

@Composable
private fun DialogSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
