package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.VideoEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiddoSearchBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.VideoCard
import com.example.ui.viewmodel.LibraryUiState
import com.example.util.categoryVisual

@Composable
fun MyVideosScreen(
    uiState: LibraryUiState,
    isWideScreen: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectPlaylist: (Long?) -> Unit,
    onSetFavoritesOnly: (Boolean) -> Unit,
    onVideoClick: (VideoEntity, Long?) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onOpenAddVideo: () -> Unit,
    onImportLocal: () -> Unit,
    modifier: Modifier = Modifier,
    gridColumns: Int = if (isWideScreen) 2 else 1
) {
    val favoritesOnly = uiState.myVideosFavoritesOnly
    val displayedVideos = remember(uiState.filteredVideos, favoritesOnly) {
        if (favoritesOnly) uiState.filteredVideos.filter { it.isFavorite } else uiState.filteredVideos
    }
    val hasActiveExtraFilter = uiState.searchQuery.isNotBlank() ||
        uiState.selectedCategoryId != null ||
        uiState.selectedPlaylistId != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("my_videos_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (favoritesOnly) "Favorites" else "My Videos",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (favoritesOnly) {
                            "${uiState.favorites.size} loved videos saved here"
                        } else {
                            "${uiState.allVideos.size} curated videos ready to watch"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onOpenAddVideo,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("my_videos_add_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add video",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            "Add",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        // All Videos / Favorites segmented toggle
        item(key = "library_scope_toggle") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val allSelected = !favoritesOnly
                    Surface(
                        onClick = { onSetFavoritesOnly(false) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (allSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("videos_tab_all")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = if (allSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "All (${uiState.allVideos.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (allSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = { onSetFavoritesOnly(true) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (favoritesOnly) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("videos_tab_favorites")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = if (favoritesOnly) {
                                    MaterialTheme.colorScheme.onTertiary
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Favorites (${uiState.favorites.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (favoritesOnly) {
                                    MaterialTheme.colorScheme.onTertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item(key = "search") {
            KiddoSearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchChange,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Category filter chips
        item(key = "category_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all_chip") {
                    FilterChip(
                        selected = uiState.selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All", style = MaterialTheme.typography.labelLarge) },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.height(48.dp)
                    )
                }
                items(uiState.categories, key = { it.id }) { cat ->
                    val selected = uiState.selectedCategoryId == cat.id
                    val visual = categoryVisual(cat.iconKey, cat.colorKey)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat.id) },
                        leadingIcon = {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = null,
                                tint = if (selected) visual.onAccent else visual.contentOnContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(cat.name, style = MaterialTheme.typography.labelLarge) },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = visual.accent,
                            selectedLabelColor = visual.onAccent,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
        }

        // Custom Playlists
        if (!favoritesOnly && uiState.playlists.isNotEmpty()) {
            item(key = "playlists_header") {
                SectionHeader(
                    title = "Playlists",
                    actionLabel = if (uiState.selectedPlaylistId != null) "Clear" else null,
                    onActionClick = if (uiState.selectedPlaylistId != null) {
                        { onSelectPlaylist(null) }
                    } else null
                )
            }
            item(key = "playlists_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.playlists, key = { it.playlist.id }) { summary ->
                        val isSelected = uiState.selectedPlaylistId == summary.playlist.id
                        val visual = categoryVisual("star", summary.playlist.colorKey)
                        Surface(
                            onClick = { onSelectPlaylist(summary.playlist.id) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) visual.accent else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 0.dp else 1.dp,
                                color = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(172.dp)
                                .testTag("playlist_chip_${summary.playlist.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) visual.onAccent.copy(alpha = 0.16f) else visual.container
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoLibrary,
                                        contentDescription = null,
                                        tint = if (isSelected) visual.onAccent else visual.contentOnContainer,
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = summary.playlist.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) visual.onAccent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${summary.videoCount} videos",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) visual.onAccent.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (displayedVideos.isEmpty()) {
            item(key = "empty_videos") {
                if (favoritesOnly && !hasActiveExtraFilter) {
                    EmptyStateCard(
                        illustrationRes = R.drawable.img_empty_videos,
                        title = "Tap a heart to save!",
                        subtitle = "Videos you love will stay right here for easy one-tap watching.",
                        primaryButtonLabel = "Show All Videos",
                        onPrimaryClick = { onSetFavoritesOnly(false) }
                    )
                } else {
                    EmptyStateCard(
                        illustrationRes = R.drawable.img_empty_videos,
                        title = if (uiState.allVideos.isEmpty()) "No videos here yet" else "No matches found",
                        subtitle = if (uiState.allVideos.isEmpty()) {
                            "Add a YouTube video link, direct authorized video URL, or import a local file."
                        } else {
                            "Try picking a different category or clearing your search."
                        },
                        primaryButtonLabel = if (uiState.allVideos.isEmpty()) "Add Video" else "Show All",
                        onPrimaryClick = {
                            if (uiState.allVideos.isEmpty()) {
                                onOpenAddVideo()
                            } else {
                                onSearchChange("")
                                onSelectCategory(null)
                                onSelectPlaylist(null)
                            }
                        },
                        secondaryButtonLabel = if (uiState.allVideos.isEmpty()) "Import Local" else null,
                        onSecondaryClick = if (uiState.allVideos.isEmpty()) onImportLocal else null
                    )
                }
            }
        } else {
            val chunkSize = gridColumns.coerceAtLeast(1)
            items(
                items = displayedVideos.chunked(chunkSize),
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
                            onClick = { onVideoClick(video, uiState.selectedPlaylistId) },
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
