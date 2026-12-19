package com.example.vault

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.example.data.local.PixashDao
import com.example.data.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class PrivateVaultStorage(private val context: Context) {

    val vaultRootDir: File
        get() = File(context.filesDir, "private_vault")

    val mediaDir: File
        get() = File(vaultRootDir, "media")

    val thumbsDir: File
        get() = File(vaultRootDir, "thumbs")

    fun ensureDirs() {
        listOf(vaultRootDir, mediaDir, thumbsDir).forEach { dir ->
            if (!dir.exists()) dir.mkdirs()
            val noMedia = File(dir, ".nomedia")
            if (!noMedia.exists()) {
                runCatching { noMedia.createNewFile() }
            }
        }
    }

    fun availableFreeBytes(): Long = runCatching {
        ensureDirs()
        StatFs(vaultRootDir.absolutePath).availableBytes
    }.getOrDefault(0L)

    fun hasEnoughSpaceFor(bytesRequired: Long, safetyMarginBytes: Long = SAFETY_MARGIN_BYTES): Boolean {
        val available = availableFreeBytes()
        return available >= (bytesRequired.coerceAtLeast(0L) + safetyMarginBytes)
    }

    suspend fun copyMediaToProtectedStorage(
        item: MediaItemModel,
        opaqueId: String,
        onBytesCopied: (Long, Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureDirs()
            val expectedBytes = resolveItemSizeBytes(item)
            if (!hasEnoughSpaceFor(expectedBytes)) {
                throw IllegalStateException("Not enough free storage space to move this file safely.")
            }
            val ext = resolveExtension(item)
            val dest = File(mediaDir, if (ext.isNotBlank()) "$opaqueId.$ext" else opaqueId)
            val srcUri = Uri.parse(item.uri)
            val input = context.contentResolver.openInputStream(srcUri)
                ?: throw IllegalStateException("Unable to read the original media file.")
            var copied = 0L
            try {
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        onBytesCopied(copied, expectedBytes)
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            } catch (t: Throwable) {
                runCatching { dest.delete() }
                throw t
            } finally {
                runCatching { input.close() }
            }
            if (copied <= 0L || (expectedBytes > 0L && dest.length() != expectedBytes)) {
                runCatching { dest.delete() }
                throw IllegalStateException("File copy verification failed. Original file was kept.")
            }
            dest
        }
    }

    suspend fun createPrivateThumbnail(
        opaqueId: String,
        mediaUriString: String,
        isVideo: Boolean,
        existingPublicThumbPath: String? = null
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            ensureDirs()
            val dest = File(thumbsDir, "$opaqueId.jpg")
            if (!existingPublicThumbPath.isNullOrBlank()) {
                val src = File(existingPublicThumbPath)
                if (src.exists() && src.isFile && src.length() > 0L) {
                    src.inputStream().use { input ->
                        FileOutputStream(dest).use { output -> input.copyTo(output) }
                    }
                    return@runCatching dest.absolutePath
                }
            }
            if (!isVideo) return@runCatching null
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(mediaUriString)
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(context, uri)
                }
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val sampleUs = if (durationMs > 2_000L) (durationMs * 100L) else 0L
                val raw = retriever.getFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L)
                    ?: return@runCatching null
                val scaled = scaleBitmapDown(raw, 480)
                FileOutputStream(dest).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                if (scaled !== raw) scaled.recycle()
                raw.recycle()
                dest.absolutePath
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    suspend fun purgePublicCachesForItem(
        dao: PixashDao,
        urisToScrub: List<String>
    ) = withContext(Dispatchers.IO) {
        for (uri in urisToScrub.distinct()) {
            val meta = runCatching { dao.getVideoMetadata(uri) }.getOrNull()
            val autoThumbPath = meta?.autoThumbPath
            if (!autoThumbPath.isNullOrBlank()) {
                runCatching {
                    val file = File(autoThumbPath)
                    if (file.exists() && file.absolutePath.startsWith(context.filesDir.absolutePath) &&
                        !file.absolutePath.startsWith(vaultRootDir.absolutePath)
                    ) {
                        file.delete()
                    }
                }
            }
        }
        runCatching { dao.scrubPublicTracesForUris(urisToScrub) }
    }

    fun buildDeleteConsentRequest(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
            }.getOrNull()
        } else {
            null
        }
    }

    suspend fun deleteOriginalMediaDirect(uris: List<Uri>): DeleteDirectOutcome = withContext(Dispatchers.IO) {
        var deleted = 0
        for (uri in uris) {
            try {
                val rows = context.contentResolver.delete(uri, null, null)
                if (rows > 0) deleted++
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    return@withContext DeleteDirectOutcome.NeedsConsent(sec.userAction.actionIntent.intentSender)
                }
            } catch (_: Throwable) {
                // Keep item intact if delete fails
            }
        }
        DeleteDirectOutcome.Done(deleted)
    }

    suspend fun exportProtectedFileToPhone(
        protectedFile: File,
        displayName: String,
        mimeType: String,
        isVideo: Boolean,
        relativeSubDir: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!protectedFile.exists() || protectedFile.length() <= 0L) {
                throw IllegalStateException("Protected file is missing.")
            }
            val safeName = displayName.ifBlank { protectedFile.name }
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val safeMime = mimeType.ifBlank { if (isVideo) "video/mp4" else "audio/mpeg" }
            val defaultRoot = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
            val cleanRel = relativeSubDir.trim().trim('/').ifBlank { "$defaultRoot/Pixash Play" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, safeMime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$cleanRel/")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val outUri = context.contentResolver.insert(collection, values)
                    ?: throw IllegalStateException("Could not create destination file in MediaStore.")
                try {
                    context.contentResolver.openOutputStream(outUri)?.use { out ->
                        FileInputStream(protectedFile).use { input ->
                            input.copyTo(out, COPY_BUFFER_BYTES)
                        }
                        out.flush()
                    } ?: throw IllegalStateException("Could not open destination stream.")
                    val complete = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    context.contentResolver.update(outUri, complete, null, null)
                    outUri.toString()
                } catch (t: Throwable) {
                    runCatching { context.contentResolver.delete(outUri, null, null) }
                    throw t
                }
            } else {
                @Suppress("DEPRECATION")
                val baseDir = Environment.getExternalStoragePublicDirectory(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
                )
                val destDir = File(baseDir, "Pixash Play").apply { mkdirs() }
                var dest = File(destDir, safeName)
                if (dest.exists()) {
                    val dot = safeName.lastIndexOf('.')
                    val stem = if (dot > 0) safeName.substring(0, dot) else safeName
                    val ext = if (dot > 0) safeName.substring(dot) else ""
                    dest = File(destDir, "${stem}_${System.currentTimeMillis()}$ext")
                }
                FileInputStream(protectedFile).use { input ->
                    FileOutputStream(dest).use { out ->
                        input.copyTo(out, COPY_BUFFER_BYTES)
                        out.flush()
                    }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(dest.absolutePath),
                    arrayOf(safeMime),
                    null
                )
                Uri.fromFile(dest).toString()
            }
        }
    }

    fun deleteFileSafely(pathOrUri: String?) {
        if (pathOrUri.isNullOrBlank()) return
        runCatching {
            val file = if (pathOrUri.startsWith("file://")) {
                File(Uri.parse(pathOrUri).path ?: return@runCatching)
            } else {
                File(pathOrUri)
            }
            if (file.exists() && file.absolutePath.startsWith(vaultRootDir.absolutePath)) {
                file.delete()
            }
        }
    }

    fun deleteAllVaultFiles() {
        runCatching {
            if (vaultRootDir.exists()) {
                vaultRootDir.deleteRecursively()
            }
        }
    }

    private fun resolveItemSizeBytes(item: MediaItemModel): Long {
        if (item.sizeBytes > 0L) return item.sizeBytes
        return runCatching {
            context.contentResolver.openFileDescriptor(Uri.parse(item.uri), "r")?.use { it.statSize } ?: 0L
        }.getOrDefault(0L)
    }

    private fun resolveExtension(item: MediaItemModel): String {
        val fromName = item.displayName.substringAfterLast('.', "").lowercase()
        if (fromName.length in 1..5 && fromName.all { it.isLetterOrDigit() }) return fromName
        val fromPath = item.filePath.substringAfterLast('.', "").lowercase()
        if (fromPath.length in 1..5 && fromPath.all { it.isLetterOrDigit() }) return fromPath
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(item.mimeType)
        if (!fromMime.isNullOrBlank()) return fromMime.lowercase()
        return if (item.isVideo) "mp4" else "mp3"
    }

    private fun scaleBitmapDown(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * scale).toInt().coerceAtLeast(1)
        val nh = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, nw, nh, true)
    }

    sealed interface DeleteDirectOutcome {
        data class Done(val deletedCount: Int) : DeleteDirectOutcome
        data class NeedsConsent(val intentSender: IntentSender) : DeleteDirectOutcome
    }

    companion object {
        const val COPY_BUFFER_BYTES = 128 * 1024
        const val SAFETY_MARGIN_BYTES = 50L * 1024L * 1024L
    }
}
