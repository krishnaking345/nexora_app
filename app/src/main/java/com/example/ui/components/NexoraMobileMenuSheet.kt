package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.SoftBlueAccent

@Immutable
data class NexoraMenuDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexoraMobileMenuSheet(
    destinations: List<NexoraMenuDestination>,
    currentRoute: String,
    adminRoute: String,
    reducedMotion: Boolean,
    onDismiss: () -> Unit,
    onNavigate: (String) -> Unit,
    onToggleTheme: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, SkyBluePrimary.copy(alpha = 0.7f)),
                    modifier = Modifier.size(44.dp)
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
                        text = "NEXORA Quick Menu",
                        style = MaterialTheme.typography.titleLarge,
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            destinations.forEachIndexed { index, dest ->
                val isSelected = currentRoute == dest.route
                AnimatedRevealItem(index = index, reducedMotion = reducedMotion) {
                    MobileMenuActionRow(
                        icon = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                        label = stringResource(dest.labelRes),
                        highlighted = isSelected,
                        reducedMotion = reducedMotion,
                        testTag = "menu_${dest.testTag}",
                        onClick = { onNavigate(dest.route) }
                    )
                }
            }

            AnimatedRevealItem(index = destinations.size, reducedMotion = reducedMotion) {
                MobileMenuActionRow(
                    icon = Icons.Rounded.Brightness4,
                    label = "Switch Light / Ocean Night Theme",
                    highlighted = false,
                    reducedMotion = reducedMotion,
                    testTag = "menu_toggle_theme",
                    onClick = onToggleTheme
                )
            }

            AnimatedRevealItem(index = destinations.size + 1, reducedMotion = reducedMotion) {
                MobileMenuActionRow(
                    icon = Icons.Rounded.AdminPanelSettings,
                    label = "Admin Dashboard",
                    highlighted = currentRoute == adminRoute,
                    reducedMotion = reducedMotion,
                    testTag = "menu_admin",
                    onClick = { onNavigate(adminRoute) }
                )
            }
        }
    }
}

@Composable
private fun MobileMenuActionRow(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    reducedMotion: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    SkyGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .nexoraInteractiveScale(interactionSource, reducedMotion, hoverScale = 1.02f, pressScale = 0.97f)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        isHovered = isHovered || highlighted,
        lowEndMode = reducedMotion,
        accentColor = if (highlighted) SoftBlueAccent else SkyBluePrimary,
        elevation = if (highlighted) 6.dp else 2.dp,
        onClick = onClick,
        interactionSource = interactionSource
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) SoftBlueAccent else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
