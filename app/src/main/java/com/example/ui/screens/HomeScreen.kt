package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.VideoEntity
import com.example.ui.components.CategoryTile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HomeProfileSwitcherRow
import com.example.ui.components.KiddoBrandHeader
import com.example.ui.components.KiddoSearchBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.VideoCard
import com.example.ui.viewmodel.LibraryUiState

@Composable
fun HomeScreen(
    uiState: LibraryUiState,
    isWideScreen: Boolean,
    isScreenPinned: Boolean = false,
    onSearchChange: (String) -> Unit,
    onCategoryClick: (Long) -> Unit,
    onClearFilters: () -> Unit,
    onVideoClick: (VideoEntity) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onOpenAddVideo: () -> Unit,
    onOpenParentSetup: () -> Unit = {},
    onDismissParentTip: () -> Unit = {},
    onSeeAllVideos: () -> Unit,
    onSeeFavorites: () -> Unit,
    onImportLocal: () -> Unit,
    onSelectProfile: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    gridColumns: Int = if (isWideScreen) 2 else 1
) {
    val hasActiveFilter = uiState.searchQuery.isNotBlank() || uiState.selectedCategoryId != null
    val selectedCategoryName = uiState.categories.find { it.id == uiState.selectedCategoryId }?.name
    val showParentTip = !hasActiveFilter && !uiState.parentSettings.hasDismissedParentTip && !uiState.parentSettings.hasPin

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "header") {
            KiddoBrandHeader(
                remainingMinutes = uiState.parentSettings.remainingMinutesToday,
                isLockModeActive = isScreenPinned || uiState.parentSettings.kidLockModeEnabled,
                onAddClick = onOpenAddVideo
            )
        }

        if (uiState.profiles.size >= 2) {
            item(key = "profile_switcher") {
                HomeProfileSwitcherRow(
                    profiles = uiState.profiles,
                    activeProfileId = uiState.activeProfile?.id ?: uiState.parentSettings.activeProfileId,
                    onSelectProfile = onSelectProfile,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        item(key = "search") {
            KiddoSearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // First-time calm Parent Quick-Start Tip card
        if (showParentTip) {
            item(key = "parent_tip") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("parent_quickstart_tip_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Quick Parent Setup",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Set a 4-digit PIN to protect settings, screen-time limits, and bedtime locks. YouTube links stream safely inside the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = onOpenParentSetup,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("tip_set_pin_button")
                            ) {
                                Text(
                                    text = "Set PIN",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                            TextButton(
                                onClick = onDismissParentTip,
                                modifier = Modifier.testTag("tip_dismiss_button")
                            ) {
                                Text("Got it", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }
        }

        // Welcome hero banner (hidden while actively typing search to keep results prominent)
        if (!hasActiveFilter) {
            item(key = "hero_banner") {
                WelcomeHeroCard(
                    hasVideos = uiState.allVideos.isNotEmpty(),
                    isWideScreen = isWideScreen,
                    onExploreClick = onSeeAllVideos,
                    onAddClick = onOpenAddVideo,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // Custom Categories Row/Grid
        if (uiState.categories.isNotEmpty()) {
            item(key = "categories_header") {
                SectionHeader(
                    title = "Explore Categories",
                    actionLabel = if (uiState.selectedCategoryId != null) "Clear" else null,
                    onActionClick = if (uiState.selectedCategoryId != null) onClearFilters else null
                )
            }
            item(key = "categories_list") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.categories, key = { it.id }) { category ->
                        CategoryTile(
                            category = category,
                            isSelected = uiState.selectedCategoryId == category.id,
                            onClick = { onCategoryClick(category.id) },
                            modifier = Modifier.width(if (isWideScreen) 136.dp else 112.dp)
                        )
                    }
                }
            }
        }

        // Active Search or Category Filter Results
        if (hasActiveFilter) {
            item(key = "filter_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildString {
                            if (selectedCategoryName != null) append(selectedCategoryName)
                            if (selectedCategoryName != null && uiState.searchQuery.isNotBlank()) append(" • ")
                            if (uiState.searchQuery.isNotBlank()) append("\"${uiState.searchQuery}\"")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        onClick = onClearFilters,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear filter",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Show all",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (uiState.filteredVideos.isEmpty()) {
                item(key = "no_matches") {
                    EmptyStateCard(
                        illustrationRes = R.drawable.img_empty_videos,
                        title = "No matching videos",
                        subtitle = "Try another word or show all videos on your shelf.",
                        primaryButtonLabel = "Show All",
                        onPrimaryClick = onClearFilters
                    )
                }
            } else {
                val chunkSize = gridColumns.coerceAtLeast(1)
                items(
                    items = uiState.filteredVideos.chunked(chunkSize),
                    key = { row -> row.joinToString("-") { it.id.toString() } }
                ) { rowVideos ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowVideos.forEach { video ->
                            VideoCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(chunkSize - rowVideos.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else if (uiState.allVideos.isEmpty()) {
            item(key = "empty_home") {
                EmptyStateCard(
                    illustrationRes = R.drawable.img_empty_videos,
                    title = "Your shelf is ready!",
                    subtitle = "Ask a grown-up to add YouTube videos or pick videos saved on this device.",
                    primaryButtonLabel = "Add Video",
                    onPrimaryClick = onOpenAddVideo,
                    secondaryButtonLabel = "Import Local",
                    onSecondaryClick = onImportLocal
                )
            }
        } else {
            // Continue Watching
            if (uiState.continueWatching.isNotEmpty()) {
                item(key = "continue_header") {
                    SectionHeader(title = "Continue Watching")
                }
                item(key = "continue_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.continueWatching, key = { "cw_${it.id}" }) { video ->
                            VideoCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                compact = true,
                                modifier = Modifier.width(if (isWideScreen) 300.dp else 256.dp)
                            )
                        }
                    }
                }
            }

            // Favorite Videos
            if (uiState.favorites.isNotEmpty()) {
                item(key = "favs_header") {
                    SectionHeader(
                        title = "Favorite Videos",
                        actionLabel = "See All",
                        onActionClick = onSeeFavorites
                    )
                }
                item(key = "favs_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(uiState.favorites, key = { "fav_${it.id}" }) { video ->
                            VideoCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                compact = true,
                                modifier = Modifier.width(if (isWideScreen) 300.dp else 256.dp)
                            )
                        }
                    }
                }
            }

            // Recently Added
            item(key = "recent_header") {
                SectionHeader(
                    title = "Recently Added",
                    actionLabel = "All Videos",
                    onActionClick = onSeeAllVideos
                )
            }
            val chunkSize = gridColumns.coerceAtLeast(1)
            items(
                items = uiState.recentlyAdded.chunked(chunkSize),
                key = { row -> "recent_${row.joinToString("-") { it.id.toString() }}" }
            ) { rowVideos ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    rowVideos.forEach { video ->
                        VideoCard(
                            video = video,
                            onClick = { onVideoClick(video) },
                            onToggleFavorite = { onToggleFavorite(video) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(chunkSize - rowVideos.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroCard(
    hasVideos: Boolean,
    isWideScreen: Boolean,
    onExploreClick: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        if (isWideScreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .height(196.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_welcome),
                        contentDescription = "Friendly KiddoFlix TV mascot and bear waving",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (hasVideos) "Pick a show to play!" else "Welcome to KiddoFlix!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Calm, ad-free videos curated by parents",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        onClick = if (hasVideos) onExploreClick else onAddClick,
                        shape = RoundedCornerShape(18.dp),
                        color = colors.primary,
                        modifier = Modifier.testTag("hero_cta_button")
                    ) {
                        Text(
                            text = if (hasVideos) "Browse" else "Add First",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        } else {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.2f)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_welcome),
                        contentDescription = "Friendly KiddoFlix TV mascot and bear waving",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasVideos) "Pick a show to play!" else "Welcome to KiddoFlix!",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Calm, ad-free videos curated by parents",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        onClick = if (hasVideos) onExploreClick else onAddClick,
                        shape = RoundedCornerShape(18.dp),
                        color = colors.primary,
                        modifier = Modifier.testTag("hero_cta_button")
                    ) {
                        Text(
                            text = if (hasVideos) "Browse" else "Add First",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}
