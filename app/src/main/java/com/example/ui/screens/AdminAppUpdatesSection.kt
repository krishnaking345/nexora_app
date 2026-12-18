package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.firebase.AdminPermission
import com.example.data.firebase.AppUpdateModel
import com.example.data.firebase.FirebaseConstants
import com.example.data.firebase.GithubReleaseUrlValidator
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.updateTypeAccent
import com.example.ui.state.AdminDashboardUiState
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyRose
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent

@Composable
internal fun AdminAppUpdatesSection(
    state: AdminDashboardUiState,
    onPublishNew: () -> Unit,
    onEditUpdate: (AppUpdateModel) -> Unit,
    onToggleActive: (AppUpdateModel, Boolean) -> Unit,
    onDeleteUpdate: (AppUpdateModel) -> Unit,
    onRequestSendPush: (AppUpdateModel) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current

    if (!state.hasPermission(AdminPermission.MANAGE_SETTINGS)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            AdminEmptyCard(
                icon = Icons.Rounded.Lock,
                title = "Permission Required",
                subtitle = "Publishing app releases and sending update broadcasts requires the Manage Settings permission or Super Admin access."
            )
        }
        return
    }

    var deleteTarget by remember { mutableStateOf<AppUpdateModel?>(null) }
    var showReleaseGuide by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionIntro(
                title = "App Update Management",
                subtitle = "Publish verified GitHub APK releases, trigger in-app announcements, and send global FCM update pushes."
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminMiniStat(
                    label = "Active",
                    value = state.activeAppUpdate?.formattedVersion?.take(10) ?: "None",
                    accent = if (state.activeAppUpdate != null) SkySuccess else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f)
                )
                AdminMiniStat(
                    label = "Releases",
                    value = "${state.appUpdates.size}",
                    accent = SoftBlueAccent,
                    modifier = Modifier.weight(1f)
                )
                AdminMiniStat(
                    label = "Installed",
                    value = "v${BuildConfig.VERSION_NAME}".take(10),
                    accent = SkyBluePrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Button(
                onClick = onPublishNew,
                enabled = !state.isBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftBlueAccent,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_publish_update_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Publish New Update")
            }
        }

        if (!state.isRoleBackendConfigured) {
            item {
                SkyGlassCard(shape = RoundedCornerShape(20.dp), accentColor = SkyAmber) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = SkyAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Push Backend Not Connected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Publishing releases and showing in-app update announcements work immediately via Cloud Firestore. To send Android FCM push notifications, deploy nexoraAdminApi and set admin_api_base_url in strings.xml.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                copyTextToClipboard(
                                    context,
                                    "Deploy Cloud Functions",
                                    FirebaseConstants.DEPLOY_FUNCTIONS_COMMAND
                                )
                                onCopyMessage("Copied deploy command")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_copy_deploy_functions_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Deploy Command")
                        }
                    }
                }
            }
        }

        // Collapsible GitHub APK Release Guide
        item {
            SkyGlassCard(
                shape = RoundedCornerShape(20.dp),
                accentColor = SkyBluePrimary,
                onClick = { showReleaseGuide = !showReleaseGuide },
                modifier = Modifier.testTag("admin_github_release_guide_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = SoftBlueAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "GitHub APK Release Guide",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showReleaseGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showReleaseGuide) "Collapse guide" else "Expand guide",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = showReleaseGuide) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "Package ID: ${BuildConfig.APPLICATION_ID}\nSigning key alias: upload (same keystore every release)\nWorkflow: .github/workflows/release-apk.yml",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Required URL format:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "https://github.com/<owner>/<repo>/releases/download/v1.1.0/nexora-v1.1.0.apk",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val sampleTagCmd = "git tag v1.1.0 && git push origin v1.1.0"
                            OutlinedButton(
                                onClick = {
                                    copyTextToClipboard(context, "Git Tag Command", sampleTagCmd)
                                    onCopyMessage("Copied sample tag command")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Sample Tag Command")
                            }
                        }
                    }
                }
            }
        }

        if (state.appUpdates.isEmpty()) {
            item {
                AdminEmptyCard(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "No app releases published",
                    subtitle = "Upload a signed APK to GitHub Releases, then tap Publish New Update to notify users."
                )
            }
        } else {
            items(state.appUpdates, key = { "upd_${it.id}" }) { update ->
                AdminAppUpdateCard(
                    update = update,
                    isBackendConfigured = state.isRoleBackendConfigured,
                    isBusy = state.isBusy,
                    onSendPush = { onRequestSendPush(update) },
                    onToggleActive = { onToggleActive(update, !update.isActive) },
                    onEdit = { onEditUpdate(update) },
                    onDelete = { deleteTarget = update },
                    onCopyUrl = {
                        copyTextToClipboard(context, "APK Download URL", update.downloadUrl)
                        onCopyMessage("Copied GitHub APK URL")
                    }
                )
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${target.formattedVersion}?") },
            text = {
                Text(
                    "Removes this release record (Build ${target.versionCode}) from Firestore. The APK file on GitHub Releases is not deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUpdate(target)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminAppUpdateCard(
    update: AppUpdateModel,
    isBackendConfigured: Boolean,
    isBusy: Boolean,
    onSendPush: () -> Unit,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopyUrl: () -> Unit
) {
    val type = update.parsedType
    val accent = updateTypeAccent(type)
    val repoSlug = GithubReleaseUrlValidator.extractRepoSlug(update.downloadUrl)
    val fileName = GithubReleaseUrlValidator.extractApkFileName(update.downloadUrl)
    var expandNotes by remember(update.id) { mutableStateOf(false) }

    SkyGlassCard(
        shape = RoundedCornerShape(20.dp),
        accentColor = if (update.isActive) accent else MaterialTheme.colorScheme.outline,
        elevation = if (update.isActive) 4.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${update.formattedVersion} • Build ${update.versionCode}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Published ${formatTimestamp(update.releaseDate ?: update.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminStatusPill(type.shortLabel, accent)
                    AdminStatusPill(
                        label = if (update.isActive) "Active" else "Inactive",
                        accent = if (update.isActive) SkySuccess else MaterialTheme.colorScheme.outline
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "github.com/$repoSlug",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCopyUrl,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy GitHub APK URL",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (update.releaseNotes.isNotBlank()) {
                Text(
                    text = update.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (expandNotes) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis
                )
                if (update.releaseNotes.length > 180 || update.releaseNotes.count { it == '\n' } >= 4) {
                    TextButton(
                        onClick = { expandNotes = !expandNotes },
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (expandNotes) "Show less" else "Read more")
                    }
                }
            }

            // Server-managed delivery stats
            if (update.hasBeenNotified) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Delivery Statistics (Last Broadcast)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DeliveryMetricChip("Targeted", update.notificationTargetCount ?: 0)
                            DeliveryMetricChip("Delivered", update.notificationSentCount ?: 0)
                            DeliveryMetricChip("Failed", update.notificationFailureCount ?: 0)
                            DeliveryMetricChip("Cleaned", update.invalidTokensRemoved ?: 0)
                            DeliveryMetricChip("Dispatches", update.dispatchCount)
                        }
                        val sender = update.lastNotifiedByEmail?.takeIf { it.isNotBlank() } ?: "admin"
                        Text(
                            text = "Last sent ${formatRelativeTime(update.lastNotifiedAt)} by $sender",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = "Push notification not sent yet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onSendPush,
                    enabled = update.isActive && isBackendConfigured && !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_send_update_push_${update.id}")
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (update.hasBeenNotified) "Resend Push" else "Send Push")
                }

                OutlinedButton(
                    onClick = onToggleActive,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_toggle_update_active_${update.id}")
                ) {
                    Text(if (update.isActive) "Deactivate" else "Activate")
                }

                IconButton(
                    onClick = onEdit,
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("admin_edit_update_${update.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${update.formattedVersion}")
                }

                IconButton(
                    onClick = onDelete,
                    enabled = !isBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("admin_delete_update_${update.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${update.formattedVersion}",
                        tint = SkyRose
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryMetricChip(label: String, value: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
