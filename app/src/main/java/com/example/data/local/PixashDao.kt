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

    @Query("SELECT * FROM playback_history WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getHistory(mediaUri: String): PlaybackHistoryEntity?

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

    @Query("UPDATE playback_history SET lastPositionMs = 0 WHERE mediaUri = :mediaUri AND isVideo = 1")
    suspend fun clearContinueWatchingItem(mediaUri: String)

    @Query("UPDATE playback_history SET lastPositionMs = 0 WHERE isVideo = 1 AND lastPositionMs > 0")
    suspend fun clearAllContinueWatchingVideos()

    // Saved Audio Session (single-row persistent audio queue & position)
    @Query("SELECT * FROM saved_audio_session WHERE id = 0 LIMIT 1")
    fun observeSavedAudioSession(): Flow<SavedAudioSessionEntity?>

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

    // Song Play Counts & Listening History
    @Query("SELECT * FROM song_play_stats")
    fun observeSongPlayStats(): Flow<List<SongPlayStatsEntity>>

    @Query("SELECT * FROM song_play_stats WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getSongPlayStats(mediaUri: String): SongPlayStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongPlayStats(stats: SongPlayStatsEntity)

    @Query("SELECT * FROM song_play_events WHERE playedAt >= :sinceMs ORDER BY playedAt DESC")
    fun observeSongPlayEventsSince(sinceMs: Long): Flow<List<SongPlayEventEntity>>

    @Query("SELECT * FROM song_play_events ORDER BY playedAt DESC")
    fun observeAllSongPlayEvents(): Flow<List<SongPlayEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongPlayEvent(event: SongPlayEventEntity): Long

    @Query("DELETE FROM song_play_stats WHERE mediaUri = :mediaUri")
    suspend fun deleteSongPlayStatsByUri(mediaUri: String)

    @Query("DELETE FROM song_play_events WHERE mediaUri = :mediaUri")
    suspend fun deleteSongPlayEventsByUri(mediaUri: String)

    @Query("DELETE FROM song_play_stats")
    suspend fun clearSongPlayStats()

    @Query("DELETE FROM song_play_events")
    suspend fun clearSongPlayEvents()

    @Query("DELETE FROM playback_history WHERE isVideo = 0")
    suspend fun clearAudioPlaybackHistory()

    @Transaction
    suspend fun recordSongPlay(
        mediaUri: String,
        playedAt: Long,
        firstAddedCandidateMs: Long,
        durationListenedMs: Long
    ) {
        val existing = getSongPlayStats(mediaUri)
        val resolvedFirstAdded = when {
            existing != null && existing.firstAddedAt > 0L && firstAddedCandidateMs > 0L ->
                minOf(existing.firstAddedAt, firstAddedCandidateMs)
            existing != null && existing.firstAddedAt > 0L -> existing.firstAddedAt
            firstAddedCandidateMs > 0L -> firstAddedCandidateMs
            else -> playedAt
        }
        val safeListened = durationListenedMs.coerceAtLeast(0L)
        upsertSongPlayStats(
            SongPlayStatsEntity(
                mediaUri = mediaUri,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayedAt = maxOf(existing?.lastPlayedAt ?: 0L, playedAt),
                totalListeningTimeMs = (existing?.totalListeningTimeMs ?: 0L) + safeListened,
                firstAddedAt = resolvedFirstAdded
            )
        )
        insertSongPlayEvent(
            SongPlayEventEntity(
                mediaUri = mediaUri,
                playedAt = playedAt,
                durationListenedMs = safeListened
            )
        )
    }

    @Transaction
    suspend fun addSongListeningTime(
        mediaUri: String,
        nowMs: Long,
        firstAddedCandidateMs: Long,
        deltaMs: Long
    ) {
        if (deltaMs <= 0L) return
        val existing = getSongPlayStats(mediaUri)
        val resolvedFirstAdded = when {
            existing != null && existing.firstAddedAt > 0L && firstAddedCandidateMs > 0L ->
                minOf(existing.firstAddedAt, firstAddedCandidateMs)
            existing != null && existing.firstAddedAt > 0L -> existing.firstAddedAt
            firstAddedCandidateMs > 0L -> firstAddedCandidateMs
            else -> nowMs
        }
        upsertSongPlayStats(
            SongPlayStatsEntity(
                mediaUri = mediaUri,
                playCount = existing?.playCount ?: 0,
                lastPlayedAt = maxOf(existing?.lastPlayedAt ?: 0L, nowMs),
                totalListeningTimeMs = (existing?.totalListeningTimeMs ?: 0L) + deltaMs,
                firstAddedAt = resolvedFirstAdded
            )
        )
    }

    @Transaction
    suspend fun clearSongListeningHistory() {
        clearSongPlayStats()
        clearSongPlayEvents()
        clearAudioPlaybackHistory()
    }

    // Video Metadata (auto thumbnails, classification, manual series info, TMDB mapping)
    @Query("SELECT * FROM video_metadata")
    fun observeAllVideoMetadata(): Flow<List<VideoMetadataEntity>>

    @Query("SELECT * FROM video_metadata")
    suspend fun getAllVideoMetadataSnapshot(): List<VideoMetadataEntity>

    @Query("SELECT * FROM video_metadata WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getVideoMetadata(mediaUri: String): VideoMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoMetadata(entity: VideoMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoMetadataList(entities: List<VideoMetadataEntity>)

    @Query("DELETE FROM video_metadata WHERE mediaUri = :mediaUri")
    suspend fun deleteVideoMetadata(mediaUri: String)

    @Query("UPDATE video_metadata SET autoThumbPath = NULL, autoThumbFingerprint = ''")
    suspend fun clearAllAutoThumbnails()

    @Transaction
    suspend fun updateVideoTracksMetadata(
        mediaUri: String,
        audioLanguagesCsv: String,
        subtitleLanguagesCsv: String,
        tracksFileFingerprint: String,
        tracksScannedAt: Long,
        cleanedTitle: String,
        extractedYear: Int,
        parsedSeriesName: String?,
        parsedSeason: Int?,
        parsedEpisode: Int?
    ) {
        val existing = getVideoMetadata(mediaUri)
        val base = existing ?: VideoMetadataEntity(
            mediaUri = mediaUri,
            cleanedTitle = cleanedTitle,
            extractedYear = extractedYear,
            parsedSeriesName = parsedSeriesName,
            parsedSeason = parsedSeason,
            parsedEpisode = parsedEpisode
        )
        upsertVideoMetadata(
            base.copy(
                audioLanguagesCsv = audioLanguagesCsv,
                subtitleLanguagesCsv = subtitleLanguagesCsv,
                tracksFileFingerprint = tracksFileFingerprint,
                tracksScannedAt = tracksScannedAt,
                updatedAt = tracksScannedAt
            )
        )
    }

    // TMDB Cache
    @Query("SELECT * FROM tmdb_cache")
    fun observeAllTmdbCache(): Flow<List<TmdbCacheEntity>>

    @Query("SELECT * FROM tmdb_cache")
    suspend fun getAllTmdbCacheSnapshot(): List<TmdbCacheEntity>

    @Query("SELECT * FROM tmdb_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getTmdbCache(cacheKey: String): TmdbCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTmdbCache(entity: TmdbCacheEntity)

    @Query("DELETE FROM tmdb_cache")
    suspend fun clearAllTmdbCache()

    // Private Vault Items & Folder Rules
    @Query("SELECT * FROM private_items ORDER BY addedAt DESC")
    fun observePrivateItems(): Flow<List<PrivateItemEntity>>

    @Query("SELECT * FROM private_items ORDER BY addedAt DESC")
    suspend fun getPrivateItemsSnapshot(): List<PrivateItemEntity>

    @Query("SELECT * FROM private_items WHERE mediaUri = :mediaUri OR originalUri = :mediaUri LIMIT 1")
    suspend fun getPrivateItemByUri(mediaUri: String): PrivateItemEntity?

    @Query("SELECT * FROM private_items WHERE id = :id LIMIT 1")
    suspend fun getPrivateItemById(id: String): PrivateItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrivateItem(item: PrivateItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrivateItems(items: List<PrivateItemEntity>)

    @Query("UPDATE private_items SET lastPositionMs = :positionMs WHERE id = :id")
    suspend fun updatePrivateItemPosition(id: String, positionMs: Long)

    @Query("UPDATE private_items SET privateThumbPath = :thumbPath WHERE id = :id")
    suspend fun updatePrivateItemThumb(id: String, thumbPath: String?)

    @Query("DELETE FROM private_items WHERE id = :id")
    suspend fun deletePrivateItemById(id: String)

    @Query("DELETE FROM private_items")
    suspend fun clearAllPrivateItems()

    @Query("SELECT * FROM private_folder_rules ORDER BY createdAt DESC")
    fun observePrivateFolderRules(): Flow<List<PrivateFolderRuleEntity>>

    @Query("SELECT * FROM private_folder_rules ORDER BY createdAt DESC")
    suspend fun getPrivateFolderRulesSnapshot(): List<PrivateFolderRuleEntity>

    @Query("SELECT * FROM private_folder_rules WHERE folderPath = :folderPath LIMIT 1")
    suspend fun getPrivateFolderRule(folderPath: String): PrivateFolderRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrivateFolderRule(rule: PrivateFolderRuleEntity)

    @Query("DELETE FROM private_folder_rules WHERE folderPath = :folderPath")
    suspend fun deletePrivateFolderRule(folderPath: String)

    @Query("DELETE FROM private_folder_rules")
    suspend fun clearAllPrivateFolderRules()

    @Query("SELECT COUNT(DISTINCT playlistId) FROM playlist_items WHERE mediaUri IN (:uris)")
    suspend fun countPlaylistsContainingUris(uris: List<String>): Int

    @Query("DELETE FROM playlist_items WHERE mediaUri IN (:uris)")
    suspend fun deletePlaylistItemsByUris(uris: List<String>): Int

    @Query("DELETE FROM favorites WHERE mediaUri IN (:uris)")
    suspend fun deleteFavoritesByUris(uris: List<String>)

    @Query("DELETE FROM playback_history WHERE mediaUri IN (:uris)")
    suspend fun deleteHistoryByUris(uris: List<String>)

    @Query("DELETE FROM song_play_stats WHERE mediaUri IN (:uris)")
    suspend fun deleteSongPlayStatsByUris(uris: List<String>)

    @Query("DELETE FROM song_play_events WHERE mediaUri IN (:uris)")
    suspend fun deleteSongPlayEventsByUris(uris: List<String>)

    @Query("DELETE FROM video_metadata WHERE mediaUri IN (:uris)")
    suspend fun deleteVideoMetadataByUris(uris: List<String>)

    @Transaction
    suspend fun scrubPublicTracesForUris(uris: List<String>): Int {
        if (uris.isEmpty()) return 0
        var playlistsRemoved = 0
        uris.chunked(400).forEach { chunk ->
            playlistsRemoved += countPlaylistsContainingUris(chunk)
            deletePlaylistItemsByUris(chunk)
            deleteFavoritesByUris(chunk)
            deleteHistoryByUris(chunk)
            deleteSongPlayStatsByUris(chunk)
            deleteSongPlayEventsByUris(chunk)
            deleteVideoMetadataByUris(chunk)
        }
        return playlistsRemoved
    }

    // Online Community Posts Cache (quota-safe Room cache)
    @Query("SELECT * FROM online_posts_cache WHERE feedBucket = :bucket ORDER BY createdAtMs DESC LIMIT :limit")
    fun observeOnlinePostsByBucket(bucket: String, limit: Int = 200): Flow<List<OnlinePostCacheEntity>>

    @Query("SELECT * FROM online_posts_cache WHERE feedBucket = :bucket ORDER BY createdAtMs DESC LIMIT :limit")
    suspend fun getOnlinePostsByBucketSnapshot(bucket: String, limit: Int = 200): List<OnlinePostCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOnlinePosts(posts: List<OnlinePostCacheEntity>)

    @Query("DELETE FROM online_posts_cache WHERE postId = :postId")
    suspend fun deleteOnlinePostById(postId: String)

    @Query("DELETE FROM online_posts_cache WHERE feedBucket = :bucket")
    suspend fun clearOnlinePostBucket(bucket: String)

    @Transaction
    suspend fun replaceOnlinePostBucket(bucket: String, posts: List<OnlinePostCacheEntity>) {
        clearOnlinePostBucket(bucket)
        if (posts.isNotEmpty()) {
            upsertOnlinePosts(posts)
        }
    }

    // Online Lyrics Cache (LRCLIB)
    @Query("SELECT * FROM lyrics_cache WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getLyricsCache(mediaUri: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyricsCache(entry: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE mediaUri = :mediaUri")
    suspend fun deleteLyricsCache(mediaUri: String)
}
