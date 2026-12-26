package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.KiddoFlixApp

class KiddoFlixViewModelFactory(
    private val app: KiddoFlixApp
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(LibraryViewModel::class.java) ->
                LibraryViewModel(app.videoRepository, app.parentPreferences) as T
            modelClass.isAssignableFrom(DownloadsViewModel::class.java) ->
                DownloadsViewModel(app.downloadRepository, app.videoRepository, app.parentPreferences) as T
            modelClass.isAssignableFrom(ParentViewModel::class.java) ->
                ParentViewModel(
                    app.videoRepository,
                    app.downloadRepository,
                    app.parentPreferences,
                    app.youTubeKidsBrowseClient,
                    app.gitHubUpdateClient,
                    onWidgetConfigChanged = {
                        com.example.widget.KiddoFlixWidgetUpdater.notifyDataChanged(app)
                    }
                ) as T
            modelClass.isAssignableFrom(PlayerViewModel::class.java) ->
                PlayerViewModel(app.videoRepository, app.parentPreferences) as T
            modelClass.isAssignableFrom(BrowseViewModel::class.java) ->
                BrowseViewModel(
                    app.youTubeKidsBrowseClient,
                    app.videoRepository,
                    app.parentPreferences
                ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
