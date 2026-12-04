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
    val bitrateKbps: Int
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
    tableName = "telegram_channels",
    indices = [Index("isPinned"), Index("lastMessageDateSec")]
)
data class TelegramChannelEntity(
    @PrimaryKey val chatId: Long,
    val title: String,
    val chatType: String, // "CHANNEL", "GROUP", "SAVED"
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val avatarLocalPath: String? = null,
    val avatarFileId: Int = 0,
    val newFilesCount: Int = 0,
    val hasUnseen: Boolean = false,
    val lastMessageDateSec: Long = 0L,
    val lastMediaTitle: String? = null,
    val mediaCountCached: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "telegram_media",
    indices = [
        Index("chatId"),
        Index("dateSec"),
        Index(value = ["chatId", "dateSec"])
    ]
)
data class TelegramMediaEntity(
    @PrimaryKey val messageKey: String, // "${chatId}_${messageId}"
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val remoteUniqueId: String = "",
    val title: String,
    val caption: String = "",
    val fileName: String = "",
    val mimeType: String,
    val isVideo: Boolean,
    val durationSec: Int = 0,
    val sizeBytes: Long = 0L,
    val dateSec: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val thumbnailPath: String? = null,
    val thumbnailFileId: Int = 0,
    val miniThumbnailBase64: String? = null,
    val localFilePath: String? = null,
    val isDownloaded: Boolean = false,
    val channelTitle: String = "",
    val isOfflinePinned: Boolean = false,
    val downloadedBytes: Long = 0L,
    val lastAccessedAt: Long = 0L
)

@Immutable
@Entity(
    tableName = "telegram_played_items",
    indices = [
        Index(value = ["isVideo", "lastPlayedAt"]),
        Index(value = ["chatId"])
    ]
)
data class TelegramPlayedItemEntity(
    @PrimaryKey val messageKey: String, // "${chatId}_${messageId}"
    val chatId: Long,
    val messageId: Long,
    val fileId: Int = 0,
    val title: String,
    val caption: String = "",
    val fileName: String = "",
    val isVideo: Boolean,
    val mimeType: String,
    val formatLabel: String = "",
    val durationSec: Int = 0,
    val sizeBytes: Long = 0L,
    val dateSec: Long = 0L,
    val channelTitle: String = "",
    val thumbnailPath: String? = null,
    val miniThumbnailBase64: String? = null,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 1,
    val lastPositionMs: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

