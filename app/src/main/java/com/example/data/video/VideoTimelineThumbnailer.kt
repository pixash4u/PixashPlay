package com.example.data.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.data.local.PixashDao
import com.example.data.local.VideoMetadataEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.VideoThumbnailPositionOption
import com.example.playback.PlaybackContentionGuard
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sqrt

data class FrameQualityScore(
    val meanLuma: Double,
    val stdDev: Double,
    val edgeScore: Double,
    val isAcceptable: Boolean,
    val compositeScore: Double
)

class VideoTimelineThumbnailer(
    private val context: Context,
    private val dao: PixashDao
) {
    private val cacheDir: File by lazy {
        File(context.cacheDir, "video_auto_thumbs").apply { if (!exists()) mkdirs() }
    }

    private val concurrencyGate = Semaphore(permits = 2)
    private val inFlight = ConcurrentHashMap<String, Deferred<String?>>()

    fun computeFingerprint(item: MediaItemModel, option: VideoThumbnailPositionOption): String {
        return "${item.sizeBytes}:${item.dateAddedSec}:${item.durationMs}:${option.name}"
    }

    suspend fun getOrGenerateThumbnail(
        item: MediaItemModel,
        option: VideoThumbnailPositionOption,
        hasManualCustomThumb: Boolean,
        targetWidthPx: Int = 360,
        targetHeightPx: Int = 204
    ): String? {
        if (!item.isVideo || hasManualCustomThumb) return null
        if (item.uri.contains("/private_vault/")) return null
        if (PlaybackContentionGuard.isVideoPlaybackActive) return null
        val isPriv = withContext(Dispatchers.IO) { runCatching { dao.getPrivateItemByUri(item.uri) != null }.getOrDefault(false) }
        if (isPriv) return null

        val fingerprint = computeFingerprint(item, option)
        val existingMeta = withContext(Dispatchers.IO) { dao.getVideoMetadata(item.uri) }
        val existingPath = existingMeta?.autoThumbPath
        if (existingMeta != null &&
            existingMeta.autoThumbFingerprint == fingerprint &&
            !existingPath.isNullOrBlank()
        ) {
            val existingFile = File(existingPath.removePrefix("file://"))
            if (existingFile.exists() && existingFile.length() > 128L) {
                return existingPath
            }
        }

        val deferred = inFlight.computeIfAbsent(item.uri) {
            CompletableDeferred()
        }
        // Only the coroutine that created the entry extracts; others await or return quickly
        val createdByMe = (deferred as? CompletableDeferred<String?>)?.let { d ->
            if (d.isCompleted) return@let false
            true
        } ?: false

        if (!createdByMe) {
            return runCatching { deferred.await() }.getOrNull()
        }

        val completable = deferred as CompletableDeferred<String?>
        return try {
            val result = concurrencyGate.withPermit {
                if (PlaybackContentionGuard.isVideoPlaybackActive) {
                    null
                } else {
                    extractBestThumbnail(
                        item = item,
                        option = option,
                        fingerprint = fingerprint,
                        targetWidthPx = targetWidthPx.coerceIn(160, 480),
                        targetHeightPx = targetHeightPx.coerceIn(90, 480)
                    )
                }
            }
            completable.complete(result)
            result
        } catch (t: Throwable) {
            completable.complete(null)
            null
        } finally {
            inFlight.remove(item.uri, completable)
        }
    }

    suspend fun regenerateAll() = withContext(Dispatchers.IO) {
        dao.clearAllAutoThumbnails()
        runCatching {
            cacheDir.listFiles()?.forEach { file ->
                file.delete()
            }
        }
    }

    private suspend fun extractBestThumbnail(
        item: MediaItemModel,
        option: VideoThumbnailPositionOption,
        fingerprint: String,
        targetWidthPx: Int,
        targetHeightPx: Int
    ): String? = withContext(Dispatchers.IO) {
        val candidatesUs = computeCandidateTimesUs(item.durationMs, option)
        val retriever = MediaMetadataRetriever()
        var bestBitmap: Bitmap? = null
        var bestScore = Double.NEGATIVE_INFINITY
        var bestWasAcceptable = false

        try {
            val parsedUri = Uri.parse(item.uri)
            if (parsedUri.scheme == "content" || parsedUri.scheme == "file") {
                retriever.setDataSource(context, parsedUri)
            } else if (item.filePath.isNotBlank()) {
                retriever.setDataSource(item.filePath)
            } else {
                return@withContext null
            }

            for (timeUs in candidatesUs) {
                if (PlaybackContentionGuard.isVideoPlaybackActive) {
                    return@withContext null
                }
                val frame = extractScaledFrame(retriever, timeUs, targetWidthPx, targetHeightPx) ?: continue
                val quality = scoreBitmapQuality(frame)
                if (quality.isAcceptable) {
                    if (!bestWasAcceptable || quality.compositeScore > bestScore) {
                        bestBitmap?.recycle()
                        bestBitmap = frame
                        bestScore = quality.compositeScore
                        bestWasAcceptable = true
                    } else {
                        frame.recycle()
                    }
                    // Good clear frame on first candidate can return immediately to save CPU
                    if (timeUs == candidatesUs.firstOrNull()) {
                        break
                    }
                } else {
                    if (!bestWasAcceptable && quality.compositeScore > bestScore) {
                        bestBitmap?.recycle()
                        bestBitmap = frame
                        bestScore = quality.compositeScore
                    } else {
                        frame.recycle()
                    }
                }
            }

            val chosen = bestBitmap ?: return@withContext null
            val outFile = File(cacheDir, "${sha1Short(item.uri)}.jpg")
            val tmpFile = File(cacheDir, "${sha1Short(item.uri)}.tmp")
            FileOutputStream(tmpFile).use { out ->
                chosen.compress(Bitmap.CompressFormat.JPEG, 84, out)
            }
            if (outFile.exists()) outFile.delete()
            tmpFile.renameTo(outFile)
            enforceDiskCacheBudget(maxBytes = 48L * 1024L * 1024L, maxFiles = 400)

            val fileUri = Uri.fromFile(outFile).toString()
            val parsed = VideoFilenameClassifier.parseFilename(item.displayName.ifBlank { item.title }, item.year)
            val current = dao.getVideoMetadata(item.uri)
            dao.upsertVideoMetadata(
                (current ?: VideoMetadataEntity(
                    mediaUri = item.uri,
                    cleanedTitle = parsed.cleanedTitle,
                    extractedYear = parsed.year,
                    parsedSeriesName = parsed.seriesName,
                    parsedSeason = parsed.season,
                    parsedEpisode = parsed.episode
                )).copy(
                    autoThumbPath = fileUri,
                    autoThumbFingerprint = fingerprint,
                    updatedAt = System.currentTimeMillis()
                )
            )
            fileUri
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { bestBitmap?.recycle() }
            runCatching { retriever.release() }
        }
    }

    private fun extractScaledFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetW,
                    targetH
                )
            } else {
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: return null
                val scale = minOf(
                    targetW.toFloat() / raw.width.coerceAtLeast(1),
                    targetH.toFloat() / raw.height.coerceAtLeast(1),
                    1f
                )
                if (scale >= 0.98f) {
                    raw
                } else {
                    val sw = (raw.width * scale).toInt().coerceAtLeast(64)
                    val sh = (raw.height * scale).toInt().coerceAtLeast(36)
                    Bitmap.createScaledBitmap(raw, sw, sh, true).also {
                        if (it !== raw) raw.recycle()
                    }
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun enforceDiskCacheBudget(maxBytes: Long, maxFiles: Int) {
        val files = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".jpg") } ?: return
        var totalSize = files.sumOf { it.length() }
        if (files.size <= maxFiles && totalSize <= maxBytes) return
        val ordered = files.sortedBy { it.lastModified() }
        var remainingCount = ordered.size
        for (f in ordered) {
            if (remainingCount <= maxFiles && totalSize <= maxBytes) break
            val len = f.length()
            if (f.delete()) {
                totalSize -= len
                remainingCount--
            }
        }
    }

    companion object {
        fun computePrimaryTimeMs(durationMs: Long, option: VideoThumbnailPositionOption): Long {
            if (durationMs <= 0L) return 0L
            val maxAllowedMs = when (option) {
                VideoThumbnailPositionOption.AUTO -> (durationMs * 0.30).toLong()
                else -> (durationMs * 0.92).toLong()
            }
            val rawMs = when (option) {
                VideoThumbnailPositionOption.AUTO -> {
                    val minutes = durationMs / 60_000.0
                    when {
                        minutes < 6.0 -> (durationMs * 0.25).toLong()
                        minutes < 30.0 -> 150_000L // 2.5 min
                        minutes <= 90.0 -> 600_000L // 10 min
                        else -> 1_500_000L // 25 min
                    }
                }
                VideoThumbnailPositionOption.PERCENT_10 -> (durationMs * 0.10).toLong()
                VideoThumbnailPositionOption.PERCENT_25 -> (durationMs * 0.25).toLong()
                VideoThumbnailPositionOption.MIN_2 -> 120_000L
                VideoThumbnailPositionOption.MIN_10 -> 600_000L
                VideoThumbnailPositionOption.MIN_25 -> 1_500_000L
            }
            return rawMs.coerceIn(0L, maxAllowedMs.coerceAtLeast(0L))
        }

        fun computeCandidateTimesUs(durationMs: Long, option: VideoThumbnailPositionOption): List<Long> {
            if (durationMs <= 0L) return listOf(0L)
            val baseMs = computePrimaryTimeMs(durationMs, option)
            val capMs = if (option == VideoThumbnailPositionOption.AUTO) {
                (durationMs * 0.30).toLong()
            } else {
                (durationMs * 0.92).toLong()
            }.coerceAtLeast(1_000L)

            val offsetsMs = listOf(0L, 60_000L, 180_000L, -60_000L)
            return offsetsMs
                .map { offset -> (baseMs + offset).coerceIn(0L, capMs) }
                .distinct()
                .map { it * 1000L }
        }

        fun scoreBitmapQuality(bitmap: Bitmap): FrameQualityScore {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 4 || h <= 4) {
                return FrameQualityScore(0.0, 0.0, 0.0, isAcceptable = false, compositeScore = -1000.0)
            }
            val sampleW = minOf(w, 64)
            val sampleH = minOf(h, 36)
            val stepX = (w / sampleW).coerceAtLeast(1)
            val stepY = (h / sampleH).coerceAtLeast(1)
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            val lumas = IntArray(sampleW * sampleH)
            var idx = 0
            for (sy in 0 until sampleH) {
                val py = (sy * stepY).coerceAtMost(h - 1)
                val rowOff = py * w
                for (sx in 0 until sampleW) {
                    val px = (sx * stepX).coerceAtMost(w - 1)
                    val c = pixels[rowOff + px]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    lumas[idx++] = ((299 * r + 587 * g + 114 * b) / 1000)
                }
            }
            return evaluateFrameQuality(lumas, sampleW, sampleH)
        }

        fun evaluateFrameQuality(lumas: IntArray, width: Int, height: Int): FrameQualityScore {
            if (lumas.isEmpty() || width <= 1 || height <= 1) {
                return FrameQualityScore(0.0, 0.0, 0.0, isAcceptable = false, compositeScore = -1000.0)
            }
            var sum = 0.0
            for (v in lumas) sum += v
            val mean = sum / lumas.size

            var sqDiff = 0.0
            for (v in lumas) {
                val d = v - mean
                sqDiff += d * d
            }
            val stdDev = sqrt(sqDiff / lumas.size)

            var edgeSum = 0.0
            var edgeCount = 0
            for (y in 0 until height - 1) {
                val row = y * width
                for (x in 0 until width - 1) {
                    val center = lumas[row + x]
                    val dx = abs(center - lumas[row + x + 1])
                    val dy = abs(center - lumas[row + width + x])
                    edgeSum += (dx + dy) * 0.5
                    edgeCount++
                }
            }
            val edgeScore = if (edgeCount > 0) edgeSum / edgeCount else 0.0

            val notTooDark = mean >= 22.0
            val notAlmostBlack = mean >= 14.0 && stdDev >= 10.0
            val notBlurry = edgeScore >= 3.2 || stdDev >= 28.0
            val isAcceptable = notTooDark && notAlmostBlack && notBlurry
            val darkPenalty = if (mean < 24.0) (24.0 - mean) * 3.0 else 0.0
            val composite = stdDev + edgeScore * 2.5 - darkPenalty

            return FrameQualityScore(
                meanLuma = mean,
                stdDev = stdDev,
                edgeScore = edgeScore,
                isAcceptable = isAcceptable,
                compositeScore = composite
            )
        }

        private fun sha1Short(input: String): String {
            val md = MessageDigest.getInstance("SHA-1")
            val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
            return bytes.take(12).joinToString("") { "%02x".format(it) }
        }
    }
}
