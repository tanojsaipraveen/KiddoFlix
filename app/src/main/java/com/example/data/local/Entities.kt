package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SourceType {
    YOUTUBE,
    LOCAL_SAF,
    DIRECT_DOWNLOAD
}

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorKey: String,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "videos",
    indices = [
        Index("category_id"),
        Index("source_type"),
        Index("is_favorite"),
        Index("last_watched_at")
    ]
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "channel_name") val channelName: String,
    @ColumnInfo(name = "source_type") val sourceType: String = SourceType.YOUTUBE.name,
    @ColumnInfo(name = "source_url") val sourceUrl: String,
    @ColumnInfo(name = "youtube_id") val youtubeId: String? = null,
    @ColumnInfo(name = "local_uri") val localUri: String? = null,
    @ColumnInfo(name = "thumbnail_uri") val thumbnailUri: String? = null,
    @ColumnInfo(name = "duration_ms") val durationMs: Long = 0L,
    @ColumnInfo(name = "file_size_bytes") val fileSizeBytes: Long = 0L,
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "last_position_ms") val lastPositionMs: Long = 0L,
    @ColumnInfo(name = "watch_count") val watchCount: Int = 0,
    @ColumnInfo(name = "added_at") val addedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_watched_at") val lastWatchedAt: Long? = null
) {
    val parsedSourceType: SourceType
        get() = runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.YOUTUBE)

    val isOfflineAvailable: Boolean
        get() = !localUri.isNullOrBlank() && parsedSourceType != SourceType.YOUTUBE

    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val colorKey: String = "blue",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_video_cross_ref",
    primaryKeys = ["playlist_id", "video_id"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlist_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlist_id"), Index("video_id")]
)
data class PlaylistVideoCrossRef(
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    @ColumnInfo(name = "video_id") val videoId: Long,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "added_at") val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "download_tasks",
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("video_id", unique = true), Index("status")]
)
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "video_id") val videoId: Long,
    @ColumnInfo(name = "source_url") val sourceUrl: String,
    @ColumnInfo(name = "target_path") val targetPath: String,
    val status: String = DownloadStatus.QUEUED.name,
    @ColumnInfo(name = "bytes_downloaded") val bytesDownloaded: Long = 0L,
    @ColumnInfo(name = "total_bytes") val totalBytes: Long = 0L,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    @ColumnInfo(name = "work_id") val workId: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
) {
    val parsedStatus: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED)

    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

@Entity(tableName = "kid_profiles")
data class KidProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "avatar_key") val avatarKey: String = "star",
    @ColumnInfo(name = "color_key") val colorKey: String = "blue",
    @ColumnInfo(name = "daily_limit_minutes") val dailyLimitMinutes: Int = 60,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "profile_video_state",
    primaryKeys = ["profile_id", "video_id"],
    foreignKeys = [
        ForeignKey(
            entity = KidProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profile_id"),
        Index("video_id"),
        Index("is_favorite"),
        Index("last_watched_at")
    ]
)
data class ProfileVideoStateEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    @ColumnInfo(name = "video_id") val videoId: Long,
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "last_position_ms") val lastPositionMs: Long = 0L,
    @ColumnInfo(name = "watch_count") val watchCount: Int = 0,
    @ColumnInfo(name = "last_watched_at") val lastWatchedAt: Long? = null
)

@Entity(
    tableName = "watch_history",
    foreignKeys = [
        ForeignKey(
            entity = VideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["video_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("video_id"), Index("watched_at"), Index("profile_id")]
)
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "video_id") val videoId: Long,
    @ColumnInfo(name = "watched_at") val watchedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "seconds_watched") val secondsWatched: Int = 0,
    @ColumnInfo(name = "profile_id") val profileId: Long = 1L
)

data class DownloadWithVideo(
    val task: DownloadTaskEntity,
    val video: VideoEntity
)

data class WatchHistoryWithVideo(
    val entryId: Long,
    val videoId: Long,
    val videoTitle: String,
    val channelName: String,
    val thumbnailUri: String?,
    val sourceType: String,
    val watchedAt: Long,
    val secondsWatched: Int
)

data class PlaylistSummary(
    val playlist: PlaylistEntity,
    val videoCount: Int,
    val previewThumbnail: String?
)
