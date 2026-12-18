package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.AdminPermission
import com.example.data.firebase.AdminRole
import com.example.data.firebase.RoleChangeRequest
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyRose
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent

@Immutable
internal data class RoleEditorTarget(
    val uid: String,
    val displayName: String,
    val email: String,
    val currentRole: AdminRole,
    val currentPermissions: Set<AdminPermission>,
    val initialSelectedRole: AdminRole,
    val isLastSuperAdmin: Boolean
)

@Composable
internal fun roleAccentColor(role: AdminRole): Color = when (role) {
    AdminRole.SUPER_ADMIN -> SkyAmber
    AdminRole.ADMIN -> SoftBlueAccent
    AdminRole.MODERATOR -> SkyBluePrimary
    AdminRole.USER -> MaterialTheme.colorScheme.outline
}

@Composable
internal fun ManageRolePermissionsDialog(
    target: RoleEditorTarget,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onReviewChange: (RoleChangeRequest) -> Unit
) {
    var selectedRole by remember(target.uid, target.initialSelectedRole) {
        mutableStateOf(target.initialSelectedRole)
    }
    var selectedPermissions by remember(target.uid, target.initialSelectedRole, target.currentPermissions) {
        mutableStateOf(
            if (target.initialSelectedRole == target.currentRole) {
                target.currentPermissions
            } else {
                AdminPermission.defaultFor(target.initialSelectedRole)
            }
        )
    }
    var reason by remember(target.uid) { mutableStateOf("") }

    val effectivePermissions = when (selectedRole) {
        AdminRole.SUPER_ADMIN -> AdminPermission.entries.toSet()
        AdminRole.USER -> emptySet()
        else -> selectedPermissions.filterTo(mutableSetOf()) { !it.superAdminOnly }
    }
    val draftRequest = RoleChangeRequest(
        targetUid = target.uid,
        targetDisplayName = target.displayName,
        targetEmail = target.email,
        previousRole = target.currentRole,
        previousPermissions = target.currentPermissions,
        newRole = selectedRole,
        newPermissions = effectivePermissions,
        reason = reason.trim().ifBlank { null }
    )
    val needsAtLeastOnePerm =
        (selectedRole == AdminRole.ADMIN || selectedRole == AdminRole.MODERATOR) &&
            effectivePermissions.isEmpty()

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = SoftBlueAccent
            )
        },
        title = { Text("Manage Role & Permissions") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = target.displayName.ifBlank { "NEXORA Member" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AdminStatusPill(
                                label = target.currentRole.displayName,
                                accent = roleAccentColor(target.currentRole)
                            )
                        }
                        Text(
                            text = target.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UID: ${target.uid}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (target.isLastSuperAdmin) {
                    NoticeBanner(
                        accent = SkyAmber,
                        text = "This is the last Super Admin. Promote another Super Admin before demoting or revoking this account."
                    )
                }

                Text(
                    text = "Select Role",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminRole.entries.forEach { role ->
                        val enabled = !isBusy && (!target.isLastSuperAdmin || role == AdminRole.SUPER_ADMIN)
                        val isSelected = selectedRole == role
                        val accent = roleAccentColor(role)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) accent.copy(alpha = 0.14f) else Color.Transparent,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = isSelected,
                                    enabled = enabled,
                                    role = Role.RadioButton,
                                    onClick = {
                                        selectedRole = role
                                        selectedPermissions = if (role == target.currentRole) {
                                            target.currentPermissions
                                        } else {
                                            AdminPermission.defaultFor(role)
                                        }
                                    }
                                )
                                .testTag("admin_role_option_${role.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                    enabled = enabled,
                                    colors = RadioButtonDefaults.colors(selectedColor = accent)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = role.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (enabled) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = role.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedRole.hasPanelAccess) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Permission Levels",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!selectedRole.isSuperAdmin) {
                            TextButton(
                                onClick = { selectedPermissions = AdminPermission.defaultFor(selectedRole) },
                                enabled = !isBusy
                            ) {
                                Text("Reset defaults")
                            }
                        }
                    }

                    AdminPermission.assignableNonSuperAdmin.forEach { perm ->
                        val checked = selectedRole.isSuperAdmin || perm in effectivePermissions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = perm.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = perm.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedPermissions = if (isChecked) {
                                        selectedPermissions + perm
                                    } else {
                                        selectedPermissions - perm
                                    }
                                },
                                enabled = !selectedRole.isSuperAdmin && !isBusy,
                                modifier = Modifier.testTag("admin_perm_switch_${perm.key}")
                            )
                        }
                    }

                    // Locked Manage Admins permission (Super Admin exclusive)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = SkyAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = AdminPermission.MANAGE_ADMINS.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = "Locked to Super Admin accounts only.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = selectedRole.isSuperAdmin,
                            onCheckedChange = null,
                            enabled = false
                        )
                    }

                    if (needsAtLeastOnePerm) {
                        NoticeBanner(
                            accent = SkyAmber,
                            text = "Select at least one permission, or choose Normal User to revoke access."
                        )
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Audit reason (optional)") },
                    placeholder = { Text("e.g., Content moderation coverage") },
                    minLines = 1,
                    maxLines = 3,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onReviewChange(draftRequest) },
                enabled = !isBusy && draftRequest.hasChanges && !needsAtLeastOnePerm,
                modifier = Modifier.testTag("admin_role_review_button")
            ) {
                Text("Review Change")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConfirmRoleChangeDialog(
    request: RoleChangeRequest,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isDestructive = request.isRevocation || request.isDemotion
    val title = when {
        request.isRevocation -> "Confirm Privilege Revocation"
        request.newRole == AdminRole.SUPER_ADMIN && request.previousRole != AdminRole.SUPER_ADMIN ->
            "Confirm Super Admin Grant"
        request.isDemotion -> "Confirm Role Demotion"
        request.previousRole == request.newRole -> "Confirm Permission Update"
        else -> "Confirm Role Promotion"
    }
    val confirmLabel = when {
        request.isRevocation -> "Revoke Access"
        request.newRole == AdminRole.SUPER_ADMIN && request.previousRole != AdminRole.SUPER_ADMIN ->
            "Grant Super Admin"
        request.isDemotion -> "Confirm Demotion"
        else -> "Confirm Change"
    }
    val confirmContainer = when {
        isDestructive -> SkyRose
        request.newRole == AdminRole.SUPER_ADMIN -> SkyAmber
        else -> SkySuccess
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = if (isDestructive || request.newRole == AdminRole.SUPER_ADMIN) {
                    Icons.Rounded.WarningAmber
                } else {
                    Icons.Rounded.Shield
                },
                contentDescription = null,
                tint = if (isDestructive) SkyRose else if (request.newRole == AdminRole.SUPER_ADMIN) SkyAmber else SoftBlueAccent
            )
        },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = request.targetDisplayName.ifBlank { request.targetEmail },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = request.targetEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AdminStatusPill(
                                label = request.previousRole.displayName,
                                accent = roleAccentColor(request.previousRole)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "to",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            AdminStatusPill(
                                label = request.newRole.displayName,
                                accent = roleAccentColor(request.newRole)
                            )
                        }
                    }
                }

                Text(
                    text = "Resulting Permissions",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (request.newPermissions.isEmpty()) {
                    Text(
                        text = "None — standard NEXORA user access only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        request.newPermissions.sortedBy { it.ordinal }.forEach { perm ->
                            AdminStatusPill(
                                label = perm.shortLabel,
                                accent = if (perm.superAdminOnly) SkyAmber else SoftBlueAccent
                            )
                        }
                    }
                }

                if (!request.reason.isNullOrBlank()) {
                    Text(
                        text = "Reason: ${request.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (request.newRole == AdminRole.SUPER_ADMIN && request.previousRole != AdminRole.SUPER_ADMIN) {
                    NoticeBanner(
                        accent = SkyAmber,
                        text = "Super Admins can manage all users, global settings, and promote or demote other administrators."
                    )
                }

                if (isDestructive || request.removesPermissions) {
                    NoticeBanner(
                        accent = SkyRose,
                        text = "Existing refresh tokens for this user will be revoked immediately so reduced privileges take effect without delay."
                    )
                }

                Text(
                    text = "This action is verified server-side by the Firebase Admin SDK backend and saved to the immutable audit log.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = confirmContainer),
                modifier = Modifier.testTag("admin_role_confirm_button")
            ) {
                Text(if (isBusy) "Applying…" else confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Back")
            }
        }
    )
}

@Composable
private fun NoticeBanner(accent: Color, text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp).padding(top = 1.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
