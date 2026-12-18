package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.AnimatedRevealItem
import com.example.ui.components.NexoraFooter
import com.example.ui.components.NovaSearchBar
import com.example.ui.components.SkyGlassCard
import com.example.ui.components.categoryIconForKey
import com.example.ui.components.rememberPrefersReducedMotion
import com.example.ui.state.NovaMainUiState
import com.example.ui.state.WebsiteUiModel
import com.example.ui.theme.SkyBluePrimary
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(
    state: NovaMainUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onOpenWebsite: (WebsiteUiModel) -> Unit,
    onToggleFavourite: (WebsiteUiModel) -> Unit,
    onInspectWebsite: (WebsiteUiModel) -> Unit,
    onToggleThemeClick: () -> Unit = {},
    onOpenAdminClick: () -> Unit = {},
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

        val resultRows = remember(state.searchResults, columns) { state.searchResults.chunked(columns) }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "cat_header", contentType = "header") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Explore Directory",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Browse ${state.allWebsites.size} curated platforms across ${state.categories.size} categories.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "cat_search", contentType = "search") {
                NovaSearchBar(
                    query = state.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onSearchSubmit = onSearchSubmit,
                    suggestions = state.searchSuggestions,
                    onSuggestionClick = onSearchSubmit,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item(key = "cat_chips", contentType = "chip_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "chip_all", contentType = "chip") {
                        FilterChip(
                            selected = state.selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All (${state.allWebsites.size})") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Category,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("filter_chip_all")
                        )
                    }
                    items(
                        items = state.categories,
                        key = { it.id },
                        contentType = { "chip" }
                    ) { category ->
                        val count = state.categoryCounts[category.id] ?: 0
                        val selected = state.selectedCategoryId == category.id
                        val accent = Color(category.accentHex)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onSelectCategory(if (selected) null else category.id)
                            },
                            label = { Text("${category.name} ($count)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIconForKey(category.iconKey),
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SkyBluePrimary.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.testTag("filter_chip_${category.slug}")
                        )
                    }
                }
            }

            if (state.searchResults.isEmpty()) {
                item(key = "cat_empty", contentType = "empty_state") {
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
                                imageVector = Icons.Rounded.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = "No platforms match your filter",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Reset search or switch categories to view all official websites.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = {
                                onSearchQueryChange("")
                                onSelectCategory(null)
                            }) {
                                Text("Show All Platforms")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = resultRows,
                    key = { _, row -> "cat_row_${row.first().website.id}" },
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

            item(key = "cat_footer", contentType = "footer") {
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
