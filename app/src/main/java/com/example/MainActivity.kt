package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutFromFirebase
import com.example.data.auth.toSessionInfo
import com.example.data.firebase.AuthSessionInfo
import com.example.data.firebase.FirebaseConstants
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.repository.NexoraFirestoreRepository
import com.example.ui.components.AnimatedSkyGlassBackground
import com.example.ui.components.FloatingGlassBubbles
import com.example.ui.components.NexoraMenuDestination
import com.example.ui.components.NexoraMobileMenuSheet
import com.example.ui.components.NotificationsInboxBottomSheet
import com.example.ui.components.NovaSplashOverlay
import com.example.ui.components.WebsiteDetailBottomSheet
import com.example.ui.components.openWebsiteInBrowser
import com.example.ui.components.rememberPrefersReducedMotion
import com.example.ui.performance.LocalDisplayPerformanceProfile
import com.example.ui.performance.rememberAdaptivePerformanceProfile
import com.example.ui.screens.AccountStatusGateScreen
import com.example.ui.screens.AdminPortalRoute
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.NovaViewModel
import com.example.ui.state.WebsiteUiModel
import com.example.ui.theme.LocalIsSkyDarkTheme
import com.example.ui.theme.NightOceanSurface
import com.example.ui.theme.NovaIndiaTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBorderTint
import com.example.ui.theme.SoftBlueAccent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private object NovaRoutes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val ADMIN = "admin"
}

