package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.ui.components.AnimatedRevealItem
import com.example.ui.components.NexoraFooter
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.rememberPrefersReducedMotion
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.state.NovaMainUiState
import com.example.ui.state.WebsiteUiModel
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    state: NovaMainUiState,
    onOpenWebsite: (WebsiteUiModel) -> Unit,
    onToggleFavourite: (WebsiteUiModel) -> Unit,
    onInspectWebsite: (WebsiteUiModel) -> Unit,
    onClearRecentVisits: () -> Unit,
    onBrowseDirectoryClick: () -> Unit,
    onToggleThemeClick: () -> Unit = {},
    onOpenAdminClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val lowEnd = state.preferences.lowEndPerformanceMode
    val reducedMotion = rememberPrefersReducedMotion(lowEnd)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val activeList = if (selectedTab == 0) state.favourites else state.recentlyVisited

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 960.dp -> 3
            maxWidth >= 600.dp -> 2
            else -> 1
        }

        val rows = remember(activeList, columns) { activeList.chunked(columns) }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "lib_header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Your Library",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Saved favourites and recently opened websites",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selectedTab == 1 && state.recentlyVisited.isNotEmpty()) {
                        TextButton(
                            onClick = onClearRecentVisits,
                            modifier = Modifier.testTag("clear_recent_visits_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(" Clear", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("tab_favourites")
                    ) {
                        Text("Favourites (${state.favourites.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("tab_recent")
                    ) {
                        Text("Recent (${state.recentlyVisited.size})")
                    }
                }
            }

            if (activeList.isEmpty()) {
                item {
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
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Rounded.Favorite else Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (selectedTab == 0) {
                                    stringResource(R.string.empty_favourites_title)
                                } else {
                                    stringResource(R.string.empty_recent_title)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (selectedTab == 0) {
                                    stringResource(R.string.empty_favourites_subtitle)
                                } else {
                                    stringResource(R.string.empty_recent_subtitle)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onBrowseDirectoryClick) {
                                Text("Browse Platforms")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, row -> "lib_${selectedTab}_${row.first().website.id}" },
                    contentType = { _, _ -> "website_row" }
                ) { index, rowItems ->
                    AnimatedRevealItem(index = index, reducedMotion = reducedMotion) {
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

            item(key = "lib_footer", contentType = "footer") {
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
