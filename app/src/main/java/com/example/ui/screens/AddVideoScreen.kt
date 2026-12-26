package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.PlaylistSummary
import com.example.data.remote.YouTubePreview
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.viewmodel.PreviewUiState
import com.example.util.categoryVisual

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddVideoScreen(
    initialTab: Int,
    categories: List<CategoryEntity>,
    playlists: List<PlaylistSummary>,
    previewState: PreviewUiState,
    isBusy: Boolean,
    errorMessage: String?,
    onFetchYouTubePreview: (String) -> Unit,
    onSaveYouTubeVideo: (YouTubePreview, String?, Long?, List<Long>) -> Unit,
    onEnqueueDirectDownload: (title: String, source: String, url: String, categoryId: Long?, playlistIds: List<Long>) -> Unit,
    onImportLocalVideo: (uri: Uri, title: String?, categoryId: Long?, playlistIds: List<Long>) -> Unit,
    onResetPreview: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialYouTubeUrl: String? = null
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var youtubeUrl by remember { mutableStateOf("") }
    var customTitle by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }
    var directSource by remember { mutableStateOf("") }
    var selectedCategoryId by remember(categories) { mutableStateOf(categories.firstOrNull()?.id) }
    val selectedPlaylists = remember { mutableStateListOf<Long>() }
    var pickedLocalUri by remember { mutableStateOf<Uri?>(null) }

    // Automatically pre-fill and fetch metadata when a video link is shared from YouTube
    LaunchedEffect(initialYouTubeUrl) {
        if (!initialYouTubeUrl.isNullOrBlank()) {
            selectedTab = 0
            youtubeUrl = initialYouTubeUrl
            onFetchYouTubePreview(initialYouTubeUrl)
        }
    }

    val openVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedLocalUri = uri
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("add_video_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("add_video_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.onBackground
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Add Video",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground
            )
        }

        // Source Mode Segmented Tabs
        Row(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SourceTabPill(
                label = "YouTube",
                icon = Icons.Rounded.SmartDisplay,
                selected = selectedTab == 0,
                onClick = {
                    selectedTab = 0
                    onResetPreview()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_add_youtube")
            )
            SourceTabPill(
                label = "Direct URL",
                icon = Icons.Rounded.CloudDownload,
                selected = selectedTab == 1,
                onClick = {
                    selectedTab = 1
                    onResetPreview()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_add_direct")
            )
            SourceTabPill(
                label = "Device",
                icon = Icons.Rounded.FolderOpen,
                selected = selectedTab == 2,
                onClick = {
                    selectedTab = 2
                    onResetPreview()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_add_local")
            )
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (!initialYouTubeUrl.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.secondaryContainer,
                            border = BorderStroke(1.dp, colors.secondary)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Shared from YouTube",
                                    tint = colors.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Shared link received — pick a category and tap Add to Library!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSecondaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = "Paste a YouTube video link to preview its thumbnail, title, and channel automatically (no API key needed).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = youtubeUrl,
                        onValueChange = { youtubeUrl = it },
                        label = { Text("YouTube Video URL") },
                        placeholder = { Text("https://youtu.be/... or youtube.com/watch?v=...") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = textFieldColors(),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    clipboard.getText()?.text?.let { pasted ->
                                        youtubeUrl = pasted.trim()
                                    }
                                },
                                modifier = Modifier.testTag("paste_youtube_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste link", tint = colors.primary)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("youtube_url_input")
                    )

                    Button(
                        onClick = { onFetchYouTubePreview(youtubeUrl) },
                        enabled = youtubeUrl.isNotBlank() && previewState !is PreviewUiState.Loading,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fetch_youtube_preview_button")
                    ) {
                        if (previewState is PreviewUiState.Loading) {
                            CircularProgressIndicator(
                                color = colors.onPrimary,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Loading video info…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Text("Fetch Video Preview", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    when (previewState) {
                        is PreviewUiState.Error -> {
                            ErrorBanner(previewState.message)
                        }
                        is PreviewUiState.Success -> {
                            val preview = previewState.preview
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = colors.surface,
                                border = BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(16.dp))
                                    ) {
                                        VideoThumbnailImage(
                                            thumbnailUri = preview.thumbnailUrl,
                                            contentDescription = preview.title,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(preview.title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                                    Text(preview.channelName, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                            }
                            OutlinedTextField(
                                value = customTitle,
                                onValueChange = { customTitle = it },
                                label = { Text("Kid-Friendly Title (optional)") },
                                placeholder = { Text(preview.title) },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                colors = textFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {}
                    }

                    InfoNoteCard("YouTube videos play via the official YouTube embedded player. Unauthorized downloading is disabled to respect YouTube terms.")
                }

                1 -> {
                    Text(
                        text = "Save an authorized direct video link (such as an open .mp4 or .webm file) for offline playback.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = directUrl,
                        onValueChange = { directUrl = it },
                        label = { Text("Authorized HTTPS Video URL") },
                        placeholder = { Text("https://example.com/kids-story.mp4") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = textFieldColors(),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    clipboard.getText()?.text?.let { pasted -> directUrl = pasted.trim() }
                                }
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste link", tint = colors.primary)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_url_input")
                    )
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Video Title") },
                        placeholder = { Text("Bedtime Story Episode 1") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = textFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_title_input")
                    )
                    OutlinedTextField(
                        value = directSource,
                        onValueChange = { directSource = it },
                        label = { Text("Source / Creator (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    InfoNoteCard("Downloads run safely in the background with WorkManager and support pause, resume, and cancel. Only add links you have permission to save.")
                }

                2 -> {
                    Text(
                        text = "Pick a video file already saved on this phone or tablet. No broad storage permissions are needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Surface(
                        onClick = { openVideoLauncher.launch(arrayOf("video/*")) },
                        shape = RoundedCornerShape(24.dp),
                        color = if (pickedLocalUri != null) colors.primaryContainer else colors.surface,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (pickedLocalUri != null) colors.primary else colors.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_local_video_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (pickedLocalUri != null) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                contentDescription = "Pick video",
                                tint = if (pickedLocalUri != null) colors.onPrimaryContainer else colors.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (pickedLocalUri != null) "Video selected! Tap to change" else "Choose Video From Device",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (pickedLocalUri != null) colors.onPrimaryContainer else colors.onSurface
                            )
                            if (pickedLocalUri != null) {
                                Text(
                                    text = pickedLocalUri?.lastPathSegment ?: "Ready to import",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Custom Title (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (errorMessage != null) {
                ErrorBanner(errorMessage)
            }

            // Shared Category Picker
            if (categories.isNotEmpty()) {
                Text("Category", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategoryId == cat.id
                        val visual = categoryVisual(cat.iconKey, cat.colorKey)
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name, style = MaterialTheme.typography.labelLarge) },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = visual.accent,
                                selectedLabelColor = visual.onAccent,
                                containerColor = colors.surface,
                                labelColor = colors.onSurface
                            ),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Shared Playlist Picker
            if (playlists.isNotEmpty()) {
                Text("Add to Playlists (optional)", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    playlists.forEach { summary ->
                        val pid = summary.playlist.id
                        val selected = pid in selectedPlaylists
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) selectedPlaylists.remove(pid)
                                else selectedPlaylists.add(pid)
                            },
                            label = { Text(summary.playlist.name, style = MaterialTheme.typography.labelLarge) },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.secondary,
                                selectedLabelColor = colors.onSecondary,
                                containerColor = colors.surface,
                                labelColor = colors.onSurface
                            ),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Primary Save / Download / Import Action
            val canSubmit = when (selectedTab) {
                0 -> previewState is PreviewUiState.Success && !isBusy
                1 -> directUrl.isNotBlank() && customTitle.isNotBlank() && !isBusy
                else -> pickedLocalUri != null && !isBusy
            }
            Button(
                onClick = {
                    when (selectedTab) {
                        0 -> (previewState as? PreviewUiState.Success)?.preview?.let { preview ->
                            onSaveYouTubeVideo(preview, customTitle, selectedCategoryId, selectedPlaylists.toList())
                        }
                        1 -> onEnqueueDirectDownload(
                            customTitle,
                            directSource,
                            directUrl,
                            selectedCategoryId,
                            selectedPlaylists.toList()
                        )
                        2 -> pickedLocalUri?.let { uri ->
                            onImportLocalVideo(uri, customTitle, selectedCategoryId, selectedPlaylists.toList())
                        }
                    }
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tertiary,
                    contentColor = colors.onTertiary
                ),
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_video_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = colors.onTertiary,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = when (selectedTab) {
                        0 -> "Add to Library"
                        1 -> "Start Offline Download"
                        else -> "Import for Offline Play"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SourceTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colors.primary else colors.surface,
        border = if (selected) null else BorderStroke(1.dp, colors.outline),
        modifier = modifier.height(50.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.onPrimary else colors.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.errorContainer,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.error)
            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.onErrorContainer)
        }
    }
}

@Composable
private fun InfoNoteCard(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = colors.onPrimaryContainer)
        }
    }
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
    cursorColor = MaterialTheme.colorScheme.primary
)
