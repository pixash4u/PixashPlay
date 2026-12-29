package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index(value = ["playlistId", "mediaUri"], unique = true)]
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long,
    val mediaId: Long,
    val mediaUri: String,
    val isVideo: Boolean,
    val title: String,
    val subtitle: String,
    val durationMs: Long,
    val albumArtUri: String?,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["mediaUri"], unique = true)]
)
data class FavoriteEntity(
    @PrimaryKey val mediaUri: String,
    val mediaId: Long,
    val isVideo: Boolean,
    val title: String,
    val subtitle: String,
    val durationMs: Long,
    val albumArtUri: String?,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey val mediaUri: String,
    val mediaId: Long,
    val isVideo: Boolean,
    val title: String,
    val subtitle: String,
    val durationMs: Long,
    val albumArtUri: String?,
    val lastPositionMs: Long,
    val lastPlayedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "picked_media")
data class PickedMediaEntity(
    @PrimaryKey val mediaUri: String,
    val mediaId: Long,
    val isVideo: Boolean,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtUri: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val formatLabel: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_metadata")
data class TrackMetadataEntity(
    @PrimaryKey val mediaUri: String,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val customArtUri: String? = null,
    val customDisplayName: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_preferences")
data class VideoPreferencesEntity(
    @PrimaryKey val mediaUri: String,
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: String = "FIT",
    val preferredAudioLanguage: String? = null,
    val preferredAudioLabel: String? = null,
    val preferredAudioGroupIndex: Int = -1,
    val preferredAudioTrackIndex: Int = -1,
    val preferredSubtitleLanguage: String? = null,
    val preferredSubtitleLabel: String? = null,
    val preferredSubtitleGroupIndex: Int = -1,
    val preferredSubtitleTrackIndex: Int = -1,
    val subtitlesDisabled: Boolean = false,
    val useCompatibilityEngine: Boolean = false,
    val useTolerantExtractor: Boolean = false,
    val videoEffectsJson: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "video_bookmarks",
    indices = [Index("mediaUri")]
)
data class VideoBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaUri: String,
    val label: String,
    val positionMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "network_sources")
data class NetworkSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val basePath: String = "/",
    val username: String = "",
    val password: String = "",
    val useTls: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_audio_session")
data class SavedAudioSessionEntity(
    @PrimaryKey val id: Int = 0,
    val currentMediaUri: String,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
    val playbackSpeed: Float,
    val sourceLabel: String,
    val queueJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "folder_preferences")
data class FolderPreferencesEntity(
    @PrimaryKey val folderPath: String,
    val customDisplayName: String? = null,
    val isHidden: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "video_damaged_ranges",
    indices = [Index("mediaUri")]
)
data class DamagedVideoRangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaUri: String,
    val startMs: Long,
    val endMs: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "cached_media",
    indices = [Index("isVideo")]
)
data class CachedMediaEntity(
    @PrimaryKey val uri: String,
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumArtUri: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderName: String,
    val folderPath: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val isVideo: Boolean,
    val formatLabel: String,
    val filePath: String,
    val displayName: String,
    val genre: String,
    val year: Int,
    val bitrateKbps: Int,
    val trackNumber: Int = 0
)

@Immutable
@Entity(tableName = "song_play_stats")
data class SongPlayStatsEntity(
    @PrimaryKey val mediaUri: String,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val totalListeningTimeMs: Long = 0L,
    val firstAddedAt: Long = 0L
)

@Immutable
@Entity(
    tableName = "song_play_events",
    indices = [
        Index("mediaUri"),
        Index("playedAt")
    ]
)
data class SongPlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaUri: String,
    val playedAt: Long,
    val durationListenedMs: Long = 0L
)

