package com.example

import android.app.Application
import com.example.data.local.KiddoFlixDatabase
import com.example.data.media.LocalVideoImporter
import com.example.data.preferences.ParentPreferencesRepository
import com.example.data.remote.GitHubUpdateClient
import com.example.data.remote.YouTubeKidsBrowseClient
import com.example.data.remote.YouTubeOEmbedClient
import com.example.data.repository.DownloadRepository
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KiddoFlixApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: KiddoFlixDatabase
        private set
    lateinit var videoRepository: VideoRepository
        private set
    lateinit var downloadRepository: DownloadRepository
        private set
    lateinit var parentPreferences: ParentPreferencesRepository
        private set
    lateinit var youTubeKidsBrowseClient: YouTubeKidsBrowseClient
        private set
    lateinit var gitHubUpdateClient: GitHubUpdateClient
        private set

    override fun onCreate() {
        super.onCreate()
        database = KiddoFlixDatabase.getInstance(this)
        val oEmbedClient = YouTubeOEmbedClient()
        youTubeKidsBrowseClient = YouTubeKidsBrowseClient()
        gitHubUpdateClient = GitHubUpdateClient()
        val importer = LocalVideoImporter(this)

        videoRepository = VideoRepository(
            videoDao = database.videoDao(),
            categoryDao = database.categoryDao(),
            playlistDao = database.playlistDao(),
            watchHistoryDao = database.watchHistoryDao(),
            kidProfileDao = database.kidProfileDao(),
            oEmbedClient = oEmbedClient,
            localVideoImporter = importer,
            onLibraryChanged = {
                com.example.widget.KiddoFlixWidgetUpdater.notifyDataChanged(this@KiddoFlixApp)
            }
        )
        parentPreferences = ParentPreferencesRepository(this)
        downloadRepository = DownloadRepository(
            context = this,
            downloadDao = database.downloadDao(),
            videoDao = database.videoDao(),
            parentPreferences = parentPreferences
        )

        appScope.launch {
            videoRepository.ensureDefaults()
        }
    }
}
