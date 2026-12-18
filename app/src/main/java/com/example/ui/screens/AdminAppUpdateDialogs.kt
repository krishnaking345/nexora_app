package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.firebase.AppUpdateModel
import com.example.data.firebase.GithubReleaseUrlValidator
import com.example.data.firebase.UpdateType
import com.example.ui.components.UpdateTypeBadge
import com.example.ui.components.updateTypeAccent
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBlueAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppUpdateEditorDialog(
    initial: AppUpdateModel?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        versionName: String,
        versionCode: Int,
        releaseNotes: String,
        downloadUrl: String,
        updateType: UpdateType,
        isActive: Boolean
    ) -> Unit
) {
    var versionName by remember(initial) { mutableStateOf(initial?.versionName.orEmpty()) }
    var versionCodeText by remember(initial) {
        mutableStateOf(
            initial?.versionCode?.takeIf { it > 0 }?.toString()
                ?: (BuildConfig.VERSION_CODE + 1).toString()
        )
    }
    var downloadUrl by remember(initial) { mutableStateOf(initial?.downloadUrl.orEmpty()) }
    var releaseNotes by remember(initial) { mutableStateOf(initial?.releaseNotes.orEmpty()) }
    var updateType by remember(initial) { mutableStateOf(initial?.parsedType ?: UpdateType.NORMAL) }
    var isActive by remember(initial) { mutableStateOf(initial?.isActive ?: true) }
    var attemptedSubmit by remember(initial) { mutableStateOf(false) }

    val versionNameError = GithubReleaseUrlValidator.validateVersionName(versionName).exceptionOrNull()?.message
    val parsedCode = versionCodeText.trim().toIntOrNull()
    val versionCodeError = when {
        versionCodeText.isBlank() -> "Version code is required."
        parsedCode == null || parsedCode !in 1..1_000_000_000 -> "Enter a positive whole number."
        else -> null
    }
    val urlError = GithubReleaseUrlValidator.validateDownloadUrl(downloadUrl).exceptionOrNull()?.message
    val notesTrimmed = releaseNotes.trim()
    val notesError = if (notesTrimmed.length !in 4..4000) {
        "Release notes must be 4 to 4000 characters."
    } else {
        null
    }
    val allValid = versionNameError == null && versionCodeError == null && urlError == null && notesError == null

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = if (initial == null) "Publish App Update" else "Edit Release ${initial.formattedVersion}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it.take(32) },
                        label = { Text("Version Name") },
                        placeholder = { Text("1.1.0") },
                        singleLine = true,
                        isError = attemptedSubmit && versionNameError != null,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("update_editor_version_name")
                    )
                    OutlinedTextField(
                        value = versionCodeText,
                        onValueChange = { input ->
                            versionCodeText = input.filter { it.isDigit() }.take(9)
                        },
                        label = { Text("Code") },
                        placeholder = { Text("${BuildConfig.VERSION_CODE + 1}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = attemptedSubmit && versionCodeError != null,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("update_editor_version_code")
                    )
                }

                if (attemptedSubmit && (versionNameError != null || versionCodeError != null)) {
                    Text(
                        text = versionNameError ?: versionCodeError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "Current installed build: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}). Use a higher code so users are prompted.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Notification Type",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        UpdateType.entries.forEach { option ->
                            FilterChip(
                                selected = updateType == option,
                                onClick = { updateType = option },
                                label = { Text(option.shortLabel) },
                                modifier = Modifier.testTag("update_type_chip_${option.key}")
                            )
                        }
                    }
                    Text(
                        text = updateType.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = downloadUrl,
                    onValueChange = { downloadUrl = it.take(500) },
                    label = { Text("GitHub APK Download URL") },
                    placeholder = { Text("https://github.com/owner/repo/releases/download/v1.1.0/nexora.apk") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = attemptedSubmit && urlError != null,
                    supportingText = {
                        val msg = if (attemptedSubmit && urlError != null) {
                            urlError
                        } else {
                            "HTTPS https://github.com/<owner>/<repo>/releases/download/<tag>/<file>.apk (or /releases/latest/download/…)"
                        }
                        Text(msg)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_editor_download_url")
                )

                OutlinedTextField(
                    value = releaseNotes,
                    onValueChange = { releaseNotes = it.take(4000) },
                    label = { Text("Release Notes") },
                    placeholder = { Text("• New features\n• Bug fixes\n• Performance improvements") },
                    minLines = 3,
                    maxLines = 7,
                    isError = attemptedSubmit && notesError != null,
                    supportingText = {
                        Text(
                            if (attemptedSubmit && notesError != null) {
                                notesError
                            } else {
                                "${notesTrimmed.length} / 4000 characters"
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_editor_release_notes")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Set as active release",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Activating this release automatically deactivates any previously active release.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("update_editor_active_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    attemptedSubmit = true
                    if (allValid && parsedCode != null) {
                        onSave(
                            versionName,
                            parsedCode,
                            releaseNotes,
                            downloadUrl,
                            updateType,
                            isActive
                        )
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftBlueAccent,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("update_editor_save_button")
            ) {
                Text(if (initial == null) "Publish" else "Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun ConfirmSendUpdatePushDialog(
    update: AppUpdateModel,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val type = update.parsedType
    val accent = updateTypeAccent(type)

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Send Global Update Push?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UpdateTypeBadge(type = type)
                Text(
                    text = "This broadcasts an FCM notification for NEXORA ${update.formattedVersion} (Build ${update.versionCode}) to all registered Android devices with notifications enabled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Expired or unregistered device tokens are automatically cleaned up by Cloud Functions. Users who disabled notifications will still see the in-app announcement.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (update.hasBeenNotified) {
                    Text(
                        text = "Note: This release has already been broadcast ${update.dispatchCount} time(s).",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_send_update_push_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send Notification")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
