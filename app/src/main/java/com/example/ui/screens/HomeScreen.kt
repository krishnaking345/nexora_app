package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.AppSettingsModel
import com.example.data.firebase.CategoryModel
import com.example.data.local.ThemeMode
import com.example.ui.components.AnimatedRevealItem
import com.example.ui.components.AnimatedSkyGlassBackground
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.CursorGlowContainer
import com.example.ui.components.FeaturedSpotlightCard
import com.example.ui.components.FloatingGlassBubbles
import com.example.ui.components.NexoraFooter
import com.example.ui.components.NovaSearchBar
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.TypewriterText
import com.example.ui.components.WebsiteCard
import com.example.ui.components.categoryIconForKey
import com.example.ui.components.nexoraInteractiveScale
import com.example.ui.components.rememberPrefersReducedMotion
import com.example.ui.state.NovaMainUiState
import com.example.ui.state.WebsiteUiModel
import com.example.ui.theme.LocalIsSkyDarkTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBorderTint
import com.example.ui.theme.SkyMistTint
import com.example.ui.theme.SoftBlueAccent
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    state: NovaMainUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onOpenWebsite: (WebsiteUiModel) -> Unit,
    onToggleFavourite: (WebsiteUiModel) -> Unit,
    onInspectWebsite: (WebsiteUiModel) -> Unit,
    onCategoryClick: (String) -> Unit,
    onExploreAllClick: () -> Unit,
    onToggleThemeClick: () -> Unit,
    onOpenAdminClick: () -> Unit,
    onOpenNotificationsClick: () -> Unit = {},
    onOpenMobileMenuClick: () -> Unit = {},
    showUpdateBanner: Boolean = false,
    onOpenUpdateScreen: () -> Unit = {},
    onDownloadUpdateClick: () -> Unit = {},
    onDismissUpdateClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lowEnd = state.preferences.lowEndPerformanceMode
    val reducedMotion = rememberPrefersReducedMotion(lowEnd)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 960.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }
        val showMenuButton = maxWidth < 600.dp

        val searchRows = remember(state.searchResults, columns) { state.searchResults.chunked(columns) }
        val trendingRows = remember(state.trendingWebsites, columns) { state.trendingWebsites.take(6).chunked(columns) }
        val recentRows = remember(state.recentlyAddedWebsites, columns) { state.recentlyAddedWebsites.take(6).chunked(columns) }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "hero_header", contentType = "hero") {
                HomeHeroHeader(
                    settings = state.settings,
                    themeMode = state.preferences.themeMode,
                    reducedMotion = reducedMotion,
                    showMenuButton = showMenuButton,
                    totalPlatforms = state.allWebsites.size,
                    totalCategories = state.categories.size,
                    notificationCount = state.notifications.size,
                    onToggleThemeClick = onToggleThemeClick,
                    onOpenAdminClick = onOpenAdminClick,
                    onOpenNotificationsClick = onOpenNotificationsClick,
                    onOpenMobileMenuClick = onOpenMobileMenuClick
                )
            }

            if (state.settings.announcementEnabled && state.settings.announcementBanner.isNotBlank()) {
                item(key = "announcement_banner", contentType = "banner") {
                    SkyGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        lowEndMode = lowEnd,
                        accentColor = SoftBlueAccent,
                        elevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = "Announcement",
                                tint = SoftBlueAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = state.settings.announcementBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            val bannerUpdate = state.availableUpdate
            if (showUpdateBanner && bannerUpdate != null) {
                item(key = "app_update_banner_${bannerUpdate.id}", contentType = "update_banner") {
                    AppUpdateBanner(
                        update = bannerUpdate,
                        lowEndMode = lowEnd,
                        onDownloadClick = onDownloadUpdateClick,
                        onViewDetailsClick = onOpenUpdateScreen,
                        onLaterClick = onDismissUpdateClick,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            item(key = "home_search_bar", contentType = "search") {
                NovaSearchBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onSearchSubmit = onSearchSubmit,
                    suggestions = state.searchSuggestions,
                    onSuggestionClick = { suggestion ->
                        onSearchSubmit(suggestion)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (state.searchQuery.isNotBlank()) {
                item(key = "search_header", contentType = "section_header") {
                    SectionHeader(
                        title = "Search Results (${state.searchResults.size})",
                        icon = Icons.Rounded.AutoAwesome,
                        actionLabel = "Clear",
                        onActionClick = { onSearchQueryChange("") }
                    )
                }
                if (state.searchResults.isEmpty()) {
                    item(key = "search_empty", contentType = "empty_state") {
                        SkyGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(22.dp),
                            lowEndMode = lowEnd
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No matching platforms found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try searching by platform name or category like Anime, Manga, or Education.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = searchRows,
                        key = { _, row -> "search_${row.first().website.id}" },
                        contentType = { _, _ -> "website_row" }
                    ) { idx, rowItems ->
                        AnimatedRevealItem(index = idx, reducedMotion = reducedMotion) {
                            WebsiteGridRow(
                                items = rowItems,
                                columns = columns,
                                lowEndMode = lowEnd,
                                onOpenWebsite = onOpenWebsite,
                                onToggleFavourite = onToggleFavourite,
                                onInspectWebsite = onInspectWebsite
                            )
                        }
                    }
                }
            } else {
                if (!state.isLoaded && state.allWebsites.isEmpty()) {
                    item(key = "catalog_loading", contentType = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = SoftBlueAccent)
                        }
                    }
                } else if (state.isLoaded && state.allWebsites.isEmpty()) {
                    item(key = "catalog_empty", contentType = "empty_state") {
                        SkyGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(22.dp),
                            lowEndMode = lowEnd
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudQueue,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Directory is syncing or empty",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (state.isVerifiedAdmin) {
                                        "Open the Admin Dashboard to initialize the curated 8-category directory or publish new official platforms."
                                    } else {
                                        "Once an administrator publishes official platforms, they will appear here in real time."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (state.featuredWebsites.isNotEmpty()) {
                    item(key = "featured_header", contentType = "section_header") {
                        SectionHeader(
                            title = stringResource(R.string.featured_section_title),
                            icon = Icons.Rounded.AutoAwesome,
                            actionLabel = "All",
                            onActionClick = onExploreAllClick
                        )
                    }
                    item(key = "featured_carousel", contentType = "featured_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = state.featuredWebsites,
                                key = { _, it -> it.website.id },
                                contentType = { _, _ -> "featured_card" }
                            ) { idx, item ->
                                AnimatedRevealItem(index = idx, reducedMotion = reducedMotion) {
                                    FeaturedSpotlightCard(
                                        item = item,
                                        lowEndMode = lowEnd,
                                        onOpenClick = { onOpenWebsite(item) },
                                        onFavouriteClick = { onToggleFavourite(item) },
                                        onCardClick = { onInspectWebsite(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.categories.isNotEmpty()) {
                    item(key = "categories_header", contentType = "section_header") {
                        SectionHeader(
                            title = "Browse Categories",
                            icon = Icons.Rounded.AutoAwesome,
                            actionLabel = "Explore",
                            onActionClick = onExploreAllClick
                        )
                    }
                    item(key = "categories_carousel", contentType = "categories_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(
                                items = state.categories,
                                key = { it.id },
                                contentType = { "category_tile" }
                            ) { category ->
                                val count = state.categoryCounts[category.id] ?: 0
                                HomeCategoryTile(
                                    category = category,
                                    count = count,
                                    reducedMotion = reducedMotion,
                                    onClick = { onCategoryClick(category.id) }
                                )
                            }
                        }
                    }
                }

                if (state.trendingWebsites.isNotEmpty()) {
                    item(key = "trending_header", contentType = "section_header") {
                        SectionHeader(
                            title = stringResource(R.string.trending_section_title),
                            icon = Icons.Rounded.LocalFireDepartment,
                            actionLabel = "See All",
                            onActionClick = onExploreAllClick
                        )
                    }
                    itemsIndexed(
                        items = trendingRows,
                        key = { _, row -> "trend_${row.first().website.id}" },
                        contentType = { _, _ -> "website_row" }
                    ) { idx, rowItems ->
                        AnimatedRevealItem(index = idx, reducedMotion = reducedMotion) {
                            WebsiteGridRow(
                                items = rowItems,
                                columns = columns,
                                lowEndMode = lowEnd,
                                onOpenWebsite = onOpenWebsite,
                                onToggleFavourite = onToggleFavourite,
                                onInspectWebsite = onInspectWebsite
                            )
                        }
                    }
                }

                if (state.recentlyAddedWebsites.isNotEmpty()) {
                    item(key = "recent_header", contentType = "section_header") {
                        SectionHeader(
                            title = stringResource(R.string.recently_added_title),
                            icon = Icons.Rounded.NewReleases,
                            actionLabel = "Directory",
                            onActionClick = onExploreAllClick
                        )
                    }
                    itemsIndexed(
                        items = recentRows,
                        key = { _, row -> "recent_${row.first().website.id}" },
                        contentType = { _, _ -> "website_row" }
                    ) { idx, rowItems ->
                        AnimatedRevealItem(index = idx, reducedMotion = reducedMotion) {
                            WebsiteGridRow(
                                items = rowItems,
                                columns = columns,
                                lowEndMode = lowEnd,
                                onOpenWebsite = onOpenWebsite,
                                onToggleFavourite = onToggleFavourite,
                                onInspectWebsite = onInspectWebsite
                            )
                        }
                    }
                }
            }

            item(key = "home_footer", contentType = "footer") {
                NexoraFooter(
                    reducedMotion = reducedMotion,
                    onScrollToTopClick = {
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                    onToggleThemeClick = onToggleThemeClick,
                    onOpenAdminClick = onOpenAdminClick
                )
            }
        }
    }
}

@Composable
private fun HomeHeroHeader(
    settings: AppSettingsModel,
    themeMode: ThemeMode,
    reducedMotion: Boolean,
    showMenuButton: Boolean,
    totalPlatforms: Int,
    totalCategories: Int,
    notificationCount: Int,
    onToggleThemeClick: () -> Unit,
    onOpenAdminClick: () -> Unit,
    onOpenNotificationsClick: () -> Unit,
    onOpenMobileMenuClick: () -> Unit
) {
    val isDark = LocalIsSkyDarkTheme.current
    val logoRingAngleState = if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        val infinite = rememberInfiniteTransition(label = "hero_logo_ring")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hero_ring_deg"
        )
    }

    SkyGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp),
        shape = RoundedCornerShape(28.dp),
        lowEndMode = reducedMotion,
        accentColor = SkyBluePrimary,
        elevation = 6.dp
    ) {
        CursorGlowContainer(
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedSkyGlassBackground(
                reducedMotion = reducedMotion,
                modifier = Modifier.matchParentSize()
            )
            FloatingGlassBubbles(
                reducedMotion = reducedMotion,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(56.dp)
                        ) {
                            if (!reducedMotion) {
                                val ringBrush = remember {
                                    Brush.sweepGradient(
                                        listOf(
                                            Color.Transparent,
                                            SkyBluePrimary,
                                            SoftBlueAccent,
                                            Color.Transparent
                                        )
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { rotationZ = logoRingAngleState.value }
                                ) {
                                    drawArc(
                                        brush = ringBrush,
                                        startAngle = 0f,
                                        sweepAngle = 210f,
                                        useCenter = false,
                                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SkyBluePrimary.copy(alpha = 0.75f)),
                                color = PureWhite,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_nexora_logo),
                                    contentDescription = "NEXORA logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = settings.appName.ifBlank { "NEXORA" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = settings.tagline.ifBlank { stringResource(R.string.tagline) },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                        IconButton(
                            onClick = onOpenNotificationsClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("notifications_bell_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (notificationCount > 0) {
                                        Badge {
                                            Text(if (notificationCount > 9) "9+" else "$notificationCount")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Announcements and notifications",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (!showMenuButton) {
                            IconButton(
                                onClick = onToggleThemeClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("quick_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Brightness4,
                                    contentDescription = "Switch theme (${themeMode.label})",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenAdminClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("quick_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Open Admin Panel",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (showMenuButton) {
                            IconButton(
                                onClick = onOpenMobileMenuClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("mobile_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Open navigation menu",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                TypewriterText(
                    fullText = settings.welcomeMessage.ifBlank {
                        com.example.data.firebase.FirebaseConstants.DEFAULT_WELCOME_MESSAGE
                    },
                    reducedMotion = reducedMotion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroStatChip(label = "$totalPlatforms Official Sites", isDark = isDark)
                    HeroStatChip(label = "$totalCategories Categories", isDark = isDark)
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(label: String, isDark: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isDark) SkyBluePrimary.copy(alpha = 0.16f) else PureWhite.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (isDark) SkyBluePrimary.copy(alpha = 0.45f) else SkyBorderTint)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun HomeCategoryTile(
    category: CategoryModel,
    count: Int,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(category.accentHex)
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    SkyGlassCard(
        modifier = Modifier
            .width(150.dp)
            .nexoraInteractiveScale(interactionSource, reducedMotion, hoverScale = 1.04f, pressScale = 0.95f)
            .testTag("home_category_${category.slug}"),
        shape = RoundedCornerShape(20.dp),
        isHovered = isHovered,
        lowEndMode = reducedMotion,
        accentColor = SkyBluePrimary,
        elevation = if (isHovered) 8.dp else 3.dp,
        onClick = onClick,
        interactionSource = interactionSource
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SkyMistTint.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, SkyBorderTint),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIconForKey(category.iconKey),
                        contentDescription = null,
                        tint = if (accent == Color.Transparent) SoftBlueAccent else accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$count platform${if (count == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun WebsiteGridRow(
    items: List<WebsiteUiModel>,
    columns: Int,
    lowEndMode: Boolean,
    onOpenWebsite: (WebsiteUiModel) -> Unit,
    onToggleFavourite: (WebsiteUiModel) -> Unit,
    onInspectWebsite: (WebsiteUiModel) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        for (i in 0 until columns) {
            if (i < items.size) {
                val item = items[i]
                WebsiteCard(
                    item = item,
                    lowEndMode = lowEndMode,
                    onOpenClick = { onOpenWebsite(item) },
                    onFavouriteClick = { onToggleFavourite(item) },
                    onCardClick = { onInspectWebsite(item) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
