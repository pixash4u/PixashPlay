package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PixashDao {

    // Playlists
    @Query(
        """
        SELECT p.id, p.name, p.createdAt, p.updatedAt,
               COUNT(pi.id) AS itemCount,
               (SELECT albumArtUri FROM playlist_items WHERE playlistId = p.id ORDER BY addedAt DESC LIMIT 1) AS coverArtUri
        FROM playlists p
        LEFT JOIN playlist_items pi ON p.id = pi.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAt DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylistById(playlistId: Long): Flow<PlaylistEntity?>

    // Playlist Items
    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY addedAt ASC")
    fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity)

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaUri = :mediaUri")
    suspend fun removePlaylistItem(playlistId: Long, mediaUri: String)

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT mediaUri FROM favorites")
    fun observeFavoriteUris(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaUri = :mediaUri")
    suspend fun deleteFavorite(mediaUri: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaUri = :mediaUri)")
    suspend fun isFavorite(mediaUri: String): Boolean

    // Playback History & Resume Position
    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT 25")
    fun observeRecentHistory(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC")
    fun observeAllHistory(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT lastPositionMs FROM playback_history WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getLastPosition(mediaUri: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(history: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history WHERE mediaUri = :mediaUri")
    suspend fun deleteHistory(mediaUri: String)

    @Query("DELETE FROM playback_history")
    suspend fun clearAllHistory()

    // Persisted SAF Picked Media
    @Query("SELECT * FROM picked_media ORDER BY addedAt DESC")
    fun observePickedMedia(): Flow<List<PickedMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPickedMedia(item: PickedMediaEntity)

    @Query("DELETE FROM picked_media WHERE mediaUri = :mediaUri")
    suspend fun deletePickedMedia(mediaUri: String)

    @Query("DELETE FROM playlist_items WHERE mediaUri = :mediaUri")
    suspend fun deletePlaylistItemsByUri(mediaUri: String)

    // Edited Track Metadata & Custom Album Art
    @Query("SELECT * FROM track_metadata")
    fun observeAllTrackMetadata(): Flow<List<TrackMetadataEntity>>

    @Query("SELECT * FROM track_metadata WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getTrackMetadata(mediaUri: String): TrackMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMetadata(metadata: TrackMetadataEntity)

    @Query("DELETE FROM track_metadata WHERE mediaUri = :mediaUri")
    suspend fun deleteTrackMetadata(mediaUri: String)

    // Per-Video Preferences (audio/sub track, speed, aspect ratio)
    @Query("SELECT * FROM video_preferences WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getVideoPreferences(mediaUri: String): VideoPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoPreferences(prefs: VideoPreferencesEntity)

    @Query("DELETE FROM video_preferences WHERE mediaUri = :mediaUri")
    suspend fun deleteVideoPreferences(mediaUri: String)

    // Video Bookmarks
    @Query("SELECT * FROM video_bookmarks WHERE mediaUri = :mediaUri ORDER BY positionMs ASC")
    fun observeBookmarksForMedia(mediaUri: String): Flow<List<VideoBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: VideoBookmarkEntity): Long

    @Query("DELETE FROM video_bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)

    @Query("DELETE FROM video_bookmarks WHERE mediaUri = :mediaUri")
    suspend fun deleteBookmarksForMedia(mediaUri: String)

    @Query(
        """
        SELECT * FROM playback_history
        WHERE isVideo = 1
          AND lastPositionMs > 1000
          AND (durationMs <= 0 OR lastPositionMs < durationMs - 4000)
        ORDER BY lastPlayedAt DESC
        LIMIT 5
        """
    )
    fun observeContinueWatchingVideos(): Flow<List<PlaybackHistoryEntity>>

    // Saved Audio Session (single-row persistent audio queue & position)
    @Query("SELECT * FROM saved_audio_session WHERE id = 0 LIMIT 1")
    suspend fun getSavedAudioSession(): SavedAudioSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedAudioSession(session: SavedAudioSessionEntity)

    @Query("DELETE FROM saved_audio_session")
    suspend fun clearSavedAudioSession()

    // Network Sources (SMB / FTP / WebDAV)
    @Query("SELECT * FROM network_sources ORDER BY createdAt DESC")
    fun observeNetworkSources(): Flow<List<NetworkSourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNetworkSource(source: NetworkSourceEntity): Long

    @Query("DELETE FROM network_sources WHERE id = :id")
    suspend fun deleteNetworkSourceById(id: Long)

    // Folder Preferences (rename display name & hide folders)
    @Query("SELECT * FROM folder_preferences")
    fun observeAllFolderPreferences(): Flow<List<FolderPreferencesEntity>>

    @Query("SELECT * FROM folder_preferences WHERE isHidden = 1 ORDER BY updatedAt DESC")
    fun observeHiddenFolders(): Flow<List<FolderPreferencesEntity>>

    @Query("SELECT * FROM folder_preferences WHERE folderPath = :folderPath LIMIT 1")
    suspend fun getFolderPreference(folderPath: String): FolderPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolderPreference(pref: FolderPreferencesEntity)

    @Query("UPDATE folder_preferences SET isHidden = 0, updatedAt = :updatedAt WHERE folderPath = :folderPath")
    suspend fun unhideFolder(folderPath: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM folder_preferences WHERE folderPath = :folderPath")
    suspend fun deleteFolderPreference(folderPath: String)

    // Damaged Video Position Ranges
    @Query("SELECT * FROM video_damaged_ranges WHERE mediaUri = :mediaUri ORDER BY startMs ASC")
    suspend fun getDamagedRangesForMedia(mediaUri: String): List<DamagedVideoRangeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDamagedRange(range: DamagedVideoRangeEntity): Long

    @Query("DELETE FROM video_damaged_ranges WHERE mediaUri = :mediaUri")
    suspend fun deleteDamagedRangesForMedia(mediaUri: String)

    // Startup Library Media Cache
    @Query("SELECT * FROM cached_media WHERE isVideo = 0 ORDER BY dateAddedSec DESC, id DESC")
    fun observeCachedSongs(): Flow<List<CachedMediaEntity>>

    @Query("SELECT * FROM cached_media WHERE isVideo = 1 ORDER BY dateAddedSec DESC, id DESC")
    fun observeCachedVideos(): Flow<List<CachedMediaEntity>>

    @Query("SELECT * FROM cached_media WHERE isVideo = 0 ORDER BY dateAddedSec DESC, id DESC")
    suspend fun getCachedSongsSnapshot(): List<CachedMediaEntity>

    @Query("SELECT * FROM cached_media WHERE isVideo = 1 ORDER BY dateAddedSec DESC, id DESC")
    suspend fun getCachedVideosSnapshot(): List<CachedMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedMedia(items: List<CachedMediaEntity>)

    @Query("DELETE FROM cached_media WHERE isVideo = :isVideo")
    suspend fun deleteCachedMediaByType(isVideo: Boolean)

    @Query("DELETE FROM cached_media WHERE isVideo = :isVideo AND uri IN (:uris)")
    suspend fun deleteCachedMediaByUris(isVideo: Boolean, uris: List<String>)

    @Transaction
    suspend fun replaceCachedSongs(items: List<CachedMediaEntity>) {
        deleteCachedMediaByType(false)
        if (items.isNotEmpty()) insertCachedMedia(items)
    }

    @Transaction
    suspend fun replaceCachedVideos(items: List<CachedMediaEntity>) {
        deleteCachedMediaByType(true)
        if (items.isNotEmpty()) insertCachedMedia(items)
    }

    @Transaction
    suspend fun applyCachedMediaDiff(
        isVideo: Boolean,
        toDeleteUris: List<String>,
        toUpsert: List<CachedMediaEntity>
    ) {
        if (toDeleteUris.isNotEmpty()) {
            toDeleteUris.chunked(500).forEach { chunk ->
                deleteCachedMediaByUris(isVideo, chunk)
            }
        }
        if (toUpsert.isNotEmpty()) {
            toUpsert.chunked(500).forEach { chunk ->
                insertCachedMedia(chunk)
            }
        }
    }

    @Query("DELETE FROM cached_media WHERE uri = :mediaUri")
    suspend fun deleteCachedMediaByUri(mediaUri: String)

    @Query("DELETE FROM cached_media")
    suspend fun clearCachedMedia()

    // Telegram Channels & Media Cache
    @Query(
        """
        SELECT * FROM telegram_channels
        ORDER BY isPinned DESC, isFavorite DESC, hasUnseen DESC, lastMessageDateSec DESC, title ASC
        """
    )
    fun observeTelegramChannels(): Flow<List<TelegramChannelEntity>>

    @Query("SELECT * FROM telegram_channels")
    suspend fun getTelegramChannelsSnapshot(): List<TelegramChannelEntity>

    @Query("SELECT * FROM telegram_channels WHERE chatId = :chatId LIMIT 1")
    suspend fun getTelegramChannel(chatId: Long): TelegramChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTelegramChannels(channels: List<TelegramChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTelegramChannel(channel: TelegramChannelEntity)

    @Query("UPDATE telegram_channels SET isPinned = :pinned, isFavorite = :pinned WHERE chatId = :chatId")
    suspend fun setTelegramChannelPinned(chatId: Long, pinned: Boolean)

    @Query("UPDATE telegram_channels SET newFilesCount = 0, hasUnseen = 0 WHERE chatId = :chatId")
    suspend fun clearTelegramChannelUnseen(chatId: Long)

    @Query("UPDATE telegram_channels SET avatarLocalPath = :path WHERE chatId = :chatId")
    suspend fun updateTelegramChannelAvatarPath(chatId: Long, path: String)

    @Query("SELECT * FROM telegram_media WHERE chatId = :chatId ORDER BY dateSec DESC, messageId DESC")
    fun observeTelegramMediaForChat(chatId: Long): Flow<List<TelegramMediaEntity>>

    @Query("SELECT * FROM telegram_media ORDER BY dateSec DESC, messageId DESC")
    fun observeAllTelegramMedia(): Flow<List<TelegramMediaEntity>>

    @Query("SELECT MAX(messageId) FROM telegram_media WHERE chatId = :chatId")
    suspend fun getLatestTelegramMessageId(chatId: Long): Long?

    @Query("SELECT COUNT(*) FROM telegram_media WHERE chatId = :chatId")
    suspend fun getTelegramMediaCount(chatId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTelegramMedia(items: List<TelegramMediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTelegramMediaItem(item: TelegramMediaEntity)

    @Query("DELETE FROM telegram_media WHERE chatId = :chatId AND messageId IN (:messageIds)")
    suspend fun deleteTelegramMessages(chatId: Long, messageIds: List<Long>)

    @Query("UPDATE telegram_media SET thumbnailPath = :path WHERE thumbnailFileId = :fileId")
    suspend fun updateTelegramThumbnailPathByFileId(fileId: Int, path: String)

    @Query("UPDATE telegram_media SET localFilePath = :path, isDownloaded = :completed WHERE fileId = :fileId")
    suspend fun updateTelegramMediaLocalFileByFileId(fileId: Int, path: String, completed: Boolean)

    @Query("SELECT * FROM telegram_media WHERE messageKey = :messageKey LIMIT 1")
    suspend fun getTelegramMediaByKey(messageKey: String): TelegramMediaEntity?

    @Query("SELECT * FROM telegram_media WHERE fileId = :fileId LIMIT 1")
    suspend fun getTelegramMediaByFileId(fileId: Int): TelegramMediaEntity?

    @Query("SELECT * FROM telegram_media WHERE chatId = :chatId AND messageId = :messageId LIMIT 1")
    suspend fun getTelegramMediaByMessage(chatId: Long, messageId: Long): TelegramMediaEntity?

    @Query("SELECT * FROM telegram_media WHERE isOfflinePinned = 1 OR isDownloaded = 1 ORDER BY lastAccessedAt DESC, dateSec DESC")
    fun observeTelegramOfflineAndDownloaded(): Flow<List<TelegramMediaEntity>>

    @Query("SELECT * FROM telegram_media WHERE isOfflinePinned = 1 ORDER BY lastAccessedAt DESC, dateSec DESC")
    fun observeTelegramOfflinePinned(): Flow<List<TelegramMediaEntity>>

    @Query("UPDATE telegram_media SET isOfflinePinned = :pinned, lastAccessedAt = :accessedAt WHERE messageKey = :messageKey")
    suspend fun setTelegramMediaOfflinePinned(messageKey: String, pinned: Boolean, accessedAt: Long = System.currentTimeMillis())

    @Query("UPDATE telegram_media SET localFilePath = :path, downloadedBytes = :downloadedBytes, isDownloaded = :completed, lastAccessedAt = :accessedAt WHERE fileId = :fileId")
    suspend fun updateTelegramMediaDownloadProgress(
        fileId: Int,
        path: String?,
        downloadedBytes: Long,
        completed: Boolean,
        accessedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE telegram_media SET fileId = :newFileId, localFilePath = :path, downloadedBytes = :downloadedBytes, isDownloaded = :completed WHERE messageKey = :messageKey")
    suspend fun updateTelegramMediaFileRef(
        messageKey: String,
        newFileId: Int,
        path: String?,
        downloadedBytes: Long,
        completed: Boolean
    )

    @Query("UPDATE telegram_media SET lastAccessedAt = :accessedAt WHERE messageKey = :messageKey")
    suspend fun touchTelegramMediaAccessed(messageKey: String, accessedAt: Long = System.currentTimeMillis())

    @Query("UPDATE telegram_media SET isOfflinePinned = 0, localFilePath = NULL, isDownloaded = 0, downloadedBytes = 0 WHERE messageKey = :messageKey")
    suspend fun clearTelegramMediaDownload(messageKey: String)

    @Query("UPDATE telegram_media SET localFilePath = NULL, isDownloaded = 0, downloadedBytes = 0 WHERE isOfflinePinned = 0")
    suspend fun clearNonPinnedTelegramCacheMetadata()

    @Query("SELECT * FROM telegram_media WHERE isOfflinePinned = 0 AND (isDownloaded = 1 OR (localFilePath IS NOT NULL AND localFilePath != '')) ORDER BY lastAccessedAt ASC, dateSec ASC")
    suspend fun getNonPinnedCachedTelegramMediaOldestFirst(): List<TelegramMediaEntity>

    @Query("SELECT localFilePath FROM telegram_media WHERE isOfflinePinned = 1 AND localFilePath IS NOT NULL")
    suspend fun getOfflinePinnedFilePaths(): List<String>

    @Query("UPDATE telegram_channels SET avatarLocalPath = :path WHERE avatarFileId = :fileId")
    suspend fun updateTelegramAvatarPathByFileId(fileId: Int, path: String)

    @Query("DELETE FROM telegram_media")
    suspend fun clearTelegramMedia()

    @Query("DELETE FROM telegram_channels")
    suspend fun clearTelegramChannels()

    @Transaction
    suspend fun clearAllTelegramData() {
        clearTelegramMedia()
        clearTelegramChannels()
    }

    // Auto-added Telegram Played Items (lightweight references only, never stores media bytes)
    @Query("SELECT * FROM telegram_played_items WHERE isVideo = :isVideo ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observePlayedTelegramItems(isVideo: Boolean): Flow<List<TelegramPlayedItemEntity>>

    @Query("SELECT * FROM telegram_played_items WHERE messageKey = :messageKey LIMIT 1")
    suspend fun getPlayedTelegramItem(messageKey: String): TelegramPlayedItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayedTelegramItem(item: TelegramPlayedItemEntity)

    @Transaction
    suspend fun recordPlayedTelegramItem(
        messageKey: String,
        chatId: Long,
        messageId: Long,
        fileId: Int,
        title: String,
        caption: String,
        fileName: String,
        isVideo: Boolean,
        mimeType: String,
        formatLabel: String,
        durationSec: Int,
        sizeBytes: Long,
        dateSec: Long,
        channelTitle: String,
        thumbnailPath: String?,
        miniThumbnailBase64: String?,
        playedAt: Long = System.currentTimeMillis()
    ) {
        val existing = getPlayedTelegramItem(messageKey)
        upsertPlayedTelegramItem(
            TelegramPlayedItemEntity(
                messageKey = messageKey,
                chatId = chatId,
                messageId = messageId,
                fileId = if (fileId != 0) fileId else (existing?.fileId ?: 0),
                title = title.ifBlank { existing?.title ?: "Telegram Media" },
                caption = caption.ifBlank { existing?.caption ?: "" },
                fileName = fileName.ifBlank { existing?.fileName ?: "" },
                isVideo = isVideo,
                mimeType = mimeType.ifBlank { existing?.mimeType ?: if (isVideo) "video/mp4" else "audio/mpeg" },
                formatLabel = formatLabel.ifBlank { existing?.formatLabel ?: if (isVideo) "VIDEO" else "AUDIO" },
                durationSec = if (durationSec > 0) durationSec else (existing?.durationSec ?: 0),
                sizeBytes = if (sizeBytes > 0L) sizeBytes else (existing?.sizeBytes ?: 0L),
                dateSec = if (dateSec > 0L) dateSec else (existing?.dateSec ?: 0L),
                channelTitle = channelTitle.ifBlank { existing?.channelTitle ?: "Telegram" },
                thumbnailPath = thumbnailPath ?: existing?.thumbnailPath,
                miniThumbnailBase64 = miniThumbnailBase64 ?: existing?.miniThumbnailBase64,
                lastPlayedAt = playedAt,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPositionMs = existing?.lastPositionMs ?: 0L,
                addedAt = existing?.addedAt ?: playedAt
            )
        )
    }

    @Query("UPDATE telegram_played_items SET lastPositionMs = :positionMs, lastPlayedAt = :playedAt WHERE messageKey = :messageKey")
    suspend fun updatePlayedTelegramPosition(
        messageKey: String,
        positionMs: Long,
        playedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE telegram_played_items SET fileId = :fileId, title = :title, durationSec = :durationSec, sizeBytes = :sizeBytes WHERE messageKey = :messageKey")
    suspend fun updatePlayedTelegramMetadata(
        messageKey: String,
        fileId: Int,
        title: String,
        durationSec: Int,
        sizeBytes: Long
    )

    @Query("DELETE FROM telegram_played_items WHERE messageKey = :messageKey")
    suspend fun deletePlayedTelegramItem(messageKey: String)

    @Query("DELETE FROM telegram_played_items WHERE isVideo = :isVideo")
    suspend fun clearPlayedTelegramItems(isVideo: Boolean)
}

