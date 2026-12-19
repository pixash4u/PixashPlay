package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.local.CachedMediaEntity
import com.example.data.local.DamagedVideoRangeEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.NetworkSourceEntity
import com.example.data.local.PickedMediaEntity
import com.example.data.local.PixashDao
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.SavedAudioSessionEntity
import com.example.data.local.SongPlayEventEntity
import com.example.data.local.SongPlayStatsEntity
import com.example.data.local.TmdbCacheEntity
import com.example.data.local.VideoBookmarkEntity
import com.example.data.local.VideoMetadataEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.VideoBookmark
import com.example.data.model.VideoClassification
import com.example.data.video.VideoFilenameClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class MediaReadStatus {
    READABLE,
    NOT_FOUND,
    NO_ACCESS
}

class MediaRepository(
    private val context: Context,
    private val scanner: MediaStoreScanner,
    private val dao: PixashDao
) {

    fun observeMediaStoreChanges(): Flow<Unit> = scanner.observeMediaStoreChanges()

    suspend fun scanAudioLibrary(): List<MediaItemModel> = scanner.scanAudio()

    suspend fun scanVideoLibrary(): List<MediaItemModel> = scanner.scanVideos()

    suspend fun inspectUri(uri: Uri): MediaItemModel? = scanner.inspectExternalUri(uri)

    suspend fun inspectReadStatus(uriString: String): MediaReadStatus = withContext(Dispatchers.IO) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return@withContext MediaReadStatus.NOT_FOUND
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("smb://") ||
            lower.startsWith("ftp://")
        ) {
            return@withContext MediaReadStatus.READABLE
        }
        try {
            val uri = if (!trimmed.contains("://") && trimmed.startsWith("/")) {
                Uri.fromFile(java.io.File(trimmed))
            } else {
                Uri.parse(trimmed)
            }
            if (uri.scheme == "file" && uri.path != null) {
                val f = java.io.File(uri.path!!)
                return@withContext when {
                    !f.exists() -> MediaReadStatus.NOT_FOUND
                    !f.canRead() -> MediaReadStatus.NO_ACCESS
                    else -> MediaReadStatus.READABLE
                }
            }
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
                MediaReadStatus.READABLE
            } ?: MediaReadStatus.NOT_FOUND
        } catch (_: java.io.FileNotFoundException) {
            MediaReadStatus.NOT_FOUND
        } catch (_: SecurityException) {
            MediaReadStatus.NO_ACCESS
        } catch (_: Throwable) {
            MediaReadStatus.NOT_FOUND
        }
    }

    suspend fun isMediaReadable(uriString: String): Boolean =
        inspectReadStatus(uriString) == MediaReadStatus.READABLE

    // Persisted SAF-Picked Files
    fun observePickedMedia(): Flow<List<MediaItemModel>> =
        dao.observePickedMedia().map { list ->
            list.map { entity ->
                MediaItemModel(
                    id = entity.mediaId,
                    uri = entity.mediaUri,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    albumArtUri = entity.albumArtUri,
                    durationMs = entity.durationMs,
                    sizeBytes = entity.sizeBytes,
                    dateAddedSec = entity.dateAddedSec,
                    folderName = entity.folderName,
                    folderPath = entity.folderPath,
                    mimeType = entity.mimeType,
                    width = entity.width,
                    height = entity.height,
                    isVideo = entity.isVideo,
                    formatLabel = entity.formatLabel
                )
            }
        }

    suspend fun savePickedMedia(item: MediaItemModel) {
        dao.insertPickedMedia(
            PickedMediaEntity(
                mediaUri = item.uri,
                mediaId = item.id,
                isVideo = item.isVideo,
                title = item.title,
                artist = item.artist,
                album = item.album,
                albumArtUri = item.albumArtUri,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                dateAddedSec = item.dateAddedSec,
                folderName = item.folderName,
                folderPath = item.folderPath,
                mimeType = item.mimeType,
                width = item.width,
                height = item.height,
                formatLabel = item.formatLabel
            )
        )
    }

    // Favorites
    fun observeFavoriteUris(): Flow<Set<String>> =
        dao.observeFavoriteUris().map { it.toSet() }

    fun observeFavorites(): Flow<List<MediaItemModel>> =
        dao.observeFavorites().map { list ->
            list.map { fav ->
                MediaItemModel(
                    id = fav.mediaId,
                    uri = fav.mediaUri,
                    title = fav.title,
                    artist = fav.subtitle,
                    album = "Favorites",
                    albumArtUri = fav.albumArtUri,
                    durationMs = fav.durationMs,
                    sizeBytes = 0L,
                    dateAddedSec = fav.addedAt / 1000L,
                    folderName = "Favorites",
                    folderPath = "Favorites",
                    mimeType = if (fav.isVideo) "video/*" else "audio/*",
                    isVideo = fav.isVideo,
                    formatLabel = if (fav.isVideo) "VIDEO" else "AUDIO"
                )
            }
        }

    suspend fun toggleFavorite(item: MediaItemModel) {
        if (dao.isFavorite(item.uri)) {
            dao.deleteFavorite(item.uri)
        } else {
            dao.insertFavorite(
                FavoriteEntity(
                    mediaUri = item.uri,
                    mediaId = item.id,
                    isVideo = item.isVideo,
                    title = item.title,
                    subtitle = item.artist,
                    durationMs = item.durationMs,
                    albumArtUri = item.albumArtUri
                )
            )
        }
    }

    // Playlists
    fun observePlaylists(): Flow<List<PlaylistSummary>> = dao.observePlaylists()

    fun observePlaylistById(playlistId: Long): Flow<PlaylistEntity?> = dao.observePlaylistById(playlistId)

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItemModel>> =
        combine(
            dao.observePlaylistItems(playlistId),
            dao.observePrivateItems()
        ) { items, privateItems ->
            val privateUris = buildSet {
                privateItems.forEach { p ->
                    if (p.mediaUri.isNotBlank()) add(p.mediaUri)
                    if (p.originalUri.isNotBlank()) add(p.originalUri)
                }
            }
            items.filterNot { it.mediaUri in privateUris }.map { entity ->
                MediaItemModel(
                    id = entity.mediaId,
                    uri = entity.mediaUri,
                    title = entity.title,
                    artist = entity.subtitle,
                    album = "Playlist",
                    albumArtUri = entity.albumArtUri,
                    durationMs = entity.durationMs,
                    sizeBytes = 0L,
                    dateAddedSec = entity.addedAt / 1000L,
                    folderName = "Playlist",
                    folderPath = "Playlist",
                    mimeType = if (entity.isVideo) "video/*" else "audio/*",
                    isVideo = entity.isVideo,
                    formatLabel = if (entity.isVideo) "VIDEO" else "AUDIO"
                )
            }
        }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty())
        return dao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addItemToPlaylist(playlistId: Long, item: MediaItemModel) {
        dao.insertPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaId = item.id,
                mediaUri = item.uri,
                isVideo = item.isVideo,
                title = item.title,
                subtitle = item.artist,
                durationMs = item.durationMs,
                albumArtUri = item.albumArtUri
            )
        )
        dao.touchPlaylist(playlistId)
    }

    suspend fun removeItemFromPlaylist(playlistId: Long, mediaUri: String) {
        dao.removePlaylistItem(playlistId, mediaUri)
        dao.touchPlaylist(playlistId)
    }

    // Playback History & Resume Position
    fun observeRecentHistory(): Flow<List<PlaybackHistoryEntity>> = dao.observeRecentHistory()

    fun observeAllHistory(): Flow<List<PlaybackHistoryEntity>> = dao.observeAllHistory()

    fun observeContinueWatchingVideos(): Flow<List<PlaybackHistoryEntity>> = dao.observeContinueWatchingVideos()

    suspend fun clearAllHistory() = dao.clearAllHistory()

    suspend fun clearContinueWatchingItem(mediaUri: String) = withContext(Dispatchers.IO) {
        dao.clearContinueWatchingItem(mediaUri)
    }

    suspend fun clearAllContinueWatchingVideos() = withContext(Dispatchers.IO) {
        dao.clearAllContinueWatchingVideos()
    }

    suspend fun getLastPosition(mediaUri: String): Long = dao.getLastPosition(mediaUri) ?: 0L

    suspend fun savePlaybackProgress(item: MediaItemModel, positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        dao.upsertHistory(
            PlaybackHistoryEntity(
                mediaUri = item.uri,
                mediaId = item.id,
                isVideo = item.isVideo,
                title = item.title,
                subtitle = item.artist,
                durationMs = item.durationMs,
                albumArtUri = item.albumArtUri,
                lastPositionMs = safePos,
                lastPlayedAt = now
            )
        )
    }

    // Song Play Counts & Listening History
    fun observeSongPlayStats(): Flow<List<SongPlayStatsEntity>> = dao.observeSongPlayStats()

    fun observeAllSongPlayEvents(): Flow<List<SongPlayEventEntity>> = dao.observeAllSongPlayEvents()

    suspend fun recordSongPlay(
        item: MediaItemModel,
        playedAtMs: Long,
        durationListenedMs: Long
    ) = withContext(Dispatchers.IO) {
        if (item.isVideo) return@withContext
        val firstAddedCandidate = if (item.dateAddedSec > 0L) item.dateAddedSec * 1000L else playedAtMs
        dao.recordSongPlay(
            mediaUri = item.uri,
            playedAt = playedAtMs,
            firstAddedCandidateMs = firstAddedCandidate,
            durationListenedMs = durationListenedMs
        )
    }

    suspend fun addSongListeningTime(
        item: MediaItemModel,
        nowMs: Long,
        deltaMs: Long
    ) = withContext(Dispatchers.IO) {
        if (item.isVideo || deltaMs <= 0L) return@withContext
        val firstAddedCandidate = if (item.dateAddedSec > 0L) item.dateAddedSec * 1000L else nowMs
        dao.addSongListeningTime(
            mediaUri = item.uri,
            nowMs = nowMs,
            firstAddedCandidateMs = firstAddedCandidate,
            deltaMs = deltaMs
        )
    }

    suspend fun clearSongListeningHistory() = withContext(Dispatchers.IO) {
        dao.clearSongListeningHistory()
    }

    // Persistent Audio Session
    fun observeSavedAudioSession(): Flow<SavedAudioSessionEntity?> = dao.observeSavedAudioSession()

    suspend fun getSavedAudioSession(): SavedAudioSessionEntity? = withContext(Dispatchers.IO) {
        dao.getSavedAudioSession()
    }

    suspend fun saveAudioSession(session: SavedAudioSessionEntity) = withContext(Dispatchers.IO) {
        dao.upsertSavedAudioSession(session)
    }

    suspend fun clearSavedAudioSession() = withContext(Dispatchers.IO) {
        dao.clearSavedAudioSession()
    }

    // Video Bookmarks
    fun observeBookmarksForMedia(mediaUri: String): Flow<List<VideoBookmark>> =
        dao.observeBookmarksForMedia(mediaUri).map { list ->
            list.map { e ->
                VideoBookmark(
                    id = e.id,
                    mediaUri = e.mediaUri,
                    label = e.label,
                    positionMs = e.positionMs,
                    createdAt = e.createdAt
                )
            }
        }

    suspend fun addBookmark(mediaUri: String, label: String, positionMs: Long): Long {
        return dao.insertBookmark(
            VideoBookmarkEntity(
                mediaUri = mediaUri,
                label = label.trim().ifBlank { "Bookmark" },
                positionMs = positionMs.coerceAtLeast(0L)
            )
        )
    }

    suspend fun deleteBookmark(id: Long) {
        dao.deleteBookmarkById(id)
    }

    // Network Sources (SMB / FTP / WebDAV)
    fun observeNetworkSources(): Flow<List<NetworkSourceEntity>> = dao.observeNetworkSources()

    suspend fun saveNetworkSource(source: NetworkSourceEntity): Long = dao.insertNetworkSource(source)

    suspend fun deleteNetworkSource(id: Long) = dao.deleteNetworkSourceById(id)

    // Track Metadata Overrides & File Editing
    fun observeAllTrackMetadata(): Flow<Map<String, com.example.data.local.TrackMetadataEntity>> =
        dao.observeAllTrackMetadata().map { list -> list.associateBy { it.mediaUri } }

    fun isWithinAppWriteSuppression(): Boolean = scanner.isWithinAppWriteSuppression()

    suspend fun saveTrackMetadata(
        item: MediaItemModel,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int
    ) {
        scanner.markAppMediaWrite()
        MediaEditHelper.tryUpdateMediaStoreTags(context, item.uri, title, artist, album, genre, year)
        val existing = dao.getTrackMetadata(item.uri)
        dao.upsertTrackMetadata(
            com.example.data.local.TrackMetadataEntity(
                mediaUri = item.uri,
                title = title.trim().ifBlank { item.title },
                artist = artist.trim().ifBlank { item.artist },
                album = album.trim().ifBlank { item.album },
                genre = genre.trim(),
                year = year,
                customArtUri = existing?.customArtUri,
                customDisplayName = existing?.customDisplayName
            )
        )
    }

    suspend fun saveCustomArtwork(
        item: MediaItemModel,
        sourceImageUri: Uri,
        zoom: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        targetAspectRatio: Float = if (item.isVideo) 16f / 9f else 1f
    ): Result<String> {
        scanner.markAppMediaWrite()
        val existing = dao.getTrackMetadata(item.uri)
        val res = MediaEditHelper.cropAndSaveArtwork(
            context = context,
            mediaUri = item.uri,
            sourceImageUri = sourceImageUri,
            zoom = zoom,
            offsetXFraction = offsetXFraction,
            offsetYFraction = offsetYFraction,
            previousArtUri = existing?.customArtUri,
            targetAspectRatio = targetAspectRatio
        )
        res.onSuccess { artUri ->
            dao.upsertTrackMetadata(
                (existing ?: com.example.data.local.TrackMetadataEntity(mediaUri = item.uri)).copy(
                    customArtUri = artUri,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return res
    }

    suspend fun extractVideoFramePreview(mediaUri: String, positionMs: Long): Bitmap? =
        MediaEditHelper.extractVideoFramePreview(context, mediaUri, positionMs)

    suspend fun saveVideoFrameThumbnail(item: MediaItemModel, positionMs: Long): Result<String> {
        scanner.markAppMediaWrite()
        val existing = dao.getTrackMetadata(item.uri)
        val res = MediaEditHelper.saveVideoFrameThumbnail(
            context = context,
            mediaUri = item.uri,
            positionMs = positionMs,
            previousArtUri = existing?.customArtUri
        )
        res.onSuccess { artUri ->
            dao.upsertTrackMetadata(
                (existing ?: com.example.data.local.TrackMetadataEntity(mediaUri = item.uri)).copy(
                    customArtUri = artUri,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return res
    }

    // Folder display names & hidden folders
    fun observeAllFolderPreferences(): Flow<Map<String, FolderPreferencesEntity>> =
        dao.observeAllFolderPreferences().map { list -> list.associateBy { it.folderPath } }

    fun observeHiddenFolders(): Flow<List<FolderPreferencesEntity>> =
        dao.observeHiddenFolders()

    suspend fun renameFolderDisplayName(folderPath: String, displayName: String) {
        val clean = displayName.trim()
        val existing = dao.getFolderPreference(folderPath)
        dao.upsertFolderPreference(
            FolderPreferencesEntity(
                folderPath = folderPath,
                customDisplayName = clean.ifBlank { null },
                isHidden = existing?.isHidden ?: false,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun hideFolder(folderPath: String, customDisplayName: String? = null) {
        val existing = dao.getFolderPreference(folderPath)
        dao.upsertFolderPreference(
            FolderPreferencesEntity(
                folderPath = folderPath,
                customDisplayName = existing?.customDisplayName ?: customDisplayName,
                isHidden = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun unhideFolder(folderPath: String) {
        dao.unhideFolder(folderPath)
    }

    suspend fun saveRenamedOverride(mediaUri: String, newName: String) {
        val existing = dao.getTrackMetadata(mediaUri)
        val cleanTitle = newName.substringBeforeLast('.').ifBlank { newName }
        dao.upsertTrackMetadata(
            (existing ?: com.example.data.local.TrackMetadataEntity(mediaUri = mediaUri)).copy(
                title = cleanTitle,
                customDisplayName = newName,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // Per-Video Preferences (audio/subtitle tracks, speed, aspect ratio)
    suspend fun getVideoPreferences(mediaUri: String): com.example.data.local.VideoPreferencesEntity? =
        dao.getVideoPreferences(mediaUri)

    suspend fun saveVideoPreferences(prefs: com.example.data.local.VideoPreferencesEntity) {
        dao.upsertVideoPreferences(prefs.copy(updatedAt = System.currentTimeMillis()))
    }

    // Damaged Video Ranges (remembered per video so broken segments are proactively skipped)
    suspend fun getDamagedRanges(mediaUri: String): List<DamagedVideoRangeEntity> = withContext(Dispatchers.IO) {
        dao.getDamagedRangesForMedia(mediaUri)
    }

    suspend fun recordDamagedRange(mediaUri: String, startMs: Long, endMs: Long) = withContext(Dispatchers.IO) {
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 1_000L)
        val existing = dao.getDamagedRangesForMedia(mediaUri)
        val overlaps = existing.any { range ->
            safeStart <= range.endMs + 2_000L && safeEnd >= range.startMs - 2_000L
        }
        if (overlaps) {
            val merged = mutableListOf<DamagedVideoRangeEntity>()
            var curStart = safeStart
            var curEnd = safeEnd
            for (r in existing) {
                if (curStart <= r.endMs + 2_000L && curEnd >= r.startMs - 2_000L) {
                    curStart = minOf(curStart, r.startMs)
                    curEnd = maxOf(curEnd, r.endMs)
                } else {
                    merged.add(r)
                }
            }
            dao.deleteDamagedRangesForMedia(mediaUri)
            merged.forEach { dao.insertDamagedRange(it.copy(id = 0L)) }
            dao.insertDamagedRange(
                DamagedVideoRangeEntity(
                    mediaUri = mediaUri,
                    startMs = curStart,
                    endMs = curEnd
                )
            )
        } else {
            dao.insertDamagedRange(
                DamagedVideoRangeEntity(
                    mediaUri = mediaUri,
                    startMs = safeStart,
                    endMs = safeEnd
                )
            )
        }
    }

    // Room Startup Media Cache (instant library seed on launch)
    suspend fun getCachedAudioLibrary(): List<MediaItemModel> = withContext(Dispatchers.IO) {
        dao.getCachedSongsSnapshot().map { it.toModel() }
    }

    suspend fun getCachedVideoLibrary(): List<MediaItemModel> = withContext(Dispatchers.IO) {
        dao.getCachedVideosSnapshot().map { it.toModel() }
    }

    suspend fun replaceCachedAudioIfChanged(items: List<MediaItemModel>): Boolean = withContext(Dispatchers.IO) {
        replaceCachedMediaDiffIfChanged(isVideo = false, items = items, current = dao.getCachedSongsSnapshot())
    }

    suspend fun replaceCachedVideoIfChanged(items: List<MediaItemModel>): Boolean = withContext(Dispatchers.IO) {
        replaceCachedMediaDiffIfChanged(isVideo = true, items = items, current = dao.getCachedVideosSnapshot())
    }

    private suspend fun replaceCachedMediaDiffIfChanged(
        isVideo: Boolean,
        items: List<MediaItemModel>,
        current: List<CachedMediaEntity>
    ): Boolean {
        val desiredByUri = items.associate { it.uri to it.toCachedEntity() }
        val currentByUri = current.associateBy { it.uri }
        val toDeleteUris = currentByUri.keys.filter { it !in desiredByUri }.toList()
        val toUpsert = desiredByUri.values.filter { entity ->
            currentByUri[entity.uri] != entity
        }
        if (toDeleteUris.isEmpty() && toUpsert.isEmpty()) return false
        dao.applyCachedMediaDiff(isVideo = isVideo, toDeleteUris = toDeleteUris, toUpsert = toUpsert)
        return true
    }

    suspend fun cleanupRemovedMedia(mediaUri: String) {
        dao.deleteFavorite(mediaUri)
        dao.deletePlaylistItemsByUri(mediaUri)
        dao.deleteHistory(mediaUri)
        dao.deletePickedMedia(mediaUri)
        dao.deleteTrackMetadata(mediaUri)
        dao.deleteVideoPreferences(mediaUri)
        dao.deleteBookmarksForMedia(mediaUri)
        dao.deleteDamagedRangesForMedia(mediaUri)
        dao.deleteCachedMediaByUri(mediaUri)
        dao.deleteSongPlayStatsByUri(mediaUri)
        dao.deleteSongPlayEventsByUri(mediaUri)
        dao.deleteVideoMetadata(mediaUri)
    }

    // Video OTT Metadata & TMDB Cache
    fun observeAllVideoMetadata(): Flow<Map<String, VideoMetadataEntity>> =
        dao.observeAllVideoMetadata().map { list -> list.associateBy { it.mediaUri } }

    fun observeAllTmdbCache(): Flow<Map<String, TmdbCacheEntity>> =
        dao.observeAllTmdbCache().map { list -> list.associateBy { it.cacheKey } }

    suspend fun setVideoClassification(item: MediaItemModel, classification: VideoClassification?) =
        withContext(Dispatchers.IO) {
            val existing = dao.getVideoMetadata(item.uri)
            val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
            val base = existing ?: VideoMetadataEntity(
                mediaUri = item.uri,
                cleanedTitle = parsed.cleanedTitle,
                extractedYear = parsed.year,
                parsedSeriesName = parsed.seriesName,
                parsedSeason = parsed.season,
                parsedEpisode = parsed.episode
            )
            dao.upsertVideoMetadata(
                base.copy(
                    manualClassification = classification?.name,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun setVideoSeriesInfo(
        item: MediaItemModel,
        seriesName: String,
        season: Int?,
        episode: Int?
    ) = withContext(Dispatchers.IO) {
        val cleanSeries = seriesName.trim().ifBlank { null }
        val existing = dao.getVideoMetadata(item.uri)
        val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
        val base = existing ?: VideoMetadataEntity(
            mediaUri = item.uri,
            cleanedTitle = parsed.cleanedTitle,
            extractedYear = parsed.year,
            parsedSeriesName = parsed.seriesName,
            parsedSeason = parsed.season,
            parsedEpisode = parsed.episode
        )
        dao.upsertVideoMetadata(
            base.copy(
                manualClassification = if (cleanSeries != null && base.manualClassification == null) {
                    VideoClassification.SERIES_EPISODE.name
                } else {
                    base.manualClassification
                },
                manualSeriesName = cleanSeries,
                manualSeason = season?.takeIf { it > 0 },
                manualEpisode = episode?.takeIf { it > 0 },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setUseVideoFrameOverride(item: MediaItemModel, useFrame: Boolean) =
        withContext(Dispatchers.IO) {
            val existing = dao.getVideoMetadata(item.uri)
            val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
            val base = existing ?: VideoMetadataEntity(
                mediaUri = item.uri,
                cleanedTitle = parsed.cleanedTitle,
                extractedYear = parsed.year,
                parsedSeriesName = parsed.seriesName,
                parsedSeason = parsed.season,
                parsedEpisode = parsed.episode
            )
            dao.upsertVideoMetadata(
                base.copy(
                    useVideoFrameOverride = useFrame,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun setDontFetchTmdb(item: MediaItemModel, dontFetch: Boolean) =
        withContext(Dispatchers.IO) {
            val existing = dao.getVideoMetadata(item.uri)
            val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
            val base = existing ?: VideoMetadataEntity(
                mediaUri = item.uri,
                cleanedTitle = parsed.cleanedTitle,
                extractedYear = parsed.year,
                parsedSeriesName = parsed.seriesName,
                parsedSeason = parsed.season,
                parsedEpisode = parsed.episode
            )
            dao.upsertVideoMetadata(
                base.copy(
                    dontFetchTmdb = dontFetch,
                    tmdbCacheKey = if (dontFetch) null else base.tmdbCacheKey,
                    tmdbId = if (dontFetch) 0L else base.tmdbId,
                    tmdbMediaType = if (dontFetch) null else base.tmdbMediaType,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun setVideoTitleOverride(
        item: MediaItemModel,
        overrideMode: com.example.data.model.VideoItemTitleOverride,
        customTitle: String? = null
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getVideoMetadata(item.uri)
        val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
        val base = existing ?: VideoMetadataEntity(
            mediaUri = item.uri,
            cleanedTitle = parsed.cleanedTitle,
            extractedYear = parsed.year,
            parsedSeriesName = parsed.seriesName,
            parsedSeason = parsed.season,
            parsedEpisode = parsed.episode
        )
        val storedOverride = when (overrideMode) {
            com.example.data.model.VideoItemTitleOverride.GLOBAL -> null
            com.example.data.model.VideoItemTitleOverride.FILE_NAME -> overrideMode.name
            com.example.data.model.VideoItemTitleOverride.CLEANED_NAME -> overrideMode.name
            com.example.data.model.VideoItemTitleOverride.CUSTOM -> {
                val cleanCustom = customTitle?.trim()
                if (cleanCustom.isNullOrBlank()) null else overrideMode.name
            }
        }
        val storedCustom = if (storedOverride == com.example.data.model.VideoItemTitleOverride.CUSTOM.name) {
            customTitle?.trim()
        } else {
            null
        }
        dao.upsertVideoMetadata(
            base.copy(
                titleOverride = storedOverride,
                customTitle = storedCustom,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun extractDetails(item: MediaItemModel): MediaDetailsInfo =
        MediaEditHelper.extractMediaDetails(context, item)

    suspend fun renameMediaFile(item: MediaItemModel, newName: String): MediaActionResult {
        scanner.markAppMediaWrite()
        return MediaEditHelper.renameMediaFile(context, item, newName)
    }

    suspend fun trimAudioFile(
        item: MediaItemModel,
        startMs: Long,
        endMs: Long,
        outputBaseName: String
    ): MediaActionResult {
        scanner.markAppMediaWrite()
        return MediaEditHelper.trimAudioFile(context, item, startMs, endMs, outputBaseName)
    }

    suspend fun setAsRingtone(item: MediaItemModel): MediaActionResult =
        MediaEditHelper.setAsRingtone(context, item)

    suspend fun deleteMediaItem(item: MediaItemModel): MediaActionResult {
        scanner.markAppMediaWrite()
        return MediaEditHelper.deleteMediaItem(context, item)
    }

    suspend fun deleteMediaItemsBatch(items: List<MediaItemModel>): BatchDeleteResult {
        scanner.markAppMediaWrite()
        return MediaEditHelper.deleteMediaItemsBatch(context, items)
    }

    fun buildShareIntent(item: MediaItemModel): android.content.Intent? =
        MediaEditHelper.buildShareIntent(context, item)

    fun buildMultiShareIntent(items: List<MediaItemModel>): android.content.Intent? =
        MediaEditHelper.buildMultiShareIntent(context, items)
}

private val audioSessionJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

data class ResolvedRestoredQueue(
    val validQueue: List<MediaItemModel>,
    val startIndex: Int,
    val startPositionMs: Long
)

fun encodeAudioQueueJson(queue: List<MediaItemModel>): String =
    runCatching { audioSessionJson.encodeToString(queue) }.getOrDefault("[]")

fun decodeAudioQueueJson(json: String): List<MediaItemModel> =
    if (json.isBlank()) emptyList()
    else runCatching { audioSessionJson.decodeFromString<List<MediaItemModel>>(json) }.getOrDefault(emptyList())

suspend fun resolveRestoredAudioQueue(
    queue: List<MediaItemModel>,
    savedIndex: Int,
    savedPositionMs: Long,
    isReadable: suspend (String) -> Boolean
): ResolvedRestoredQueue? {
    if (queue.isEmpty()) return null
    val clampedIndex = savedIndex.coerceIn(0, queue.lastIndex)

    if (queue.size <= 60) {
        val validIndexed = mutableListOf<Pair<Int, MediaItemModel>>()
        for ((idx, item) in queue.withIndex()) {
            if (isReadable(item.uri)) {
                validIndexed.add(idx to item)
            }
        }
        if (validIndexed.isEmpty()) return null
        val exactMatchPos = validIndexed.indexOfFirst { it.first == clampedIndex }
        if (exactMatchPos >= 0) {
            return ResolvedRestoredQueue(
                validQueue = validIndexed.map { it.second },
                startIndex = exactMatchPos,
                startPositionMs = savedPositionMs.coerceAtLeast(0L)
            )
        }
        val nextAfterPos = validIndexed.indexOfFirst { it.first > clampedIndex }
        val fallbackPos = if (nextAfterPos >= 0) nextAfterPos else 0
        return ResolvedRestoredQueue(
            validQueue = validIndexed.map { it.second },
            startIndex = fallbackPos,
            startPositionMs = 0L
        )
    }

    if (isReadable(queue[clampedIndex].uri)) {
        return ResolvedRestoredQueue(
            validQueue = queue,
            startIndex = clampedIndex,
            startPositionMs = savedPositionMs.coerceAtLeast(0L)
        )
    }

    for (offset in 1 until queue.size) {
        val idx = (clampedIndex + offset) % queue.size
        if (isReadable(queue[idx].uri)) {
            return ResolvedRestoredQueue(
                validQueue = queue,
                startIndex = idx,
                startPositionMs = 0L
            )
        }
    }
    return null
}

private fun CachedMediaEntity.toModel(): MediaItemModel = MediaItemModel(
    id = id,
    uri = uri,
    title = title,
    artist = artist,
    album = album,
    albumArtUri = albumArtUri,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    dateAddedSec = dateAddedSec,
    folderName = folderName,
    folderPath = folderPath,
    mimeType = mimeType,
    width = width,
    height = height,
    isVideo = isVideo,
    formatLabel = formatLabel,
    filePath = filePath,
    displayName = displayName,
    genre = genre,
    year = year,
    bitrateKbps = bitrateKbps,
    trackNumber = trackNumber
)

private fun MediaItemModel.toCachedEntity(): CachedMediaEntity = CachedMediaEntity(
    uri = uri,
    id = id,
    title = title,
    artist = artist,
    album = album,
    albumArtUri = albumArtUri,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    dateAddedSec = dateAddedSec,
    folderName = folderName,
    folderPath = folderPath,
    mimeType = mimeType,
    width = width,
    height = height,
    isVideo = isVideo,
    formatLabel = formatLabel,
    filePath = filePath,
    displayName = displayName,
    genre = genre,
    year = year,
    bitrateKbps = bitrateKbps,
    trackNumber = trackNumber
)
