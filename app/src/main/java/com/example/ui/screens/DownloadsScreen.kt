package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadWithVideo
import com.example.data.local.VideoEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DarkNavy
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.DownloadsUiState
import com.example.util.formatDuration
import com.example.util.formatFileSize

@Composable
fun DownloadsScreen(
    uiState: DownloadsUiState,
    onPlayOffline: (VideoEntity) -> Unit,
    onPauseDownload: (Long) -> Unit,
    onResumeDownload: (Long) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onDeleteOfflineVideo: (VideoEntity) -> Unit,
    onImportLocal: () -> Unit,
    onAddDirectUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var pendingDelete by remember { mutableStateOf<VideoEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("downloads_screen"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${uiState.offlineVideos.size} offline videos ready anytime",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onImportLocal,
                    shape = RoundedCornerShape(18.dp),
                    color = colors.secondary,
                    modifier = Modifier.testTag("downloads_import_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Import local video",
                            tint = colors.onSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Import", style = MaterialTheme.typography.labelLarge, color = colors.onSecondary)
                    }
                }
            }
        }

        // Storage Summary Card
        item(key = "storage_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Storage Used",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = "${formatFileSize(uiState.usedStorageBytes)} stored privately in KiddoFlix",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Surface(
                        onClick = onAddDirectUrl,
                        shape = RoundedCornerShape(14.dp),
                        color = colors.primaryContainer
                    ) {
                        Text(
                            text = "+ Link",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Clear platform policy notice
        item(key = "policy_notice") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(20.dp),
                color = colors.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.24f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "YouTube videos stream using the official embedded player and cannot be downloaded here. For offline playback, import videos from your device or add authorized HTTPS direct video links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimaryContainer
                    )
                }
            }
        }

        // Active / Paused / Failed Downloads
        if (uiState.activeDownloads.isNotEmpty()) {
            item(key = "active_header") {
                SectionHeader(title = "Active Downloads")
            }
            items(uiState.activeDownloads, key = { "dl_${it.task.id}" }) { item ->
                ActiveDownloadRow(
                    item = item,
                    wifiOnly = uiState.wifiOnlyDownloads,
                    onPause = { onPauseDownload(item.task.id) },
                    onResume = { onResumeDownload(item.task.id) },
                    onCancel = { onCancelDownload(item.task.id) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // Completed Offline Videos
        if (uiState.offlineVideos.isEmpty() && uiState.activeDownloads.isEmpty()) {
            item(key = "empty_downloads") {
                EmptyStateCard(
                    illustrationRes = R.drawable.img_empty_downloads,
                    title = "No offline videos yet",
                    subtitle = "Import videos saved on this device or download authorized direct video links for trips without Wi-Fi.",
                    primaryButtonLabel = "Import Local",
                    onPrimaryClick = onImportLocal,
                    secondaryButtonLabel = "Add Direct URL",
                    onSecondaryClick = onAddDirectUrl
                )
            }
        } else if (uiState.offlineVideos.isNotEmpty()) {
            item(key = "saved_header") {
                SectionHeader(title = "Ready Offline")
            }
            items(uiState.offlineVideos, key = { "off_${it.id}" }) { video ->
                OfflineVideoRow(
                    video = video,
                    onPlay = { onPlayOffline(video) },
                    onDelete = { pendingDelete = video },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
    }

    pendingDelete?.let { video ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            title = {
                Text(
                    "Remove offline video?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    "\"${video.title}\" will be removed from KiddoFlix. Imported files stay safe in your device's original folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteOfflineVideo(video)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tertiary,
                        contentColor = colors.onTertiary
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Keep", color = colors.primary)
                }
            }
        )
    }
}

@Composable
private fun ActiveDownloadRow(
    item: DownloadWithVideo,
    wifiOnly: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val status = item.task.parsedStatus
    val statusText = when (status) {
        DownloadStatus.QUEUED -> if (wifiOnly) "Waiting for Wi-Fi…" else "Waiting to start…"
        DownloadStatus.DOWNLOADING -> "Downloading…"
        DownloadStatus.PAUSED -> "Paused"
        DownloadStatus.FAILED -> item.task.errorMessage ?: "Download failed"
        DownloadStatus.COMPLETED -> "Done"
        DownloadStatus.CANCELLED -> "Cancelled"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(
            1.dp,
            if (status == DownloadStatus.FAILED) colors.tertiary.copy(alpha = 0.6f) else colors.outline
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.video.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(statusText)
                            if (item.task.bytesDownloaded > 0L) {
                                append(" • ")
                                append(formatFileSize(item.task.bytesDownloaded))
                                if (item.task.totalBytes > 0L) {
                                    append(" / ")
                                    append(formatFileSize(item.task.totalBytes))
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == DownloadStatus.FAILED) colors.tertiary else colors.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                when (status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onPause, modifier = Modifier.testTag("pause_download_${item.task.id}")) {
                            Icon(Icons.Rounded.Pause, contentDescription = "Pause download", tint = colors.primary)
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume, modifier = Modifier.testTag("resume_download_${item.task.id}")) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume download", tint = colors.primary)
                        }
                    }
                    DownloadStatus.FAILED -> {
                        IconButton(onClick = onResume, modifier = Modifier.testTag("retry_download_${item.task.id}")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Retry download", tint = colors.primary)
                        }
                    }
                    else -> {}
                }
                IconButton(onClick = onCancel, modifier = Modifier.testTag("cancel_download_${item.task.id}")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel download", tint = colors.tertiary)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (item.task.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { item.task.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = if (status == DownloadStatus.PAUSED) colors.secondary else colors.primary,
                    trackColor = colors.primaryContainer
                )
            } else if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = colors.primary,
                    trackColor = colors.primaryContainer
                )
            }
        }
    }
}

@Composable
private fun OfflineVideoRow(
    video: VideoEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onPlay)
            .testTag("offline_video_row_${video.id}"),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primaryContainer)
            ) {
                VideoThumbnailImage(
                    thumbnailUri = video.thumbnailUri,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize()
                )
                val duration = formatDuration(video.durationMs)
                if (duration.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = DarkNavy.copy(alpha = 0.88f)
                    ) {
                        Text(
                            text = duration,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (video.progressFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { video.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter),
                        color = CoralAccent,
                        trackColor = PureWhite.copy(alpha = 0.5f)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(if (video.fileSizeBytes > 0L) formatFileSize(video.fileSizeBytes) else "Device file")
                        val d = formatDuration(video.durationMs)
                        if (d.isNotEmpty()) {
                            append(" • ")
                            append(d)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_offline_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete offline video",
                    tint = colors.tertiary
                )
            }
        }
    }
}
