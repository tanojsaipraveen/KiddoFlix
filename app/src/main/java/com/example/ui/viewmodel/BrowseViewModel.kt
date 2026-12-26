package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.remote.KidsBrowseCategory
import com.example.data.remote.KidsBrowseResponse
import com.example.data.remote.KidsBrowseVideo
import com.example.data.remote.TrustedKidsChannel
import com.example.data.remote.YouTubeKidsBrowseClient
import com.example.data.remote.YouTubePreview
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseUiState(
    val selectedCategory: KidsBrowseCategory = KidsBrowseCategory.ALL,
    val selectedChannelId: String? = null,
    val availableChannels: List<TrustedKidsChannel> = emptyList(),
    val searchQuery: String = "",
    val allFetchedVideos: List<KidsBrowseVideo> = emptyList(),
    val videos: List<KidsBrowseVideo> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val savedYoutubeIds: Set<String> = emptySet(),
    val feedbackMessage: String? = null,
    val channelCount: Int = 0
)

class BrowseViewModel(
    private val browseClient: YouTubeKidsBrowseClient,
    private val videoRepository: VideoRepository,
    private val parentPreferences: ParentPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BrowseUiState(
            availableChannels = browseClient.trustedChannels,
            channelCount = browseClient.trustedChannels.size
        )
    )
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private var hasLoadedInitially = false
    private var latestCustomChannels: List<TrustedKidsChannel> = emptyList()
    private var latestHiddenIds: Set<String> = emptySet()

    init {
        viewModelScope.launch {
            videoRepository.allVideos.collect { allVideos ->
                val ytIds = allVideos.mapNotNull { it.youtubeId }.toSet()
                _uiState.update { it.copy(savedYoutubeIds = ytIds) }
            }
        }
        viewModelScope.launch {
            parentPreferences.settings
                .map { it.customKidsChannels to it.hiddenBuiltInChannelIds }
                .distinctUntilChanged()
                .collect { (customList, hiddenIds) ->
                    val mappedCustom = customList.map { c ->
                        TrustedKidsChannel(
                            channelId = c.channelId,
                            displayName = c.displayName,
                            category = KidsBrowseCategory.fromId(c.categoryId)
                        )
                    }
                    latestCustomChannels = mappedCustom
                    latestHiddenIds = hiddenIds
                    val activeAll = browseClient.activeChannels(mappedCustom, hiddenIds)
                    _uiState.update { state ->
                        val catChannels = channelsForCategory(state.selectedCategory, activeAll)
                        val validChannelId = state.selectedChannelId?.takeIf { id ->
                            catChannels.any { it.channelId == id }
                        }
                        state.copy(
                            channelCount = activeAll.size,
                            availableChannels = catChannels,
                            selectedChannelId = validChannelId,
                            videos = applyFilters(state.allFetchedVideos, state.searchQuery, validChannelId)
                        )
                    }
                    if (hasLoadedInitially) {
                        loadCategory(_uiState.value.selectedCategory, forceRefresh = false)
                    }
                }
        }
    }

    fun ensureLoaded() {
        if (hasLoadedInitially) return
        hasLoadedInitially = true
        loadCategory(KidsBrowseCategory.ALL, forceRefresh = false)
    }

    fun selectCategory(category: KidsBrowseCategory) {
        val activeAll = browseClient.activeChannels(latestCustomChannels, latestHiddenIds)
        val catChannels = channelsForCategory(category, activeAll)
        _uiState.update { state ->
            val keptChannelId = state.selectedChannelId?.takeIf { id ->
                catChannels.any { it.channelId == id }
            }
            state.copy(
                selectedCategory = category,
                availableChannels = catChannels,
                selectedChannelId = keptChannelId
            )
        }
        loadCategory(category, forceRefresh = false)
    }

    fun selectChannel(channelId: String?) {
        _uiState.update { state ->
            val next = if (channelId == null || state.selectedChannelId == channelId) null else channelId
            state.copy(
                selectedChannelId = next,
                videos = applyFilters(state.allFetchedVideos, state.searchQuery, next)
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                videos = applyFilters(state.allFetchedVideos, query, state.selectedChannelId)
            )
        }
    }

    fun clearSearch() {
        _uiState.update { state ->
            state.copy(
                searchQuery = "",
                selectedChannelId = null,
                videos = applyFilters(state.allFetchedVideos, "", null)
            )
        }
    }

    fun retry() {
        loadCategory(_uiState.value.selectedCategory, forceRefresh = true)
    }

    fun saveToLibrary(item: KidsBrowseVideo) {
        viewModelScope.launch {
            val preview = YouTubePreview(
                videoId = item.youtubeId,
                canonicalUrl = item.canonicalUrl,
                title = item.title,
                channelName = item.channelName,
                thumbnailUrl = item.thumbnailUrl
            )
            videoRepository.saveYouTubeVideo(
                preview = preview,
                customTitle = item.title,
                categoryId = null,
                playlistIds = emptyList()
            ).onSuccess {
                _uiState.update { it.copy(feedbackMessage = "Saved \"${item.title}\" to your library!") }
            }.onFailure {
                _uiState.update { it.copy(feedbackMessage = "Couldn't save video. Please try again.") }
            }
        }
    }

    fun saveAndPlay(item: KidsBrowseVideo, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val preview = YouTubePreview(
                videoId = item.youtubeId,
                canonicalUrl = item.canonicalUrl,
                title = item.title,
                channelName = item.channelName,
                thumbnailUrl = item.thumbnailUrl
            )
            videoRepository.saveYouTubeVideo(
                preview = preview,
                customTitle = item.title,
                categoryId = null,
                playlistIds = emptyList()
            ).onSuccess { videoId ->
                onReady(videoId)
            }.onFailure {
                _uiState.update { it.copy(feedbackMessage = "Couldn't open video. Please try again.") }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun loadCategory(category: KidsBrowseCategory, forceRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (
                val result = browseClient.fetchCategoryVideos(
                    category = category,
                    forceRefresh = forceRefresh,
                    customChannels = latestCustomChannels,
                    hiddenBuiltInIds = latestHiddenIds
                )
            ) {
                is KidsBrowseResponse.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allFetchedVideos = result.videos,
                            videos = applyFilters(result.videos, state.searchQuery, state.selectedChannelId),
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is KidsBrowseResponse.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun channelsForCategory(
        category: KidsBrowseCategory,
        activeAll: List<TrustedKidsChannel>
    ): List<TrustedKidsChannel> {
        return if (category == KidsBrowseCategory.ALL) {
            activeAll
        } else {
            activeAll.filter { it.category == category }
        }
    }

    private fun applyFilters(
        source: List<KidsBrowseVideo>,
        query: String,
        selectedChannelId: String?
    ): List<KidsBrowseVideo> {
        val clean = query.trim().lowercase()
        return source.filter { video ->
            val matchesChannel = selectedChannelId == null || video.channelId == selectedChannelId
            val matchesQuery = clean.isEmpty() ||
                video.title.lowercase().contains(clean) ||
                video.channelName.lowercase().contains(clean)
            matchesChannel && matchesQuery
        }
    }
}
