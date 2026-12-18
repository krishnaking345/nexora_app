package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.performance.LocalDisplayPerformanceProfile
import com.example.ui.theme.LightSkyBlueBg
import com.example.ui.theme.LocalIsSkyDarkTheme
import com.example.ui.theme.NightOceanBg
import com.example.ui.theme.NightOceanSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SkyBorderTint
import com.example.ui.theme.SkyMistTint
import com.example.ui.theme.SoftBlueAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun rememberPrefersReducedMotion(lowEndMode: Boolean): Boolean {
    val context = LocalContext.current
    val perfProfile = LocalDisplayPerformanceProfile.current
    val systemReduced = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
    return lowEndMode || systemReduced || perfProfile.isPowerSaveMode
}

@Composable
fun rememberNexoraPulseState(reducedMotion: Boolean): State<Float> {
    val staticState = remember { mutableStateOf(0.5f) }
    if (reducedMotion) return staticState
    val infinite = rememberInfiniteTransition(label = "nexora_sky_pulse")
    return infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sky_pulse_phase"
    )
}

@Composable
fun Modifier.nexoraInteractiveScale(
    interactionSource: MutableInteractionSource,
    reducedMotion: Boolean,
    hoverScale: Float = 1.02f,
    pressScale: Float = 0.96f
): Modifier {
    if (reducedMotion) return this
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetScale = when {
        isPressed -> pressScale
        isHovered -> hoverScale
        else -> 1f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sky_interactive_scale"
    )
    return this.graphicsLayer {
        scaleX = animatedScale
        scaleY = animatedScale
    }
}

@Composable
fun SkyGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    isHovered: Boolean = false,
    lowEndMode: Boolean = false,
    accentColor: Color = SkyBluePrimary,
    elevation: Dp = if (isHovered) 6.dp else 2.dp,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsSkyDarkTheme.current
    val perf = LocalDisplayPerformanceProfile.current
    val lightweightMode = lowEndMode || perf.reduceHeavyEffects

    val glassFill = remember(isDark, lightweightMode, isHovered) {
        when {
            lightweightMode && isDark -> Brush.verticalGradient(listOf(NightOceanSurface, NightOceanSurface))
            lightweightMode -> Brush.verticalGradient(listOf(PureWhite, LightSkyBlueBg))
            isDark -> Brush.linearGradient(
                listOf(
                    NightOceanSurface.copy(alpha = if (isHovered) 0.92f else 0.84f),
                    NightOceanBg.copy(alpha = 0.90f)
                )
            )
            else -> Brush.linearGradient(
                listOf(
                    PureWhite.copy(alpha = if (isHovered) 0.94f else 0.84f),
                    LightSkyBlueBg.copy(alpha = if (isHovered) 0.88f else 0.76f)
                )
            )
        }
    }

    val borderBrush = remember(isDark, isHovered, accentColor) {
        if (isDark) {
            Brush.linearGradient(
                listOf(
                    accentColor.copy(alpha = if (isHovered) 0.85f else 0.45f),
                    SkyBluePrimary.copy(alpha = if (isHovered) 0.65f else 0.25f)
                )
            )
        } else {
            Brush.linearGradient(
                listOf(
                    PureWhite.copy(alpha = 0.96f),
                    accentColor.copy(alpha = if (isHovered) 0.85f else 0.42f),
                    SkyBorderTint.copy(alpha = if (isHovered) 0.95f else 0.68f)
                )
            )
        }
    }

    val shadowModifier = if (lightweightMode || elevation <= 0.dp) {
        modifier
    } else {
        modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = SkyBluePrimary.copy(alpha = 0.22f),
            spotColor = SoftBlueAccent.copy(alpha = 0.22f)
        )
    }

    val clickableModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = SoftBlueAccent),
                onClick = onClick
            )
    } else {
        Modifier.clip(shape)
    }

    Surface(
        modifier = shadowModifier.then(clickableModifier),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (isHovered) 1.4.dp else 1.dp, borderBrush)
    ) {
        Box(
            modifier = Modifier.background(glassFill),
            content = content
        )
    }
}

