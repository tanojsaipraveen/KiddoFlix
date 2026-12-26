package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.VideoEntity
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.preferences.ParentSettings
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerUiState(
    val queue: List<VideoEntity> = emptyList(),
    val currentIndex: Int = 0,
    val autoPlayNext: Boolean = true,
    val isLoopingOne: Boolean = false,
    val isShuffleEnabled: Boolean = false,
    val isLocalFileMissing: Boolean = false,
    val isBedtimeLocked: Boolean = false,
    val isTimeLimitReached: Boolean = false,
    val isFinishingLastVideo: Boolean = false,
    val allowExternalLinks: Boolean = false,
    val isLoading: Boolean = true,
    val parentSettings: ParentSettings = ParentSettings()
) {
    val currentVideo: VideoEntity?
        get() = queue.getOrNull(currentIndex)

    val hasPrevious: Boolean
        get() = currentIndex > 0

    val hasNext: Boolean
        get() = currentIndex < queue.lastIndex

    val canShuffle: Boolean
        get() = queue.size > 1
}

class PlayerViewModel(
    private val videoRepository: VideoRepository,
    private val parentPreferences: ParentPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var originalQueue: List<VideoEntity> = emptyList()
    private var activeHistoryEntryId: Long = 0L
    private var activeProfileId: Long = 1L
    private var gracePeriodConsumedForSession: Boolean = false

    init {
        viewModelScope.launch {
            combine(
                parentPreferences.settings,
                videoRepository.profiles
            ) { settings, profiles ->
                val activeProfile = profiles.find { it.id == settings.activeProfileId }
                    ?: profiles.firstOrNull()
                if (activeProfile != null) {
                    activeProfile.id to settings.copy(dailyLimitMinutes = activeProfile.dailyLimitMinutes)
                } else {
                    settings.activeProfileId to settings
                }
            }.collect { (profileId, settings) ->
                activeProfileId = profileId
                _uiState.update { state ->
                    val rawLimitReached = settings.isDailyLimitReached
                    val canStartGrace = rawLimitReached &&
                        !state.isLoading &&
                        state.currentVideo != null &&
                        !state.isTimeLimitReached &&
                        settings.finishCurrentVideoEnabled &&
                        !gracePeriodConsumedForSession

                    val finishingLast = when {
                        !rawLimitReached -> false
                        state.isFinishingLastVideo -> true
                        canStartGrace -> true
                        else -> false
                    }
                    val enforceLimitNow = rawLimitReached && !finishingLast

                    state.copy(
                        parentSettings = settings,
                        autoPlayNext = settings.autoPlayNext,
                        allowExternalLinks = settings.allowExternalLinks,
                        isBedtimeLocked = settings.isBedtimeNow,
                        isFinishingLastVideo = finishingLast,
                        isTimeLimitReached = enforceLimitNow
                    )
                }
            }
        }
    }

    fun loadQueue(startVideoId: Long, playlistId: Long? = null, favoritesOnly: Boolean = false) {
        gracePeriodConsumedForSession = false
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isFinishingLastVideo = false) }
            val rawSettings = parentPreferences.settings.first()
            val profiles = videoRepository.profiles.first()
            val activeProfile = profiles.find { it.id == rawSettings.activeProfileId }
                ?: profiles.firstOrNull()
            val profileId = activeProfile?.id ?: rawSettings.activeProfileId
            activeProfileId = profileId
            val settings = if (activeProfile != null) {
                rawSettings.copy(dailyLimitMinutes = activeProfile.dailyLimitMinutes)
            } else {
                rawSettings
            }

            val profileVideos = videoRepository.observeAllForProfile(profileId).first()
            val profileMap = profileVideos.associateBy { it.id }

            val sourceList = when {
                playlistId != null && playlistId > 0L ->
                    videoRepository.observeVideosForPlaylist(playlistId).first()
                        .map { v -> profileMap[v.id] ?: v }
                favoritesOnly ->
                    profileVideos.filter { it.isFavorite }
                else ->
                    profileVideos
            }
            val queue = if (sourceList.any { it.id == startVideoId }) {
                sourceList
            } else {
                val single = profileMap[startVideoId] ?: videoRepository.getVideoById(startVideoId)
                if (single != null) listOf(single) else sourceList
            }
            originalQueue = queue
            val index = queue.indexOfFirst { it.id == startVideoId }.coerceAtLeast(0)
            val current = queue.getOrNull(index)
            val missing = current != null && !videoRepository.isLocalVideoAccessible(current)

            _uiState.update {
                it.copy(
                    queue = queue,
                    currentIndex = index,
                    isShuffleEnabled = false,
                    isLocalFileMissing = missing,
                    isBedtimeLocked = settings.isBedtimeNow,
                    isFinishingLastVideo = false,
                    isTimeLimitReached = settings.isDailyLimitReached,
                    autoPlayNext = settings.autoPlayNext,
                    allowExternalLinks = settings.allowExternalLinks,
                    isLoading = false
                )
            }
            current?.let { beginWatchSession(it.id) }
        }
    }

    /**
     * Called when the current video finishes playing.
     * Returns true if the grace period ended and the daily break screen should now take over.
     */
    fun onCurrentVideoFinished(): Boolean {
        val state = _uiState.value
        if (state.isFinishingLastVideo) {
            gracePeriodConsumedForSession = true
            _uiState.update {
                it.copy(
                    isFinishingLastVideo = false,
                    isTimeLimitReached = true
                )
            }
            return true
        }
        return false
    }

    fun toggleLoopOne() {
        _uiState.update { it.copy(isLoopingOne = !it.isLoopingOne) }
    }

    fun toggleShuffle() {
        val state = _uiState.value
        if (state.queue.size <= 1) return
        val current = state.currentVideo ?: return

        if (!state.isShuffleEnabled) {
            val rest = originalQueue.filterNot { it.id == current.id }.shuffled()
            val shuffled = listOf(current) + rest
            _uiState.update {
                it.copy(
                    queue = shuffled,
                    currentIndex = 0,
                    isShuffleEnabled = true
                )
            }
        } else {
            val restored = originalQueue.ifEmpty { state.queue }
            val restoredIndex = restored.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    queue = restored,
                    currentIndex = restoredIndex,
                    isShuffleEnabled = false
                )
            }
        }
    }

    fun playNext() {
        val state = _uiState.value
        if (state.isFinishingLastVideo) {
            onCurrentVideoFinished()
            return
        }
        if (!state.hasNext) return
        switchToIndex(state.currentIndex + 1)
    }

    fun playPrevious() {
        val state = _uiState.value
        if (state.isFinishingLastVideo) {
            onCurrentVideoFinished()
            return
        }
        if (!state.hasPrevious) return
        switchToIndex(state.currentIndex - 1)
    }

    private fun switchToIndex(index: Int) {
        val video = _uiState.value.queue.getOrNull(index) ?: return
        val missing = !videoRepository.isLocalVideoAccessible(video)
        _uiState.update {
            it.copy(currentIndex = index, isLocalFileMissing = missing)
        }
        viewModelScope.launch { beginWatchSession(video.id) }
    }

    private suspend fun beginWatchSession(videoId: Long) {
        activeHistoryEntryId = videoRepository.startWatchSession(videoId, activeProfileId)
    }

    fun saveProgress(videoId: Long, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            videoRepository.savePlaybackProgress(videoId, positionMs, durationMs, activeProfileId)
            val updateVideo: (VideoEntity) -> VideoEntity = { v ->
                if (v.id == videoId) {
                    v.copy(
                        lastPositionMs = positionMs,
                        durationMs = if (durationMs > 0L) durationMs else v.durationMs
                    )
                } else v
            }
            originalQueue = originalQueue.map(updateVideo)
            _uiState.update { state ->
                state.copy(queue = state.queue.map(updateVideo))
            }
        }
    }

    fun recordWatchedSeconds(seconds: Int) {
        if (seconds <= 0) return
        viewModelScope.launch {
            parentPreferences.addWatchedSeconds(seconds, activeProfileId)
            if (activeHistoryEntryId > 0L) {
                videoRepository.addWatchSeconds(activeHistoryEntryId, seconds)
            }
        }
    }

    fun toggleFavoriteCurrent() {
        val current = _uiState.value.currentVideo ?: return
        viewModelScope.launch {
            videoRepository.toggleFavorite(current, activeProfileId)
            val updateFav: (VideoEntity) -> VideoEntity = { v ->
                if (v.id == current.id) v.copy(isFavorite = !v.isFavorite) else v
            }
            originalQueue = originalQueue.map(updateFav)
            _uiState.update { state ->
                state.copy(queue = state.queue.map(updateFav))
            }
        }
    }

    fun toggleAutoPlayLocal() {
        val next = !_uiState.value.autoPlayNext
        _uiState.update { it.copy(autoPlayNext = next) }
        viewModelScope.launch { parentPreferences.setAutoPlayNext(next) }
    }

    fun setDefaultSleepTimerMinutes(minutes: Int) {
        viewModelScope.launch { parentPreferences.setDefaultSleepTimerMinutes(minutes) }
    }
}
