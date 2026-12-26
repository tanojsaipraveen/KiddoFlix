package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.local.KidProfileEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.VideoEntity
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.preferences.ParentSettings
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val allVideos: List<VideoEntity> = emptyList(),
    val filteredVideos: List<VideoEntity> = emptyList(),
    val continueWatching: List<VideoEntity> = emptyList(),
    val recentlyAdded: List<VideoEntity> = emptyList(),
    val favorites: List<VideoEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val profiles: List<KidProfileEntity> = emptyList(),
    val activeProfile: KidProfileEntity? = null,
    val selectedCategoryId: Long? = null,
    val selectedPlaylistId: Long? = null,
    val myVideosFavoritesOnly: Boolean = false,
    val searchQuery: String = "",
    val parentSettings: ParentSettings = ParentSettings(),
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val videoRepository: VideoRepository,
    private val parentPreferences: ParentPreferencesRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    val selectedCategoryId: StateFlow<Long?> = _selectedCategoryId.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

    private val _playlistVideoIds = MutableStateFlow<Set<Long>?>(null)
    private val _myVideosFavoritesOnly = MutableStateFlow(false)

    private val activeProfileIdFlow = parentPreferences.settings
        .map { it.activeProfileId }
        .distinctUntilChanged()

    private val profileVideosFlow = activeProfileIdFlow.flatMapLatest { profileId ->
        videoRepository.observeAllForProfile(profileId)
    }

    private val filtersFlow = combine(
        _searchQuery,
        _selectedCategoryId,
        _selectedPlaylistId,
        _playlistVideoIds,
        _myVideosFavoritesOnly
    ) { query, categoryId, playlistId, playlistIds, favoritesOnly ->
        FilterState(query, categoryId, playlistId, playlistIds, favoritesOnly)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        profileVideosFlow,
        videoRepository.categories,
        videoRepository.playlistSummaries,
        videoRepository.profiles
    ) { videos, cats, playlists, profiles ->
        BaseData(videos, cats, playlists, profiles)
    }.combine(
        combine(
            parentPreferences.settings,
            filtersFlow
        ) { settings, filters -> settings to filters }
    ) { base, (settings, filters) ->
        val activeProfile = base.profiles.find { it.id == settings.activeProfileId }
            ?: base.profiles.firstOrNull()
        val effectiveSettings = if (activeProfile != null) {
            settings.copy(dailyLimitMinutes = activeProfile.dailyLimitMinutes)
        } else {
            settings
        }

        val query = filters.query.trim().lowercase()
        val filtered = base.videos.filter { video ->
            val matchesQuery = query.isEmpty() ||
                video.title.lowercase().contains(query) ||
                video.channelName.lowercase().contains(query)
            val matchesCategory = filters.categoryId == null || video.categoryId == filters.categoryId
            val matchesPlaylist = filters.playlistVideoIds == null || video.id in filters.playlistVideoIds
            matchesQuery && matchesCategory && matchesPlaylist
        }
        val favorites = base.videos.filter { it.isFavorite }
        val continueWatching = base.videos
            .filter { it.lastWatchedAt != null }
            .sortedByDescending { it.lastWatchedAt }
            .take(12)
        val recentlyAdded = base.videos.take(12)

        LibraryUiState(
            allVideos = base.videos,
            filteredVideos = filtered,
            continueWatching = continueWatching,
            recentlyAdded = recentlyAdded,
            favorites = favorites,
            categories = base.categories,
            playlists = base.playlists,
            profiles = base.profiles,
            activeProfile = activeProfile,
            selectedCategoryId = filters.categoryId,
            selectedPlaylistId = filters.playlistId,
            myVideosFavoritesOnly = filters.favoritesOnly,
            searchQuery = filters.query,
            parentSettings = effectiveSettings,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    private var playlistObserveJob: kotlinx.coroutines.Job? = null

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: Long?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun selectProfile(profileId: Long) {
        viewModelScope.launch {
            parentPreferences.setActiveProfileId(profileId)
        }
    }

    fun selectPlaylist(playlistId: Long?) {
        if (_selectedPlaylistId.value == playlistId) {
            _selectedPlaylistId.value = null
            _playlistVideoIds.value = null
            playlistObserveJob?.cancel()
            return
        }
        _selectedPlaylistId.value = playlistId
        playlistObserveJob?.cancel()
        if (playlistId == null) {
            _playlistVideoIds.value = null
        } else {
            playlistObserveJob = viewModelScope.launch {
                videoRepository.observeVideosForPlaylist(playlistId).collect { list ->
                    _playlistVideoIds.value = list.map { it.id }.toSet()
                }
            }
        }
    }

    fun setMyVideosFavoritesOnly(favoritesOnly: Boolean) {
        _myVideosFavoritesOnly.value = favoritesOnly
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategoryId.value = null
        _selectedPlaylistId.value = null
        _playlistVideoIds.value = null
        _myVideosFavoritesOnly.value = false
        playlistObserveJob?.cancel()
    }

    fun toggleFavorite(video: VideoEntity) {
        viewModelScope.launch {
            val profileId = uiState.value.activeProfile?.id ?: uiState.value.parentSettings.activeProfileId
            videoRepository.toggleFavorite(video, profileId)
        }
    }

    fun dismissParentTip() {
        viewModelScope.launch { parentPreferences.dismissParentTip() }
    }

    private data class FilterState(
        val query: String,
        val categoryId: Long?,
        val playlistId: Long?,
        val playlistVideoIds: Set<Long>?,
        val favoritesOnly: Boolean
    )

    private data class BaseData(
        val videos: List<VideoEntity>,
        val categories: List<CategoryEntity>,
        val playlists: List<PlaylistSummary>,
        val profiles: List<KidProfileEntity>
    )
}