private val topDestinations = listOf(
    NexoraMenuDestination(
        route = NovaRoutes.HOME,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    NexoraMenuDestination(
        route = NovaRoutes.CATEGORIES,
        labelRes = R.string.nav_categories,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_categories"
    ),
    NexoraMenuDestination(
        route = NovaRoutes.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_library"
    ),
    NexoraMenuDestination(
        route = NovaRoutes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        val app = application as NovaIndiaApp
        setContent {
            NexoraAuthGateRoot(app = app)
        }
    }
}

@Composable
private fun NexoraAuthGateRoot(app: NovaIndiaApp) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val prefs by app.preferencesManager.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val perfProfile = rememberAdaptivePerformanceProfile(prefs.lowEndPerformanceMode)
    val reducedMotion = rememberPrefersReducedMotion(prefs.lowEndPerformanceMode)
    var showSplash by rememberSaveable { mutableStateOf(true) }

    CompositionLocalProvider(LocalDisplayPerformanceProfile provides perfProfile) {
        NovaIndiaTheme(themeMode = prefs.themeMode) {
            Box(modifier = Modifier.fillMaxSize()) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        reducedMotion = reducedMotion,
                        onAuthSuccess = { /* authStateFlow updates automatically */ }
                    )
                } else {
                    val session = remember(
                        user.uid,
                        user.email,
                        user.displayName,
                        user.photoUrl,
                        user.isEmailVerified
                    ) { user.toSessionInfo() }

                    key(session.uid) {
                        val novaViewModel: NovaViewModel = viewModel(
                            key = session.uid,
                            factory = viewModelFactory {
                                initializer {
                                    NovaViewModel(
                                        repository = NexoraFirestoreRepository(
                                            db = app.firestore,
                                            preferencesManager = app.preferencesManager
                                        ),
                                        session = session
                                    )
                                }
                            }
                        )
                        AuthenticatedNexoraShell(
                            app = app,
                            viewModel = novaViewModel,
                            session = session
                        )
                    }
                }

                NovaSplashOverlay(
                    visible = showSplash,
                    reducedMotion = reducedMotion,
                    onFinish = { showSplash = false }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNexoraShell(
    app: NovaIndiaApp,
    viewModel: NovaViewModel,
    session: AuthSessionInfo
) {
    val mainState by viewModel.mainUiState.collectAsStateWithLifecycle()
    val reducedMotion = rememberPrefersReducedMotion(mainState.preferences.lowEndPerformanceMode)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showMobileMenu by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var inspectedWebsite by remember { mutableStateOf<WebsiteUiModel?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NovaRoutes.HOME

    val invalidUrlMsg = stringResource(R.string.invalid_url_message)
    val noBrowserMsg = stringResource(R.string.no_browser_message)

    fun performSignOut() {
        signOutFromFirebase(credentialManager = credentialManager, scope = scope)
    }

    LaunchedEffect(mainState.feedbackMessage, mainState.errorMessage) {
        val msg = mainState.feedbackMessage ?: mainState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val isSuspended = mainState.userProfile?.accountStatus == FirebaseConstants.STATUS_SUSPENDED &&
        !mainState.isVerifiedAdmin
    val isMaintenanceBlocked = mainState.settings.maintenanceMode && !mainState.isVerifiedAdmin

    if (isSuspended || isMaintenanceBlocked) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedSkyGlassBackground(reducedMotion = reducedMotion, modifier = Modifier.fillMaxSize())
            FloatingGlassBubbles(reducedMotion = reducedMotion, modifier = Modifier.fillMaxSize())
            AccountStatusGateScreen(
                isMaintenance = !isSuspended,
                title = if (isSuspended) "Account Suspended" else "Scheduled Maintenance",
                message = if (isSuspended) {
                    "Your account access has been paused by an administrator. Sign out to switch accounts or try again later."
                } else {
                    mainState.settings.maintenanceMessage.ifBlank { FirebaseConstants.DEFAULT_MAINTENANCE_MESSAGE }
                },
                email = session.email,
                onSignOut = ::performSignOut
            )
        }
        return
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun toggleTheme() {
        val next = when (mainState.preferences.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        viewModel.setThemeMode(next)
    }

    fun openExternalUrl(url: String, recordWebsiteId: String? = null) {
        openWebsiteInBrowser(
            context = context,
            url = url,
            onInvalidUrl = { scope.launch { snackbarHostState.showSnackbar(invalidUrlMsg) } },
            onNoBrowser = { scope.launch { snackbarHostState.showSnackbar(noBrowserMsg) } },
            onLaunched = {
                if (!recordWebsiteId.isNullOrBlank()) {
                    viewModel.recordVisit(recordWebsiteId)
                }
            }
        )
    }

    fun launchWebsite(item: WebsiteUiModel) {
        openExternalUrl(item.website.url, recordWebsiteId = item.website.id)
    }

    val isDark = LocalIsSkyDarkTheme.current
    val frostedBarColor = if (isDark) NightOceanSurface.copy(alpha = 0.88f) else PureWhite.copy(alpha = 0.82f)
    val frostedBarBorder = if (isDark) SkyBluePrimary.copy(alpha = 0.35f) else SkyBorderTint

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedSkyGlassBackground(
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize()
        )
        FloatingGlassBubbles(
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize()
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && currentRoute != NovaRoutes.ADMIN) {
                        Surface(
                            color = frostedBarColor,
                            border = BorderStroke(1.dp, frostedBarBorder),
                            modifier = Modifier.shadow(
                                elevation = 10.dp,
                                ambientColor = SkyBluePrimary.copy(alpha = 0.25f),
                                spotColor = SoftBlueAccent.copy(alpha = 0.25f)
                            )
                        ) {
                            NavigationBar(
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp
                            ) {
                                topDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (!reducedMotion && selected) 1.16f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "nav_bar_icon_scale"
                                    )
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = SkyBluePrimary.copy(alpha = 0.22f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail && currentRoute != NovaRoutes.ADMIN) {
                        Surface(
                            color = frostedBarColor,
                            border = BorderStroke(1.dp, frostedBarBorder),
                            modifier = Modifier.shadow(
                                elevation = 8.dp,
                                ambientColor = SkyBluePrimary.copy(alpha = 0.20f),
                                spotColor = SoftBlueAccent.copy(alpha = 0.20f)
                            )
                        ) {
                            NavigationRail(containerColor = Color.Transparent) {
                                Spacer(modifier = Modifier.weight(0.1f))
                                topDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (!reducedMotion && selected) 1.16f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "nav_rail_icon_scale"
                                    )
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = SkyBluePrimary.copy(alpha = 0.22f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                NavigationRailItem(
                                    selected = currentRoute == NovaRoutes.ADMIN,
                                    onClick = {
                                        navController.navigate(NovaRoutes.ADMIN) {
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = "Admin"
                                        )
                                    },
                                    label = { Text("Admin") },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = SkyBluePrimary.copy(alpha = 0.22f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Spacer(modifier = Modifier.weight(0.1f))
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = NovaRoutes.HOME,
                        enterTransition = {
                            if (reducedMotion) fadeIn(tween(80)) else {
                                fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 14 }
                            }
                        },
                        exitTransition = {
                            if (reducedMotion) fadeOut(tween(80)) else {
                                fadeOut(tween(190, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 16 }
                            }
                        },
                        popEnterTransition = {
                            if (reducedMotion) fadeIn(tween(80)) else {
                                fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 14 }
                            }
                        },
                        popExitTransition = {
                            if (reducedMotion) fadeOut(tween(80)) else {
                                fadeOut(tween(190, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 14 }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        composable(NovaRoutes.HOME) {
                            HomeScreen(
                                state = mainState,
                                onSearchQueryChange = viewModel::onSearchQueryChanged,
                                onSearchSubmit = viewModel::submitSearchQuery,
                                onOpenWebsite = ::launchWebsite,
                                onToggleFavourite = viewModel::toggleFavourite,
                                onInspectWebsite = { inspectedWebsite = it },
                                onCategoryClick = { catId ->
                                    viewModel.selectCategoryFilter(catId)
                                    navigateTopLevel(NovaRoutes.CATEGORIES)
                                },
                                onExploreAllClick = {
                                    viewModel.selectCategoryFilter(null)
                                    navigateTopLevel(NovaRoutes.CATEGORIES)
                                },
                                onToggleThemeClick = ::toggleTheme,
                                onOpenAdminClick = {
                                    navController.navigate(NovaRoutes.ADMIN) { launchSingleTop = true }
                                },
                                onOpenNotificationsClick = { showNotifications = true },
                                onOpenMobileMenuClick = { showMobileMenu = true }
                            )
                        }

                        composable(NovaRoutes.CATEGORIES) {
                            CategoriesScreen(
                                state = mainState,
                                onSearchQueryChange = viewModel::onSearchQueryChanged,
                                onSearchSubmit = viewModel::submitSearchQuery,
                                onSelectCategory = viewModel::selectCategoryFilter,
                                onOpenWebsite = ::launchWebsite,
                                onToggleFavourite = viewModel::toggleFavourite,
                                onInspectWebsite = { inspectedWebsite = it },
                                onToggleThemeClick = ::toggleTheme,
                                onOpenAdminClick = {
                                    navController.navigate(NovaRoutes.ADMIN) { launchSingleTop = true }
                                }
                            )
                        }

                        composable(NovaRoutes.LIBRARY) {
                            LibraryScreen(
                                state = mainState,
                                onOpenWebsite = ::launchWebsite,
                                onToggleFavourite = viewModel::toggleFavourite,
                                onInspectWebsite = { inspectedWebsite = it },
                                onClearRecentVisits = viewModel::clearRecentVisits,
                                onBrowseDirectoryClick = { navigateTopLevel(NovaRoutes.CATEGORIES) },
                                onToggleThemeClick = ::toggleTheme,
                                onOpenAdminClick = {
                                    navController.navigate(NovaRoutes.ADMIN) { launchSingleTop = true }
                                }
                            )
                        }

                        composable(NovaRoutes.SETTINGS) {
                            SettingsScreen(
                                state = mainState,
                                onThemeModeChange = viewModel::setThemeMode,
                                onLowEndModeChange = viewModel::setLowEndPerformanceMode,
                                onClearSearchHistory = viewModel::clearSearchHistory,
                                onClearRecentVisits = viewModel::clearRecentVisits,
                                onOpenAdminDashboard = {
                                    navController.navigate(NovaRoutes.ADMIN) { launchSingleTop = true }
                                },
                                onSignOut = ::performSignOut
                            )
                        }

                        composable(NovaRoutes.ADMIN) {
                            AdminPortalRoute(
                                firestore = app.firestore,
                                mainState = mainState,
                                onBackToApp = { navController.popBackStack() },
                                onThemeModeChange = viewModel::setThemeMode,
                                onToggleTheme = ::toggleTheme,
                                onSignOut = ::performSignOut
                            )
                        }
                    }
                }
            }
        }

        if (showMobileMenu) {
            NexoraMobileMenuSheet(
                destinations = topDestinations,
                currentRoute = currentRoute,
                adminRoute = NovaRoutes.ADMIN,
                reducedMotion = reducedMotion,
                onDismiss = { showMobileMenu = false },
                onNavigate = { route ->
                    showMobileMenu = false
                    if (route == NovaRoutes.ADMIN) {
                        navController.navigate(NovaRoutes.ADMIN) { launchSingleTop = true }
                    } else {
                        navigateTopLevel(route)
                    }
                },
                onToggleTheme = {
                    showMobileMenu = false
                    toggleTheme()
                }
            )
        }

        if (showNotifications) {
            NotificationsInboxBottomSheet(
                notifications = mainState.notifications,
                onDismiss = { showNotifications = false },
                onOpenActionUrl = { url ->
                    showNotifications = false
                    openExternalUrl(url)
                }
            )
        }

        inspectedWebsite?.let { item ->
            val latestItem = mainState.allWebsites.firstOrNull { it.website.id == item.website.id } ?: item
            WebsiteDetailBottomSheet(
                item = latestItem,
                onDismiss = { inspectedWebsite = null },
                onOpenClick = {
                    launchWebsite(latestItem)
                    inspectedWebsite = null
                },
                onFavouriteClick = { viewModel.toggleFavourite(latestItem) }
            )
        }
    }
}
