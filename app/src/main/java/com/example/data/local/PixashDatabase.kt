package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        FavoriteEntity::class,
        PlaybackHistoryEntity::class,
        PickedMediaEntity::class,
        TrackMetadataEntity::class,
        VideoPreferencesEntity::class,
        VideoBookmarkEntity::class,
        NetworkSourceEntity::class,
        SavedAudioSessionEntity::class,
        FolderPreferencesEntity::class,
        DamagedVideoRangeEntity::class,
        CachedMediaEntity::class,
        SongPlayStatsEntity::class,
        SongPlayEventEntity::class,
        VideoMetadataEntity::class,
        TmdbCacheEntity::class,
        PrivateItemEntity::class,
        PrivateFolderRuleEntity::class,
        OnlinePostCacheEntity::class,
        LyricsCacheEntity::class
    ],
    version = 22,
    exportSchema = false
)
abstract class PixashDatabase : RoomDatabase() {
    abstract fun pixashDao(): PixashDao

    companion object {
        @Volatile
        private var INSTANCE: PixashDatabase? = null

        private const val LEGACY_TABLE_PREFIX = "tele" + "gram"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `picked_media` (
                        `mediaUri` TEXT NOT NULL,
                        `mediaId` INTEGER NOT NULL,
                        `isVideo` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `albumArtUri` TEXT,
                        `durationMs` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `dateAddedSec` INTEGER NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `folderPath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `formatLabel` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaUri`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_metadata` (
                        `mediaUri` TEXT NOT NULL,
                        `title` TEXT,
                        `artist` TEXT,
                        `album` TEXT,
                        `genre` TEXT,
                        `year` INTEGER,
                        `customArtUri` TEXT,
                        `customDisplayName` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaUri`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_preferences` (
                        `mediaUri` TEXT NOT NULL,
                        `playbackSpeed` REAL NOT NULL,
                        `aspectRatioMode` TEXT NOT NULL,
                        `preferredAudioLanguage` TEXT,
                        `preferredAudioLabel` TEXT,
                        `preferredAudioGroupIndex` INTEGER NOT NULL,
                        `preferredAudioTrackIndex` INTEGER NOT NULL,
                        `preferredSubtitleLanguage` TEXT,
                        `preferredSubtitleLabel` TEXT,
                        `preferredSubtitleGroupIndex` INTEGER NOT NULL,
                        `preferredSubtitleTrackIndex` INTEGER NOT NULL,
                        `subtitlesDisabled` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaUri`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_bookmarks_mediaUri` ON `video_bookmarks` (`mediaUri`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `network_sources` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `protocol` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `port` INTEGER NOT NULL,
                        `basePath` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `password` TEXT NOT NULL,
                        `useTls` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `video_preferences` ADD COLUMN `useCompatibilityEngine` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `video_preferences` ADD COLUMN `useTolerantExtractor` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_audio_session` (
                        `id` INTEGER NOT NULL,
                        `currentMediaUri` TEXT NOT NULL,
                        `currentIndex` INTEGER NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `shuffleEnabled` INTEGER NOT NULL,
                        `repeatMode` INTEGER NOT NULL,
                        `playbackSpeed` REAL NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `queueJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folder_preferences` (
                        `folderPath` TEXT NOT NULL,
                        `customDisplayName` TEXT,
                        `isHidden` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`folderPath`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_damaged_ranges` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `startMs` INTEGER NOT NULL,
                        `endMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_video_damaged_ranges_mediaUri` ON `video_damaged_ranges` (`mediaUri`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_media` (
                        `uri` TEXT NOT NULL,
                        `id` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `albumArtUri` TEXT,
                        `durationMs` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `dateAddedSec` INTEGER NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `folderPath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `isVideo` INTEGER NOT NULL,
                        `formatLabel` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `year` INTEGER NOT NULL,
                        `bitrateKbps` INTEGER NOT NULL,
                        PRIMARY KEY(`uri`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_media_isVideo` ON `cached_media` (`isVideo`)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val p = LEGACY_TABLE_PREFIX
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `${p}_channels` (
                        `chatId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `chatType` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL DEFAULT 0,
                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                        `avatarLocalPath` TEXT,
                        `avatarFileId` INTEGER NOT NULL DEFAULT 0,
                        `newFilesCount` INTEGER NOT NULL DEFAULT 0,
                        `hasUnseen` INTEGER NOT NULL DEFAULT 0,
                        `lastMessageDateSec` INTEGER NOT NULL DEFAULT 0,
                        `lastMediaTitle` TEXT,
                        `mediaCountCached` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`chatId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_channels_isPinned` ON `${p}_channels` (`isPinned`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_channels_lastMessageDateSec` ON `${p}_channels` (`lastMessageDateSec`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `${p}_media` (
                        `messageKey` TEXT NOT NULL,
                        `chatId` INTEGER NOT NULL,
                        `messageId` INTEGER NOT NULL,
                        `fileId` INTEGER NOT NULL,
                        `remoteUniqueId` TEXT NOT NULL DEFAULT '',
                        `title` TEXT NOT NULL,
                        `caption` TEXT NOT NULL DEFAULT '',
                        `fileName` TEXT NOT NULL DEFAULT '',
                        `mimeType` TEXT NOT NULL,
                        `isVideo` INTEGER NOT NULL,
                        `durationSec` INTEGER NOT NULL DEFAULT 0,
                        `sizeBytes` INTEGER NOT NULL DEFAULT 0,
                        `dateSec` INTEGER NOT NULL DEFAULT 0,
                        `width` INTEGER NOT NULL DEFAULT 0,
                        `height` INTEGER NOT NULL DEFAULT 0,
                        `thumbnailPath` TEXT,
                        `thumbnailFileId` INTEGER NOT NULL DEFAULT 0,
                        `miniThumbnailBase64` TEXT,
                        `localFilePath` TEXT,
                        `isDownloaded` INTEGER NOT NULL DEFAULT 0,
                        `channelTitle` TEXT NOT NULL DEFAULT '',
                        PRIMARY KEY(`messageKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_media_chatId` ON `${p}_media` (`chatId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_media_dateSec` ON `${p}_media` (`dateSec`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_media_chatId_dateSec` ON `${p}_media` (`chatId`, `dateSec`)"
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val p = LEGACY_TABLE_PREFIX
                db.execSQL("ALTER TABLE `${p}_media` ADD COLUMN `isOfflinePinned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `${p}_media` ADD COLUMN `downloadedBytes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `${p}_media` ADD COLUMN `lastAccessedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val p = LEGACY_TABLE_PREFIX
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `${p}_played_items` (
                        `messageKey` TEXT NOT NULL,
                        `chatId` INTEGER NOT NULL,
                        `messageId` INTEGER NOT NULL,
                        `fileId` INTEGER NOT NULL DEFAULT 0,
                        `title` TEXT NOT NULL,
                        `caption` TEXT NOT NULL DEFAULT '',
                        `fileName` TEXT NOT NULL DEFAULT '',
                        `isVideo` INTEGER NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `formatLabel` TEXT NOT NULL DEFAULT '',
                        `durationSec` INTEGER NOT NULL DEFAULT 0,
                        `sizeBytes` INTEGER NOT NULL DEFAULT 0,
                        `dateSec` INTEGER NOT NULL DEFAULT 0,
                        `channelTitle` TEXT NOT NULL DEFAULT '',
                        `thumbnailPath` TEXT,
                        `miniThumbnailBase64` TEXT,
                        `lastPlayedAt` INTEGER NOT NULL DEFAULT 0,
                        `playCount` INTEGER NOT NULL DEFAULT 1,
                        `lastPositionMs` INTEGER NOT NULL DEFAULT 0,
                        `addedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`messageKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_played_items_isVideo_lastPlayedAt` ON `${p}_played_items` (`isVideo`, `lastPlayedAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_${p}_played_items_chatId` ON `${p}_played_items` (`chatId`)"
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val p = LEGACY_TABLE_PREFIX
                db.execSQL(
                    "ALTER TABLE `${p}_media` ADD COLUMN `downloadLocation` TEXT NOT NULL DEFAULT 'APP_STORAGE'"
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val p = LEGACY_TABLE_PREFIX
                db.execSQL("DROP TABLE IF EXISTS `${p}_played_items`")
                db.execSQL("DROP TABLE IF EXISTS `${p}_media`")
                db.execSQL("DROP TABLE IF EXISTS `${p}_channels`")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `cached_media` ADD COLUMN `trackNumber` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `song_play_stats` (
                        `mediaUri` TEXT NOT NULL,
                        `playCount` INTEGER NOT NULL DEFAULT 0,
                        `lastPlayedAt` INTEGER NOT NULL DEFAULT 0,
                        `totalListeningTimeMs` INTEGER NOT NULL DEFAULT 0,
                        `firstAddedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`mediaUri`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `song_play_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `playedAt` INTEGER NOT NULL,
                        `durationListenedMs` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_play_events_mediaUri` ON `song_play_events` (`mediaUri`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_play_events_playedAt` ON `song_play_events` (`playedAt`)"
                )
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_metadata` (
                        `mediaUri` TEXT NOT NULL,
                        `manualClassification` TEXT,
                        `manualSeriesName` TEXT,
                        `manualSeason` INTEGER,
                        `manualEpisode` INTEGER,
                        `autoClassification` TEXT NOT NULL DEFAULT 'OTHER',
                        `cleanedTitle` TEXT NOT NULL DEFAULT '',
                        `extractedYear` INTEGER NOT NULL DEFAULT 0,
                        `parsedSeriesName` TEXT,
                        `parsedSeason` INTEGER,
                        `parsedEpisode` INTEGER,
                        `tmdbCacheKey` TEXT,
                        `tmdbId` INTEGER NOT NULL DEFAULT 0,
                        `tmdbMediaType` TEXT,
                        `tmdbNoMatch` INTEGER NOT NULL DEFAULT 0,
                        `dontFetchTmdb` INTEGER NOT NULL DEFAULT 0,
                        `useVideoFrameOverride` INTEGER NOT NULL DEFAULT 0,
                        `autoThumbPath` TEXT,
                        `autoThumbFingerprint` TEXT NOT NULL DEFAULT '',
                        `tmdbLastAttemptAt` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`mediaUri`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_video_metadata_tmdbCacheKey` ON `video_metadata` (`tmdbCacheKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_video_metadata_manualSeriesName` ON `video_metadata` (`manualSeriesName`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tmdb_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `tmdbId` INTEGER NOT NULL DEFAULT 0,
                        `mediaType` TEXT NOT NULL DEFAULT 'movie',
                        `title` TEXT NOT NULL DEFAULT '',
                        `year` INTEGER NOT NULL DEFAULT 0,
                        `overview` TEXT NOT NULL DEFAULT '',
                        `genres` TEXT NOT NULL DEFAULT '',
                        `voteAverage` REAL NOT NULL DEFAULT 0.0,
                        `runtimeMinutes` INTEGER NOT NULL DEFAULT 0,
                        `posterRemotePath` TEXT,
                        `backdropRemotePath` TEXT,
                        `posterLocalPath` TEXT,
                        `posterLargeLocalPath` TEXT,
                        `backdropLocalPath` TEXT,
                        `noMatch` INTEGER NOT NULL DEFAULT 0,
                        `fetchedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_tmdb_cache_tmdbId` ON `tmdb_cache` (`tmdbId`)"
                )
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `video_metadata` ADD COLUMN `titleOverride` TEXT")
                db.execSQL("ALTER TABLE `video_metadata` ADD COLUMN `customTitle` TEXT")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `video_metadata` ADD COLUMN `audioLanguagesCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `video_metadata` ADD COLUMN `subtitleLanguagesCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `video_metadata` ADD COLUMN `tracksFileFingerprint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `video_metadata` ADD COLUMN `tracksScannedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tmdb_cache` ADD COLUMN `certification` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `video_preferences` ADD COLUMN `videoEffectsJson` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `private_items` (
                        `id` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `originalUri` TEXT NOT NULL,
                        `originalRelativePath` TEXT NOT NULL DEFAULT '',
                        `originalFilePath` TEXT NOT NULL DEFAULT '',
                        `storageMode` TEXT NOT NULL DEFAULT 'HIDE_IN_APP',
                        `isVideo` INTEGER NOT NULL,
                        `mediaId` INTEGER NOT NULL DEFAULT 0,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL DEFAULT '',
                        `album` TEXT NOT NULL DEFAULT '',
                        `displayName` TEXT NOT NULL DEFAULT '',
                        `mimeType` TEXT NOT NULL DEFAULT '',
                        `formatLabel` TEXT NOT NULL DEFAULT '',
                        `durationMs` INTEGER NOT NULL DEFAULT 0,
                        `sizeBytes` INTEGER NOT NULL DEFAULT 0,
                        `width` INTEGER NOT NULL DEFAULT 0,
                        `height` INTEGER NOT NULL DEFAULT 0,
                        `dateAddedSec` INTEGER NOT NULL DEFAULT 0,
                        `folderName` TEXT NOT NULL DEFAULT '',
                        `folderPath` TEXT NOT NULL DEFAULT '',
                        `privateThumbPath` TEXT,
                        `lastPositionMs` INTEGER NOT NULL DEFAULT 0,
                        `addedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_private_items_mediaUri` ON `private_items` (`mediaUri`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_private_items_folderPath` ON `private_items` (`folderPath`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_private_items_originalUri` ON `private_items` (`originalUri`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `private_folder_rules` (
                        `folderPath` TEXT NOT NULL,
                        `id` TEXT NOT NULL,
                        `folderName` TEXT NOT NULL,
                        `storageMode` TEXT NOT NULL DEFAULT 'HIDE_IN_APP',
                        `createdAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`folderPath`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `online_posts_cache` (
                        `postId` TEXT NOT NULL,
                        `feedBucket` TEXT NOT NULL,
                        `ownerUid` TEXT NOT NULL,
                        `ownerName` TEXT NOT NULL,
                        `showName` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL DEFAULT '',
                        `sourceUrl` TEXT NOT NULL,
                        `playUrl` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `visibility` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `thumbnailB64` TEXT,
                        `durationMs` INTEGER NOT NULL DEFAULT 0,
                        `mimeType` TEXT NOT NULL DEFAULT '',
                        `tagsCsv` TEXT NOT NULL DEFAULT '',
                        `language` TEXT NOT NULL DEFAULT '',
                        `reportCount` INTEGER NOT NULL DEFAULT 0,
                        `rightsConfirmed` INTEGER NOT NULL DEFAULT 1,
                        `playCount` INTEGER NOT NULL DEFAULT 0,
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `cachedAtMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`postId`, `feedBucket`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_online_posts_cache_feedBucket_createdAtMs` ON `online_posts_cache` (`feedBucket`, `createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_online_posts_cache_ownerUid` ON `online_posts_cache` (`ownerUid`)"
                )
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                        `mediaUri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `syncedLyrics` TEXT,
                        `plainLyrics` TEXT,
                        `sourceName` TEXT NOT NULL,
                        `notFound` INTEGER NOT NULL,
                        `fetchedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaUri`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PixashDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PixashDatabase::class.java,
                    "pixash_media.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18,
                        MIGRATION_18_19,
                        MIGRATION_19_20,
                        MIGRATION_20_21,
                        MIGRATION_21_22
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
