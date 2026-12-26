package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DownloadStatus
import com.example.data.local.DownloadWithVideo
import com.example.data.local.VideoEntity
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val activeDownloads: List<DownloadWithVideo> = emptyList(),
    val offlineVideos: List<VideoEntity> = emptyList(),
    val usedStorageBytes: Long = 0L,
    val wifiOnlyDownloads: Boolean = true,
    val statusMessage: String? = null
)

class DownloadsViewModel(
    private val downloadRepository: DownloadRepository,
    private val videoRepository: VideoRepository,
    parentPreferences: ParentPreferencesRepository
) : ViewModel() {

    private val _storageBytes = MutableStateFlow(0L)
    private val _statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadRepository.downloadsWithVideos,
        videoRepository.offlineVideos,
        _storageBytes,
        _statusMessage,
        parentPreferences.settings
    ) { tasks, offline, storage, message, settings ->
        val active = tasks.filter { it.task.parsedStatus != DownloadStatus.COMPLETED }
        DownloadsUiState(
            activeDownloads = active,
            offlineVideos = offline,
            usedStorageBytes = storage,
            wifiOnlyDownloads = settings.wifiOnlyDownloads,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DownloadsUiState()
    )

    init {
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageBytes.value = downloadRepository.getUsedStorageBytes()
        }
    }

    fun pauseDownload(taskId: Long) {
        viewModelScope.launch { downloadRepository.pauseDownload(taskId) }
    }

    fun resumeDownload(taskId: Long) {
        viewModelScope.launch { downloadRepository.resumeDownload(taskId) }
    }

    fun cancelDownload(taskId: Long) {
        viewModelScope.launch {
            downloadRepository.cancelDownload(taskId)
            refreshStorageUsage()
            _statusMessage.value = "Download cancelled"
        }
    }

    fun deleteOfflineVideo(video: VideoEntity) {
        viewModelScope.launch {
            downloadRepository.deleteDownloadedFile(video)
            refreshStorageUsage()
            _statusMessage.value = "Removed \"${video.title}\""
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
