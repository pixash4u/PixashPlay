package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

object VideoFramePreviewExtractor {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val cache = LruCache<String, Bitmap>(28)

    private val retrieverLock = Any()
    private var activeUri: String? = null
    private var retriever: MediaMetadataRetriever? = null

    suspend fun extractThumbnail(
        context: Context,
        mediaUri: String,
        positionMs: Long
    ): Bitmap? {
        if (mediaUri.isBlank()) return null
        val bucketMs = (positionMs.coerceAtLeast(0L) / 2000L) * 2000L
        val key = "${mediaUri.hashCode()}:$bucketMs"
        cache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        val parsed = Uri.parse(mediaUri)
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "smb" || scheme == "ftp") {
            return null
        }

        return withContext(decodeDispatcher) {
            cache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }
            synchronized(retrieverLock) {
                runCatching {
                    val r = ensureRetrieverLocked(context, mediaUri, parsed) ?: return@runCatching null
                    val timeUs = bucketMs * 1000L
                    val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        r.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            320,
                            180
                        )
                    } else {
                        r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                            val scaled = Bitmap.createScaledBitmap(raw, 320, 180, true)
                            if (scaled !== raw) raw.recycle()
                            scaled
                        }
                    }
                    if (bmp != null) {
                        cache.put(key, bmp)
                    }
                    bmp
                }.getOrNull()
            }
        }
    }

    private fun ensureRetrieverLocked(
        context: Context,
        mediaUri: String,
        parsed: Uri
    ): MediaMetadataRetriever? {
        if (activeUri != mediaUri || retriever == null) {
            runCatching { retriever?.release() }
            retriever = null
            activeUri = null
            val fresh = MediaMetadataRetriever()
            val ok = runCatching {
                fresh.setDataSource(context, parsed)
                true
            }.getOrDefault(false)
            if (!ok) {
                runCatching { fresh.release() }
                return null
            }
            retriever = fresh
            activeUri = mediaUri
        }
        return retriever
    }

    fun release() {
        synchronized(retrieverLock) {
            runCatching { retriever?.release() }
            retriever = null
            activeUri = null
        }
    }
}
