package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.KidsBrowseCategory
import com.example.data.remote.KidsBrowseVideo
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.BrowseUiState

@Composable
fun BrowseKidsScreen(
    uiState: BrowseUiState,
    isWideScreen: Boolean,
    onEnsureLoaded: () -> Unit,
    onSelectCategory: (KidsBrowseCategory) -> Unit,
    onSelectChannel: (String?) -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRetry: () -> Unit,
    onPlayVideo: (KidsBrowseVideo) -> Unit,
    onSaveVideo: (KidsBrowseVideo) -> Unit,
    modifier: Modifier = Modifier,
    gridColumns: Int = if (isWideScreen) 2 else 1
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        onEnsureLoaded()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("browse_kids_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp, start = 18.dp, end = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Trusted Kids badge
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.browse_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${uiState.channelCount} trusted kids channels • No API key needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = stringResource(R.string.browse_badge_made_for_kids),
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.browse_badge_made_for_kids),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Instant client-side keyword filter bar
        item(key = "search") {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.browse_search_hint),
                        color = colors.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Filter videos",
                        tint = colors.primary
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                onClearSearch()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear filter",
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = { focusManager.clearFocus() },
                    onDone = { focusManager.clearFocus() }
                ),
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface,
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.outline,
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface,
                    cursorColor = colors.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("browse_search_input")
            )
        }

        // Horizontal curated kids categories
        item(key = "categories") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KidsBrowseCategory.entries.forEach { category ->
                    val selected = uiState.selectedCategory == category
                    Surface(
                        onClick = {
                            focusManager.clearFocus()
                            onSelectCategory(category)
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) colors.primary else colors.surface,
                        border = if (selected) null else BorderStroke(1.dp, colors.outline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("browse_category_${category.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = browseCategoryIcon(category),
                                contentDescription = null,
                                tint = if (selected) colors.onPrimary else colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.onPrimary else colors.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Horizontal trusted channel filter chips
        if (uiState.availableChannels.size > 1) {
            item(key = "channel_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("browse_channel_chips"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSelected = uiState.selectedChannelId == null
                    Surface(
                        onClick = {
                            focusManager.clearFocus()
                            onSelectChannel(null)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (allSelected) colors.secondaryContainer else colors.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (allSelected) colors.secondary else colors.outline
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("browse_channel_all")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "All Channels",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (allSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    uiState.availableChannels.forEach { channel ->
                        val selected = uiState.selectedChannelId == channel.channelId
                        Surface(
                            onClick = {
                                focusManager.clearFocus()
                                onSelectChannel(channel.channelId)
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) colors.secondaryContainer else colors.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) colors.secondary else colors.outline
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("browse_channel_${channel.channelId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (selected) colors.onSecondaryContainer else colors.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = channel.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Content state
        when {
            uiState.isLoading -> {
                item(key = "loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = colors.primary,
                            trackColor = colors.primaryContainer
                        )
                        Text(
                            text = "Loading trusted kids channels…",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
            uiState.errorMessage != null -> {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = colors.tertiary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRetry,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("browse_retry_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }
            uiState.videos.isEmpty() -> {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = stringResource(R.string.browse_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = stringResource(R.string.browse_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.searchQuery.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onClearSearch,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Clear filter")
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                item(key = "result_count") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val activeChannelName = uiState.availableChannels
                            .find { it.channelId == uiState.selectedChannelId }?.displayName
                        val channelSuffix = if (activeChannelName != null) " • $activeChannelName" else ""
                        val suffix = if (uiState.searchQuery.isNotBlank()) {
                            " matching \"${uiState.searchQuery.trim()}\""
                        } else {
                            ""
                        }
                        Text(
                            text = "${uiState.videos.size} kids videos in ${uiState.selectedCategory.label}$channelSuffix$suffix",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("browse_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh kids videos",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                val chunkSize = gridColumns.coerceAtLeast(1)
                if (chunkSize > 1) {
                    val rows = uiState.videos.chunked(chunkSize)
                    items(rows, key = { row -> row.joinToString("_") { it.youtubeId } }) { rowVideos ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowVideos.forEach { video ->
                                KidsBrowseVideoCard(
                                    video = video,
                                    isSaved = video.youtubeId in uiState.savedYoutubeIds,
                                    onPlay = { onPlayVideo(video) },
                                    onSave = { onSaveVideo(video) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(chunkSize - rowVideos.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(uiState.videos, key = { it.youtubeId }) { video ->
                        KidsBrowseVideoCard(
                            video = video,
                            isSaved = video.youtubeId in uiState.savedYoutubeIds,
                            onPlay = { onPlayVideo(video) },
                            onSave = { onSaveVideo(video) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KidsBrowseVideoCard(
    video: KidsBrowseVideo,
    isSaved: Boolean,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        modifier = modifier.testTag("browse_video_card_${video.youtubeId}")
    ) {
        Column {
            // 16:9 Thumbnail with Play overlay and Trusted Kids badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(DarkNavy)
                    .clickable(onClick = onPlay)
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Soft play badge center
                Surface(
                    shape = CircleShape,
                    color = DarkNavy.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${video.title}",
                            tint = PureWhite,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                // Top-left Trusted Kids badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.primary.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.browse_badge_made_for_kids),
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite
                        )
                    }
                }
            }

            // Title, channel & actions
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = video.channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Play", style = MaterialTheme.typography.labelLarge)
                    }

                    Surface(
                        onClick = onSave,
                        enabled = !isSaved,
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSaved) colors.secondaryContainer else colors.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isSaved) colors.secondary else colors.outline
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isSaved) "Saved" else "Save to library",
                                tint = if (isSaved) colors.onSecondaryContainer else colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isSaved) "Saved" else "Save",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSaved) colors.onSecondaryContainer else colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun browseCategoryIcon(category: KidsBrowseCategory): ImageVector = when (category) {
    KidsBrowseCategory.ALL -> Icons.Rounded.Explore
    KidsBrowseCategory.RHYMES -> Icons.Rounded.MusicNote
    KidsBrowseCategory.LEARNING -> Icons.Rounded.School
    KidsBrowseCategory.STORIES -> Icons.Rounded.AutoStories
    KidsBrowseCategory.CRAFTS -> Icons.Rounded.Palette
    KidsBrowseCategory.TELUGU -> Icons.Rounded.Translate
}