@Composable
fun AnimatedSkyGlassBackground(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsSkyDarkTheme.current
    val perf = LocalDisplayPerformanceProfile.current
    val animateOrbs = !reducedMotion && !perf.reduceHeavyEffects
    val phaseState = rememberNexoraPulseState(!animateOrbs)

    val baseBrush = remember(isDark) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(NightOceanBg, NightOceanSurface, NightOceanBg)
            } else {
                listOf(PureWhite, LightSkyBlueBg, SkyMistTint.copy(alpha = 0.72f))
            }
        )
    }

    // Read phaseState ONLY in Canvas draw phase -> 0 recompositions/sec even on 120Hz displays.
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val angle = phaseState.value * 2f * PI.toFloat()

        drawRect(brush = baseBrush)

        val orb1Center = Offset(
            x = w * (0.22f + 0.14f * cos(angle)),
            y = h * (0.20f + 0.10f * sin(angle))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SkyBluePrimary.copy(alpha = if (isDark) 0.22f else 0.24f),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = w * 0.60f
            ),
            radius = w * 0.60f,
            center = orb1Center
        )

        val orb2Center = Offset(
            x = w * (0.80f - 0.12f * sin(angle)),
            y = h * (0.55f - 0.14f * cos(angle))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SoftBlueAccent.copy(alpha = 0.15f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = w * 0.52f
            ),
            radius = w * 0.52f,
            center = orb2Center
        )

        val orb3Center = Offset(
            x = w * (0.45f + 0.10f * sin(angle * 0.8f)),
            y = h * (0.88f - 0.08f * cos(angle))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SkyBorderTint.copy(alpha = if (isDark) 0.14f else 0.36f),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = orb3Center
        )
    }
}

private data class GlassBubbleSpec(
    val xFrac: Float,
    val speed: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val tint: Color
)

private val DefaultGlassBubbles = listOf(
    GlassBubbleSpec(0.11f, 0.9f, 0.05f, 7.5f, SkyBluePrimary),
    GlassBubbleSpec(0.24f, 1.2f, 0.32f, 5.0f, SoftBlueAccent),
    GlassBubbleSpec(0.38f, 0.75f, 0.61f, 9.0f, PureWhite),
    GlassBubbleSpec(0.52f, 1.05f, 0.18f, 4.5f, SkyBluePrimary),
    GlassBubbleSpec(0.65f, 0.85f, 0.77f, 8.0f, PureWhite),
    GlassBubbleSpec(0.79f, 1.15f, 0.44f, 5.5f, SoftBlueAccent),
    GlassBubbleSpec(0.90f, 0.95f, 0.89f, 7.0f, SkyBluePrimary),
    GlassBubbleSpec(0.18f, 1.3f, 0.52f, 4.2f, PureWhite)
)

@Composable
fun FloatingGlassBubbles(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val perf = LocalDisplayPerformanceProfile.current
    if (reducedMotion || perf.reduceHeavyEffects) return

    val phaseState = rememberNexoraPulseState(reducedMotion = false)
    val isDark = LocalIsSkyDarkTheme.current

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val phase = phaseState.value
        val strokeWidth = 1.dp.toPx()

        for (b in DefaultGlassBubbles) {
            val progress = (phase * b.speed + b.phaseOffset) % 1f
            val y = h * (1f - progress)
            val drift = sin(progress * 2f * PI.toFloat()) * 16f
            val x = (w * b.xFrac) + drift
            val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * if (isDark) 0.24f else 0.40f
            val radiusPx = b.radiusDp.dp.toPx()

            drawCircle(
                color = b.tint.copy(alpha = alpha * 0.42f),
                radius = radiusPx,
                center = Offset(x, y)
            )
            drawCircle(
                color = PureWhite.copy(alpha = alpha * 0.82f),
                radius = radiusPx,
                center = Offset(x, y),
                style = Stroke(width = strokeWidth)
            )
        }
    }
}

