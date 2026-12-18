package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.OnlinePrediction
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.auth.isBootstrapAdminSession
import com.example.data.firebase.AdminBackendClient
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AppUpdateModel
import com.example.data.firebase.CategoryModel
import com.example.data.firebase.NotificationModel
import com.example.data.firebase.RoleChangeRequest
import com.example.data.firebase.WebsiteModel
import com.example.data.local.ThemeMode
import com.example.data.repository.NexoraAdminRepository
import com.example.data.repository.NexoraUpdateRepository
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.rememberPrefersReducedMotion
import com.example.ui.state.AdminDashboardUiState
import com.example.ui.state.AdminSection
import com.example.ui.state.AdminViewModel
import com.example.ui.state.NovaMainUiState
import com.example.ui.theme.LightSkyBlueBg
import com.example.ui.theme.LocalIsSkyDarkTheme
import com.example.ui.theme.NightOceanBg
import com.example.ui.theme.NightOceanSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyAmber
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBorderTint
import com.example.ui.theme.SoftBlueAccent
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class AdminNavItem(
    val section: AdminSection,
    val label: String,
    val icon: ImageVector
)

private val adminNavItems = listOf(
    AdminNavItem(AdminSection.OVERVIEW, "Overview", Icons.Rounded.Dashboard),
    AdminNavItem(AdminSection.TOTAL_USERS, "Total Users", Icons.Rounded.Group),
    AdminNavItem(AdminSection.ACTIVE_USERS, "Active Users", Icons.Rounded.OnlinePrediction),
    AdminNavItem(AdminSection.USER_MANAGEMENT, "User Management", Icons.Rounded.ManageAccounts),
    AdminNavItem(AdminSection.USER_DETAILS, "User Details", Icons.Rounded.PersonSearch),
    AdminNavItem(AdminSection.ADMIN_MANAGEMENT, "Admin Management", Icons.Rounded.Shield),
    AdminNavItem(AdminSection.CONTENT, "Content", Icons.Rounded.Language),
    AdminNavItem(AdminSection.NOTIFICATIONS, "Notifications", Icons.Rounded.Campaign),
    AdminNavItem(AdminSection.APP_UPDATES, "App Updates", Icons.Rounded.SystemUpdate),
    AdminNavItem(AdminSection.SETTINGS, "App Settings", Icons.Rounded.Settings),
    AdminNavItem(AdminSection.ACTIVITY_LOGS, "Activity Logs", Icons.Rounded.History),
    AdminNavItem(AdminSection.PROFILE, "Admin Profile", Icons.Rounded.AccountCircle)
)

@Composable
fun AdminPortalRoute(
    firestore: FirebaseFirestore,
    mainState: NovaMainUiState,
    onBackToApp: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!mainState.adminCheckLoaded) {
        BackHandler(onBack = onBackToApp)
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            SkyGlassCard(shape = RoundedCornerShape(26.dp), accentColor = SkyBluePrimary) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(color = SoftBlueAccent)
                    Text(
                        text = "Verifying admin access…",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        return
    }

    if (!mainState.isVerifiedAdmin) {
        BackHandler(onBack = onBackToApp)
        AdminAccessDeniedScreen(
            email = mainState.session.email,
            onBackToApp = onBackToApp,
            onSignOut = onSignOut,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val backendClient = remember(context) { AdminBackendClient(context.applicationContext) }
    val isBootstrap = remember(mainState.session) { isBootstrapAdminSession(mainState.session) }
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_${mainState.session.uid}",
        factory = viewModelFactory {
            initializer {
                AdminViewModel(
                    adminRepository = NexoraAdminRepository(
                        db = firestore,
                        backendClient = backendClient
                    ),
                    updateRepository = NexoraUpdateRepository(
                        db = firestore,
                        backendClient = backendClient
                    ),
                    session = mainState.session,
                    isBootstrapAdmin = isBootstrap
                )
            }
        }
    )

    AdminDashboardScreen(
        adminViewModel = adminViewModel,
        mainState = mainState,
        isBootstrapAdmin = isBootstrap,
        onBackToApp = onBackToApp,
        onThemeModeChange = onThemeModeChange,
        onToggleTheme = onToggleTheme,
        onSignOut = onSignOut,
        modifier = modifier
    )
}

@Composable
private fun AdminAccessDeniedScreen(
    email: String,
    onBackToApp: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        SkyGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            accentColor = MaterialTheme.colorScheme.error
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Admin Access Denied",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "This account ($email) is not listed as an authorized NEXORA administrator. Admin roles are enforced server-side and cannot be self-registered.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onBackToApp,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_denied_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Back to App")
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_denied_signout_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Switch Google Account")
                }
            }
        }
    }
}

