package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.util.AppUpdateInstaller
import com.example.data.local.CategoryEntity
import com.example.data.local.KidProfileEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.VideoEntity
import com.example.data.local.WatchHistoryWithVideo
import com.example.data.preferences.CustomKidsChannel
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.preferences.ParentSettings
import com.example.data.remote.GitHubReleaseInfo
import com.example.data.remote.GitHubUpdateClient
import com.example.data.remote.GitHubUpdateResult
import com.example.data.remote.KidsBrowseCategory
import com.example.data.remote.TrustedKidsChannel
import com.example.data.remote.YouTubeKidsBrowseClient
import com.example.data.remote.YouTubePreview
import com.example.data.repository.DailyWatchStat
import com.example.data.repository.DownloadRepository
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PreviewUiState {
    data object Idle : PreviewUiState
    data object Loading : PreviewUiState
    data class Success(val preview: YouTubePreview) : PreviewUiState
    data class Error(val message: String) : PreviewUiState
}

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val latestTag: String) : AppUpdateUiState
    data class UpdateAvailable(
        val release: GitHubReleaseInfo,
        val promptNonce: Long = 0L,
        val alreadyDownloaded: Boolean = false
    ) : AppUpdateUiState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateUiState
    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkPath: String,
        val needsPermission: Boolean,
        val installToken: Long
    ) : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

