package com.example.data.repository

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.example.data.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class MediaDetailsInfo(
    val format: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val sizeBytes: Long,
    val filePath: String,
    val durationMs: Long,
    val artist: String,
    val album: String,
    val genre: String,
    val year: Int,
    val width: Int,
    val height: Int,
    val videoCodec: String = "",
    val frameRate: Float = 0f,
    val audioCodec: String = "",
    val audioChannels: Int = 0,
    val audioLanguage: String = ""
)

sealed interface MediaActionResult {
    data class Success(val message: String, val updatedUri: String? = null) : MediaActionResult
    data class NeedsIntentSender(val intentSender: IntentSender) : MediaActionResult
    data object NeedsWriteSettingsPermission : MediaActionResult
    data class Failure(val message: String) : MediaActionResult
}

sealed interface BatchDeleteResult {
    data class Success(val deletedUris: List<String>, val message: String) : BatchDeleteResult
    data class NeedsIntentSender(
        val intentSender: IntentSender,
        val targetItems: List<MediaItemModel>,
        val fileDeletedUris: List<String>
    ) : BatchDeleteResult
    data class Failure(val message: String) : BatchDeleteResult
}

object MediaEditHelper {

    fun friendlyCodecLabel(mime: String?): String {
        val m = mime?.lowercase()?.trim().orEmpty()
        if (m.isBlank()) return ""
        return when {
            m.contains("avc") || m.contains("h264") -> "H.264 (AVC)"
            m.contains("hevc") || m.contains("h265") -> "H.265 (HEVC)"
            m.contains("vp09") || m.contains("vp9") -> "VP9"
            m.contains("vp08") || m.contains("vp8") -> "VP8"
            m.contains("av01") -> "AV1"
            m.contains("mp4v") -> "MPEG-4"
            m.contains("mp4a") || m.contains("aac") -> "AAC"
            m.contains("mpeg") && m.startsWith("audio") -> "MP3"
            m.contains("opus") -> "Opus"
            m.contains("vorbis") -> "Vorbis"
            m.contains("flac") -> "FLAC"
            m.contains("eac3") -> "E-AC-3 (Dolby Digital+)"
            m.contains("ac3") -> "AC-3 (Dolby Digital)"
            m.contains("raw") -> "PCM"
            else -> m.substringAfter('/').uppercase()
        }
    }

