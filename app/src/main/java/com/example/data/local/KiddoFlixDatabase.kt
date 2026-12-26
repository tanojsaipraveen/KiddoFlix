package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        VideoEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        DownloadTaskEntity::class,
        WatchHistoryEntity::class,
        KidProfileEntity::class,
        ProfileVideoStateEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KiddoFlixDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun videoDao(): VideoDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun downloadDao(): DownloadDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun kidProfileDao(): KidProfileDao

    companion object {
        const val DEFAULT_PROFILE_ID = 1L

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS kid_profiles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        avatar_key TEXT NOT NULL,
                        color_key TEXT NOT NULL,
                        daily_limit_minutes INTEGER NOT NULL,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO kid_profiles (id, name, avatar_key, color_key, daily_limit_minutes, created_at)
                    VALUES ($DEFAULT_PROFILE_ID, 'Kiddo', 'star', 'blue', 60, ${System.currentTimeMillis()})
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS profile_video_state (
                        profile_id INTEGER NOT NULL,
                        video_id INTEGER NOT NULL,
                        is_favorite INTEGER NOT NULL,
                        last_position_ms INTEGER NOT NULL,
                        watch_count INTEGER NOT NULL,
                        last_watched_at INTEGER,
                        PRIMARY KEY(profile_id, video_id),
                        FOREIGN KEY(profile_id) REFERENCES kid_profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(video_id) REFERENCES videos(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_profile_video_state_profile_id ON profile_video_state(profile_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_profile_video_state_video_id ON profile_video_state(video_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_profile_video_state_is_favorite ON profile_video_state(is_favorite)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_profile_video_state_last_watched_at ON profile_video_state(last_watched_at)")

                // Preserve existing favorites, resume position, and watch counts for default profile
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO profile_video_state (profile_id, video_id, is_favorite, last_position_ms, watch_count, last_watched_at)
                    SELECT $DEFAULT_PROFILE_ID, id, is_favorite, last_position_ms, watch_count, last_watched_at
                    FROM videos
                    WHERE is_favorite = 1 OR last_position_ms > 0 OR watch_count > 0 OR last_watched_at IS NOT NULL
                    """.trimIndent()
                )

                db.execSQL("ALTER TABLE watch_history ADD COLUMN profile_id INTEGER NOT NULL DEFAULT $DEFAULT_PROFILE_ID")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_watch_history_profile_id ON watch_history(profile_id)")
            }
        }

        @Volatile
        private var INSTANCE: KiddoFlixDatabase? = null

        fun getInstance(context: Context): KiddoFlixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KiddoFlixDatabase::class.java,
                    "kiddoflix.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(name = "Cartoons", iconKey = "cartoon", colorKey = "blue", sortOrder = 0),
            CategoryEntity(name = "Learning", iconKey = "learning", colorKey = "yellow", sortOrder = 1),
            CategoryEntity(name = "Rhymes", iconKey = "rhymes", colorKey = "coral", sortOrder = 2),
            CategoryEntity(name = "Stories", iconKey = "stories", colorKey = "lavender", sortOrder = 3),
            CategoryEntity(name = "Animals", iconKey = "animals", colorKey = "green", sortOrder = 4),
            CategoryEntity(name = "Music", iconKey = "music", colorKey = "mint", sortOrder = 5)
        )

        val DEFAULT_PROFILE = KidProfileEntity(
            id = DEFAULT_PROFILE_ID,
            name = "Kiddo",
            avatarKey = "star",
            colorKey = "blue",
            dailyLimitMinutes = 60
        )
    }
}
