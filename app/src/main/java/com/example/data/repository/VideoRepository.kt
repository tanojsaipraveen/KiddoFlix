package com.example.data.repository

import android.net.Uri
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.KidProfileDao
import com.example.data.local.KidProfileEntity
import com.example.data.local.KiddoFlixDatabase
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.PlaylistVideoCrossRef
import com.example.data.local.ProfileVideoStateEntity
import com.example.data.local.SourceType
import com.example.data.local.VideoDao
import com.example.data.local.VideoEntity
import com.example.data.local.WatchHistoryDao
import com.example.data.local.WatchHistoryEntity
import com.example.data.local.WatchHistoryWithVideo
import com.example.data.media.LocalVideoImporter
import com.example.data.remote.YouTubeOEmbedClient
import com.example.data.remote.YouTubePreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyWatchStat(
    val dayLabel: String,
    val minutesWatched: Int,
    val isToday: Boolean
)

class VideoRepository(
    private val videoDao: VideoDao,
    private val categoryDao: CategoryDao,
    private val playlistDao: PlaylistDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val kidProfileDao: KidProfileDao,
    private val oEmbedClient: YouTubeOEmbedClient,
    private val localVideoImporter: LocalVideoImporter,
    private val onLibraryChanged: () -> Unit = {}
) {
    val allVideos: Flow<List<VideoEntity>> = videoDao.observeAll()
    val favorites: Flow<List<VideoEntity>> = videoDao.observeFavorites()
    val continueWatching: Flow<List<VideoEntity>> = videoDao.observeContinueWatching()
    val recentlyAdded: Flow<List<VideoEntity>> = videoDao.observeRecentlyAdded()
    val offlineVideos: Flow<List<VideoEntity>> = videoDao.observeOfflineVideos()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val playlists: Flow<List<PlaylistEntity>> = playlistDao.observeAll()
    val recentHistory: Flow<List<WatchHistoryWithVideo>> = watchHistoryDao.observeRecent()
    val profiles: Flow<List<KidProfileEntity>> = kidProfileDao.observeAll()

    fun observeAllForProfile(profileId: Long): Flow<List<VideoEntity>> = combine(
        videoDao.observeAll(),
        kidProfileDao.observeVideoStates(profileId)
    ) { videos, states ->
        val stateMap = states.associateBy { it.videoId }
        videos.map { video -> overlayProfileState(video, stateMap[video.id]) }
    }

    fun observeRecentHistoryForProfile(profileId: Long): Flow<List<WatchHistoryWithVideo>> =
        watchHistoryDao.observeRecentForProfile(profileId)

    fun observeLast7DaysStats(profileId: Long? = null): Flow<List<DailyWatchStat>> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val startMs = cal.timeInMillis
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale.US)
        val source = if (profileId != null) {
            watchHistoryDao.observeSinceForProfile(profileId, startMs)
        } else {
            watchHistoryDao.observeSince(startMs)
        }

        return source.map { entries ->
            val secondsByDay = mutableMapOf<String, Int>()
            entries.forEach { entry ->
                val dayKey = keyFmt.format(Date(entry.watchedAt))
                secondsByDay[dayKey] = (secondsByDay[dayKey] ?: 0) + entry.secondsWatched
            }
            val result = mutableListOf<DailyWatchStat>()
            val cursor = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, -6)
            }
            repeat(7) { idx ->
                val date = cursor.time
                val key = keyFmt.format(date)
                val secs = secondsByDay[key] ?: 0
                val mins = if (secs > 0) ((secs + 59) / 60) else 0
                result.add(
                    DailyWatchStat(
                        dayLabel = if (idx == 6) "Today" else labelFmt.format(date),
                        minutesWatched = mins,
                        isToday = idx == 6
                    )
                )
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
            result
        }
    }

    val playlistSummaries: Flow<List<PlaylistSummary>> = combine(
        playlistDao.observeAll(),
        playlistDao.observeAllCrossRefs(),
        videoDao.observeAll()
    ) { playlists, refs, videos ->
        val videoMap = videos.associateBy { it.id }
        playlists.map { playlist ->
            val matching = refs.filter { it.playlistId == playlist.id }
                .sortedBy { it.sortOrder }
            val thumb = matching.firstNotNullOfOrNull { ref -> videoMap[ref.videoId]?.thumbnailUri }
            PlaylistSummary(
                playlist = playlist,
                videoCount = matching.size,
                previewThumbnail = thumb
            )
        }
    }

    suspend fun ensureDefaults() = withContext(Dispatchers.IO) {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(KiddoFlixDatabase.DEFAULT_CATEGORIES)
        }
        if (kidProfileDao.count() == 0) {
            kidProfileDao.insert(KiddoFlixDatabase.DEFAULT_PROFILE)
        }
    }

    suspend fun createProfile(
        name: String,
        avatarKey: String,
        colorKey: String,
        dailyLimitMinutes: Int
    ): Long = withContext(Dispatchers.IO) {
        kidProfileDao.insert(
            KidProfileEntity(
                name = name.trim().ifBlank { "Kid" },
                avatarKey = avatarKey,
                colorKey = colorKey,
                dailyLimitMinutes = dailyLimitMinutes.coerceIn(0, 240)
            )
        )
    }

    suspend fun updateProfile(profile: KidProfileEntity) = withContext(Dispatchers.IO) {
        kidProfileDao.update(
            profile.copy(
                name = profile.name.trim().ifBlank { "Kid" },
                dailyLimitMinutes = profile.dailyLimitMinutes.coerceIn(0, 240)
            )
        )
    }

    suspend fun deleteProfile(profile: KidProfileEntity) = withContext(Dispatchers.IO) {
        if (kidProfileDao.count() <= 1) return@withContext
        watchHistoryDao.clearForProfile(profile.id)
        kidProfileDao.delete(profile)
        onLibraryChanged()
    }

    suspend fun fetchYouTubePreview(rawUrl: String): Result<YouTubePreview> =
        oEmbedClient.fetchPreview(rawUrl)

    suspend fun saveYouTubeVideo(
        preview: YouTubePreview,
        customTitle: String?,
        categoryId: Long?,
        playlistIds: List<Long>
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = videoDao.findByYoutubeId(preview.videoId)
            val videoId = if (existing != null) {
                videoDao.update(
                    existing.copy(
                        title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: preview.title,
                        channelName = preview.channelName,
                        thumbnailUri = preview.thumbnailUrl,
                        categoryId = categoryId ?: existing.categoryId
                    )
                )
                existing.id
            } else {
                videoDao.insert(
                    VideoEntity(
                        title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: preview.title,
                        channelName = preview.channelName,
                        sourceType = SourceType.YOUTUBE.name,
                        sourceUrl = preview.canonicalUrl,
                        youtubeId = preview.videoId,
                        thumbnailUri = preview.thumbnailUrl,
                        categoryId = categoryId
                    )
                )
            }
            playlistIds.forEach { playlistId ->
                playlistDao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId, videoId))
            }
            onLibraryChanged()
            videoId
        }
    }

    suspend fun importLocalVideo(
        uri: Uri,
        customTitle: String?,
        categoryId: Long?,
        playlistIds: List<Long>
    ): Result<Long> = withContext(Dispatchers.IO) {
        localVideoImporter.persistReadPermission(uri)
        val metadataResult = localVideoImporter.inspectUri(uri)
        metadataResult.mapCatching { meta ->
            val videoId = videoDao.insert(
                VideoEntity(
                    title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: meta.title,
                    channelName = "Device Video",
                    sourceType = SourceType.LOCAL_SAF.name,
                    sourceUrl = uri.toString(),
                    localUri = uri.toString(),
                    thumbnailUri = meta.thumbnailPath,
                    durationMs = meta.durationMs,
                    fileSizeBytes = meta.fileSizeBytes,
                    categoryId = categoryId
                )
            )
            playlistIds.forEach { playlistId ->
                playlistDao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId, videoId))
            }
            onLibraryChanged()
            videoId
        }
    }

    fun isLocalVideoAccessible(video: VideoEntity): Boolean {
        if (video.parsedSourceType == SourceType.YOUTUBE) return true
        return localVideoImporter.isUriStillReadable(video.localUri)
    }

    suspend fun getVideoById(id: Long): VideoEntity? = videoDao.getById(id)

    fun observeVideoById(id: Long): Flow<VideoEntity?> = videoDao.observeById(id)

    fun observeVideosForPlaylist(playlistId: Long): Flow<List<VideoEntity>> =
        playlistDao.observeVideosForPlaylist(playlistId)

    fun observePlaylistIdsForVideo(videoId: Long): Flow<List<Long>> =
        playlistDao.observePlaylistIdsForVideo(videoId)

    suspend fun toggleFavorite(video: VideoEntity, profileId: Long = KiddoFlixDatabase.DEFAULT_PROFILE_ID) {
        withContext(Dispatchers.IO) {
            val existing = kidProfileDao.getVideoState(profileId, video.id)
            val nextFav = !(existing?.isFavorite ?: video.isFavorite)
            kidProfileDao.upsertVideoState(
                (existing ?: ProfileVideoStateEntity(profileId = profileId, videoId = video.id))
                    .copy(isFavorite = nextFav)
            )
            if (profileId == KiddoFlixDatabase.DEFAULT_PROFILE_ID) {
                videoDao.setFavorite(video.id, nextFav)
            }
            onLibraryChanged()
        }
    }

    suspend fun savePlaybackProgress(
        videoId: Long,
        positionMs: Long,
        durationMs: Long,
        profileId: Long = KiddoFlixDatabase.DEFAULT_PROFILE_ID
    ) {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val safePos = positionMs.coerceAtLeast(0L)
            val existing = kidProfileDao.getVideoState(profileId, videoId)
            kidProfileDao.upsertVideoState(
                (existing ?: ProfileVideoStateEntity(profileId = profileId, videoId = videoId))
                    .copy(lastPositionMs = safePos, lastWatchedAt = now)
            )
            videoDao.updatePlaybackProgress(
                videoId = videoId,
                positionMs = safePos,
                durationMs = durationMs.coerceAtLeast(0L),
                watchedAt = now
            )
        }
    }

    suspend fun startWatchSession(
        videoId: Long,
        profileId: Long = KiddoFlixDatabase.DEFAULT_PROFILE_ID
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = kidProfileDao.getVideoState(profileId, videoId)
        kidProfileDao.upsertVideoState(
            (existing ?: ProfileVideoStateEntity(profileId = profileId, videoId = videoId))
                .copy(
                    watchCount = (existing?.watchCount ?: 0) + 1,
                    lastWatchedAt = now
                )
        )
        videoDao.recordWatchStart(videoId, now)
        watchHistoryDao.insert(
            WatchHistoryEntity(
                videoId = videoId,
                watchedAt = now,
                profileId = profileId
            )
        )
    }

    suspend fun addWatchSeconds(historyEntryId: Long, seconds: Int) {
        if (historyEntryId > 0L && seconds > 0) {
            watchHistoryDao.addSeconds(historyEntryId, seconds)
        }
    }

    suspend fun clearWatchHistory(profileId: Long? = null) {
        if (profileId != null) {
            watchHistoryDao.clearForProfile(profileId)
        } else {
            watchHistoryDao.clearAll()
        }
    }

    suspend fun deleteVideo(video: VideoEntity) {
        videoDao.delete(video)
        onLibraryChanged()
    }

    suspend fun updateVideoCategory(video: VideoEntity, categoryId: Long?) {
        videoDao.update(video.copy(categoryId = categoryId))
        onLibraryChanged()
    }

    suspend fun updateVideoDetails(
        video: VideoEntity,
        newTitle: String,
        newCategoryId: Long?,
        playlistIds: List<Long>
    ) = withContext(Dispatchers.IO) {
        val cleanTitle = newTitle.trim().ifBlank { video.title }
        videoDao.update(video.copy(title = cleanTitle, categoryId = newCategoryId))
        playlistDao.removeAllPlaylistsForVideo(video.id)
        playlistIds.forEach { pid ->
            playlistDao.addVideoToPlaylist(PlaylistVideoCrossRef(pid, video.id))
        }
        onLibraryChanged()
    }

    suspend fun addCategory(name: String, iconKey: String, colorKey: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        categoryDao.insert(
            CategoryEntity(name = clean, iconKey = iconKey, colorKey = colorKey, sortOrder = 10)
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.update(category)
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        videoDao.clearCategory(category.id)
        categoryDao.delete(category)
    }

    suspend fun createPlaylist(name: String, description: String, colorKey: String): Long {
        return playlistDao.insert(
            PlaylistEntity(name = name.trim(), description = description.trim(), colorKey = colorKey)
        )
    }

    suspend fun updatePlaylist(playlist: PlaylistEntity) {
        playlistDao.update(playlist)
    }

    suspend fun deletePlaylist(playlist: PlaylistEntity) {
        playlistDao.delete(playlist)
    }

    suspend fun addVideoToPlaylist(playlistId: Long, videoId: Long) {
        playlistDao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId, videoId))
    }

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) {
        playlistDao.removeVideoFromPlaylist(playlistId, videoId)
    }

    private fun overlayProfileState(video: VideoEntity, state: ProfileVideoStateEntity?): VideoEntity {
        if (state == null) {
            return video.copy(
                isFavorite = false,
                lastPositionMs = 0L,
                watchCount = 0,
                lastWatchedAt = null
            )
        }
        return video.copy(
            isFavorite = state.isFavorite,
            lastPositionMs = state.lastPositionMs,
            watchCount = state.watchCount,
            lastWatchedAt = state.lastWatchedAt
        )
    }
}
