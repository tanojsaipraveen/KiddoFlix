package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CategoryEntity
import com.example.data.local.KidProfileEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.VideoEntity
import com.example.data.preferences.CustomKidsChannel
import com.example.data.preferences.ThemeMode
import com.example.data.remote.GitHubReleaseInfo
import com.example.data.remote.KidsBrowseCategory
import com.example.ui.components.AppUpdatesCard
import com.example.ui.components.ManageKidProfilesCard
import com.example.ui.components.TrustedChannelsCard
import com.example.ui.components.VideoThumbnailImage
import com.example.ui.viewmodel.AppUpdateUiState
import com.example.ui.viewmodel.ParentUiState
import com.example.util.categoryVisual
import com.example.util.formatClockTime
import com.example.util.formatRelativeDate
import com.example.util.formatSecondsShort
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentDashboardScreen(
    uiState: ParentUiState,
    isScreenPinned: Boolean,
    onToggleScreenPin: () -> Unit,
    onLockParentArea: () -> Unit,
    onOpenAddVideo: (Int) -> Unit,
    onOpenDownloads: () -> Unit,
    onPlayVideo: (VideoEntity) -> Unit,
    onEditVideo: (VideoEntity, String, Long?, List<Long>) -> Unit,
    onObservePlaylistIdsForVideo: (Long) -> Flow<List<Long>>,
    onDeleteVideo: (VideoEntity) -> Unit,
    onCreatePlaylist: (name: String, description: String, colorKey: String) -> Unit,
    onUpdatePlaylist: (PlaylistEntity, name: String, description: String, colorKey: String) -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    onObservePlaylistVideos: (Long) -> Flow<List<VideoEntity>>,
    onToggleVideoInPlaylist: (playlistId: Long, videoId: Long, currentlyInPlaylist: Boolean) -> Unit,
    onAddCategory: (name: String, iconKey: String, colorKey: String) -> Unit,
    onUpdateCategory: (CategoryEntity, name: String, iconKey: String, colorKey: String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onSetDailyLimit: (Int) -> Unit,
    onResetTodayUsage: () -> Unit,
    onSetBedtime: (enabled: Boolean, startH: Int, startM: Int, endH: Int, endM: Int) -> Unit,
    onSetAutoPlayNext: (Boolean) -> Unit,
    onSetAllowExternalLinks: (Boolean) -> Unit,
    onSetWifiOnlyDownloads: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetFinishCurrentVideo: (Boolean) -> Unit = {},
    isVerifyingChannel: Boolean = false,
    channelError: String? = null,
    onToggleBuiltInChannel: (String, Boolean) -> Unit = { _, _ -> },
    onAddCustomChannel: (String, String, KidsBrowseCategory, () -> Unit) -> Unit = { _, _, _, _ -> },
    onRemoveCustomChannel: (CustomKidsChannel) -> Unit = {},
    onClearChannelError: () -> Unit = {},
    onSelectProfile: (Long) -> Unit = {},
    onAddProfile: (String, String, String, Int) -> Unit = { _, _, _, _ -> },
    onUpdateProfile: (KidProfileEntity, String, String, String, Int) -> Unit = { _, _, _, _, _ -> },
    onDeleteProfile: (KidProfileEntity) -> Unit = {},
    onSetWidgetFavoritesOnly: (Boolean) -> Unit = {},
    updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    repoConfigError: String? = null,
    onSaveGithubRepo: (String) -> Unit = {},
    onCheckForUpdate: (String) -> Unit = {},
    onStartInAppUpdate: (Context, GitHubReleaseInfo) -> Unit = { _, _ -> },
    onCancelInAppUpdate: (GitHubReleaseInfo) -> Unit = {},
    onInstallPermissionUpdated: (Context) -> Unit = {},
    onClearRepoError: () -> Unit = {},
    onChangePin: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var managingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var editingVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var showChangePin by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showLibraryManager by remember { mutableStateOf(false) }
    var librarySearchQuery by remember { mutableStateOf("") }
    var libraryVisibleCount by remember { mutableIntStateOf(50) }

    val filteredLibraryVideos = remember(uiState.videos, librarySearchQuery) {
        val q = librarySearchQuery.trim()
        if (q.isEmpty()) {
            uiState.videos
        } else {
            uiState.videos.filter { video ->
                video.title.contains(q, ignoreCase = true) ||
                    video.channelName.contains(q, ignoreCase = true)
            }
        }
    }
    val visibleLibraryVideos = remember(filteredLibraryVideos, libraryVisibleCount) {
        filteredLibraryVideos.take(libraryVisibleCount)
    }

    var pendingDeleteVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var pendingDeletePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var pendingDeleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var pendingClearHistory by remember { mutableStateOf(false) }

    val settings = uiState.settings

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .testTag("parent_dashboard_screen"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Parent Dashboard",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onBackground
                    )
                    Text(
                        text = "Manage safe videos, limits & playlists",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onLockParentArea,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.tertiaryContainer,
                    modifier = Modifier.testTag("parent_lock_exit_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Lock parent dashboard",
                            tint = colors.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            "Lock",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onTertiaryContainer
                        )
                    }
                }
            }
        }

        // Quick Stats Row
        item(key = "stats") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChipCard(
                    label = "Videos",
                    value = uiState.videos.size.toString(),
                    containerColor = colors.primaryContainer,
                    valueColor = colors.onPrimaryContainer,
                    labelColor = colors.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "Playlists",
                    value = uiState.playlists.size.toString(),
                    containerColor = colors.secondaryContainer,
                    valueColor = colors.onSecondaryContainer,
                    labelColor = colors.onSecondaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "Watched",
                    value = formatSecondsShort(settings.todayWatchedSeconds),
                    containerColor = colors.tertiaryContainer,
                    valueColor = colors.onTertiaryContainer,
                    labelColor = colors.onTertiaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Add & Import Actions
        item(key = "quick_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onOpenAddVideo(0) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parent_add_youtube_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Video", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { onOpenAddVideo(2) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = colors.onSecondary
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("parent_import_local_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import File", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Kid Profiles (for siblings)
        item(key = "kid_profiles") {
            ManageKidProfilesCard(
                profiles = uiState.profiles,
                activeProfileId = uiState.activeProfile?.id ?: settings.activeProfileId,
                watchedSecondsByProfile = settings.profileWatchedSeconds,
                onSelectProfile = onSelectProfile,
                onAddProfile = onAddProfile,
                onUpdateProfile = onUpdateProfile,
                onDeleteProfile = onDeleteProfile
            )
        }

        // Appearance / Theme Mode Selector
        item(key = "appearance") {
            ParentSectionCard(
                title = "Appearance",
                icon = Icons.Rounded.Palette,
                iconTint = colors.primary
            ) {
                Text(
                    text = "Choose how KiddoFlix looks — cozy light, OLED black dark, or match your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeOptionPill(
                        label = ThemeMode.SYSTEM.label,
                        icon = Icons.Rounded.PhoneAndroid,
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_system")
                    )
                    ThemeOptionPill(
                        label = ThemeMode.LIGHT.label,
                        icon = Icons.Rounded.LightMode,
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_light")
                    )
                    ThemeOptionPill(
                        label = ThemeMode.DARK.label,
                        icon = Icons.Rounded.DarkMode,
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { onSetThemeMode(ThemeMode.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_mode_dark")
                    )
                }
            }
        }

        // Daily Screen-Time Limit + 7-Day Activity Chart
        item(key = "screen_time") {
            ParentSectionCard(title = "Screen Time & Activity", icon = Icons.Rounded.Timer, iconTint = colors.primary) {
                val limitLabel = if (settings.dailyLimitMinutes == 0) "Unlimited" else "${settings.dailyLimitMinutes} min / day"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(limitLabel, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    TextButton(onClick = onResetTodayUsage, modifier = Modifier.testTag("reset_usage_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Today")
                    }
                }
                Slider(
                    value = settings.dailyLimitMinutes.toFloat(),
                    onValueChange = { onSetDailyLimit(((it / 15f).toInt()) * 15) },
                    valueRange = 0f..180f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.primaryContainer
                    ),
                    modifier = Modifier.testTag("daily_limit_slider")
                )
                Text(
                    text = "Used today: ${formatSecondsShort(settings.todayWatchedSeconds)}" +
                        (settings.remainingMinutesToday?.let { " • $it min left" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = 10.dp))
                ParentToggleRow(
                    icon = Icons.Rounded.Timer,
                    title = "Finish Current Video",
                    subtitle = "Let the current song or story finish before the daily break",
                    checked = settings.finishCurrentVideoEnabled,
                    onCheckedChange = onSetFinishCurrentVideo,
                    testTag = "finish_current_video_switch"
                )
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = 12.dp))
                WeeklyScreenTimeChart(
                    stats = uiState.last7DaysStats,
                    dailyLimitMinutes = settings.dailyLimitMinutes
                )
            }
        }

        // Bedtime Schedule Card
        item(key = "bedtime") {
            ParentSectionCard(title = "Bedtime Restriction", icon = Icons.Rounded.Bedtime, iconTint = colors.tertiary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Bedtime Lock", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text(
                            text = "${formatClockTime(settings.bedtimeStartHour, settings.bedtimeStartMinute)} to ${formatClockTime(settings.bedtimeEndHour, settings.bedtimeEndMinute)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.bedtimeEnabled,
                        onCheckedChange = {
                            onSetBedtime(
                                it,
                                settings.bedtimeStartHour,
                                settings.bedtimeStartMinute,
                                settings.bedtimeEndHour,
                                settings.bedtimeEndMinute
                            )
                        },
                        colors = kiddoSwitchColors(checkedTrack = colors.tertiary),
                        modifier = Modifier.testTag("bedtime_switch")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HourStepper(
                        label = "Starts",
                        hour = settings.bedtimeStartHour,
                        onChange = { h ->
                            onSetBedtime(settings.bedtimeEnabled, h, 0, settings.bedtimeEndHour, 0)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HourStepper(
                        label = "Wakes",
                        hour = settings.bedtimeEndHour,
                        onChange = { h ->
                            onSetBedtime(settings.bedtimeEnabled, settings.bedtimeStartHour, 0, h, 0)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Playback, Links, Wi-Fi Downloads, Screen Pinning & Change PIN
        item(key = "safety") {
            ParentSectionCard(title = "Safety & Playback", icon = Icons.Rounded.Lock, iconTint = colors.onSurface) {
                ParentToggleRow(
                    icon = Icons.Rounded.Repeat,
                    title = "Auto-Play Next Video",
                    subtitle = "Continue smoothly to the next video in queue",
                    checked = settings.autoPlayNext,
                    onCheckedChange = onSetAutoPlayNext,
                    testTag = "autoplay_switch"
                )
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = 8.dp))
                ParentToggleRow(
                    icon = Icons.Rounded.Wifi,
                    title = "Wi-Fi Only Downloads",
                    subtitle = "Pause direct downloads when on mobile data",
                    checked = settings.wifiOnlyDownloads,
                    onCheckedChange = onSetWifiOnlyDownloads,
                    testTag = "wifi_only_switch"
                )
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = 8.dp))
                ParentToggleRow(
                    icon = Icons.Rounded.Link,
                    title = "Allow External Links",
                    subtitle = "Keep OFF so kids stay inside KiddoFlix",
                    checked = settings.allowExternalLinks,
                    onCheckedChange = onSetAllowExternalLinks,
                    testTag = "external_links_switch"
                )
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = 8.dp))
                ParentToggleRow(
                    icon = Icons.Rounded.Lock,
                    title = "Screen Pinning (Lock Mode)",
                    subtitle = if (isScreenPinned) "Pinned — hold Back + Overview to unpin" else "Lock KiddoFlix on screen during playtime",
                    checked = isScreenPinned,
                    onCheckedChange = { onToggleScreenPin() },
                    testTag = "screen_pin_switch"
                )
                HorizontalDivider(color = colors.outline, modifier = Modifier.padding(vertical = 10.dp))
                OutlinedButton(
                    onClick = { showChangePin = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pin_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Change Parent PIN")
                }
            }
        }

        // Custom & Built-In Browse Channels
        item(key = "browse_channels") {
            TrustedChannelsCard(
                builtInChannels = uiState.builtInChannels,
                customChannels = settings.customKidsChannels,
                hiddenBuiltInIds = settings.hiddenBuiltInChannelIds,
                isVerifying = isVerifyingChannel,
                errorMessage = channelError,
                onToggleBuiltIn = onToggleBuiltInChannel,
                onAddCustomChannel = onAddCustomChannel,
                onRemoveCustomChannel = onRemoveCustomChannel,
                onClearError = onClearChannelError
            )
        }

        // App Updates (GitHub Releases)
        item(key = "app_updates") {
            AppUpdatesCard(
                savedRepo = settings.githubUpdateRepo,
                lastCheckMs = settings.lastUpdateCheckMs,
                updateState = updateState,
                repoError = repoConfigError,
                onSaveRepo = onSaveGithubRepo,
                onCheckForUpdate = onCheckForUpdate,
                onStartInAppUpdate = onStartInAppUpdate,
                onCancelInAppUpdate = onCancelInAppUpdate,
                onInstallPermissionUpdated = onInstallPermissionUpdated,
                onClearRepoError = onClearRepoError
            )
        }

        // Home Screen Widget Mode (All Videos vs Favorites Only)
        item(key = "widget_mode") {
            ParentSectionCard(
                title = "Home Screen Widget",
                icon = Icons.Rounded.Widgets,
                iconTint = colors.primary
            ) {
                Text(
                    text = "Choose which videos appear in your snapping home screen widget (for the active kid profile).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeOptionPill(
                        label = "All Videos",
                        icon = Icons.Rounded.VideoLibrary,
                        selected = !settings.widgetFavoritesOnly,
                        onClick = { onSetWidgetFavoritesOnly(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("widget_mode_all")
                    )
                    ThemeOptionPill(
                        label = "Favorites Only",
                        icon = Icons.Rounded.Favorite,
                        selected = settings.widgetFavoritesOnly,
                        onClick = { onSetWidgetFavoritesOnly(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("widget_mode_favorites")
                    )
                }
            }
        }

        // Manage Playlists (with Edit, Assign Videos, Confirm Delete)
        item(key = "playlists") {
            ParentSectionCard(title = "Manage Playlists", icon = Icons.Rounded.PlaylistAdd, iconTint = colors.primary) {
                if (uiState.playlists.isEmpty()) {
                    Text(
                        "Create playlists like \"Bedtime Songs\" or \"Morning Cartoons\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.playlists.forEach { summary ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(summary.playlist.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                    Text("${summary.videoCount} videos", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                TextButton(onClick = { managingPlaylist = summary.playlist }) {
                                    Text("Videos")
                                }
                                IconButton(onClick = { editingPlaylist = summary.playlist }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit playlist", tint = colors.primary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { pendingDeletePlaylist = summary.playlist }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = colors.tertiary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showCreatePlaylist = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Playlist")
                }
            }
        }

        // Manage Categories (with Edit + Confirm Delete)
        item(key = "categories") {
            ParentSectionCard(title = "Manage Categories", icon = Icons.Rounded.Category, iconTint = colors.primary) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.categories.forEach { cat ->
                        val visual = categoryVisual(cat.iconKey, cat.colorKey)
                        Surface(
                            onClick = { editingCategory = cat },
                            shape = RoundedCornerShape(16.dp),
                            color = visual.container
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(visual.icon, contentDescription = null, tint = visual.contentOnContainer, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(cat.name, style = MaterialTheme.typography.labelMedium, color = visual.contentOnContainer)
                                IconButton(onClick = { pendingDeleteCategory = cat }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove ${cat.name}",
                                        tint = visual.contentOnContainer.copy(alpha = 0.78f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAddCategory = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_category_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Category")
                }
            }
        }

        // Downloads, Video Library & Watch History links
        item(key = "management_links") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showLibraryManager = !showLibraryManager },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (showLibraryManager) "Hide Video Library (${uiState.videos.size})" else "Manage Library Videos (${uiState.videos.size})")
                }
                OutlinedButton(
                    onClick = onOpenDownloads,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Manage Downloads & Storage")
                }
                OutlinedButton(
                    onClick = { showHistory = !showHistory },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_history_button")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (showHistory) "Hide Recently Watched" else "View Recently Watched (${uiState.recentHistory.size})")
                }
            }
        }

        if (showLibraryManager && uiState.videos.isNotEmpty()) {
            item(key = "mgr_search") {
                OutlinedTextField(
                    value = librarySearchQuery,
                    onValueChange = {
                        librarySearchQuery = it
                        libraryVisibleCount = 50
                    },
                    placeholder = { Text("Search videos or channels…") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = "Search library videos",
                            tint = colors.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (librarySearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    librarySearchQuery = ""
                                    libraryVisibleCount = 50
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_library_search_input")
                )
            }

            if (filteredLibraryVideos.isEmpty()) {
                item(key = "mgr_empty_search") {
                    Text(
                        text = "No videos match \"$librarySearchQuery\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
            } else {
                items(visibleLibraryVideos, key = { "mgr_${it.id}" }) { video ->
                    Surface(
                        onClick = { onPlayVideo(video) },
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.testTag("parent_video_row_${video.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                VideoThumbnailImage(
                                    thumbnailUri = video.thumbnailUri,
                                    contentDescription = video.title,
                                    placeholderIconSize = 24.dp,
                                    modifier = Modifier
                                        .width(96.dp)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = video.channelName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { editingVideo = video },
                                    modifier = Modifier.testTag("parent_edit_video_${video.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit", color = colors.primary)
                                }
                                TextButton(
                                    onClick = { onPlayVideo(video) },
                                    modifier = Modifier.testTag("parent_play_video_${video.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play", color = colors.primary)
                                }
                                TextButton(
                                    onClick = { pendingDeleteVideo = video },
                                    modifier = Modifier.testTag("parent_delete_video_${video.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete", color = colors.tertiary)
                                }
                            }
                        }
                    }
                }

                val remaining = filteredLibraryVideos.size - visibleLibraryVideos.size
                if (remaining > 0) {
                    item(key = "mgr_show_more") {
                        OutlinedButton(
                            onClick = { libraryVisibleCount += 50 },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("parent_library_show_more_button")
                        ) {
                            Text("Show ${minOf(50, remaining)} more ($remaining remaining)")
                        }
                    }
                }
            }
        }

        if (showHistory) {
            item(key = "history_card") {
                ParentSectionCard(title = "Recently Watched", icon = Icons.Rounded.History, iconTint = colors.primary) {
                    if (uiState.recentHistory.isEmpty()) {
                        Text("No videos watched yet.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.recentHistory.take(15).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.videoTitle, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatRelativeDate(entry.watchedAt), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                    }
                                    Text(formatSecondsShort(entry.secondsWatched), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            TextButton(onClick = { pendingClearHistory = true }) {
                                Text("Clear History", color = colors.tertiary)
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Dialogs
    if (showCreatePlaylist) {
        EditPlaylistDialog(
            playlist = null,
            onDismiss = { showCreatePlaylist = false },
            onSave = { name, desc, colorKey ->
                onCreatePlaylist(name, desc, colorKey)
                showCreatePlaylist = false
            }
        )
    }

    editingPlaylist?.let { playlist ->
        EditPlaylistDialog(
            playlist = playlist,
            onDismiss = { editingPlaylist = null },
            onSave = { name, desc, colorKey ->
                onUpdatePlaylist(playlist, name, desc, colorKey)
                editingPlaylist = null
            }
        )
    }

    managingPlaylist?.let { playlist ->
        val inPlaylist by onObservePlaylistVideos(playlist.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val inIds = remember(inPlaylist) { inPlaylist.map { it.id }.toSet() }
        var playlistSearch by remember(playlist.id) { mutableStateOf("") }
        val filteredForPlaylist = remember(uiState.videos, playlistSearch) {
            val q = playlistSearch.trim()
            if (q.isEmpty()) uiState.videos else uiState.videos.filter {
                it.title.contains(q, ignoreCase = true) || it.channelName.contains(q, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { managingPlaylist = null },
            containerColor = colors.surface,
            title = { Text(playlist.name, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
            text = {
                if (uiState.videos.isEmpty()) {
                    Text("Add some videos first to organize them into playlists.", color = colors.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = playlistSearch,
                            onValueChange = { playlistSearch = it },
                            placeholder = { Text("Search videos…") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filteredForPlaylist, key = { "pl_vid_${it.id}" }) { video ->
                                val checked = video.id in inIds
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleVideoInPlaylist(playlist.id, video.id, checked) },
                                        colors = CheckboxDefaults.colors(checkedColor = colors.primary)
                                    )
                                    VideoThumbnailImage(
                                        thumbnailUri = video.thumbnailUri,
                                        contentDescription = video.title,
                                        placeholderIconSize = 18.dp,
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    Text(
                                        video.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { managingPlaylist = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("Done")
                }
            }
        )
    }

    if (showAddCategory) {
        CategoryEditorDialog(
            category = null,
            onDismiss = { showAddCategory = false },
            onSave = { name, iconKey, colorKey ->
                onAddCategory(name, iconKey, colorKey)
                showAddCategory = false
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            category = cat,
            onDismiss = { editingCategory = null },
            onSave = { name, iconKey, colorKey ->
                onUpdateCategory(cat, name, iconKey, colorKey)
                editingCategory = null
            }
        )
    }

    editingVideo?.let { video ->
        val assignedIds by onObservePlaylistIdsForVideo(video.id).collectAsStateWithLifecycle(initialValue = emptyList())
        EditVideoDialog(
            video = video,
            categories = uiState.categories,
            playlists = uiState.playlists,
            initialPlaylistIds = assignedIds,
            onDismiss = { editingVideo = null },
            onSave = { newTitle, newCategoryId, newPlaylistIds ->
                onEditVideo(video, newTitle, newCategoryId, newPlaylistIds)
                editingVideo = null
            }
        )
    }

    if (showChangePin) {
        ChangePinDialog(
            onDismiss = { showChangePin = false },
            onSavePin = { newPin ->
                onChangePin(newPin)
                showChangePin = false
            }
        )
    }

    pendingDeleteVideo?.let { video ->
        ConfirmDeleteDialog(
            title = "Remove video?",
            message = "\"${video.title}\" will be deleted from KiddoFlix and removed from any playlists.",
            confirmLabel = "Remove",
            onDismiss = { pendingDeleteVideo = null },
            onConfirm = {
                onDeleteVideo(video)
                pendingDeleteVideo = null
            }
        )
    }
    pendingDeletePlaylist?.let { playlist ->
        ConfirmDeleteDialog(
            title = "Delete playlist?",
            message = "Delete \"${playlist.name}\"? Your videos will stay safe in the library.",
            onDismiss = { pendingDeletePlaylist = null },
            onConfirm = {
                onDeletePlaylist(playlist)
                pendingDeletePlaylist = null
            }
        )
    }
    pendingDeleteCategory?.let { category ->
        ConfirmDeleteDialog(
            title = "Remove category?",
            message = "Remove \"${category.name}\"? Videos in it won't be deleted.",
            confirmLabel = "Remove",
            onDismiss = { pendingDeleteCategory = null },
            onConfirm = {
                onDeleteCategory(category)
                pendingDeleteCategory = null
            }
        )
    }
    if (pendingClearHistory) {
        ConfirmDeleteDialog(
            title = "Clear watch history?",
            message = "This will erase the recently watched log and reset the 7-day activity chart.",
            confirmLabel = "Clear",
            onDismiss = { pendingClearHistory = false },
            onConfirm = {
                onClearHistory()
                pendingClearHistory = false
            }
        )
    }
}

@Composable
private fun ThemeOptionPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primary else colors.surfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, colors.outline),
        modifier = modifier.height(48.dp)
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
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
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
private fun StatChipCard(
    label: String,
    value: String,
    containerColor: Color,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor)
            Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
    }
}

@Composable
private fun ParentSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ParentToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = kiddoSwitchColors(checkedTrack = colors.primary),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun kiddoSwitchColors(checkedTrack: Color) = MaterialTheme.colorScheme.let { colors ->
    SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = checkedTrack,
        checkedBorderColor = checkedTrack,
        uncheckedThumbColor = colors.onSurfaceVariant,
        uncheckedTrackColor = colors.surfaceVariant,
        uncheckedBorderColor = colors.onSurfaceVariant.copy(alpha = 0.65f)
    )
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 1
            )
            Text(
                text = formatClockTime(hour, 0),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onPrimaryContainer,
                maxLines = 1
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onChange((hour + 23) % 24) },
                    modifier = Modifier.testTag("bedtime_minus_${label.lowercase()}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease $label hour",
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { onChange((hour + 1) % 24) },
                    modifier = Modifier.testTag("bedtime_plus_${label.lowercase()}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase $label hour",
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