data class ParentUiState(
    val isUnlocked: Boolean = false,
    val settings: ParentSettings = ParentSettings(),
    val videos: List<VideoEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val recentHistory: List<WatchHistoryWithVideo> = emptyList(),
    val last7DaysStats: List<DailyWatchStat> = emptyList(),
    val builtInChannels: List<TrustedKidsChannel> = emptyList(),
    val profiles: List<KidProfileEntity> = emptyList(),
    val activeProfile: KidProfileEntity? = null,
    val pinError: String? = null,
    val feedbackMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ParentViewModel(
    private val videoRepository: VideoRepository,
    private val downloadRepository: DownloadRepository,
    private val parentPreferences: ParentPreferencesRepository,
    private val browseClient: YouTubeKidsBrowseClient,
    private val gitHubUpdateClient: GitHubUpdateClient = GitHubUpdateClient(),
    private val onWidgetConfigChanged: () -> Unit = {}
) : ViewModel() {

    private val _isUnlocked = MutableStateFlow(false)
    private val _pinError = MutableStateFlow<String?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)

    private val _previewState = MutableStateFlow<PreviewUiState>(PreviewUiState.Idle)
    val previewState: StateFlow<PreviewUiState> = _previewState.asStateFlow()

    private val _isBusyAdding = MutableStateFlow(false)
    val isBusyAdding: StateFlow<Boolean> = _isBusyAdding.asStateFlow()

    private val _addError = MutableStateFlow<String?>(null)
    val addError: StateFlow<String?> = _addError.asStateFlow()

    private val _isVerifyingChannel = MutableStateFlow(false)
    val isVerifyingChannel: StateFlow<Boolean> = _isVerifyingChannel.asStateFlow()

    private val _channelError = MutableStateFlow<String?>(null)
    val channelError: StateFlow<String?> = _channelError.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _repoConfigError = MutableStateFlow<String?>(null)
    val repoConfigError: StateFlow<String?> = _repoConfigError.asStateFlow()

    private var updateDownloadJob: Job? = null
    private var hasAutoCheckedOnStart = false

    private val activeProfileIdFlow = parentPreferences.settings
        .map { it.activeProfileId }
        .distinctUntilChanged()

    private val recentHistoryFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        videoRepository.observeRecentHistoryForProfile(profileId)
    }

    private val weeklyStatsFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        videoRepository.observeLast7DaysStats(profileId)
    }

    val uiState: StateFlow<ParentUiState> = combine(
        _isUnlocked,
        parentPreferences.settings,
        videoRepository.allVideos,
        videoRepository.categories,
        videoRepository.playlistSummaries
    ) { unlocked, settings, videos, categories, playlists ->
        ParentBase(unlocked, settings, videos, categories, playlists)
    }.combine(
        combine(
            recentHistoryFlow,
            weeklyStatsFlow,
            videoRepository.profiles,
            _pinError,
            _feedbackMessage
        ) { history, weeklyStats, profiles, pinError, feedback ->
            ExtraParentData(history, weeklyStats, profiles, pinError, feedback)
        }
    ) { base, extra ->
        val activeProfile = extra.profiles.find { it.id == base.settings.activeProfileId }
            ?: extra.profiles.firstOrNull()
        val effectiveSettings = if (activeProfile != null) {
            base.settings.copy(dailyLimitMinutes = activeProfile.dailyLimitMinutes)
        } else {
            base.settings
        }
        ParentUiState(
            isUnlocked = base.unlocked,
            settings = effectiveSettings,
            videos = base.videos,
            categories = base.categories,
            playlists = base.playlists,
            recentHistory = extra.history,
            last7DaysStats = extra.weeklyStats,
            builtInChannels = browseClient.trustedChannels,
            profiles = extra.profiles,
            activeProfile = activeProfile,
            pinError = extra.pinError,
            feedbackMessage = extra.feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ParentUiState()
    )

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            if (uiState.value.settings.isPinLockedOut) {
                _pinError.value = "Too many attempts. Please wait a moment."
                return@launch
            }
            if (parentPreferences.verifyPin(pin)) {
                parentPreferences.resetPinFailures()
                _isUnlocked.value = true
                _pinError.value = null
            } else {
                val lockoutUntil = parentPreferences.recordFailedPinAttempt()
                _pinError.value = if (lockoutUntil > 0L) {
                    "Too many tries. Keypad paused for 30 seconds."
                } else {
                    "Incorrect PIN. Please try again."
                }
            }
        }
    }

    fun resetForgottenPin() {
        viewModelScope.launch {
            parentPreferences.clearPin()
            parentPreferences.resetPinFailures()
            _isUnlocked.value = false
            _pinError.value = null
            _feedbackMessage.value = "Create a new 4-digit Parent PIN."
        }
    }

    fun recordForgotPinFailure() {
        viewModelScope.launch {
            val lockoutUntil = parentPreferences.recordFailedPinAttempt()
            if (lockoutUntil > 0L) {
                _pinError.value = "Too many tries. Keypad paused for 30 seconds."
            }
        }
    }

    fun setupNewPin(pin: String) {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            _pinError.value = "PIN must be 4 digits."
            return
        }
        viewModelScope.launch {
            parentPreferences.setPin(pin)
            parentPreferences.resetPinFailures()
            parentPreferences.dismissParentTip()
            _isUnlocked.value = true
            _pinError.value = null
            _feedbackMessage.value = "Parent PIN saved!"
        }
    }

    fun lockParentArea() {
        _isUnlocked.value = false
        _pinError.value = null
    }

    fun clearPinError() {
        _pinError.value = null
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearAddError() {
        _addError.value = null
    }

    fun resetPreview() {
        _previewState.value = PreviewUiState.Idle
        _addError.value = null
    }

    fun fetchYouTubePreview(url: String) {
        if (url.isBlank()) {
            _previewState.value = PreviewUiState.Error("Please paste a YouTube video link first.")
            return
        }
        viewModelScope.launch {
            _previewState.value = PreviewUiState.Loading
            _addError.value = null
            videoRepository.fetchYouTubePreview(url)
                .onSuccess { preview ->
                    _previewState.value = PreviewUiState.Success(preview)
                }
                .onFailure { err ->
                    val message = when {
                        err is IllegalArgumentException -> err.message ?: "Invalid YouTube URL."
                        err is java.net.UnknownHostException -> "No internet connection. Check Wi-Fi and retry."
                        err is retrofit2.HttpException && err.code() in listOf(401, 403, 404) ->
                            "This video could not be found or embedding is restricted."
                        else -> "Could not load video details. Check the link and connection."
                    }
                    _previewState.value = PreviewUiState.Error(message)
                }
        }
    }

    fun saveYouTubeVideo(
        preview: YouTubePreview,
        customTitle: String?,
        categoryId: Long?,
        playlistIds: List<Long>,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusyAdding.value = true
            _addError.value = null
            videoRepository.saveYouTubeVideo(preview, customTitle, categoryId, playlistIds)
                .onSuccess {
                    _feedbackMessage.value = "Added \"${customTitle?.ifBlank { null } ?: preview.title}\""
                    _previewState.value = PreviewUiState.Idle
                    onSaved()
                }
                .onFailure { err ->
                    _addError.value = err.message ?: "Could not save video."
                }
            _isBusyAdding.value = false
        }
    }

    fun enqueueDirectDownload(
        title: String,
        sourceName: String,
        url: String,
        categoryId: Long?,
        playlistIds: List<Long>,
        onQueued: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusyAdding.value = true
            _addError.value = null
            downloadRepository.enqueueDirectDownload(
                title = title,
                sourceName = sourceName,
                url = url,
                categoryId = categoryId,
                playlistIds = playlistIds,
                playlistAddAction = { playlistId, videoId ->
                    videoRepository.addVideoToPlaylist(playlistId, videoId)
                }
            ).onSuccess {
                _feedbackMessage.value = "Download started!"
                onQueued()
            }.onFailure { err ->
                _addError.value = err.message ?: "Could not start download."
            }
            _isBusyAdding.value = false
        }
    }

    fun importLocalVideo(
        uri: Uri,
        customTitle: String?,
        categoryId: Long?,
        playlistIds: List<Long>,
        onImported: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusyAdding.value = true
            _addError.value = null
            videoRepository.importLocalVideo(uri, customTitle, categoryId, playlistIds)
                .onSuccess {
                    _feedbackMessage.value = "Local video imported for offline playback!"
                    onImported()
                }
                .onFailure { err ->
                    _addError.value = err.message ?: "Unable to read the selected video file."
                }
            _isBusyAdding.value = false
        }
    }

    fun deleteVideo(video: VideoEntity) {
        viewModelScope.launch {
            downloadRepository.deleteDownloadedFile(video)
            _feedbackMessage.value = "Removed \"${video.title}\""
        }
    }

    fun createPlaylist(name: String, description: String, colorKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            videoRepository.createPlaylist(name, description, colorKey)
            _feedbackMessage.value = "Playlist \"$name\" created"
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            videoRepository.deletePlaylist(playlist)
            _feedbackMessage.value = "Deleted playlist \"${playlist.name}\""
        }
    }

    fun toggleVideoInPlaylist(playlistId: Long, videoId: Long, currentlyInPlaylist: Boolean) {
        viewModelScope.launch {
            if (currentlyInPlaylist) {
                videoRepository.removeVideoFromPlaylist(playlistId, videoId)
            } else {
                videoRepository.addVideoToPlaylist(playlistId, videoId)
            }
        }
    }

    fun observeVideosForPlaylist(playlistId: Long) = videoRepository.observeVideosForPlaylist(playlistId)

    fun updateVideoDetails(
        video: VideoEntity,
        newTitle: String,
        newCategoryId: Long?,
        playlistIds: List<Long>
    ) {
        viewModelScope.launch {
            videoRepository.updateVideoDetails(video, newTitle, newCategoryId, playlistIds)
            _feedbackMessage.value = "Updated \"${newTitle.trim().ifBlank { video.title }}\""
        }
    }

    fun observePlaylistIdsForVideo(videoId: Long) =
        videoRepository.observePlaylistIdsForVideo(videoId)

    fun addCategory(name: String, iconKey: String, colorKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            videoRepository.addCategory(name, iconKey, colorKey)
            _feedbackMessage.value = "Category \"$name\" added"
        }
    }

    fun updateCategory(category: CategoryEntity, newName: String, iconKey: String, colorKey: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            videoRepository.updateCategory(
                category.copy(name = newName.trim(), iconKey = iconKey, colorKey = colorKey)
            )
            _feedbackMessage.value = "Updated category \"$newName\""
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            videoRepository.deleteCategory(category)
            _feedbackMessage.value = "Removed category \"${category.name}\""
        }
    }

    fun setDailyLimitMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceIn(0, 240)
            parentPreferences.setDailyLimitMinutes(clamped)
            uiState.value.activeProfile?.let { profile ->
                videoRepository.updateProfile(profile.copy(dailyLimitMinutes = clamped))
            }
        }
    }

    fun resetTodayUsage() {
        viewModelScope.launch {
            val active = uiState.value.activeProfile
            parentPreferences.resetTodayUsage(active?.id)
            _feedbackMessage.value = if (active != null) {
                "Reset ${active.name}'s screen time for today"
            } else {
                "Today's screen time reset"
            }
        }
    }

    fun setBedtime(enabled: Boolean, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            parentPreferences.setBedtime(enabled, startHour, startMinute, endHour, endMinute)
        }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { parentPreferences.setAutoPlayNext(enabled) }
    }

    fun setAllowExternalLinks(enabled: Boolean) {
        viewModelScope.launch { parentPreferences.setAllowExternalLinks(enabled) }
    }

    fun setKidLockModeEnabled(enabled: Boolean) {
        viewModelScope.launch { parentPreferences.setKidLockModeEnabled(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch {
            parentPreferences.setWifiOnlyDownloads(enabled)
            _feedbackMessage.value = if (enabled) "Downloads set to Wi-Fi only" else "Mobile data downloads allowed"
        }
    }

    fun setThemeMode(mode: com.example.data.preferences.ThemeMode) {
        viewModelScope.launch {
            parentPreferences.setThemeMode(mode)
        }
    }

    fun setFinishCurrentVideoEnabled(enabled: Boolean) {
        viewModelScope.launch {
            parentPreferences.setFinishCurrentVideoEnabled(enabled)
        }
    }

    fun toggleBuiltInChannel(channelId: String, visible: Boolean) {
        viewModelScope.launch {
            parentPreferences.setBuiltInChannelHidden(channelId, hidden = !visible)
        }
    }

    fun clearChannelError() {
        _channelError.value = null
    }

    fun addCustomChannel(
        rawInput: String,
        customName: String,
        category: KidsBrowseCategory,
        onAdded: () -> Unit
    ) {
        if (rawInput.isBlank()) {
            _channelError.value = "Paste a YouTube channel link or UC… channel ID."
            return
        }
        viewModelScope.launch {
            _isVerifyingChannel.value = true
            _channelError.value = null
            browseClient.verifyCustomChannel(rawInput)
                .onSuccess { (channelId, feedTitle) ->
                    val name = customName.trim().ifBlank { feedTitle }
                    parentPreferences.addCustomKidsChannel(
                        CustomKidsChannel(
                            channelId = channelId,
                            displayName = name,
                            categoryId = category.id
                        )
                    )
                    _feedbackMessage.value = "Added \"$name\" to Browse!"
                    onAdded()
                }
                .onFailure { err ->
                    _channelError.value = err.message ?: "Couldn't verify that channel."
                }
            _isVerifyingChannel.value = false
        }
    }

    fun removeCustomChannel(channel: CustomKidsChannel) {
        viewModelScope.launch {
            parentPreferences.removeCustomKidsChannel(channel.channelId)
            _feedbackMessage.value = "Removed \"${channel.displayName}\" from Browse"
        }
    }

    fun renamePlaylist(playlist: PlaylistEntity, newName: String, newDescription: String, colorKey: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            videoRepository.updatePlaylist(
                playlist.copy(name = newName.trim(), description = newDescription.trim(), colorKey = colorKey)
            )
            _feedbackMessage.value = "Updated playlist \"$newName\""
        }
    }

    fun selectProfile(profileId: Long) {
        viewModelScope.launch {
            parentPreferences.setActiveProfileId(profileId)
            onWidgetConfigChanged()
        }
    }

    fun addKidProfile(name: String, avatarKey: String, colorKey: String, dailyLimitMinutes: Int) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val newId = videoRepository.createProfile(clean, avatarKey, colorKey, dailyLimitMinutes)
            parentPreferences.setActiveProfileId(newId)
            onWidgetConfigChanged()
            _feedbackMessage.value = "Created profile \"$clean\""
        }
    }

    fun updateKidProfile(
        profile: KidProfileEntity,
        name: String,
        avatarKey: String,
        colorKey: String,
        dailyLimitMinutes: Int
    ) {
        val clean = name.trim().ifBlank { profile.name }
        viewModelScope.launch {
            videoRepository.updateProfile(
                profile.copy(
                    name = clean,
                    avatarKey = avatarKey,
                    colorKey = colorKey,
                    dailyLimitMinutes = dailyLimitMinutes.coerceIn(0, 240)
                )
            )
            if (profile.id == uiState.value.activeProfile?.id) {
                parentPreferences.setDailyLimitMinutes(dailyLimitMinutes.coerceIn(0, 240))
            }
            _feedbackMessage.value = "Updated profile \"$clean\""
        }
    }

    fun deleteKidProfile(profile: KidProfileEntity) {
        viewModelScope.launch {
            val remaining = uiState.value.profiles.filterNot { it.id == profile.id }
            if (remaining.isEmpty()) {
                _feedbackMessage.value = "Keep at least one kid profile."
                return@launch
            }
            videoRepository.deleteProfile(profile)
            if (uiState.value.activeProfile?.id == profile.id) {
                parentPreferences.setActiveProfileId(remaining.first().id)
                onWidgetConfigChanged()
            }
            _feedbackMessage.value = "Deleted profile \"${profile.name}\""
        }
    }

    fun setWidgetFavoritesOnly(enabled: Boolean) {
        viewModelScope.launch {
            parentPreferences.setWidgetFavoritesOnly(enabled)
            onWidgetConfigChanged()
            _feedbackMessage.value = if (enabled) {
                "Home widget set to Favorites Only"
            } else {
                "Home widget set to All Videos"
            }
        }
    }

    fun clearRepoConfigError() {
        _repoConfigError.value = null
    }

    fun saveGithubUpdateRepo(rawInput: String) {
        val slug = GitHubUpdateClient.parseRepoSlug(rawInput)
        if (slug == null) {
            _repoConfigError.value = "Use owner/repo or https://github.com/owner/repo"
            return
        }
        viewModelScope.launch {
            parentPreferences.setGithubUpdateRepo(slug)
            _repoConfigError.value = null
            _updateState.value = AppUpdateUiState.Idle
            _feedbackMessage.value = "Saved GitHub repo: $slug"
        }
    }

    fun autoCheckForUpdateOnStart() {
        if (hasAutoCheckedOnStart) return
        hasAutoCheckedOnStart = true
        checkForAppUpdate(isAutoCheck = true)
    }

    fun dismissUpdatePrompt() {
        val current = _updateState.value
        if (current is AppUpdateUiState.UpdateAvailable && current.promptNonce != 0L) {
            _updateState.value = current.copy(promptNonce = 0L)
        }
    }

    fun checkForAppUpdate(isAutoCheck: Boolean = false) {
        if (_updateState.value is AppUpdateUiState.Checking ||
            _updateState.value is AppUpdateUiState.Downloading
        ) {
            return
        }
        viewModelScope.launch {
            val currentSettings = parentPreferences.settings.first()
            val slug = GitHubUpdateClient.parseRepoSlug(currentSettings.githubUpdateRepo)
                ?: GitHubUpdateClient.parseRepoSlug(ParentPreferencesRepository.DEFAULT_GITHUB_REPO)
            if (slug == null) {
                if (!isAutoCheck) {
                    _updateState.value = AppUpdateUiState.Error("Update check is currently unavailable.")
                }
                return@launch
            }
            _repoConfigError.value = null
            _updateState.value = AppUpdateUiState.Checking

            when (val result = gitHubUpdateClient.checkLatestRelease(slug, BuildConfig.VERSION_NAME)) {
                is GitHubUpdateResult.UpdateAvailable -> {
                    parentPreferences.setLastUpdateCheckMs(System.currentTimeMillis())
                    val lastSha = currentSettings.lastDownloadedApkSha
                    val alreadyGotIt = !result.release.apkSha.isNullOrBlank() && result.release.apkSha == lastSha
                    if (alreadyGotIt && result.release.isBranchFallback) {
                        _updateState.value = AppUpdateUiState.UpToDate(result.release.tagName)
                    } else {
                        _updateState.value = AppUpdateUiState.UpdateAvailable(
                            release = result.release,
                            promptNonce = System.nanoTime(),
                            alreadyDownloaded = alreadyGotIt
                        )
                    }
                }
                is GitHubUpdateResult.UpToDate -> {
                    parentPreferences.setLastUpdateCheckMs(System.currentTimeMillis())
                    _updateState.value = AppUpdateUiState.UpToDate(result.latestTag)
                }
                is GitHubUpdateResult.Error -> {
                    _updateState.value = AppUpdateUiState.Error(result.message)
                }
            }
        }
    }

    fun startInAppUpdate(context: Context, release: GitHubReleaseInfo) {
        val downloadUrl = release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            _updateState.value = AppUpdateUiState.Error("No update file is available for this version.")
            return
        }
        val appContext = context.applicationContext
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateState.value = AppUpdateUiState.Downloading(
                release = release,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes
            )
            val result = gitHubUpdateClient.downloadApkToCache(
                downloadUrl = downloadUrl,
                updatesDir = AppUpdateInstaller.updatesDir(appContext),
                expectedSizeBytes = release.apkSizeBytes,
                onProgress = { downloaded, total ->
                    _updateState.value = AppUpdateUiState.Downloading(
                        release = release,
                        downloadedBytes = downloaded,
                        totalBytes = total
                    )
                }
            )
            result.onSuccess { apkFile ->
                if (!AppUpdateInstaller.verifyApkMatchesCurrentApp(appContext, apkFile)) {
                    runCatching { apkFile.delete() }
                    _updateState.value = AppUpdateUiState.Error(
                        "Downloaded APK did not match KiddoFlix and was deleted for safety."
                    )
                    return@onSuccess
                }
                release.apkSha?.let { sha ->
                    parentPreferences.setLastDownloadedApkSha(sha)
                }
                val needsPerm = !AppUpdateInstaller.canRequestPackageInstalls(appContext)
                _updateState.value = AppUpdateUiState.ReadyToInstall(
                    release = release,
                    apkPath = apkFile.absolutePath,
                    needsPermission = needsPerm,
                    installToken = System.nanoTime()
                )
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _updateState.value = AppUpdateUiState.Error(
                    err.message ?: "Could not download the update right now."
                )
            }
        }
    }

    fun cancelInAppUpdate(release: GitHubReleaseInfo) {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        val lastSha = uiState.value.settings.lastDownloadedApkSha
        val alreadyGotIt = !release.apkSha.isNullOrBlank() && release.apkSha == lastSha
        _updateState.value = AppUpdateUiState.UpdateAvailable(
            release = release,
            promptNonce = 0L,
            alreadyDownloaded = alreadyGotIt
        )
    }

    fun onInstallPermissionUpdated(context: Context) {
        val current = _updateState.value
        if (current is AppUpdateUiState.ReadyToInstall && AppUpdateInstaller.canRequestPackageInstalls(context)) {
            _updateState.value = current.copy(
                needsPermission = false,
                installToken = System.nanoTime()
            )
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            val profileId = uiState.value.activeProfile?.id
            videoRepository.clearWatchHistory(profileId)
            _feedbackMessage.value = "Watch history cleared"
        }
    }

    private data class ParentBase(
        val unlocked: Boolean,
        val settings: ParentSettings,
        val videos: List<VideoEntity>,
        val categories: List<CategoryEntity>,
        val playlists: List<PlaylistSummary>
    )

    private data class ExtraParentData(
        val history: List<WatchHistoryWithVideo>,
        val weeklyStats: List<DailyWatchStat>,
        val profiles: List<KidProfileEntity>,
        val pinError: String?,
        val feedback: String?
    )
}
