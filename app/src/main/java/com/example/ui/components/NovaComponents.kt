package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.security.UrlValidator
import com.example.ui.state.WebsiteUiModel
import com.example.ui.theme.DeepSkyAction
import com.example.ui.theme.LocalIsSkyDarkTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBorderTint
import com.example.ui.theme.SkyMistTint
import com.example.ui.theme.SoftBlueAccent

fun categoryIconForKey(key: String): ImageVector = when (key) {
    "movie" -> Icons.Rounded.Movie
    "live_tv" -> Icons.Rounded.LiveTv
    "menu_book" -> Icons.AutoMirrored.Rounded.MenuBook
    "sports_esports" -> Icons.Rounded.SportsEsports
    "apps" -> Icons.Rounded.Apps
    "language" -> Icons.Rounded.Language
    "school" -> Icons.Rounded.School
    "memory" -> Icons.Rounded.Memory
    "music_note" -> Icons.Rounded.MusicNote
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "code" -> Icons.Rounded.Code
    else -> Icons.Rounded.Star
}

fun openWebsiteInBrowser(
    context: Context,
    url: String,
    onInvalidUrl: () -> Unit,
    onNoBrowser: () -> Unit,
    onLaunched: () -> Unit
) {
    if (!UrlValidator.isSafeOpenableHttps(url)) {
        onInvalidUrl()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        onLaunched()
    } catch (_: Exception) {
        onNoBrowser()
    }
}

fun extractHostLabel(url: String): String {
    return try {
        Uri.parse(url).host?.removePrefix("www.") ?: url
    } catch (_: Exception) {
        url
    }
}

@Composable
fun WebsiteLogo(
    name: String,
    logoPath: String?,
    accentHex: Long,
    iconKey: String,
    size: Dp = 52.dp,
    isHighlighted: Boolean = false,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accentColor = Color(accentHex)
    val initials = remember(name) {
        name.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "N" }
    }
    val logoScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isHighlighted) 1.09f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "logo_hover_scale"
    )
    val logoRotate by animateFloatAsState(
        targetValue = if (!reducedMotion && isHighlighted) -4f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "logo_hover_rotate"
    )

    Surface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = logoScale
                scaleY = logoScale
                rotationZ = logoRotate
            },
        shape = RoundedCornerShape(15.dp),
        color = PureWhite.copy(alpha = 0.78f),
        border = BorderStroke(
            width = if (isHighlighted) 1.6.dp else 1.dp,
            color = if (isHighlighted) SkyBluePrimary else accentColor.copy(alpha = 0.45f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accentColor.copy(alpha = 0.16f),
                            SkyMistTint.copy(alpha = 0.55f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            val safeLogoUrl = remember(logoPath) {
                logoPath?.takeIf { UrlValidator.isSafeOpenableHttps(it) }
            }
            if (safeLogoUrl != null) {
                val context = LocalContext.current
                val targetPx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(64) }
                val imageRequest = remember(safeLogoUrl, targetPx) {
                    ImageRequest.Builder(context)
                        .data(safeLogoUrl)
                        .size(targetPx)
                        .crossfade(false)
                        .build()
                }
                var loadFailed by remember(logoPath) { mutableStateOf(false) }
                if (!loadFailed) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = "$name logo",
                        contentScale = ContentScale.Crop,
                        onError = { loadFailed = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(15.dp))
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        color = DeepSkyAction,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = categoryIconForKey(iconKey),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryBadge(
    label: String,
    iconKey: String,
    accentHex: Long,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsSkyDarkTheme.current
    val accentColor = Color(accentHex)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (isDark) accentColor.copy(alpha = 0.18f) else SkyMistTint.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (isDark) accentColor.copy(alpha = 0.45f) else SkyBorderTint)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = categoryIconForKey(iconKey),
                contentDescription = null,
                tint = if (isDark) SkyBluePrimary else SoftBlueAccent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SkyGlassActionButton(
    text: String,
    onClick: () -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val isHovered by interactionSource.collectIsHoveredAsState()
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isHovered) DeepSkyAction else SoftBlueAccent,
            contentColor = PureWhite
        ),
        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.45f)),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 3.dp,
            hoveredElevation = 6.dp,
            pressedElevation = 1.dp
        ),
        modifier = modifier
            .height(48.dp)
            .nexoraInteractiveScale(interactionSource, reducedMotion, hoverScale = 1.04f, pressScale = 0.94f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun WebsiteCard(
    item: WebsiteUiModel,
    lowEndMode: Boolean,
    onOpenClick: () -> Unit,
    onFavouriteClick: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val website = item.website
    val reducedMotion = rememberPrefersReducedMotion(lowEndMode)
    val cardInteraction = remember { MutableInteractionSource() }
    val isHovered by cardInteraction.collectIsHoveredAsState()
    val buttonInteraction = remember { MutableInteractionSource() }

    val favScale by animateFloatAsState(
        targetValue = if (item.favourite) 1.18f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy),
        label = "fav_heart_scale"
    )

    SkyGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .nexoraInteractiveScale(cardInteraction, reducedMotion, hoverScale = 1.018f, pressScale = 0.98f)
            .testTag("website_card_${website.id}"),
        shape = RoundedCornerShape(22.dp),
        isHovered = isHovered,
        lowEndMode = lowEndMode,
        accentColor = SkyBluePrimary,
        onClick = onCardClick,
        interactionSource = cardInteraction
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WebsiteLogo(
                    name = website.name,
                    logoPath = website.logoUrl,
                    accentHex = website.accentHex,
                    iconKey = item.categoryIconKey,
                    size = 52.dp,
                    isHighlighted = isHovered,
                    reducedMotion = reducedMotion
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = website.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (website.featured) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Featured",
                                tint = SoftBlueAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = extractHostLabel(website.url),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onFavouriteClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fav_button_${website.id}")
                ) {
                    Icon(
                        imageVector = if (item.favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.favourite) "Remove from favourites" else "Add to favourites",
                        tint = if (item.favourite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer {
                            if (!reducedMotion) {
                                scaleX = favScale
                                scaleY = favScale
                            }
                        }
                    )
                }
            }

            Text(
                text = website.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CategoryBadge(
                    label = item.categoryName,
                    iconKey = item.categoryIconKey,
                    accentHex = item.categoryAccentHex,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                SkyGlassActionButton(
                    text = stringResource(R.string.open_website),
                    onClick = onOpenClick,
                    reducedMotion = reducedMotion,
                    interactionSource = buttonInteraction,
                    modifier = Modifier.testTag("open_website_btn_${website.id}")
                )
            }
        }
    }
}