@Composable
fun CursorGlowContainer(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val pointerPos = remember { mutableStateOf<Offset?>(null) }
    val glowModifier = if (reducedMotion) {
        modifier
    } else {
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    when (event.type) {
                        PointerEventType.Move, PointerEventType.Enter, PointerEventType.Press -> {
                            pointerPos.value = event.changes.firstOrNull()?.position
                        }
                        PointerEventType.Exit, PointerEventType.Release -> {
                            pointerPos.value = null
                        }
                    }
                }
            }
        }
    }

    Box(modifier = glowModifier) {
        content()
        if (!reducedMotion) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val pos = pointerPos.value ?: return@Canvas
                val radiusPx = 150.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SkyBluePrimary.copy(alpha = 0.22f),
                            PureWhite.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = pos,
                        radius = radiusPx
                    ),
                    radius = radiusPx,
                    center = pos
                )
            }
        }
    }
}

/**
 * GPU-only transform & opacity reveal that never triggers layout/measure shifts during 120Hz scrolling.
 */
@Composable
fun AnimatedRevealItem(
    index: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (reducedMotion || index > 5) {
        Box(modifier = modifier) { content() }
        return
    }

    val reveal = remember { Animatable(0f) }
    val slideOffsetPx = with(LocalDensity.current) { 14.dp.toPx() }

    LaunchedEffect(Unit) {
        delay(index * 28L)
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier.graphicsLayer {
            val v = reveal.value
            alpha = v
            translationY = (1f - v) * slideOffsetPx
        }
    ) {
        content()
    }
}

@Composable
fun TypewriterText(
    fullText: String,
    reducedMotion: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    if (reducedMotion) {
        Text(text = fullText, style = style, color = color, modifier = modifier)
        return
    }

    var charCount by remember(fullText) { mutableIntStateOf(0) }
    LaunchedEffect(fullText) {
        charCount = 0
        val step = if (fullText.length > 48) 2 else 1
        var current = 0
        while (current < fullText.length) {
            current = (current + step).coerceAtMost(fullText.length)
            charCount = current
            delay(14L)
        }
    }

    Text(
        text = fullText.take(charCount),
        style = style,
        color = color,
        modifier = modifier
    )
}

@Composable
fun NexoraFooter(
    reducedMotion: Boolean,
    onScrollToTopClick: () -> Unit,
    onToggleThemeClick: () -> Unit,
    onOpenAdminClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    SkyGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
        shape = RoundedCornerShape(26.dp),
        lowEndMode = reducedMotion,
        accentColor = SkyBluePrimary,
        elevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, SkyBluePrimary.copy(alpha = 0.65f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexora_logo),
                        contentDescription = "NEXORA emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column {
                    Text(
                        text = "NEXORA",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = "Sky-light glass portal for verified official streaming, anime, manga, gaming, education & technology.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FooterActionIconButton(
                    icon = Icons.Rounded.ArrowUpward,
                    contentDescription = "Back to top",
                    reducedMotion = reducedMotion,
                    onClick = onScrollToTopClick,
                    testTag = "footer_back_to_top"
                )
                FooterActionIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share NEXORA",
                    reducedMotion = reducedMotion,
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Explore • Stream • Discover official digital platforms on NEXORA!"
                            )
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share NEXORA"))
                    },
                    testTag = "footer_share"
                )
                FooterActionIconButton(
                    icon = Icons.Rounded.Brightness4,
                    contentDescription = "Toggle theme",
                    reducedMotion = reducedMotion,
                    onClick = onToggleThemeClick,
                    testTag = "footer_theme"
                )
                FooterActionIconButton(
                    icon = Icons.Rounded.AdminPanelSettings,
                    contentDescription = "Admin Dashboard",
                    reducedMotion = reducedMotion,
                    onClick = onOpenAdminClick,
                    testTag = "footer_admin"
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Verified Official HTTPS Links • Adaptive Refresh Engine",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FooterActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val rotation by animateFloatAsState(
        targetValue = if (!reducedMotion && isHovered) 10f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "footer_icon_rotate"
    )

    Surface(
        modifier = Modifier
            .size(48.dp)
            .nexoraInteractiveScale(interactionSource, reducedMotion, hoverScale = 1.10f, pressScale = 0.90f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = SoftBlueAccent),
                onClick = onClick
            )
            .testTag(testTag),
        shape = CircleShape,
        color = if (isHovered || isPressed) {
            SkyBluePrimary.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isHovered) 1.5.dp else 1.dp,
            color = if (isHovered) SoftBlueAccent else SkyBorderTint
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isHovered) SoftBlueAccent else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}
