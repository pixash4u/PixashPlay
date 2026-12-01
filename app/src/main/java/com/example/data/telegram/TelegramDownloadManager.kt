package com.example.data.telegram

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.PixashDao
import com.example.data.local.TelegramMediaEntity
import com.example.data.repository.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class TelegramDownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

data class TelegramDownloadItemState(
    val messageKey: String,
    val fileId: Int,
    val title: String,
    val status: TelegramDownloadStatus,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val localFilePath: String? = null,
    val errorMessage: String? = null,
    val isOfflinePinned: Boolean = true
) {
    val progress: Float
        get() = when {
            status == TelegramDownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

class TelegramDownloadManager(
    private val appContext: Context,
    private val daoProvider: () -> PixashDao,
    private val clientManagerProvider: () -> TelegramClientManager,
    private val preferencesRepositoryProvider: () -> PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observerAttached = AtomicBoolean(false)
    private val cacheMutex = Mutex()
    private val fileIdToMessageKey = ConcurrentHashMap<Int, String>()

    @Volatile
    private var activeStreamingFileId: Int = 0

    private val _downloadStates = MutableStateFlow<Map<String, TelegramDownloadItemState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, TelegramDownloadItemState>> = _downloadStates.asStateFlow()

    private val _streamBufferState = MutableStateFlow<TelegramStreamBufferState?>(null)
    val streamBufferState: StateFlow<TelegramStreamBufferState?> = _streamBufferState.asStateFlow()

    private val _cacheUsedBytes = MutableStateFlow(0L)
    val cacheUsedBytes: StateFlow<Long> = _cacheUsedBytes.asStateFlow()

    fun ensureObserverAttached() {
        if (!observerAttached.compareAndSet(false, true)) return
        val clientManager = clientManagerProvider()
        scope.launch {
            clientManager.fileUpdates.collect { tdFile ->
                handleTdFileUpdate(tdFile)
            }
        }
    }

    fun markActiveStream(fileId: Int) {
        activeStreamingFileId = fileId
    }

    fun clearActiveStream(fileId: Int = activeStreamingFileId) {
        if (activeStreamingFileId == fileId || fileId == 0) {
            activeStreamingFileId = 0
        }
    }

    fun updateStreamBufferState(state: TelegramStreamBufferState) {
        _streamBufferState.value = state
    }

    fun clearStreamBufferStateIfMatching(sourceToken: Long) {
        val current = _streamBufferState.value
        if (current != null && current.sourceToken == sourceToken) {
            _streamBufferState.value = null
        }
    }

    fun clearStreamBufferState() {
        _streamBufferState.value = null
    }

    fun stopActiveNonPinnedStreamingDownloads() {
        val streamId = activeStreamingFileId
        clearActiveStream(streamId)
        _streamBufferState.value = null
        if (streamId <= 0) return
        val clientManager = clientManagerProvider()
        if (!clientManager.isClientActive()) return
        scope.launch {
            val entity = daoProvider().getTelegramMediaByFileId(streamId)
            val isPinned = entity?.isOfflinePinned == true ||
                _downloadStates.value.values.any { it.fileId == streamId && it.isOfflinePinned }
            if (!isPinned && entity?.isDownloaded != true) {
                clientManager.pauseDownload(streamId)
            }
        }
    }

    fun touchAccessAndMaybeEvictAsync(messageKey: String, isLocalCompleted: Boolean) {
        scope.launch {
            runCatching {
                daoProvider().touchTelegramMediaAccessed(messageKey, System.currentTimeMillis())
                if (isLocalCompleted) {
                    val limitMb = preferencesRepositoryProvider().preferencesFlow.first().telegramCacheLimitMb
                    enforceCacheLimit(limitMb)
                }
            }
        }
    }

    suspend fun startDownload(entity: TelegramMediaEntity): Result<Unit> = withContext(Dispatchers.IO) {
        ensureObserverAttached()
        val dao = daoProvider()
        val clientManager = clientManagerProvider()

        if (entity.localFilePath != null && entity.isDownloaded && File(entity.localFilePath).exists()) {
            dao.setTelegramMediaOfflinePinned(entity.messageKey, true)
            _downloadStates.update { cur ->
                cur + (
                    entity.messageKey to TelegramDownloadItemState(
                        messageKey = entity.messageKey,
                        fileId = entity.fileId,
                        title = entity.title,
                        status = TelegramDownloadStatus.COMPLETED,
                        downloadedBytes = entity.sizeBytes,
                        totalBytes = entity.sizeBytes,
                        localFilePath = entity.localFilePath,
                        isOfflinePinned = true
                    )
                )
            }
            return@withContext Result.success(Unit)
        }

        dao.setTelegramMediaOfflinePinned(entity.messageKey, true)
        fileIdToMessageKey[entity.fileId] = entity.messageKey

        _downloadStates.update { cur ->
            cur + (
                entity.messageKey to TelegramDownloadItemState(
                    messageKey = entity.messageKey,
                    fileId = entity.fileId,
                    title = entity.title,
                    status = TelegramDownloadStatus.QUEUED,
                    downloadedBytes = entity.downloadedBytes,
                    totalBytes = entity.sizeBytes,
                    localFilePath = entity.localFilePath,
                    isOfflinePinned = true
                )
            )
        }

        if (!clientManager.ensureStarted()) {
            val errMsg = "Configure Telegram API credentials in Settings > Telegram."
            markDownloadFailed(entity.messageKey, entity.fileId, entity.title, entity.downloadedBytes, entity.sizeBytes, errMsg)
            return@withContext Result.failure(IllegalStateException(errMsg))
        }
        val auth = clientManager.awaitReady(timeoutMs = 15_000L)
        if (auth !is TelegramAuthState.Ready) {
            val errMsg = "No network connection or Telegram is not signed in."
            markDownloadFailed(entity.messageKey, entity.fileId, entity.title, entity.downloadedBytes, entity.sizeBytes, errMsg)
            return@withContext Result.failure(IllegalStateException(errMsg))
        }

        var targetFileId = entity.fileId
        var startRes = clientManager.startDownload(fileId = targetFileId, priority = 16, offset = 0L, limit = 0L)
        val err = startRes.exceptionOrNull() as? TdApiException
        if (startRes.isFailure && (err?.isFileReferenceExpired == true || err?.isFileUnavailable == true)) {
            val msgRes = clientManager.getMessage(entity.chatId, entity.messageId)
            val refreshed = msgRes.getOrNull()?.let { extractTelegramMediaFromMessage(it, entity.channelTitle) }
            if (refreshed != null && refreshed.fileId > 0) {
                targetFileId = refreshed.fileId
                fileIdToMessageKey[targetFileId] = entity.messageKey
                dao.updateTelegramMediaFileRef(
                    messageKey = entity.messageKey,
                    newFileId = targetFileId,
                    path = refreshed.localFilePath,
                    downloadedBytes = refreshed.downloadedBytes,
                    completed = refreshed.isDownloaded
                )
                startRes = clientManager.startDownload(fileId = targetFileId, priority = 16, offset = 0L, limit = 0L)
            }
        }

        startRes.fold(
            onSuccess = { tdFile ->
                applyTdFileToDownloadState(entity.messageKey, entity.title, tdFile)
                updateDownloadNotification()
                Result.success(Unit)
            },
            onFailure = { throwable ->
                val message = throwable.message ?: "Failed to download Telegram file."
                markDownloadFailed(
                    messageKey = entity.messageKey,
                    fileId = targetFileId,
                    title = entity.title,
                    downloadedBytes = entity.downloadedBytes,
                    totalBytes = entity.sizeBytes,
                    errorMessage = message
                )
                updateDownloadNotification()
                Result.failure(throwable)
            }
        )
    }

    suspend fun startDownloads(entities: List<TelegramMediaEntity>): Result<Int> = withContext(Dispatchers.IO) {
        if (entities.isEmpty()) return@withContext Result.success(0)
        ensureObserverAttached()
        var started = 0
        var firstError: Throwable? = null
        for (entity in entities) {
            val res = startDownload(entity)
            if (res.isSuccess) {
                started++
            } else if (firstError == null) {
                firstError = res.exceptionOrNull()
            }
        }
        if (started == 0 && firstError != null) {
            Result.failure(firstError)
        } else {
            Result.success(started)
        }
    }

    suspend fun pauseDownload(messageKey: String) = withContext(Dispatchers.IO) {
        val state = _downloadStates.value[messageKey]
        val entity = daoProvider().getTelegramMediaByKey(messageKey)
        val fileId = state?.fileId ?: entity?.fileId ?: return@withContext
        clientManagerProvider().pauseDownload(fileId)
        _downloadStates.update { cur ->
            val prev = cur[messageKey] ?: TelegramDownloadItemState(
                messageKey = messageKey,
                fileId = fileId,
                title = entity?.title ?: "Telegram media",
                status = TelegramDownloadStatus.PAUSED,
                downloadedBytes = entity?.downloadedBytes ?: 0L,
                totalBytes = entity?.sizeBytes ?: 0L,
                localFilePath = entity?.localFilePath,
                isOfflinePinned = true
            )
            cur + (messageKey to prev.copy(status = TelegramDownloadStatus.PAUSED, errorMessage = null))
        }
        updateDownloadNotification()
    }

    suspend fun resumeDownload(messageKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val entity = daoProvider().getTelegramMediaByKey(messageKey)
            ?: return@withContext Result.failure(IllegalStateException("Media item not found."))
        startDownload(entity)
    }

    suspend fun cancelDownload(messageKey: String) = withContext(Dispatchers.IO) {
        removeDownload(messageKey)
    }

    suspend fun removeDownload(messageKey: String) = withContext(Dispatchers.IO) {
        val dao = daoProvider()
        val state = _downloadStates.value[messageKey]
        val entity = dao.getTelegramMediaByKey(messageKey)
        val fileId = state?.fileId ?: entity?.fileId ?: 0
        val localPath = state?.localFilePath ?: entity?.localFilePath

        val clientManager = clientManagerProvider()
        if (fileId > 0 && clientManager.isClientActive()) {
            clientManager.cancelDownload(fileId, onlyIfPending = false)
            clientManager.deleteTdFile(fileId)
        }
        if (!localPath.isNullOrBlank()) {
            runCatching { File(localPath).delete() }
        }
        dao.clearTelegramMediaDownload(messageKey)
        _downloadStates.update { cur -> cur - messageKey }
        updateDownloadNotification()
        calculateCacheUsedBytes()
    }

    suspend fun saveToDevice(entity: TelegramMediaEntity): Result<String> = withContext(Dispatchers.IO) {
        val path = entity.localFilePath?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalStateException("Download the file first before saving to device."))
        val sourceFile = File(path)
        if (!sourceFile.exists() || !sourceFile.canRead()) {
            return@withContext Result.failure(IllegalStateException("Downloaded file is no longer on storage."))
        }

        val cleanFileName = entity.fileName.ifBlank {
            if (entity.isVideo) "Pixash_${entity.messageId}.mp4" else "Pixash_${entity.messageId}.mp3"
        }
        val mime = entity.mimeType.ifBlank { if (entity.isVideo) "video/mp4" else "audio/mpeg" }

        return@withContext runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (entity.isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val relativeDir = if (entity.isVideo) {
                    "${Environment.DIRECTORY_MOVIES}/Pixash Play"
                } else {
                    "${Environment.DIRECTORY_MUSIC}/Pixash Play"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, cleanFileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val destUri = resolver.insert(collection, values)
                    ?: error("Could not create MediaStore entry.")
                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        FileInputStream(sourceFile).use { inp ->
                            inp.copyTo(out, 64 * 1024)
                        }
                    } ?: error("Could not open MediaStore output stream.")
                    val doneValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(destUri, doneValues, null, null)
                } catch (t: Throwable) {
                    runCatching { resolver.delete(destUri, null, null) }
                    throw t
                }
                cleanFileName
            } else {
                val baseDir = appContext.getExternalFilesDir(
                    if (entity.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
                ) ?: appContext.filesDir
                val exportDir = File(baseDir, "Pixash Play").apply { mkdirs() }
                val dest = File(exportDir, cleanFileName)
                sourceFile.copyTo(dest, overwrite = true)
                MediaScannerConnection.scanFile(appContext, arrayOf(dest.absolutePath), arrayOf(mime), null)
                dest.name
            }
        }
    }

    suspend fun calculateCacheUsedBytes(): Long = withContext(Dispatchers.IO) {
        val dao = daoProvider()
        val pinnedPaths = dao.getOfflinePinnedFilePaths().map { File(it).absolutePath }.toSet()
        val total = collectStreamCacheFiles(pinnedPaths).sumOf { it.length() }
        _cacheUsedBytes.value = total
        total
    }

    suspend fun clearStreamedCache(): Long = withContext(Dispatchers.IO) {
        cacheMutex.withLock {
            val dao = daoProvider()
            val clientManager = clientManagerProvider()
            val pinnedPaths = dao.getOfflinePinnedFilePaths().map { File(it).absolutePath }.toSet()
            val nonPinnedEntities = dao.getNonPinnedCachedTelegramMediaOldestFirst()
            var freed = 0L

            if (clientManager.isClientActive()) {
                for (item in nonPinnedEntities) {
                    if (item.fileId > 0 && item.fileId != activeStreamingFileId) {
                        clientManager.cancelDownload(item.fileId, onlyIfPending = false)
                        clientManager.deleteTdFile(item.fileId)
                    }
                }
            }

            for (file in collectStreamCacheFiles(pinnedPaths)) {
                val len = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    freed += len
                }
            }

            dao.clearNonPinnedTelegramCacheMetadata()
            val remaining = collectStreamCacheFiles(pinnedPaths).sumOf { it.length() }
            _cacheUsedBytes.value = remaining
            freed
        }
    }

    suspend fun enforceCacheLimit(limitMb: Int) = withContext(Dispatchers.IO) {
        cacheMutex.withLock {
            val limitBytes = limitMb.coerceAtLeast(100).toLong() * 1024L * 1024L
            val dao = daoProvider()
            val clientManager = clientManagerProvider()
            val pinnedPaths = dao.getOfflinePinnedFilePaths().map { File(it).absolutePath }.toSet()
            var currentUsed = collectStreamCacheFiles(pinnedPaths).sumOf { it.length() }

            if (currentUsed <= limitBytes) {
                _cacheUsedBytes.value = currentUsed
                return@withLock
            }

            // 1. Evict oldest non-pinned tracked media records first
            val nonPinnedOldest = dao.getNonPinnedCachedTelegramMediaOldestFirst()
            for (entity in nonPinnedOldest) {
                if (currentUsed <= limitBytes) break
                if (entity.fileId == activeStreamingFileId) continue
                val path = entity.localFilePath
                var deletedBytes = 0L
                if (!path.isNullOrBlank()) {
                    val f = File(path)
                    if (f.exists() && f.absolutePath !in pinnedPaths) {
                        deletedBytes = f.length()
                        runCatching { f.delete() }
                    }
                }
                if (clientManager.isClientActive() && entity.fileId > 0) {
                    clientManager.deleteTdFile(entity.fileId)
                }
                dao.clearTelegramMediaDownload(entity.messageKey)
                currentUsed = (currentUsed - deletedBytes).coerceAtLeast(0L)
            }

            // 2. If untracked TDLib streamed files still push over limit, delete oldest files by lastModified
            if (currentUsed > limitBytes) {
                val activePath = if (activeStreamingFileId > 0) {
                    dao.getTelegramMediaByFileId(activeStreamingFileId)?.localFilePath?.let { File(it).absolutePath }
                } else null
                val remainingOldest = collectStreamCacheFiles(pinnedPaths)
                    .filter { activePath == null || it.absolutePath != activePath }
                    .sortedBy { it.lastModified() }
                for (file in remainingOldest) {
                    if (currentUsed <= limitBytes) break
                    val len = file.length()
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        currentUsed = (currentUsed - len).coerceAtLeast(0L)
                    }
                }
            }

            _cacheUsedBytes.value = collectStreamCacheFiles(pinnedPaths).sumOf { it.length() }
        }
    }

    private fun collectStreamCacheFiles(pinnedPaths: Set<String>): List<File> {
        val tdRoot = File(appContext.filesDir, "tdlib_files")
        if (!tdRoot.exists()) return emptyList()
        val cacheFolders = listOf("videos", "music", "documents", "temp")
        val files = ArrayList<File>()
        for (folderName in cacheFolders) {
            val dir = File(tdRoot, folderName)
            if (!dir.exists() || !dir.isDirectory) continue
            dir.walkTopDown()
                .filter { it.isFile && it.absolutePath !in pinnedPaths }
                .forEach { files.add(it) }
        }
        return files
    }

    private suspend fun handleTdFileUpdate(file: TdApi.File) {
        val dao = daoProvider()
        val loc = file.local
        val path = loc?.path?.takeIf { it.isNotBlank() }
        val completed = loc?.isDownloadingCompleted == true && path != null && File(path).exists()
        val downloaded = when {
            loc == null -> 0L
            completed -> maxOf(file.size, file.expectedSize, loc.downloadedSize)
            else -> maxOf(loc.downloadedSize, loc.downloadedPrefixSize, 0L)
        }

        // Persist progress to Room only when tracked or completed to avoid needless DB churn
        val mappedKey = fileIdToMessageKey[file.id] ?: dao.getTelegramMediaByFileId(file.id)?.messageKey
        if (mappedKey != null) {
            fileIdToMessageKey[file.id] = mappedKey
            val existingState = _downloadStates.value[mappedKey]
            val shouldUpdateDb = completed || existingState != null
            if (shouldUpdateDb) {
                dao.updateTelegramMediaDownloadProgress(
                    fileId = file.id,
                    path = path,
                    downloadedBytes = downloaded,
                    completed = completed,
                    accessedAt = System.currentTimeMillis()
                )
            }
            if (existingState != null) {
                applyTdFileToDownloadState(mappedKey, existingState.title, file)
                updateDownloadNotification()
            }
        }

        if (completed && mappedKey != null) {
            val limitMb = runCatching {
                preferencesRepositoryProvider().preferencesFlow.first().telegramCacheLimitMb
            }.getOrDefault(1024)
            enforceCacheLimit(limitMb)
        }
    }

    private fun applyTdFileToDownloadState(messageKey: String, title: String, file: TdApi.File) {
        val loc = file.local
        val path = loc?.path?.takeIf { it.isNotBlank() }
        val completed = loc?.isDownloadingCompleted == true && path != null && File(path).exists()
        val total = maxOf(file.size, file.expectedSize, 0L)
        val downloaded = when {
            loc == null -> 0L
            completed -> maxOf(total, loc.downloadedSize)
            else -> maxOf(loc.downloadedSize, loc.downloadedPrefixSize, 0L)
        }

        _downloadStates.update { cur ->
            val prev = cur[messageKey]
            val nextStatus = when {
                completed -> TelegramDownloadStatus.COMPLETED
                loc?.isDownloadingActive == true -> TelegramDownloadStatus.DOWNLOADING
                prev?.status == TelegramDownloadStatus.PAUSED -> TelegramDownloadStatus.PAUSED
                loc != null && !loc.canBeDownloaded -> TelegramDownloadStatus.FAILED
                else -> prev?.status ?: TelegramDownloadStatus.PAUSED
            }
            cur + (
                messageKey to TelegramDownloadItemState(
                    messageKey = messageKey,
                    fileId = file.id,
                    title = title,
                    status = nextStatus,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    localFilePath = path ?: prev?.localFilePath,
                    errorMessage = if (nextStatus == TelegramDownloadStatus.FAILED) {
                        "File is unavailable on Telegram."
                    } else null,
                    isOfflinePinned = true
                )
            )
        }
    }

    private fun markDownloadFailed(
        messageKey: String,
        fileId: Int,
        title: String,
        downloadedBytes: Long,
        totalBytes: Long,
        errorMessage: String
    ) {
        _downloadStates.update { cur ->
            val prev = cur[messageKey]
            cur + (
                messageKey to TelegramDownloadItemState(
                    messageKey = messageKey,
                    fileId = fileId,
                    title = title,
                    status = TelegramDownloadStatus.FAILED,
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes,
                    localFilePath = prev?.localFilePath,
                    errorMessage = errorMessage,
                    isOfflinePinned = true
                )
            )
        }
    }

    private fun updateDownloadNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val active = _downloadStates.value.values.filter {
            it.status == TelegramDownloadStatus.DOWNLOADING || it.status == TelegramDownloadStatus.QUEUED
        }
        val nm = NotificationManagerCompat.from(appContext)
        if (active.isEmpty()) {
            nm.cancel(DOWNLOAD_NOTIFICATION_ID)
            return
        }

        ensureNotificationChannel()
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            appContext,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val first = active.first()
        val totalBytes = active.sumOf { it.totalBytes.coerceAtLeast(0L) }
        val doneBytes = active.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
        val percent = if (totalBytes > 0L) ((doneBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
        val titleText = if (active.size == 1) {
            "Downloading ${first.title}"
        } else {
            "Downloading ${active.size} Telegram files ($percent%)"
        }

        val notif = NotificationCompat.Builder(appContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titleText)
            .setContentText(if (totalBytes > 0L) "$percent% complete" else "Starting download...")
            .setProgress(100, percent, totalBytes <= 0L)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()

        runCatching { nm.notify(DOWNLOAD_NOTIFICATION_ID, notif) }
    }

    private fun ensureNotificationChannel() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(DOWNLOAD_CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                "Telegram Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows offline Telegram file download progress"
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val DOWNLOAD_CHANNEL_ID = "pixash_telegram_downloads"
        private const val DOWNLOAD_NOTIFICATION_ID = 4402
    }
}