@Immutable
@Entity(
    tableName = "video_metadata",
    indices = [
        Index("tmdbCacheKey"),
        Index("manualSeriesName")
    ]
)
data class VideoMetadataEntity(
    @PrimaryKey val mediaUri: String,
    val manualClassification: String? = null,
    val manualSeriesName: String? = null,
    val manualSeason: Int? = null,
    val manualEpisode: Int? = null,
    val autoClassification: String = "OTHER",
    val cleanedTitle: String = "",
    val extractedYear: Int = 0,
    val parsedSeriesName: String? = null,
    val parsedSeason: Int? = null,
    val parsedEpisode: Int? = null,
    val tmdbCacheKey: String? = null,
    val tmdbId: Long = 0L,
    val tmdbMediaType: String? = null,
    val tmdbNoMatch: Boolean = false,
    val dontFetchTmdb: Boolean = false,
    val useVideoFrameOverride: Boolean = false,
    val autoThumbPath: String? = null,
    val autoThumbFingerprint: String = "",
    val tmdbLastAttemptAt: Long = 0L,
    val titleOverride: String? = null,
    val customTitle: String? = null,
    val audioLanguagesCsv: String = "",
    val subtitleLanguagesCsv: String = "",
    val tracksFileFingerprint: String = "",
    val tracksScannedAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "tmdb_cache",
    indices = [Index("tmdbId")]
)
data class TmdbCacheEntity(
    @PrimaryKey val cacheKey: String,
    val tmdbId: Long = 0L,
    val mediaType: String = "movie",
    val title: String = "",
    val year: Int = 0,
    val overview: String = "",
    val genres: String = "",
    val voteAverage: Float = 0f,
    val runtimeMinutes: Int = 0,
    val posterRemotePath: String? = null,
    val backdropRemotePath: String? = null,
    val posterLocalPath: String? = null,
    val posterLargeLocalPath: String? = null,
    val backdropLocalPath: String? = null,
    val noMatch: Boolean = false,
    val certification: String = "",
    val fetchedAt: Long = System.currentTimeMillis()
)

@Immutable
data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val itemCount: Int,
    val coverArtUri: String?
)

@Immutable
@Entity(
    tableName = "private_items",
    indices = [
        Index(value = ["mediaUri"], unique = true),
        Index(value = ["folderPath"]),
        Index(value = ["originalUri"])
    ]
)
data class PrivateItemEntity(
    @PrimaryKey val id: String,
    val mediaUri: String,
    val originalUri: String,
    val originalRelativePath: String = "",
    val originalFilePath: String = "",
    val storageMode: String = "HIDE_IN_APP",
    val isVideo: Boolean,
    val mediaId: Long = 0L,
    val title: String,
    val artist: String = "",
    val album: String = "",
    val displayName: String = "",
    val mimeType: String = "",
    val formatLabel: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val dateAddedSec: Long = 0L,
    val folderName: String = "",
    val folderPath: String = "",
    val privateThumbPath: String? = null,
    val lastPositionMs: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "private_folder_rules")
data class PrivateFolderRuleEntity(
    @PrimaryKey val folderPath: String,
    val id: String,
    val folderName: String,
    val storageMode: String = "HIDE_IN_APP",
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "online_posts_cache",
    primaryKeys = ["postId", "feedBucket"],
    indices = [
        Index(value = ["feedBucket", "createdAtMs"]),
        Index(value = ["ownerUid"])
    ]
)
data class OnlinePostCacheEntity(
    val postId: String,
    val feedBucket: String,
    val ownerUid: String,
    val ownerName: String,
    val showName: Boolean,
    val type: String,
    val title: String,
    val description: String = "",
    val sourceUrl: String,
    val playUrl: String,
    val provider: String,
    val visibility: String,
    val status: String,
    val thumbnailB64: String? = null,
    val durationMs: Long = 0L,
    val mimeType: String = "",
    val tagsCsv: String = "",
    val language: String = "",
    val reportCount: Int = 0,
    val rightsConfirmed: Boolean = true,
    val playCount: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val mediaUri: String,
    val title: String,
    val artist: String,
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null,
    val sourceName: String = "LRCLIB",
    val notFound: Boolean = false,
    val fetchedAtMs: Long = System.currentTimeMillis()
)