@Composable
fun FeaturedSpotlightCard(
    item: WebsiteUiModel,
    lowEndMode: Boolean,
    onOpenClick: () -> Unit,
    onFavouriteClick: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val website = item.website
    val reducedMotion = rememberPrefersReducedMotion(lowEndMode)
    val cardInteraction = remember { MutableInteractionSource() }
    val isHovered by cardInteraction.collectIsHoveredAsState()
    val buttonInteraction = remember { MutableInteractionSource() }

    val favScale by animateFloatAsState(
        targetValue = if (item.favourite) 1.18f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy),
        label = "featured_fav_scale"
    )

    SkyGlassCard(
        modifier = modifier
            .width(296.dp)
            .nexoraInteractiveScale(cardInteraction, reducedMotion, hoverScale = 1.025f, pressScale = 0.975f),
        shape = RoundedCornerShape(24.dp),
        isHovered = isHovered,
        lowEndMode = lowEndMode,
        accentColor = SoftBlueAccent,
        elevation = if (isHovered) 12.dp else 6.dp,
        onClick = onCardClick,
        interactionSource = cardInteraction
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SkyBluePrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, SkyBluePrimary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = SoftBlueAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Featured",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(
                    onClick = onFavouriteClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (item.favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.favourite) "Remove favourite" else "Add favourite",
                        tint = if (item.favourite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer {
                            if (!reducedMotion) {
                                scaleX = favScale
                                scaleY = favScale
                            }
                        }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WebsiteLogo(
                    name = website.name,
                    logoPath = website.logoUrl,
                    accentHex = website.accentHex,
                    iconKey = item.categoryIconKey,
                    size = 56.dp,
                    isHighlighted = isHovered,
                    reducedMotion = reducedMotion
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = website.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = extractHostLabel(website.url),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = website.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(38.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(
                    label = item.categoryName,
                    iconKey = item.categoryIconKey,
                    accentHex = item.categoryAccentHex,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                SkyGlassActionButton(
                    text = "Open",
                    onClick = onOpenClick,
                    reducedMotion = reducedMotion,
                    interactionSource = buttonInteraction
                )
            }
        }
    }
}