@Composable
private fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    mainState: NovaMainUiState,
    isBootstrapAdmin: Boolean,
    onBackToApp: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by adminViewModel.uiState.collectAsStateWithLifecycle()
    val reducedMotion = rememberPrefersReducedMotion(mainState.preferences.lowEndPerformanceMode)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var editingWebsite by remember { mutableStateOf<WebsiteModel?>(null) }
    var showWebsiteDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryModel?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingNotification by remember { mutableStateOf<NotificationModel?>(null) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var editingAppUpdate by remember { mutableStateOf<AppUpdateModel?>(null) }
    var showAppUpdateDialog by remember { mutableStateOf(false) }
    var pendingSendPushUpdate by remember { mutableStateOf<AppUpdateModel?>(null) }
    var roleEditorTarget by remember { mutableStateOf<RoleEditorTarget?>(null) }
    var pendingRoleChange by remember { mutableStateOf<RoleChangeRequest?>(null) }

    BackHandler {
        if (state.activeSection == AdminSection.USER_DETAILS) {
            adminViewModel.navigateBackFromDetails()
        } else {
            onBackToApp()
        }
    }

    LaunchedEffect(state.feedbackMessage, state.errorMessage) {
        val msg = state.feedbackMessage ?: state.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            adminViewModel.clearMessages()
        }
    }

    LaunchedEffect(state.allowedSections, state.activeSection) {
        if (state.activeSection !in state.allowedSections) {
            adminViewModel.selectSection(AdminSection.OVERVIEW)
        }
    }

    fun selectSectionAndClose(section: AdminSection) {
        adminViewModel.selectSection(section)
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val showPermanentSidebar = maxWidth >= 760.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    AdminTopBar(
                        title = state.activeSection.label,
                        roleLabel = state.currentRole.displayName,
                        showMenuButton = !showPermanentSidebar,
                        showBackFromDetails = state.activeSection == AdminSection.USER_DETAILS,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onBackFromDetails = adminViewModel::navigateBackFromDetails,
                        onToggleTheme = onToggleTheme,
                        onBackToApp = onBackToApp
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (state.isBusy || state.isLoading) {
                        LinearProgressIndicator(
                            color = SoftBlueAccent,
                            trackColor = SkyBluePrimary.copy(alpha = 0.2f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (mainState.settings.maintenanceMode) {
                        Surface(
                            color = SkyAmber.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, SkyAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SkyAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Maintenance mode is ON — regular users currently see the maintenance screen.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = state.activeSection,
                        transitionSpec = {
                            if (reducedMotion) fadeIn(tween(60)) togetherWith fadeOut(tween(60))
                            else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        },
                        label = "admin_section_switch",
                        modifier = Modifier.fillMaxSize()
                    ) { section ->
                        when (section) {
                            AdminSection.OVERVIEW -> AdminOverviewSection(
                                state = state,
                                onNavigate = adminViewModel::selectSection,
                                onOpenUser = adminViewModel::openUserDetails
                            )
                            AdminSection.TOTAL_USERS -> AdminTotalUsersSection(
                                state = state,
                                onOpenUser = adminViewModel::openUserDetails
                            )
                            AdminSection.ACTIVE_USERS -> AdminActiveUsersSection(
                                state = state,
                                onToggleWindow = adminViewModel::setActiveUserWindow24h,
                                onOpenUser = adminViewModel::openUserDetails
                            )
                            AdminSection.USER_MANAGEMENT -> AdminUserManagementSection(
                                state = state,
                                onSearchChange = adminViewModel::updateUserSearch,
                                onStatusFilterChange = adminViewModel::updateUserStatusFilter,
                                onOpenUser = adminViewModel::openUserDetails,
                                onOpenAdminManagement = {
                                    adminViewModel.selectSection(AdminSection.ADMIN_MANAGEMENT)
                                }
                            )
                            AdminSection.USER_DETAILS -> AdminUserDetailsSection(
                                state = state,
                                currentAdminUid = mainState.session.uid,
                                onPickUserClick = { adminViewModel.selectSection(AdminSection.USER_MANAGEMENT) },
                                onSaveUserAccount = adminViewModel::updateUserAccount,
                                onManageUserRole = { target -> roleEditorTarget = target },
                                onCopyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            AdminSection.ADMIN_MANAGEMENT -> AdminManagementSection(
                                state = state,
                                onSearchChange = adminViewModel::updateAdminMgmtSearch,
                                onRoleFilterChange = adminViewModel::updateAdminMgmtRoleFilter,
                                onOpenRoleEditor = { target -> roleEditorTarget = target },
                                onRequestQuickRevoke = { request -> pendingRoleChange = request },
                                onCopyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            AdminSection.CONTENT -> AdminContentSection(
                                state = state,
                                onAddWebsite = {
                                    editingWebsite = null
                                    showWebsiteDialog = true
                                },
                                onEditWebsite = {
                                    editingWebsite = it
                                    showWebsiteDialog = true
                                },
                                onDeleteWebsite = adminViewModel::deleteWebsite,
                                onToggleWebsiteFlag = adminViewModel::toggleWebsiteFlag,
                                onAddCategory = {
                                    editingCategory = null
                                    showCategoryDialog = true
                                },
                                onEditCategory = {
                                    editingCategory = it
                                    showCategoryDialog = true
                                },
                                onDeleteCategory = { cat ->
                                    adminViewModel.deleteCategory(cat, state.categoryCounts[cat.id] ?: 0)
                                },
                                onRestoreDefault = adminViewModel::restoreDefaultDirectory
                            )
                            AdminSection.NOTIFICATIONS -> AdminNotificationsSection(
                                state = state,
                                onAddNotification = {
                                    editingNotification = null
                                    showNotificationDialog = true
                                },
                                onEditNotification = {
                                    editingNotification = it
                                    showNotificationDialog = true
                                },
                                onToggleActive = adminViewModel::toggleNotificationActive,
                                onDeleteNotification = adminViewModel::deleteNotification
                            )
                            AdminSection.APP_UPDATES -> AdminAppUpdatesSection(
                                state = state,
                                onPublishNew = {
                                    editingAppUpdate = null
                                    showAppUpdateDialog = true
                                },
                                onEditUpdate = {
                                    editingAppUpdate = it
                                    showAppUpdateDialog = true
                                },
                                onToggleActive = adminViewModel::toggleAppUpdateActive,
                                onDeleteUpdate = adminViewModel::deleteAppUpdate,
                                onRequestSendPush = { pendingSendPushUpdate = it },
                                onCopyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                            AdminSection.SETTINGS -> AdminSettingsSection(
                                currentSettings = mainState.settings,
                                isBusy = state.isBusy,
                                onSaveSettings = adminViewModel::saveGlobalSettings
                            )
                            AdminSection.ACTIVITY_LOGS -> AdminActivityLogsSection(
                                state = state,
                                onFilterChange = adminViewModel::updateLogFilter
                            )
                            AdminSection.PROFILE -> AdminProfileSection(
                                session = mainState.session,
                                currentRole = state.currentRole,
                                currentPermissions = state.currentPermissions,
                                isBootstrapAdmin = isBootstrapAdmin,
                                isRoleBackendConfigured = state.isRoleBackendConfigured,
                                roleBackendUrl = state.roleBackendUrl,
                                themeMode = mainState.preferences.themeMode,
                                onThemeModeChange = onThemeModeChange,
                                onCopyMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                onLogoutClick = { showLogoutDialog = true }
                            )
                        }
                    }
                }
            }
        }

        if (showPermanentSidebar) {
            Row(modifier = Modifier.fillMaxSize()) {
                AdminSidebarContent(
                    activeSection = state.activeSection,
                    allowedSections = state.allowedSections,
                    currentRole = state.currentRole,
                    adminEmail = mainState.session.email,
                    onSelectSection = adminViewModel::selectSection,
                    onLogoutClick = { showLogoutDialog = true },
                    modifier = Modifier
                        .width(264.dp)
                        .fillMaxHeight()
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    mainContent()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = if (LocalIsSkyDarkTheme.current) NightOceanSurface else PureWhite,
                        modifier = Modifier.width(284.dp)
                    ) {
                        AdminSidebarContent(
                            activeSection = state.activeSection,
                            allowedSections = state.allowedSections,
                            currentRole = state.currentRole,
                            adminEmail = mainState.session.email,
                            onSelectSection = ::selectSectionAndClose,
                            onLogoutClick = {
                                scope.launch { drawerState.close() }
                                showLogoutDialog = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                },
                content = mainContent
            )
        }
    }

    if (showWebsiteDialog) {
        AdminWebsiteEditorDialog(
            initial = editingWebsite,
            categories = state.categories,
            isBusy = state.isBusy,
            onDismiss = { showWebsiteDialog = false },
            onSave = { name, desc, url, catId, logoUrl, accent, featured, trending, published ->
                adminViewModel.saveWebsite(
                    id = editingWebsite?.id,
                    name = name,
                    description = desc,
                    rawUrl = url,
                    categoryId = catId,
                    rawLogoUrl = logoUrl,
                    accentHex = accent,
                    featured = featured,
                    trending = trending,
                    published = published,
                    onSuccess = { showWebsiteDialog = false }
                )
            }
        )
    }

    if (showCategoryDialog) {
        AdminCategoryEditorDialog(
            initial = editingCategory,
            isBusy = state.isBusy,
            onDismiss = { showCategoryDialog = false },
            onSave = { name, iconKey, accent, sortOrder, published ->
                adminViewModel.saveCategory(
                    id = editingCategory?.id,
                    name = name,
                    iconKey = iconKey,
                    accentHex = accent,
                    sortOrder = sortOrder,
                    published = published,
                    onSuccess = { showCategoryDialog = false }
                )
            }
        )
    }

    if (showNotificationDialog) {
        AdminNotificationEditorDialog(
            initial = editingNotification,
            isBusy = state.isBusy,
            onDismiss = { showNotificationDialog = false },
            onSave = { title, message, severity, actionUrl, active ->
                adminViewModel.saveNotification(
                    id = editingNotification?.id,
                    title = title,
                    message = message,
                    severity = severity,
                    rawActionUrl = actionUrl,
                    active = active,
                    onSuccess = { showNotificationDialog = false }
                )
            }
        )
    }

    if (showAppUpdateDialog) {
        AppUpdateEditorDialog(
            initial = editingAppUpdate,
            isBusy = state.isBusy,
            onDismiss = { showAppUpdateDialog = false },
            onSave = { versionName, versionCode, releaseNotes, downloadUrl, updateType, isActive ->
                adminViewModel.saveAppUpdate(
                    id = editingAppUpdate?.id,
                    versionName = versionName,
                    versionCode = versionCode,
                    releaseNotes = releaseNotes,
                    downloadUrl = downloadUrl,
                    updateType = updateType,
                    isActive = isActive,
                    onSuccess = { showAppUpdateDialog = false }
                )
            }
        )
    }

    pendingSendPushUpdate?.let { targetUpdate ->
        ConfirmSendUpdatePushDialog(
            update = targetUpdate,
            isBusy = state.isBusy,
            onDismiss = { pendingSendPushUpdate = null },
            onConfirm = {
                adminViewModel.sendAppUpdateNotification(targetUpdate.id) {
                    pendingSendPushUpdate = null
                }
            }
        )
    }

    roleEditorTarget?.let { target ->
        if (pendingRoleChange == null) {
            ManageRolePermissionsDialog(
                target = target,
                isBusy = state.isBusy,
                onDismiss = { roleEditorTarget = null },
                onReviewChange = { request -> pendingRoleChange = request }
            )
        }
    }

    pendingRoleChange?.let { request ->
        ConfirmRoleChangeDialog(
            request = request,
            isBusy = state.isBusy,
            onDismiss = { pendingRoleChange = null },
            onConfirm = {
                adminViewModel.setUserRole(request) {
                    pendingRoleChange = null
                    roleEditorTarget = null
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign Out of Admin Console?") },
            text = { Text("This will end your Google session on this device for ${mainState.session.email}.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminTopBar(
    title: String,
    roleLabel: String,
    showMenuButton: Boolean,
    showBackFromDetails: Boolean,
    onOpenDrawer: () -> Unit,
    onBackFromDetails: () -> Unit,
    onToggleTheme: () -> Unit,
    onBackToApp: () -> Unit
) {
    val isDark = LocalIsSkyDarkTheme.current
    Surface(
        color = if (isDark) NightOceanSurface.copy(alpha = 0.90f) else PureWhite.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, if (isDark) SkyBluePrimary.copy(alpha = 0.30f) else SkyBorderTint),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackFromDetails) {
                IconButton(onClick = onBackFromDetails, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to users")
                }
            } else if (showMenuButton) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("admin_drawer_menu_button")
                ) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Open admin sidebar")
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "NEXORA • $roleLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("admin_theme_toggle")
            ) {
                Icon(Icons.Rounded.Brightness4, contentDescription = "Toggle light or dark theme")
            }
            TextButton(
                onClick = onBackToApp,
                modifier = Modifier.testTag("admin_back_to_app_button")
            ) {
                Text("App")
            }
        }
    }
}

@Composable
private fun AdminSidebarContent(
    activeSection: AdminSection,
    allowedSections: Set<AdminSection>,
    currentRole: AdminRole,
    adminEmail: String,
    onSelectSection: (AdminSection) -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsSkyDarkTheme.current
    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(listOf(NightOceanSurface.copy(alpha = 0.94f), NightOceanBg.copy(alpha = 0.96f)))
        } else {
            Brush.verticalGradient(listOf(PureWhite.copy(alpha = 0.94f), LightSkyBlueBg.copy(alpha = 0.90f)))
        }
    }

    Surface(
        modifier = modifier,
        color = Color.Transparent,
        border = BorderStroke(1.dp, if (isDark) SkyBluePrimary.copy(alpha = 0.25f) else SkyBorderTint)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, SkyBluePrimary),
                    modifier = Modifier.size(42.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexora_logo),
                        contentDescription = "NEXORA logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "NEXORA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = SoftBlueAccent, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = adminEmail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    AdminStatusPill(
                        label = currentRole.displayName,
                        accent = roleAccentColor(currentRole)
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 10.dp)
            )

            val visibleNavItems = remember(allowedSections) {
                adminNavItems.filter { it.section in allowedSections }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(visibleNavItems, key = { it.section.name }) { item ->
                    val selected = activeSection == item.section
                    NavigationDrawerItem(
                        selected = selected,
                        onClick = { onSelectSection(item.section) },
                        icon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        label = {
                            Text(
                                text = item.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = SkyBluePrimary.copy(alpha = 0.22f),
                            unselectedContainerColor = Color.Transparent,
                            selectedIconColor = SoftBlueAccent,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.testTag("admin_nav_${item.section.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            NavigationDrawerItem(
                selected = false,
                onClick = onLogoutClick,
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.sign_out),
                        color = MaterialTheme.colorScheme.error
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                modifier = Modifier.testTag("admin_nav_logout")
            )
        }
    }
}
