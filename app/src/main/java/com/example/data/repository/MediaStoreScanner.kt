package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.MediaItemModel
import com.example.data.model.resolveResolutionBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreScanner(private val context: Context) {

    private val audioExtensions = setOf("mp3", "aac", "flac", "wav", "ogg", "opus", "m4a", "amr", "wma", "m4b")
    private val videoExtensions = setOf("mp4", "mkv", "avi", "webm", "mov", "3gp", "m4v", "ts", "flv")

    @Volatile
    private var suppressObserverUntilElapsedMs: Long = 0L

    fun markAppMediaWrite(windowMs: Long = 6_000L) {
        val target = SystemClock.elapsedRealtime() + windowMs.coerceAtLeast(1_000L)
        if (target > suppressObserverUntilElapsedMs) {
            suppressObserverUntilElapsedMs = target
        }
    }

    fun isWithinAppWriteSuppression(): Boolean =
        SystemClock.elapsedRealtime() < suppressObserverUntilElapsedMs

    fun observeMediaStoreChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                if (selfChange || isWithinAppWriteSuppression()) return
                trySend(Unit)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                if (selfChange || isWithinAppWriteSuppression()) return
                trySend(Unit)
            }
        }

        val resolver = context.contentResolver
        runCatching {
            resolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            resolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        }.onFailure { err ->
            Log.w(TAG, "Failed to register MediaStore ContentObserver", err)
        }

        awaitClose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    suspend fun scanAudio(): List<MediaItemModel> = withContext(Dispatchers.IO) {
        val results = mutableListOf<MediaItemModel>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val baseProjection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            baseProjection.add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            baseProjection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            baseProjection.add(MediaStore.MediaColumns.IS_TRASHED)
            baseProjection.add(MediaStore.MediaColumns.GENRE)
        }

        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC, ${MediaStore.Audio.Media._ID} DESC"

        val cursor = querySafely(collection, baseProjection.toTypedArray(), sortOrder)
            ?: querySafely(
                collection,
                arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.ALBUM_ID,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.SIZE,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.MIME_TYPE
                ),
                sortOrder
            )

        cursor?.use { c ->
            val idCol = c.getColumnIndex(MediaStore.Audio.Media._ID)
            if (idCol < 0) return@use
            val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val displayCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val dateCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val mimeCol = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)
            val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            } else -1
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
            } else -1
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.MediaColumns.GENRE)
            } else -1

            while (c.moveToNext()) {
                if (trashedCol >= 0 && c.safeInt(trashedCol) == 1) continue

                val id = c.getLong(idCol)
                val displayName = c.safeString(displayCol)
                val rawTitle = c.safeString(titleCol)
                val mime = c.safeString(mimeCol)
                val size = c.safeLong(sizeCol)
                val duration = c.safeLong(durationCol)
                val ext = displayName.substringAfterLast('.', "").lowercase()

                val isAudio = mime.startsWith("audio/") || ext in audioExtensions ||
                    mime.equals("application/ogg", ignoreCase = true)
                if (!isAudio && displayName.isBlank() && rawTitle.isBlank()) continue
                if (size <= 0L && duration <= 0L && displayName.isBlank()) continue

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                ).toString()

                val albumId = c.safeLong(albumIdCol)
                val artUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()
                } else null

                val title = rawTitle.ifBlank {
                    displayName.substringBeforeLast('.').ifBlank { "Audio Track #$id" }
                }
                val rawArtist = c.safeString(artistCol)
                val artist = if (rawArtist.isNotBlank() && rawArtist != "<unknown>") rawArtist else "Unknown Artist"
                val rawAlbum = c.safeString(albumCol)
                val album = if (rawAlbum.isNotBlank() && rawAlbum != "<unknown>") rawAlbum else "Single"

                val path = c.safeString(dataCol)
                val relPath = c.safeString(relPathCol)
                val folderName = c.safeString(bucketCol).ifBlank {
                    extractFolderName(path, relPath)
                }
                val folderPath = relPath.ifBlank { File(path).parent ?: folderName }

                val formatLabel = ext.uppercase().ifBlank {
                    mime.substringAfterLast('/').uppercase().take(5).ifBlank { "AUDIO" }
                }

                val rawGenre = c.safeString(genreCol).let { g ->
                    if (g.equals("<unknown>", ignoreCase = true)) "" else g.trim()
                }
                results.add(
                    MediaItemModel(
                        id = id,
                        uri = contentUri,
                        title = title,
                        artist = artist,
                        album = album,
                        albumArtUri = artUri,
                        durationMs = duration,
                        sizeBytes = size,
                        dateAddedSec = c.safeLong(dateCol),
                        folderName = folderName,
                        folderPath = folderPath,
                        mimeType = mime.ifBlank { "audio/*" },
                        isVideo = false,
                        formatLabel = formatLabel,
                        filePath = path.ifBlank { relPath + displayName },
                        displayName = displayName,
                        genre = rawGenre,
                        year = c.safeInt(yearCol),
                        trackNumber = c.safeInt(trackCol)
                    )
                )
            }
        }
        results
    }

    suspend fun scanVideos(): List<MediaItemModel> = withContext(Dispatchers.IO) {
        val results = mutableListOf<MediaItemModel>()
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        val baseProjection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            baseProjection.add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            baseProjection.add(MediaStore.Video.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            baseProjection.add(MediaStore.MediaColumns.IS_TRASHED)
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC, ${MediaStore.Video.Media._ID} DESC"

        val cursor = querySafely(collection, baseProjection.toTypedArray(), sortOrder)
            ?: querySafely(
                collection,
                arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.TITLE,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.DURATION,
                    MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_ADDED,
                    MediaStore.Video.Media.MIME_TYPE,
                    MediaStore.Video.Media.WIDTH,
                    MediaStore.Video.Media.HEIGHT
                ),
                sortOrder
            )

        cursor?.use { c ->
            val idCol = c.getColumnIndex(MediaStore.Video.Media._ID)
            if (idCol < 0) return@use
            val titleCol = c.getColumnIndex(MediaStore.Video.Media.TITLE)
            val displayCol = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val durationCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeCol = c.getColumnIndex(MediaStore.Video.Media.SIZE)
            val dateCol = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
            val mimeCol = c.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
            val widthCol = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
            val heightCol = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
            val dataCol = c.getColumnIndex(MediaStore.Video.Media.DATA)
            val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            } else -1
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
            } else -1
            val trashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                c.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
            } else -1

            while (c.moveToNext()) {
                if (trashedCol >= 0 && c.safeInt(trashedCol) == 1) continue

                val id = c.getLong(idCol)
                val displayName = c.safeString(displayCol)
                val rawTitle = c.safeString(titleCol)
                val mime = c.safeString(mimeCol)
                val size = c.safeLong(sizeCol)
                val duration = c.safeLong(durationCol)
                val ext = displayName.substringAfterLast('.', "").lowercase()

                val isVideo = mime.startsWith("video/") || ext in videoExtensions
                if (!isVideo && displayName.isBlank() && rawTitle.isBlank()) continue
                if (size <= 0L && duration <= 0L && displayName.isBlank()) continue

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    id
                ).toString()

                val title = rawTitle.ifBlank {
                    displayName.substringBeforeLast('.').ifBlank { "Video #$id" }
                }
                val width = c.safeInt(widthCol)
                val height = c.safeInt(heightCol)
                val path = c.safeString(dataCol)
                val relPath = c.safeString(relPathCol)
                val folderName = c.safeString(bucketCol).ifBlank {
                    extractFolderName(path, relPath)
                }
                val folderPath = relPath.ifBlank { File(path).parent ?: folderName }

                results.add(
                    MediaItemModel(
                        id = id,
                        uri = contentUri,
                        title = title,
                        artist = folderName,
                        album = folderName,
                        albumArtUri = contentUri,
                        durationMs = duration,
                        sizeBytes = size,
                        dateAddedSec = c.safeLong(dateCol),
                        folderName = folderName,
                        folderPath = folderPath,
                        mimeType = mime.ifBlank { "video/*" },
                        width = width,
                        height = height,
                        isVideo = true,
                        formatLabel = resolveResolutionBadge(width, height, ext.ifBlank { mime }),
                        filePath = path.ifBlank { relPath + displayName },
                        displayName = displayName
                    )
                )
            }
        }
        results
    }

    private fun querySafely(
        collection: Uri,
        projection: Array<String>,
        sortOrder: String
    ): Cursor? {
        return try {
            context.contentResolver.query(collection, projection, null, null, sortOrder)
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission missing when querying $collection", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query $collection with projection", e)
            null
        }
    }

    suspend fun inspectExternalUri(uri: Uri): MediaItemModel? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment ?: "Media File"
            var sizeBytes = 0L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val mime = resolver.getType(uri) ?: guessMimeFromName(displayName)
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val isVideo = mime.startsWith("video/") || ext in videoExtensions

            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.').ifBlank { displayName }
            var artist = if (isVideo) "Picked Video" else "Unknown Artist"
            var album = "Picked Media"
            var durationMs = 0L
            var width = 0
            var height = 0
            var genre = ""
            var year = 0
            var trackNumber = 0

            runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.trim().orEmpty()
                year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.trim()?.take(4)?.toIntOrNull() ?: 0
                trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    ?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
            }
            runCatching { retriever.release() }

            MediaItemModel(
                id = uri.toString().hashCode().toLong(),
                uri = uri.toString(),
                title = title,
                artist = artist,
                album = album,
                albumArtUri = if (isVideo) uri.toString() else null,
                durationMs = durationMs,
                sizeBytes = sizeBytes,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                folderName = "Picked Files",
                folderPath = "Picked Files",
                mimeType = mime,
                width = width,
                height = height,
                isVideo = isVideo,
                formatLabel = if (isVideo) {
                    resolveResolutionBadge(width, height, ext.ifBlank { mime })
                } else {
                    ext.uppercase().ifBlank { "AUDIO" }
                },
                filePath = uri.path ?: displayName,
                displayName = displayName,
                genre = genre,
                year = year,
                trackNumber = trackNumber
            )
        }.getOrNull()
    }

    private fun extractFolderName(fullPath: String, relativePath: String): String {
        val candidate = relativePath.trim('/').substringAfterLast('/', "")
        if (candidate.isNotBlank()) return candidate
        if (fullPath.isNotBlank()) {
            val parent = File(fullPath).parentFile?.name
            if (!parent.isNullOrBlank()) return parent
        }
        return "Internal Storage"
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "3gp" -> "video/3gpp"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "opus" -> "audio/opus"
            "aac" -> "audio/aac"
            "m4a" -> "audio/mp4"
            else -> "audio/mpeg"
        }
    }

    private fun Cursor.safeString(index: Int): String =
        if (index >= 0) getString(index) ?: "" else ""

    private fun Cursor.safeLong(index: Int): Long =
        if (index >= 0) getLong(index) else 0L

    private fun Cursor.safeInt(index: Int): Int =
        if (index >= 0) getInt(index) else 0

    companion object {
        private const val TAG = "MediaStoreScanner"
    }
}
