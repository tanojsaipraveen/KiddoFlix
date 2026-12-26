package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)
}

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY added_at DESC")
    fun observeAll(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos ORDER BY added_at DESC LIMIT 50")
    fun getAllSync(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE is_favorite = 1 ORDER BY added_at DESC")
    fun observeFavorites(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE last_watched_at IS NOT NULL ORDER BY last_watched_at DESC LIMIT 12")
    fun observeContinueWatching(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos ORDER BY added_at DESC LIMIT 12")
    fun observeRecentlyAdded(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE category_id = :categoryId ORDER BY added_at DESC")
    fun observeByCategory(categoryId: Long): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE local_uri IS NOT NULL AND local_uri != '' AND source_type != 'YOUTUBE' ORDER BY added_at DESC")
    fun observeOfflineVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VideoEntity?

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VideoEntity?>

    @Query("SELECT * FROM videos WHERE youtube_id = :youtubeId LIMIT 1")
    suspend fun findByYoutubeId(youtubeId: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(video: VideoEntity): Long

    @Update
    suspend fun update(video: VideoEntity)

    @Query("UPDATE videos SET is_favorite = :favorite WHERE id = :videoId")
    suspend fun setFavorite(videoId: Long, favorite: Boolean)

    @Query("UPDATE videos SET last_position_ms = :positionMs, duration_ms = CASE WHEN :durationMs > 0 THEN :durationMs ELSE duration_ms END, last_watched_at = :watchedAt WHERE id = :videoId")
    suspend fun updatePlaybackProgress(videoId: Long, positionMs: Long, durationMs: Long, watchedAt: Long)

    @Query("UPDATE videos SET watch_count = watch_count + 1, last_watched_at = :watchedAt WHERE id = :videoId")
    suspend fun recordWatchStart(videoId: Long, watchedAt: Long)

    @Query("UPDATE videos SET local_uri = :localUri, file_size_bytes = :sizeBytes, duration_ms = CASE WHEN :durationMs > 0 THEN :durationMs ELSE duration_ms END, thumbnail_uri = CASE WHEN :thumbnailUri IS NOT NULL THEN :thumbnailUri ELSE thumbnail_uri END WHERE id = :videoId")
    suspend fun attachDownloadedFile(videoId: Long, localUri: String, sizeBytes: Long, durationMs: Long, thumbnailUri: String?)

    @Query("UPDATE videos SET category_id = NULL WHERE category_id = :categoryId")
    suspend fun clearCategory(categoryId: Long)

    @Delete
    suspend fun delete(video: VideoEntity)

    @Query("DELETE FROM videos WHERE id = :videoId")
    suspend fun deleteById(videoId: Long)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY created_at DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query(
        """
        SELECT v.* FROM videos v
        INNER JOIN playlist_video_cross_ref ref ON ref.video_id = v.id
        WHERE ref.playlist_id = :playlistId
        ORDER BY ref.sort_order ASC, ref.added_at DESC
        """
    )
    fun observeVideosForPlaylist(playlistId: Long): Flow<List<VideoEntity>>

    @Query("SELECT * FROM playlist_video_cross_ref")
    fun observeAllCrossRefs(): Flow<List<PlaylistVideoCrossRef>>

    @Query("SELECT playlist_id FROM playlist_video_cross_ref WHERE video_id = :videoId")
    fun observePlaylistIdsForVideo(videoId: Long): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Delete
    suspend fun delete(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addVideoToPlaylist(crossRef: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_video_cross_ref WHERE playlist_id = :playlistId AND video_id = :videoId")
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long)

    @Query("DELETE FROM playlist_video_cross_ref WHERE video_id = :videoId")
    suspend fun removeAllPlaylistsForVideo(videoId: Long)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_tasks ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE video_id = :videoId LIMIT 1")
    suspend fun getByVideoId(videoId: Long): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getById(taskId: Long): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: DownloadTaskEntity): Long

    @Query(
        """
        UPDATE download_tasks
        SET status = :status, bytes_downloaded = :bytesDownloaded, total_bytes = :totalBytes,
            error_message = :errorMessage, updated_at = :updatedAt
        WHERE id = :taskId
        """
    )
    suspend fun updateProgress(
        taskId: Long,
        status: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        errorMessage: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE download_tasks SET work_id = :workId, status = :status, error_message = NULL, updated_at = :updatedAt WHERE id = :taskId")
    suspend fun updateWorkIdAndStatus(
        taskId: Long,
        workId: String?,
        status: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM download_tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)
}

@Dao
interface WatchHistoryDao {
    @Query(
        """
        SELECT h.id AS entryId, h.video_id AS videoId, v.title AS videoTitle,
               v.channel_name AS channelName, v.thumbnail_uri AS thumbnailUri,
               v.source_type AS sourceType, h.watched_at AS watchedAt,
               h.seconds_watched AS secondsWatched
        FROM watch_history h
        INNER JOIN videos v ON v.id = h.video_id
        ORDER BY h.watched_at DESC
        LIMIT 50
        """
    )
    fun observeRecent(): Flow<List<WatchHistoryWithVideo>>

    @Query(
        """
        SELECT h.id AS entryId, h.video_id AS videoId, v.title AS videoTitle,
               v.channel_name AS channelName, v.thumbnail_uri AS thumbnailUri,
               v.source_type AS sourceType, h.watched_at AS watchedAt,
               h.seconds_watched AS secondsWatched
        FROM watch_history h
        INNER JOIN videos v ON v.id = h.video_id
        WHERE h.profile_id = :profileId
        ORDER BY h.watched_at DESC
        LIMIT 50
        """
    )
    fun observeRecentForProfile(profileId: Long): Flow<List<WatchHistoryWithVideo>>

    @Insert
    suspend fun insert(entry: WatchHistoryEntity): Long

    @Query("UPDATE watch_history SET seconds_watched = seconds_watched + :additionalSeconds, watched_at = :timestamp WHERE id = :entryId")
    suspend fun addSeconds(entryId: Long, additionalSeconds: Int, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM watch_history WHERE watched_at >= :sinceMs ORDER BY watched_at ASC")
    fun observeSince(sinceMs: Long): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE profile_id = :profileId AND watched_at >= :sinceMs ORDER BY watched_at ASC")
    fun observeSinceForProfile(profileId: Long, sinceMs: Long): Flow<List<WatchHistoryEntity>>

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()

    @Query("DELETE FROM watch_history WHERE profile_id = :profileId")
    suspend fun clearForProfile(profileId: Long)
}

@Dao
interface KidProfileDao {
    @Query("SELECT * FROM kid_profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<KidProfileEntity>>

    @Query("SELECT * FROM kid_profiles ORDER BY id ASC")
    suspend fun getAll(): List<KidProfileEntity>

    @Query("SELECT COUNT(*) FROM kid_profiles")
    suspend fun count(): Int

    @Query("SELECT * FROM kid_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): KidProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: KidProfileEntity): Long

    @Update
    suspend fun update(profile: KidProfileEntity)

    @Delete
    suspend fun delete(profile: KidProfileEntity)

    @Query("SELECT * FROM profile_video_state WHERE profile_id = :profileId")
    fun observeVideoStates(profileId: Long): Flow<List<ProfileVideoStateEntity>>

    @Query("SELECT * FROM profile_video_state WHERE profile_id = :profileId AND video_id = :videoId LIMIT 1")
    suspend fun getVideoState(profileId: Long, videoId: Long): ProfileVideoStateEntity?

    @Query(
        """
        SELECT v.* FROM videos v
        INNER JOIN profile_video_state s ON s.video_id = v.id
        WHERE s.profile_id = :profileId AND s.is_favorite = 1
        ORDER BY v.added_at DESC
        LIMIT 50
        """
    )
    fun getFavoriteVideosSync(profileId: Long): List<VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoState(state: ProfileVideoStateEntity)
}
