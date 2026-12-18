package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.firebase.AdminRole
import com.example.data.local.ThemeMode
import com.example.data.security.UrlValidator
import com.example.ui.components.AnimatedRevealItem
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.rememberPrefersReducedMotion
import com.example.ui.components.updateTypeAccent
import com.example.ui.performance.LocalDisplayPerformanceProfile
import com.example.ui.state.NovaMainUiState
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBorderTint
import com.example.ui.theme.SkyMistTint
import com.example.ui.theme.SkySuccess
import com.example.ui.theme.SoftBlueAccent

@Composable
fun SettingsScreen(
    state: NovaMainUiState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLowEndModeChange: (Boolean) -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearRecentVisits: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onSignOut: () -> Unit,
    notificationsEnabled: Boolean = false,
    onOpenAppUpdates: () -> Unit = {},
    onRequestNotifications: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showSignOutDialog by remember { mutableStateOf(false) }
    val lowEnd = state.preferences.lowEndPerformanceMode
    val reducedMotion = rememberPrefersReducedMotion(lowEnd)
    val perfProfile = LocalDisplayPerformanceProfile.current
    val session = state.session

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Account, appearance, performance tuning, and admin console",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Signed-In Google Account Card
            item {
                AnimatedRevealItem(index = 0, reducedMotion = reducedMotion) {
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = SkyBluePrimary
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
                                val initials = remember(session.displayName) {
                                    session.displayName.split(" ").filter { it.isNotBlank() }.take(2)
                                        .joinToString("") { it.first().uppercaseChar().toString() }
                                        .ifBlank { "N" }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = SkyMistTint,
                                    border = BorderStroke(1.5.dp, SkyBluePrimary),
                                    modifier = Modifier.size(50.dp)
                                ) {
                                    val photo = session.photoUrl?.takeIf { UrlValidator.isSafeOpenableHttps(it) }
                                    if (photo != null) {
                                        AsyncImage(
                                            model = photo,
                                            contentDescription = "Profile photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(SkyMistTint),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = SoftBlueAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.displayName.ifBlank { "NEXORA Member" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = session.email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val badgeAccent = if (state.isVerifiedAdmin) {
                                    roleAccentColor(state.currentRole)
                                } else {
                                    SkySuccess
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = badgeAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.isVerifiedAdmin) Icons.Rounded.VerifiedUser else Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = badgeAccent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (state.isVerifiedAdmin) {
                                                state.currentRole.displayName
                                            } else {
                                                "Synced"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { showSignOutDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SkyBorderTint),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.sign_out))
                            }
                        }
                    }
                }
            }

            // Admin Dashboard Portal Card
            item {
                AnimatedRevealItem(index = 1, reducedMotion = reducedMotion) {
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = SoftBlueAccent
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Admin Console",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = when (state.currentRole) {
                                            AdminRole.SUPER_ADMIN ->
                                                "Super Admin • Full dashboard, Admin Management & audit logs"
                                            AdminRole.ADMIN ->
                                                "Admin • Live users, directory content & assigned controls"
                                            AdminRole.MODERATOR ->
                                                "Moderator • Directory curation & assigned dashboard controls"
                                            AdminRole.USER ->
                                                "Restricted to authorized Google admin accounts"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onOpenAdminDashboard,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SoftBlueAccent,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_admin_dashboard_button")
                            ) {
                                Text(
                                    text = if (state.isVerifiedAdmin) "Open Admin Dashboard" else "Check Admin Access",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // App Updates & Notifications Card
            item {
                AnimatedRevealItem(index = 2, reducedMotion = reducedMotion) {
                    val available = state.availableUpdate
                    val cardAccent = available?.let { updateTypeAccent(it.parsedType) } ?: SkyBluePrimary
                    val installedLabel = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = cardAccent
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = if (available != null) cardAccent else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.app_update_check_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Installed: $installedLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AdminStatusPill(
                                    label = if (available != null) {
                                        "Update: ${available.formattedVersion}"
                                    } else {
                                        "Up to Date"
                                    },
                                    accent = if (available != null) cardAccent else SkySuccess
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenAppUpdates,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (available != null) cardAccent.copy(alpha = 0.65f) else SkyBorderTint
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_check_updates_button")
                            ) {
                                Text(if (available != null) "View Update Details" else "Check / View Updates")
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (notificationsEnabled) {
                                        Icons.Rounded.NotificationsActive
                                    } else {
                                        Icons.Rounded.NotificationsOff
                                    },
                                    contentDescription = null,
                                    tint = if (notificationsEnabled) SkySuccess else SkyAmber,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Release Push Alerts",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (notificationsEnabled) {
                                            "Enabled — you'll be alerted when new NEXORA APKs ship."
                                        } else {
                                            "Off — enable to receive new release alerts on this device."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = onRequestNotifications,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("settings_notifications_button")
                                ) {
                                    Text(if (notificationsEnabled) "Manage" else "Enable")
                                }
                            }
                        }
                    }
                }
            }

            // Theme Card
            item {
                AnimatedRevealItem(index = 2, reducedMotion = reducedMotion) {
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = SkyBluePrimary
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Appearance",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                ThemeMode.entries.forEachIndexed { index, mode ->
                                    val icon = when (mode) {
                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        ThemeMode.SYSTEM -> Icons.Rounded.PhoneAndroid
                                    }
                                    SegmentedButton(
                                        selected = state.preferences.themeMode == mode,
                                        onClick = { onThemeModeChange(mode) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = ThemeMode.entries.size
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                                    ) {
                                        Text(mode.label)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Performance Optimization Card
            item {
                AnimatedRevealItem(index = 3, reducedMotion = reducedMotion) {
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = SkyBluePrimary
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Low-End Device Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Reduces layered gradients, bubbles, and requests standard 60Hz refresh rate to save battery on entry-level devices.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val frameInfo = perfProfile.measuredFrameMs?.let { " • Avg frame: ${it}ms" }.orEmpty()
                                val saverInfo = if (perfProfile.isPowerSaveMode) " • Battery Saver" else ""
                                Text(
                                    text = "Display: ${perfProfile.tierLabel} (Max ${perfProfile.hardwareMaxHz}Hz)$frameInfo$saverInfo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = state.preferences.lowEndPerformanceMode,
                                onCheckedChange = onLowEndModeChange,
                                modifier = Modifier.testTag("low_end_mode_switch")
                            )
                        }
                    }
                }
            }

            // Data & Preferences Management
            item {
                AnimatedRevealItem(index = 4, reducedMotion = reducedMotion) {
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = SkyBluePrimary
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Data & History",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = onClearSearchHistory,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SkyBorderTint),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Clear Search Suggestions (${state.preferences.recentSearches.size})")
                            }
                            OutlinedButton(
                                onClick = onClearRecentVisits,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SkyBorderTint),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Clear Recently Visited (${state.recentlyVisited.size})")
                            }
                        }
                    }
                }
            }

            // About Official Links
            item {
                AnimatedRevealItem(index = 5, reducedMotion = reducedMotion) {
                    SkyGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        lowEndMode = lowEnd,
                        accentColor = SkyBluePrimary
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${state.settings.appName.ifBlank { "NEXORA" }} • ${state.settings.tagline.ifBlank { stringResource(R.string.tagline) }}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "NEXORA strictly indexes official, legal HTTPS websites. Your favourites, visit history, live announcements, and directory sync in real time with Cloud Firestore. Theme and motion preferences stay on this device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign Out of NEXORA?") },
            text = { Text("You will be signed out of ${session.email}. Your saved favourites remain safely synced to your account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    }
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