    suspend fun extractMediaDetails(
        context: Context,
        item: MediaItemModel
    ): MediaDetailsInfo = withContext(Dispatchers.IO) {
        val uri = Uri.parse(item.uri)
        var bitrateKbps = item.bitrateKbps
        var sampleRateHz = 0
        var genre = item.genre
        var year = item.year
        var filePath = item.filePath.ifBlank { item.uri }
        var sizeBytes = item.sizeBytes
        var durationMs = item.durationMs
        var width = item.width
        var height = item.height
        var videoCodec = ""
        var frameRate = 0f
        var audioCodec = ""
        var audioChannels = 0
        var audioLanguage = ""

        if (uri.scheme == "content") {
            runCatching {
                val cols = mutableListOf(
                    MediaStore.MediaColumns.DATA,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.SIZE
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cols.add(MediaStore.MediaColumns.RELATIVE_PATH)
                }
                context.contentResolver.query(uri, cols.toTypedArray(), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val dataIdx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                        val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                        } else -1
                        val nameIdx = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)

                        val rawData = if (dataIdx >= 0) c.getString(dataIdx) ?: "" else ""
                        val relPath = if (relIdx >= 0) c.getString(relIdx) ?: "" else ""
                        val disp = if (nameIdx >= 0) c.getString(nameIdx) ?: "" else ""
                        if (rawData.isNotBlank()) {
                            filePath = rawData
                        } else if (relPath.isNotBlank() || disp.isNotBlank()) {
                            filePath = "/storage/emulated/0/$relPath$disp"
                        }
                        if (sizeBytes <= 0L && sizeIdx >= 0) {
                            sizeBytes = c.getLong(sizeIdx)
                        }
                    }
                }
            }
        } else if (uri.scheme == "file" && uri.path != null) {
            filePath = uri.path!!
        }

        val isLocalUri = uri.scheme == "content" || uri.scheme == "file" || uri.scheme == null
        if (isLocalUri) {
            val retriever = MediaMetadataRetriever()
            try {
                runCatching {
                    retriever.setDataSource(context, uri)
                    val rawBitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                    if (rawBitrate > 0L) bitrateKbps = (rawBitrate / 1000L).toInt()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val fpsMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
                        if (fpsMeta != null && fpsMeta > 0f) frameRate = fpsMeta
                    }
                    if (genre.isBlank()) {
                        genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() } ?: ""
                    }
                    if (year <= 0) {
                        year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                            ?.take(4)?.toIntOrNull() ?: 0
                    }
                    if (durationMs <= 0L) {
                        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    }
                    if (width <= 0) {
                        width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    }
                    if (height <= 0) {
                        height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    }
                }
            } finally {
                runCatching { retriever.release() }
            }

            val extractor = MediaExtractor()
            try {
                runCatching {
                    extractor.setDataSource(context, uri, null)
                    for (i in 0 until extractor.trackCount) {
                        val fmt = extractor.getTrackFormat(i)
                        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/") && videoCodec.isBlank()) {
                            videoCodec = friendlyCodecLabel(mime)
                            if (frameRate <= 0f && fmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                                frameRate = runCatching { fmt.getFloat(MediaFormat.KEY_FRAME_RATE) }
                                    .getOrElse { fmt.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                            }
                            if (width <= 0 && fmt.containsKey(MediaFormat.KEY_WIDTH)) {
                                width = fmt.getInteger(MediaFormat.KEY_WIDTH)
                            }
                            if (height <= 0 && fmt.containsKey(MediaFormat.KEY_HEIGHT)) {
                                height = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                            }
                            if (bitrateKbps <= 0 && fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                                bitrateKbps = (fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000).coerceAtLeast(0)
                            }
                        } else if (mime.startsWith("audio/") && audioCodec.isBlank()) {
                            audioCodec = friendlyCodecLabel(mime)
                            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                audioChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            if (sampleRateHz <= 0 && fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRateHz = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_LANGUAGE)) {
                                audioLanguage = fmt.getString(MediaFormat.KEY_LANGUAGE)?.uppercase().orEmpty()
                            }
                            if (!item.isVideo && bitrateKbps <= 0 && fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                                bitrateKbps = (fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000).coerceAtLeast(0)
                            }
                        }
                    }
                }
            } finally {
                runCatching { extractor.release() }
            }
        }

        MediaDetailsInfo(
            format = item.formatLabel.ifBlank { item.mimeType.substringAfterLast('/').uppercase() },
            mimeType = item.mimeType,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            sizeBytes = sizeBytes,
            filePath = filePath,
            durationMs = durationMs,
            artist = item.artist,
            album = item.album,
            genre = genre,
            year = year,
            width = width,
            height = height,
            videoCodec = videoCodec,
            frameRate = frameRate,
            audioCodec = audioCodec,
            audioChannels = audioChannels,
            audioLanguage = audioLanguage
        )
    }

    suspend fun tryUpdateMediaStoreTags(
        context: Context,
        uriString: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int
    ): Boolean = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        if (!uriString.startsWith("content://media/")) return@withContext false
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.ALBUM, album)
                if (year > 0) put(MediaStore.Audio.Media.YEAR, year)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && genre.isNotBlank()) {
                    put(MediaStore.Audio.AudioColumns.GENRE, genre)
                }
            }
            context.contentResolver.update(uri, values, null, null) > 0
        }.getOrDefault(false)
    }

    fun resolveOriginalExtension(displayName: String, filePath: String, isVideo: Boolean): String {
        return displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() && it.length <= 6 }
            ?: filePath.substringAfterLast('.', "").takeIf { it.isNotBlank() && it.length <= 6 }
            ?: if (isVideo) "mp4" else "mp3"
    }

    fun buildRenamedFileNameKeepingExtension(
        requestedName: String,
        originalDisplayName: String,
        originalFilePath: String,
        isVideo: Boolean
    ): String? {
        val sanitized = requestedName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
        if (sanitized.isBlank()) return null
        val currentExt = resolveOriginalExtension(originalDisplayName, originalFilePath, isVideo)
        val extSuffix = ".$currentExt"
        val base = if (sanitized.endsWith(extSuffix, ignoreCase = true)) {
            sanitized.dropLast(extSuffix.length).trim()
        } else {
            sanitized
        }
        if (base.isBlank()) return null
        return "$base$extSuffix"
    }

    suspend fun renameMediaFile(
        context: Context,
        item: MediaItemModel,
        requestedName: String
    ): MediaActionResult = withContext(Dispatchers.IO) {
        val finalDisplayName = buildRenamedFileNameKeepingExtension(
            requestedName = requestedName,
            originalDisplayName = item.displayName,
            originalFilePath = item.filePath,
            isVideo = item.isVideo
        ) ?: return@withContext MediaActionResult.Failure("Please enter a valid file name.")

        val uri = Uri.parse(item.uri)
        return@withContext when {
            uri.scheme == "file" && uri.path != null -> {
                val src = File(uri.path!!)
                val dst = File(src.parentFile, finalDisplayName)
                if (src.exists() && src.renameTo(dst)) {
                    MediaScannerConnection.scanFile(context, arrayOf(dst.absolutePath), null, null)
                    MediaActionResult.Success(
                        message = "Renamed to $finalDisplayName",
                        updatedUri = Uri.fromFile(dst).toString()
                    )
                } else {
                    MediaActionResult.Failure("Could not rename file on disk.")
                }
            }

            item.uri.startsWith("content://media/") -> {
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, finalDisplayName)
                        put(MediaStore.MediaColumns.TITLE, finalDisplayName.substringBeforeLast('.'))
                    }
                    val updated = context.contentResolver.update(uri, values, null, null)
                    if (updated > 0) {
                        MediaActionResult.Success("Renamed to $finalDisplayName")
                    } else {
                        MediaActionResult.Failure("Could not update file name in MediaStore.")
                    }
                } catch (sec: SecurityException) {
                    when {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                            val pi = MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
                            MediaActionResult.NeedsIntentSender(pi.intentSender)
                        }
                        Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException -> {
                            MediaActionResult.NeedsIntentSender(sec.userAction.actionIntent.intentSender)
                        }
                        else -> MediaActionResult.Failure("Permission required to rename this file.")
                    }
                } catch (e: Exception) {
                    MediaActionResult.Failure("Rename failed: ${e.localizedMessage ?: "unknown error"}")
                }
            }

            DocumentsContract.isDocumentUri(context, uri) -> {
                val newUri = runCatching {
                    DocumentsContract.renameDocument(context.contentResolver, uri, finalDisplayName)
                }.getOrNull()
                if (newUri != null) {
                    MediaActionResult.Success("Renamed to $finalDisplayName", newUri.toString())
                } else {
                    MediaActionResult.Failure("Document provider does not allow renaming.")
                }
            }

            else -> MediaActionResult.Failure("Renaming is not supported for this URI.")
        }
    }

    suspend fun cropAndSaveArtwork(
        context: Context,
        mediaUri: String,
        sourceImageUri: Uri,
        zoom: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        previousArtUri: String?,
        targetAspectRatio: Float = 1f
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = decodeSampledBitmap(context, sourceImageUri, 1280)
                ?: error("Unable to read selected image.")

            val srcW = decoded.width.toFloat()
            val srcH = decoded.height.toFloat()
            val aspect = targetAspectRatio.coerceIn(0.5f, 2.5f)
            val safeZoom = zoom.coerceIn(1f, 5f)
            val baseCropW: Float
            val baseCropH: Float
            if (srcW / srcH > aspect) {
                baseCropH = (srcH / safeZoom).coerceAtLeast(16f)
                baseCropW = (baseCropH * aspect).coerceAtMost(srcW)
            } else {
                baseCropW = (srcW / safeZoom).coerceAtLeast(16f)
                baseCropH = (baseCropW / aspect).coerceAtMost(srcH)
            }

            val maxShiftX = max(0f, (srcW - baseCropW) / 2f)
            val maxShiftY = max(0f, (srcH - baseCropH) / 2f)
            val centerX = (srcW / 2f) - (offsetXFraction.coerceIn(-1f, 1f) * maxShiftX)
            val centerY = (srcH / 2f) - (offsetYFraction.coerceIn(-1f, 1f) * maxShiftY)

            val left = (centerX - baseCropW / 2f).coerceIn(0f, max(0f, srcW - baseCropW)).roundToInt()
            val top = (centerY - baseCropH / 2f).coerceIn(0f, max(0f, srcH - baseCropH)).roundToInt()
            val cropWInt = baseCropW.roundToInt().coerceIn(1, max(1, decoded.width - left))
            val cropHInt = baseCropH.roundToInt().coerceIn(1, max(1, decoded.height - top))

            val outW = if (aspect > 1.2f) 640 else 512
            val outH = if (aspect > 1.2f) 360 else 512

            val cropped = Bitmap.createBitmap(decoded, left, top, cropWInt, cropHInt)
            val scaled = if (cropWInt != outW || cropHInt != outH) {
                Bitmap.createScaledBitmap(cropped, outW, outH, true)
            } else cropped

            val artDir = File(context.filesDir, "artwork").apply { mkdirs() }
            if (!previousArtUri.isNullOrBlank() && previousArtUri.contains("/artwork/")) {
                runCatching {
                    Uri.parse(previousArtUri).path?.let { File(it).delete() }
                }
            }

            val outFile = File(artDir, "art_${abs(mediaUri.hashCode())}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            if (scaled !== cropped) scaled.recycle()
            if (cropped !== decoded) cropped.recycle()
            decoded.recycle()

            Uri.fromFile(outFile).toString()
        }
    }

    suspend fun extractVideoFramePreview(
        context: Context,
        mediaUri: String,
        positionMs: Long
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        runCatching {
            val uri = Uri.parse(mediaUri)
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else if (!mediaUri.contains("://") && mediaUri.startsWith("/")) {
                retriever.setDataSource(mediaUri)
            } else {
                retriever.setDataSource(context, uri)
            }
            val raw = retriever.getFrameAtTime(
                positionMs.coerceAtLeast(0L) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.getFrameAtTime(
                positionMs.coerceAtLeast(0L) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST
            ) ?: return@runCatching null

            val maxDim = 640f
            val ratio = min(maxDim / raw.width.coerceAtLeast(1), 360f / raw.height.coerceAtLeast(1))
            if (ratio < 1f) {
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * ratio).roundToInt().coerceAtLeast(1),
                    (raw.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== raw) raw.recycle()
                scaled
            } else {
                raw
            }
        }.getOrNull().also {
            runCatching { retriever.release() }
        }
    }

    suspend fun saveVideoFrameThumbnail(
        context: Context,
        mediaUri: String,
        positionMs: Long,
        previousArtUri: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val frame = extractVideoFramePreview(context, mediaUri, positionMs)
                ?: error("Could not extract a video frame at this position.")
            val srcW = frame.width.toFloat()
            val srcH = frame.height.toFloat()
            val targetAspect = 16f / 9f
            val cropW: Int
            val cropH: Int
            val left: Int
            val top: Int
            if (srcW / srcH > targetAspect) {
                cropH = frame.height
                cropW = (cropH * targetAspect).roundToInt().coerceIn(1, frame.width)
                left = ((frame.width - cropW) / 2).coerceAtLeast(0)
                top = 0
            } else {
                cropW = frame.width
                cropH = (cropW / targetAspect).roundToInt().coerceIn(1, frame.height)
                left = 0
                top = ((frame.height - cropH) / 2).coerceAtLeast(0)
            }
            val cropped = Bitmap.createBitmap(frame, left, top, cropW, cropH)
            val scaled = if (cropW != 640 || cropH != 360) {
                Bitmap.createScaledBitmap(cropped, 640, 360, true)
            } else cropped

            val artDir = File(context.filesDir, "artwork").apply { mkdirs() }
            if (!previousArtUri.isNullOrBlank() && previousArtUri.contains("/artwork/")) {
                runCatching {
                    Uri.parse(previousArtUri).path?.let { File(it).delete() }
                }
            }
            val outFile = File(artDir, "art_${abs(mediaUri.hashCode())}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            if (scaled !== cropped) scaled.recycle()
            if (cropped !== frame) cropped.recycle()
            frame.recycle()

            Uri.fromFile(outFile).toString()
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val largest = max(info.size.width, info.size.height)
                    if (largest > maxDim) {
                        val ratio = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                            (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    suspend fun trimAudioFile(
        context: Context,
        item: MediaItemModel,
        startMs: Long,
        endMs: Long,
        outputBaseName: String
    ): MediaActionResult = withContext(Dispatchers.IO) {
        if (endMs <= startMs + 500L) {
            return@withContext MediaActionResult.Failure("Trim duration must be at least 0.5 seconds.")
        }
        val cleanName = outputBaseName.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .ifBlank { "${item.title}_trim" }

        val srcUri = Uri.parse(item.uri)
        val extractor = MediaExtractor()
        return@withContext try {
            extractor.setDataSource(context, srcUri, null)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) {
                return@withContext MediaActionResult.Failure("No audio track found in this file.")
            }

            extractor.selectTrack(audioTrackIndex)
            val trackMime = trackFormat.getString(MediaFormat.KEY_MIME) ?: ""
            val tempDir = File(context.cacheDir, "trims").apply { mkdirs() }

            val canMuxMp4 = trackMime.equals("audio/mp4a-latm", ignoreCase = true)
            val outExt = if (canMuxMp4) "m4a" else "wav"
            val outMime = if (canMuxMp4) "audio/mp4" else "audio/wav"
            val tempFile = File(tempDir, "${cleanName}.${outExt}")
            if (tempFile.exists()) tempFile.delete()

            if (canMuxMp4) {
                trimViaMuxer(extractor, trackFormat, tempFile, startMs * 1000L, endMs * 1000L)
            } else {
                trimViaPcmWav(extractor, trackFormat, trackMime, tempFile, startMs * 1000L, endMs * 1000L)
            }

            val finalName = "$cleanName.$outExt"
            val savedUri = publishAudioToMediaStore(context, tempFile, finalName, outMime, endMs - startMs)
            tempFile.delete()

            if (savedUri != null) {
                MediaActionResult.Success("Saved trimmed audio: $finalName", savedUri.toString())
            } else {
                MediaActionResult.Failure("Failed to save trimmed audio to device storage.")
            }
        } catch (e: Exception) {
            MediaActionResult.Failure("Audio trim failed: ${e.localizedMessage ?: "unsupported codec"}")
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun trimViaMuxer(
        extractor: MediaExtractor,
        format: MediaFormat,
        outFile: File,
        startUs: Long,
        endUs: Long
    ) {
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val outTrack = muxer.addTrack(format)
            muxer.start()

            val bufferSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
            } else 256 * 1024
            val buffer = ByteBuffer.allocate(bufferSize)
            val info = MediaCodec.BufferInfo()

            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            var basePtsUs = -1L
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val pts = extractor.sampleTime
                if (pts > endUs) break
                if (pts >= startUs) {
                    if (basePtsUs < 0L) basePtsUs = pts
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = (pts - basePtsUs).coerceAtLeast(0L)
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(outTrack, buffer, info)
                }
                extractor.advance()
            }
            muxer.stop()
        } finally {
            runCatching { muxer.release() }
        }
    }

    private fun trimViaPcmWav(
        extractor: MediaExtractor,
        format: MediaFormat,
        mime: String,
        outFile: File,
        startUs: Long,
        endUs: Long
    ) {
        var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else 44100
        var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        } else 2

        val codec = MediaCodec.createDecoderByType(mime)
        var totalDataBytes = 0L

        RandomAccessFile(outFile, "rw").use { raf ->
            raf.setLength(0L)
            // Reserve 44 bytes for RIFF/WAVE header
            raf.write(ByteArray(44))

            try {
                codec.configure(format, null, null, 0)
                codec.start()

                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false

                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val pts = extractor.sampleTime
                            if (sampleSize < 0 || pts > endUs) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, extractor.sampleFlags)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0 && info.presentationTimeUs in startUs..endUs) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val chunk = ByteArray(info.size)
                                outBuf.get(chunk)
                                raf.write(chunk)
                                totalDataBytes += chunk.size
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            // Write accurate RIFF/WAVE header at start of file
            raf.seek(0L)
            raf.write(buildWavHeader(totalDataBytes, sampleRate, channels, 16))
        }
    }

    private fun buildWavHeader(
        pcmDataSize: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8L
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt((36L + pcmDataSize).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1.toShort()) // AudioFormat PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataSize.toInt())
        }.array()
    }

    private fun publishAudioToMediaStore(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        durationMs: Long
    ): Uri? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.TITLE, displayName.substringBeforeLast('.'))
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.DURATION, durationMs)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MUSIC}/Pixash Trims"
                )
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { it.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }.onFailure {
                runCatching { resolver.delete(uri, null, null) }
                return null
            }
            return uri
        } else {
            @Suppress("DEPRECATION")
            val musicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                "Pixash Trims"
            ).apply { mkdirs() }
            val target = File(musicDir, displayName)
            return runCatching {
                sourceFile.copyTo(target, overwrite = true)
                MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(mimeType), null)
                Uri.fromFile(target)
            }.getOrElse {
                val appMusic = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Pixash Trims")
                    .apply { mkdirs() }
                val fallbackTarget = File(appMusic, displayName)
                sourceFile.copyTo(fallbackTarget, overwrite = true)
                Uri.fromFile(fallbackTarget)
            }
        }
    }

    suspend fun setAsRingtone(
        context: Context,
        item: MediaItemModel
    ): MediaActionResult = withContext(Dispatchers.IO) {
        if (!Settings.System.canWrite(context)) {
            return@withContext MediaActionResult.NeedsWriteSettingsPermission
        }
        val resolver = context.contentResolver
        val srcUri = Uri.parse(item.uri)

        // Try direct update if it's already a MediaStore audio URI
        if (item.uri.startsWith("content://media/external/audio")) {
            val directSuccess = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                }
                resolver.update(srcUri, values, null, null)
                RingtoneManager.setActualDefaultRingtoneUri(
                    context,
                    RingtoneManager.TYPE_RINGTONE,
                    srcUri
                )
                true
            }.getOrDefault(false)
            if (directSuccess) {
                return@withContext MediaActionResult.Success("Set \"${item.title}\" as ringtone")
            }
        }

        // Copy to Ringtones folder in MediaStore (works reliably on Android 10+)
        return@withContext runCatching {
            val ext = item.displayName.substringAfterLast('.', "")
                .ifBlank { item.formatLabel.lowercase().takeIf { it.length in 2..4 } ?: "mp3" }
            val safeName = item.title.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "pixash_ringtone" }
            val displayName = "${safeName}_ringtone.$ext"

            val ringtoneUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Audio.Media.TITLE, item.title)
                    put(MediaStore.Audio.Media.MIME_TYPE, item.mimeType.ifBlank { "audio/mpeg" })
                    put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val inserted = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not insert ringtone into MediaStore")
                resolver.openOutputStream(inserted)?.use { out ->
                    resolver.openInputStream(srcUri)?.use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(inserted, values, null, null)
                inserted
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RINGTONES)
                    .apply { mkdirs() }
                val outFile = File(dir, displayName)
                resolver.openInputStream(srcUri)?.use { input ->
                    FileOutputStream(outFile).use { out -> input.copyTo(out) }
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DATA, outFile.absolutePath)
                    put(MediaStore.MediaColumns.TITLE, item.title)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType.ifBlank { "audio/mpeg" })
                    put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                }
                resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: Uri.fromFile(outFile)
            }

            RingtoneManager.setActualDefaultRingtoneUri(
                context,
                RingtoneManager.TYPE_RINGTONE,
                ringtoneUri
            )
            MediaActionResult.Success("Set \"${item.title}\" as default ringtone")
        }.getOrElse { err ->
            MediaActionResult.Failure("Failed to set ringtone: ${err.localizedMessage ?: "error"}")
        }
    }

    fun buildShareIntent(context: Context, item: MediaItemModel): Intent? {
        val rawUri = Uri.parse(item.uri)
        val shareUri = when (rawUri.scheme) {
            "content" -> rawUri
            "file" -> {
                val file = rawUri.path?.let { File(it) } ?: return null
                if (!file.exists()) return null
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull() ?: return null
            }
            else -> return null
        }

        val mime = item.mimeType.ifBlank { if (item.isVideo) "video/*" else "audio/*" }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${item.title}")
    }

    fun buildMultiShareIntent(context: Context, items: List<MediaItemModel>): Intent? {
        if (items.isEmpty()) return null
        if (items.size == 1) return buildShareIntent(context, items.first())
        val uris = ArrayList<Uri>()
        items.forEach { item ->
            val rawUri = Uri.parse(item.uri)
            val shareUri = when (rawUri.scheme) {
                "content" -> rawUri
                "file" -> {
                    val file = rawUri.path?.let { File(it) }
                    if (file != null && file.exists()) {
                        runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        }.getOrNull()
                    } else null
                }
                else -> null
            }
            if (shareUri != null) uris.add(shareUri)
        }
        if (uris.isEmpty()) return null
        val allVideo = items.all { it.isVideo }
        val allAudio = items.all { !it.isVideo }
        val mime = when {
            allVideo -> "video/*"
            allAudio -> "audio/*"
            else -> "*/*"
        }
        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share ${uris.size} items")
    }

    suspend fun deleteMediaItemsBatch(
        context: Context,
        items: List<MediaItemModel>
    ): BatchDeleteResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) {
            return@withContext BatchDeleteResult.Failure("No items selected.")
        }
        val directlyDeletedUris = mutableListOf<String>()
        val mediaStoreItems = mutableListOf<MediaItemModel>()

        items.forEach { item ->
            val uri = Uri.parse(item.uri)
            when {
                uri.scheme == "file" && uri.path != null -> {
                    val file = File(uri.path!!)
                    if (!file.exists() || file.delete()) {
                        directlyDeletedUris.add(item.uri)
                    }
                }
                item.uri.startsWith("content://media/") -> {
                    mediaStoreItems.add(item)
                }
                DocumentsContract.isDocumentUri(context, uri) -> {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                    directlyDeletedUris.add(item.uri)
                }
                else -> directlyDeletedUris.add(item.uri)
            }
        }

        if (mediaStoreItems.isEmpty()) {
            return@withContext if (directlyDeletedUris.isNotEmpty()) {
                BatchDeleteResult.Success(
                    deletedUris = directlyDeletedUris,
                    message = "Deleted ${directlyDeletedUris.size} item(s)"
                )
            } else {
                BatchDeleteResult.Failure("Could not delete selected files.")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val uris = mediaStoreItems.map { Uri.parse(it.uri) }
            return@withContext runCatching {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, uris)
                BatchDeleteResult.NeedsIntentSender(
                    intentSender = pi.intentSender,
                    targetItems = mediaStoreItems,
                    fileDeletedUris = directlyDeletedUris
                )
            }.getOrElse { err ->
                BatchDeleteResult.Failure("Batch delete failed: ${err.localizedMessage ?: "permission error"}")
            }
        }

        // API 26-29 fallback
        val remaining = mutableListOf<MediaItemModel>()
        var pendingRecoverable: IntentSender? = null
        for (item in mediaStoreItems) {
            val uri = Uri.parse(item.uri)
            try {
                val deleted = context.contentResolver.delete(uri, null, null)
                if (deleted > 0) {
                    directlyDeletedUris.add(item.uri)
                } else {
                    remaining.add(item)
                }
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException && pendingRecoverable == null) {
                    pendingRecoverable = sec.userAction.actionIntent.intentSender
                }
                remaining.add(item)
            }
        }
        return@withContext if (pendingRecoverable != null) {
            BatchDeleteResult.NeedsIntentSender(
                intentSender = pendingRecoverable,
                targetItems = remaining,
                fileDeletedUris = directlyDeletedUris
            )
        } else if (directlyDeletedUris.isNotEmpty()) {
            BatchDeleteResult.Success(
                deletedUris = directlyDeletedUris,
                message = "Deleted ${directlyDeletedUris.size} item(s)"
            )
        } else {
            BatchDeleteResult.Failure("Permission required to delete selected files.")
        }
    }

    suspend fun deleteMediaItem(
        context: Context,
        item: MediaItemModel
    ): MediaActionResult = withContext(Dispatchers.IO) {
        val uri = Uri.parse(item.uri)
        return@withContext when {
            uri.scheme == "file" && uri.path != null -> {
                val file = File(uri.path!!)
                if (!file.exists() || file.delete()) {
                    MediaActionResult.Success("Deleted \"${item.title}\"")
                } else {
                    MediaActionResult.Failure("Could not delete file from storage.")
                }
            }

            item.uri.startsWith("content://media/") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                    MediaActionResult.NeedsIntentSender(pi.intentSender)
                } else {
                    try {
                        val deleted = context.contentResolver.delete(uri, null, null)
                        if (deleted > 0) {
                            MediaActionResult.Success("Deleted \"${item.title}\"")
                        } else {
                            MediaActionResult.Failure("Could not delete file from MediaStore.")
                        }
                    } catch (sec: SecurityException) {
                        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                            MediaActionResult.NeedsIntentSender(sec.userAction.actionIntent.intentSender)
                        } else {
                            MediaActionResult.Failure("Permission required to delete this file.")
                        }
                    }
                }
            }

            DocumentsContract.isDocumentUri(context, uri) -> {
                runCatching {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                }
                MediaActionResult.Success("Removed \"${item.title}\" from library")
            }

            else -> MediaActionResult.Success("Removed \"${item.title}\" from library")
        }
    }
}
