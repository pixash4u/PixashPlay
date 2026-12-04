package com.example.data.telegram

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.example.data.local.PixashDao
import com.example.data.repository.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong

class TelegramStreamException(
    message: String,
    val isFileUnavailable: Boolean = false,
    val isExpired: Boolean = false,
    val floodWaitSeconds: Int? = null,
    val isNetworkError: Boolean = false,
    cause: Throwable? = null
) : IOException(message, cause)

data class TelegramStreamBufferState(
    val sourceToken: Long = 0L,
    val fileId: Int = 0,
    val title: String = "",
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val requestedOffset: Long = 0L,
    val isBuffering: Boolean = false,
    val isLocalPlayback: Boolean = false,
    val isLowStorageWarning: Boolean = false
) {
    val progress: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

/**
 * Custom Media3 DataSource that streams Telegram files progressively from TDLib using
 * bounded lookahead ranges (DownloadFile with 28 MB limit) + GetFile/UpdateFile,
 * supports random-access seeking (including MKV Cues), rolls over temp files if
 * temporary storage limit is exceeded, and plays explicitly offline-pinned files directly.
 */
@OptIn(UnstableApi::class)
class TelegramDataSource(
    private val clientManagerProvider: () -> TelegramClientManager,
    private val daoProvider: () -> PixashDao,
    private val downloadManagerProvider: (() -> TelegramDownloadManager)? = null,
    private val preferencesRepositoryProvider: (() -> PreferencesRepository)? = null
) : BaseDataSource(/* isNetwork = */ true) {

    private var currentUri: Uri? = null
    private var currentTarget: TelegramPlaybackTarget? = null
    private var activeFileId: Int = 0
    private var messageKey: String = ""
    private var totalFileSize: Long = 0L
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var readPosition: Long = 0L
    private var randomAccessFile: RandomAccessFile? = null
    private var currentLocalFile: File? = null
    private var lastKnownTdFile: TdApi.File? = null
    private var isLocalCompleted: Boolean = false
    private var isOfflinePinned: Boolean = false
    private var isOpened: Boolean = false
    private var lastUiUpdateMs: Long = 0L
    private var lastRolloverCheckMs: Long = 0L
    private var lastTrackedDownloadedBytes: Long = 0L
    private val sourceToken: Long = NEXT_SOURCE_TOKEN.incrementAndGet()

    override fun open(dataSpec: DataSpec): Long {
        currentUri = dataSpec.uri
        val target = parseTelegramUri(dataSpec.uri.toString())
            ?: throw TelegramStreamException(
                "Invalid Telegram media source.",
                isFileUnavailable = true
            )
        currentTarget = target
        activeFileId = target.fileId
        readPosition = dataSpec.position.coerceAtLeast(0L)
        messageKey = if (target.chatId != 0L && target.messageId != 0L) {
            "${target.chatId}_${target.messageId}"
        } else ""

        val dao = daoProvider()
        val downloadManager = downloadManagerProvider?.invoke()
        downloadManager?.ensureObserverAttached()
        downloadManager?.refreshStorageStats()
        lastTrackedDownloadedBytes = 0L

        // Fast path: only treat explicitly offline-pinned files on disk as permanent local playback
        val cachedEntity = runBlockingSafely(Dispatchers.IO) {
            when {
                messageKey.isNotBlank() -> dao.getTelegramMediaByKey(messageKey)
                activeFileId > 0 -> dao.getTelegramMediaByFileId(activeFileId)
                else -> null
            }
        }
        if (cachedEntity != null) {
            if (messageKey.isBlank()) messageKey = cachedEntity.messageKey
            if (cachedEntity.fileId > 0) activeFileId = cachedEntity.fileId
            isOfflinePinned = cachedEntity.isOfflinePinned
            val diskPath = cachedEntity.localFilePath?.takeIf { it.isNotBlank() }
            if (isOfflinePinned && diskPath != null) {
                val diskFile = File(diskPath)
                if (cachedEntity.isDownloaded && diskFile.exists() && diskFile.length() > 0L) {
                    val fileLen = maxOf(diskFile.length(), cachedEntity.sizeBytes, target.sizeBytes)
                    if (dataSpec.position > diskFile.length()) {
                        throw DataSourceException(DataSourceException.POSITION_OUT_OF_RANGE)
                    }
                    totalFileSize = fileLen
                    isLocalCompleted = true
                    currentLocalFile = diskFile
                    val raf = RandomAccessFile(diskFile, "r").apply { seek(readPosition) }
                    randomAccessFile = raf
                    bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                        dataSpec.length
                    } else {
                        (diskFile.length() - readPosition).coerceAtLeast(0L)
                    }
                    isOpened = true
                    transferInitializing(dataSpec)
                    transferStarted(dataSpec)
                    downloadManager?.markActiveStream(activeFileId)
                    downloadManager?.updateStreamBufferState(
                        TelegramStreamBufferState(
                            sourceToken = sourceToken,
                            fileId = activeFileId,
                            title = cachedEntity.title.ifBlank { target.fileName },
                            totalBytes = diskFile.length(),
                            downloadedBytes = diskFile.length(),
                            requestedOffset = readPosition,
                            isBuffering = false,
                            isLocalPlayback = true,
                            isLowStorageWarning = downloadManager.isLowStorage.value
                        )
                    )
                    if (messageKey.isNotBlank()) {
                        downloadManager?.touchAccessAndMaybeEvictAsync(messageKey, isLocalCompleted = true)
                    }
                    return bytesRemaining
                }
            }
        }

        // Enforce Wi-Fi only streaming setting before touching network
        val wifiOnly = runBlockingSafely(Dispatchers.IO) {
            preferencesRepositoryProvider?.invoke()?.preferencesFlow?.first()?.streamTelegramWifiOnly ?: false
        }
        if (downloadManager != null && !downloadManager.isStreamAllowed(wifiOnly, isLocalOfflineFile = false)) {
            throw TelegramStreamException(
                "Wi-Fi only streaming is enabled in Settings > Telegram.",
                isNetworkError = true
            )
        }

        // Stream-only path via TDLib bounded lookahead
        val clientManager = clientManagerProvider()
        if (!clientManager.ensureStarted()) {
            throw TelegramStreamException(
                "Configure Telegram API credentials in Settings > Telegram.",
                isFileUnavailable = true
            )
        }
        val auth = runBlockingSafely(Dispatchers.IO) {
            clientManager.awaitReady(timeoutMs = 15_000L)
        }
        if (auth !is TelegramAuthState.Ready) {
            throw TelegramStreamException(
                "No network connection or Telegram session is not signed in.",
                isNetworkError = true
            )
        }

        var tdFile = fetchTdFileWithAutoRefresh(clientManager, dao, target)
        totalFileSize = maxOf(tdFile.size, tdFile.expectedSize, target.sizeBytes, cachedEntity?.sizeBytes ?: 0L)

        if (totalFileSize > 0L && readPosition > totalFileSize) {
            throw DataSourceException(DataSourceException.POSITION_OUT_OF_RANGE)
        }

        // Rollover upfront if residual non-pinned temp bytes already exceed the active limit
        tdFile = maybeRolloverIfOverLimit(
            clientManager = clientManager,
            dao = dao,
            target = target,
            currentTdFile = tdFile,
            title = cachedEntity?.title ?: target.fileName,
            downloadManager = downloadManager,
            minBytesNeeded = minOf(INITIAL_BUFFER_BYTES, (totalFileSize - readPosition).coerceAtLeast(1L))
        )

        val initialTargetBytes = if (totalFileSize > 0L) {
            minOf(INITIAL_BUFFER_BYTES, (totalFileSize - readPosition).coerceAtLeast(1L))
        } else {
            INITIAL_BUFFER_BYTES
        }

        downloadManager?.markActiveStream(activeFileId)
        downloadManager?.updateStreamBufferState(
            TelegramStreamBufferState(
                sourceToken = sourceToken,
                fileId = activeFileId,
                title = cachedEntity?.title ?: target.fileName,
                totalBytes = totalFileSize,
                downloadedBytes = computeDownloadedAmount(tdFile),
                requestedOffset = readPosition,
                isBuffering = !hasBytesAvailable(tdFile, readPosition, initialTargetBytes),
                isLocalPlayback = false
            )
        )

        if (!hasBytesAvailable(tdFile, readPosition, initialTargetBytes)) {
            tdFile = requestOffsetAndWait(
                clientManager = clientManager,
                dao = dao,
                target = target,
                offset = readPosition,
                minBytesNeeded = initialTargetBytes,
                title = cachedEntity?.title ?: target.fileName,
                downloadManager = downloadManager,
                timeoutMs = OPEN_TIMEOUT_MS
            )
        }

        lastKnownTdFile = tdFile
        recordCellularDelta(downloadManager, tdFile)
        totalFileSize = maxOf(totalFileSize, tdFile.size, tdFile.expectedSize)
        val localPath = tdFile.local?.path?.takeIf { it.isNotBlank() }
            ?: throw TelegramStreamException(
                "Telegram file path is unavailable. Tap Retry.",
                isFileUnavailable = true
            )
        val diskFile = File(localPath)
        if (!diskFile.exists()) {
            throw TelegramStreamException(
                "Telegram stream buffer file not created yet. Tap Retry.",
                isNetworkError = true
            )
        }
        currentLocalFile = diskFile
        isLocalCompleted = isOfflinePinned && tdFile.local?.isDownloadingCompleted == true

        val raf = RandomAccessFile(diskFile, "r").apply {
            seek(readPosition)
        }
        randomAccessFile = raf

        bytesRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            totalFileSize > 0L -> (totalFileSize - readPosition).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }

        isOpened = true
        transferInitializing(dataSpec)
        transferStarted(dataSpec)
        emitProgressState(
            downloadManager = downloadManager,
            tdFile = tdFile,
            title = cachedEntity?.title ?: target.fileName,
            buffering = false
        )
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        if (totalFileSize > 0L && readPosition >= totalFileSize) return C.RESULT_END_OF_INPUT

        val raf = randomAccessFile ?: throw TelegramStreamException("Stream closed.")
        val downloadManager = downloadManagerProvider?.invoke()
        val maxWanted = if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            minOf(length.toLong(), bytesRemaining).toInt()
        } else {
            length
        }
        if (maxWanted <= 0) return C.RESULT_END_OF_INPUT

        // Instant zero-overhead read for explicitly offline-pinned completed files
        if (isLocalCompleted && isOfflinePinned) {
            val diskLen = currentLocalFile?.length() ?: 0L
            if (readPosition >= diskLen) return C.RESULT_END_OF_INPUT
            val bounded = minOf(maxWanted.toLong(), diskLen - readPosition).toInt()
            raf.seek(readPosition)
            val n = raf.read(buffer, offset, bounded)
            if (n <= 0) return C.RESULT_END_OF_INPUT
            readPosition += n
            if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
                bytesRemaining -= n
            }
            bytesTransferred(n)
            return n
        }

        // Progressive bounded-lookahead stream read
        val nowMs = System.currentTimeMillis()
        if (!isOfflinePinned && nowMs - lastRolloverCheckMs >= 1_200L) {
            lastRolloverCheckMs = nowMs
            val freshTd = runBlockingSafely(Dispatchers.IO) {
                clientManagerProvider().getFile(activeFileId).getOrNull()
            } ?: lastKnownTdFile
            if (freshTd != null) {
                lastKnownTdFile = freshTd
                recordCellularDelta(downloadManager, freshTd)
                val effectiveLimit = runBlockingSafely(Dispatchers.IO) {
                    downloadManager?.getEffectiveTempLimitBytes() ?: (300L * 1024L * 1024L)
                }
                val tempUsed = computeTempUsedForFile(freshTd)
                if (tempUsed > effectiveLimit) {
                    val dao = daoProvider()
                    val target = currentTarget ?: throw TelegramStreamException("Missing stream metadata.")
                    val rolled = rolloverStreamAtCurrentPosition(
                        clientManager = clientManagerProvider(),
                        dao = dao,
                        target = target,
                        title = target.fileName,
                        downloadManager = downloadManager,
                        minBytesNeeded = if (totalFileSize > 0L) {
                            minOf(READ_REBUFFER_BYTES, (totalFileSize - readPosition).coerceAtLeast(1L))
                        } else {
                            READ_REBUFFER_BYTES
                        }
                    )
                    lastKnownTdFile = rolled
                } else {
                    maybeAdvanceLookaheadWindow(freshTd, clientManagerProvider())
                }
            }
        }

        var tdFile = lastKnownTdFile
        var availableNow = availableBytesAt(tdFile, readPosition, currentLocalFile)
        if (availableNow <= 0L) {
            val clientManager = clientManagerProvider()
            val dao = daoProvider()
            val target = currentTarget ?: throw TelegramStreamException("Missing stream metadata.")
            val minBurst = if (totalFileSize > 0L) {
                minOf(READ_REBUFFER_BYTES, (totalFileSize - readPosition).coerceAtLeast(1L))
            } else {
                1L
            }
            tdFile = requestOffsetAndWait(
                clientManager = clientManager,
                dao = dao,
                target = target,
                offset = readPosition,
                minBytesNeeded = minBurst,
                title = target.fileName,
                downloadManager = downloadManager,
                timeoutMs = READ_TIMEOUT_MS
            )
            lastKnownTdFile = tdFile
            recordCellularDelta(downloadManager, tdFile)
            totalFileSize = maxOf(totalFileSize, tdFile.size, tdFile.expectedSize)
            val newPath = tdFile.local?.path?.takeIf { it.isNotBlank() }
            if (newPath != null && newPath != currentLocalFile?.absolutePath) {
                val f = File(newPath)
                if (f.exists()) {
                    runCatching { randomAccessFile?.close() }
                    currentLocalFile = f
                    randomAccessFile = RandomAccessFile(f, "r")
                }
            }
            availableNow = availableBytesAt(tdFile, readPosition, currentLocalFile)
            if (availableNow <= 0L && tdFile.local?.isDownloadingCompleted == true) {
                return C.RESULT_END_OF_INPUT
            }
            if (availableNow <= 0L) {
                throw TelegramStreamException(
                    "Streaming stalled waiting for Telegram data. Check your network and retry.",
                    isNetworkError = true
                )
            }
        }

        val activeRaf = randomAccessFile ?: raf
        val toRead = minOf(maxWanted.toLong(), availableNow).toInt().coerceAtLeast(1)
        activeRaf.seek(readPosition)
        val n = activeRaf.read(buffer, offset, toRead)
        if (n <= 0) {
            return if (lastKnownTdFile?.local?.isDownloadingCompleted == true ||
                (totalFileSize > 0L && readPosition >= totalFileSize)
            ) {
                C.RESULT_END_OF_INPUT
            } else {
                throw TelegramStreamException(
                    "Stream read interrupted. Tap Retry.",
                    isNetworkError = true
                )
            }
        }

        readPosition += n
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= n
        }
        bytesTransferred(n)

        val now = System.currentTimeMillis()
        if (now - lastUiUpdateMs >= 450L) {
            lastUiUpdateMs = now
            val updated = lastKnownTdFile
            if (updated != null) {
                emitProgressState(
                    downloadManager = downloadManager,
                    tdFile = updated,
                    title = currentTarget?.fileName.orEmpty(),
                    buffering = false
                )
            }
        }
        return n
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        val raf = randomAccessFile
        randomAccessFile = null
        if (raf != null) {
            runCatching { raf.close() }
        }
        downloadManagerProvider?.invoke()?.let { dm ->
            dm.flushPendingMobileDataBytes()
            dm.clearStreamBufferStateIfMatching(sourceToken)
        }
        if (isOpened) {
            isOpened = false
            transferEnded()
        }
    }

    private fun fetchTdFileWithAutoRefresh(
        clientManager: TelegramClientManager,
        dao: PixashDao,
        target: TelegramPlaybackTarget
    ): TdApi.File {
        val initialRes = runBlockingSafely(Dispatchers.IO) {
            clientManager.getFile(activeFileId)
        }
        if (initialRes.isSuccess) {
            return initialRes.getOrThrow()
        }
        val err = initialRes.exceptionOrNull()
        val tdErr = err as? TdApiException
        if (tdErr?.isFileReferenceExpired == true || tdErr?.isFileUnavailable == true) {
            val refreshed = tryRefreshFileReference(clientManager, dao, target)
            if (refreshed != null) {
                return refreshed
            }
        }
        throw mapToStreamException(err, "Unable to open Telegram file.")
    }

    private fun tryRefreshFileReference(
        clientManager: TelegramClientManager,
        dao: PixashDao,
        target: TelegramPlaybackTarget
    ): TdApi.File? {
        if (target.chatId == 0L || target.messageId == 0L) return null
        val msgRes = runBlockingSafely(Dispatchers.IO) {
            clientManager.getMessage(target.chatId, target.messageId)
        }
        val msg = msgRes.getOrNull() ?: return null
        val extracted = extractTelegramMediaFromMessage(msg, channelTitle = "") ?: return null
        val newFileId = extracted.fileId
        if (newFileId <= 0) return null
        activeFileId = newFileId
        runBlockingSafely(Dispatchers.IO) {
            dao.updateTelegramMediaFileRef(
                messageKey = "${target.chatId}_${target.messageId}",
                newFileId = newFileId,
                path = extracted.localFilePath,
                downloadedBytes = extracted.sizeBytes.takeIf { extracted.isDownloaded } ?: 0L,
                completed = extracted.isDownloaded
            )
        }
        return runBlockingSafely(Dispatchers.IO) {
            clientManager.getFile(newFileId).getOrNull()
        }
    }

    private fun requestOffsetAndWait(
        clientManager: TelegramClientManager,
        dao: PixashDao,
        target: TelegramPlaybackTarget,
        offset: Long,
        minBytesNeeded: Long,
        title: String,
        downloadManager: TelegramDownloadManager?,
        timeoutMs: Long
    ): TdApi.File {
        val safeOffset = offset.coerceAtLeast(0L)
        val currentFile = runBlockingSafely(Dispatchers.IO) {
            clientManager.getFile(activeFileId).getOrNull()
        }
        if (currentFile != null && hasBytesAvailable(currentFile, safeOffset, minBytesNeeded)) {
            return currentFile
        }

        val curLocal = currentFile?.local
        val alreadyCatchingUp = curLocal != null &&
            curLocal.isDownloadingActive &&
            safeOffset >= curLocal.downloadOffset &&
            safeOffset <= curLocal.downloadOffset + curLocal.downloadedPrefixSize + CATCHUP_WINDOW_BYTES

        if (!alreadyCatchingUp) {
            val lookaheadLimit = computeStreamLookaheadLimit(safeOffset, totalFileSize)
            val startRes = runBlockingSafely(Dispatchers.IO) {
                clientManager.startDownload(
                    fileId = activeFileId,
                    priority = 32,
                    offset = safeOffset,
                    limit = lookaheadLimit
                )
            }
            if (startRes.isFailure) {
                val err = startRes.exceptionOrNull()
                val tdErr = err as? TdApiException
                if (tdErr?.isFileReferenceExpired == true) {
                    val refreshed = tryRefreshFileReference(clientManager, dao, target)
                    if (refreshed != null) {
                        val retryRes = runBlockingSafely(Dispatchers.IO) {
                            clientManager.startDownload(activeFileId, 32, safeOffset, lookaheadLimit)
                        }
                        if (retryRes.isFailure) {
                            throw mapToStreamException(retryRes.exceptionOrNull(), "File reference expired.")
                        }
                    } else {
                        throw mapToStreamException(err, "Telegram file reference expired.")
                    }
                } else {
                    throw mapToStreamException(err, "Failed to stream Telegram file.")
                }
            }
        }

        val startTime = System.currentTimeMillis()
        while (true) {
            if (Thread.currentThread().isInterrupted) {
                throw InterruptedIOException("Telegram stream interrupted.")
            }
            val latest = runBlockingSafely(Dispatchers.IO) {
                val event = withTimeoutOrNull(400L) {
                    clientManager.fileUpdates.first { it.id == activeFileId }
                }
                event ?: clientManager.getFile(activeFileId).getOrNull()
            }
            if (latest != null) {
                lastKnownTdFile = latest
                totalFileSize = maxOf(totalFileSize, latest.size, latest.expectedSize)
                emitProgressState(
                    downloadManager = downloadManager,
                    tdFile = latest,
                    title = title,
                    buffering = !hasBytesAvailable(latest, safeOffset, minBytesNeeded)
                )
                if (hasBytesAvailable(latest, safeOffset, minBytesNeeded)) {
                    return latest
                }
                val loc = latest.local
                if (loc != null && loc.isDownloadingCompleted) {
                    return latest
                }
                if (loc != null && !loc.isDownloadingActive && !loc.canBeDownloaded) {
                    throw TelegramStreamException(
                        "This file is no longer available on Telegram.",
                        isFileUnavailable = true
                    )
                }
            }
            if (System.currentTimeMillis() - startTime >= timeoutMs) {
                val fallback = latestOrNull()
                if (fallback != null && hasBytesAvailable(fallback, safeOffset, 1L)) {
                    return fallback
                }
                throw TelegramStreamException(
                    "Timed out buffering Telegram stream. Check your network and tap Retry.",
                    isNetworkError = true
                )
            }
        }
    }

    private fun latestOrNull(): TdApi.File? = lastKnownTdFile

    private fun maybeRolloverIfOverLimit(
        clientManager: TelegramClientManager,
        dao: PixashDao,
        target: TelegramPlaybackTarget,
        currentTdFile: TdApi.File,
        title: String,
        downloadManager: TelegramDownloadManager?,
        minBytesNeeded: Long
    ): TdApi.File {
        if (isOfflinePinned) return currentTdFile
        val effectiveLimit = runBlockingSafely(Dispatchers.IO) {
            downloadManager?.getEffectiveTempLimitBytes() ?: (300L * 1024L * 1024L)
        }
        val used = computeTempUsedForFile(currentTdFile)
        if (used <= effectiveLimit) return currentTdFile
        return rolloverStreamAtCurrentPosition(
            clientManager = clientManager,
            dao = dao,
            target = target,
            title = title,
            downloadManager = downloadManager,
            minBytesNeeded = minBytesNeeded
        )
    }

    private fun rolloverStreamAtCurrentPosition(
        clientManager: TelegramClientManager,
        dao: PixashDao,
        target: TelegramPlaybackTarget,
        title: String,
        downloadManager: TelegramDownloadManager?,
        minBytesNeeded: Long
    ): TdApi.File {
        val restartOffset = readPosition.coerceAtLeast(0L)
        val oldPath = currentLocalFile?.absolutePath ?: lastKnownTdFile?.local?.path
        runCatching { randomAccessFile?.close() }
        randomAccessFile = null
        currentLocalFile = null
        lastKnownTdFile = null
        lastTrackedDownloadedBytes = 0L

        runBlockingSafely(Dispatchers.IO) {
            clientManager.cancelAndDeleteFile(activeFileId, oldPath)
        }

        val freshFile = requestOffsetAndWait(
            clientManager = clientManager,
            dao = dao,
            target = target,
            offset = restartOffset,
            minBytesNeeded = minBytesNeeded.coerceAtLeast(1L),
            title = title,
            downloadManager = downloadManager,
            timeoutMs = READ_TIMEOUT_MS
        )
        val freshPath = freshFile.local?.path?.takeIf { it.isNotBlank() }
        if (freshPath != null) {
            val disk = File(freshPath)
            if (disk.exists()) {
                currentLocalFile = disk
                randomAccessFile = RandomAccessFile(disk, "r").apply { seek(restartOffset) }
            }
        }
        recordCellularDelta(downloadManager, freshFile)
        return freshFile
    }

    private fun maybeAdvanceLookaheadWindow(tdFile: TdApi.File, clientManager: TelegramClientManager) {
        if (isOfflinePinned) return
        val loc = tdFile.local ?: return
        if (loc.isDownloadingCompleted || loc.isDownloadingActive) return
        val end = loc.downloadOffset + loc.downloadedPrefixSize
        if (totalFileSize in 1L..end) return
        if (readPosition in loc.downloadOffset..end && (end - readPosition) < LOOKAHEAD_REFILL_THRESHOLD_BYTES) {
            val nextLimit = computeStreamLookaheadLimit(readPosition, totalFileSize)
            runBlockingSafely(Dispatchers.IO) {
                clientManager.startDownload(
                    fileId = activeFileId,
                    priority = 32,
                    offset = readPosition,
                    limit = nextLimit
                )
            }
        }
    }

    private fun computeTempUsedForFile(file: TdApi.File?): Long {
        val loc = file?.local ?: return 0L
        return maxOf(loc.downloadedSize, loc.downloadedPrefixSize, 0L)
    }

    private fun recordCellularDelta(downloadManager: TelegramDownloadManager?, file: TdApi.File) {
        if (downloadManager == null || isOfflinePinned) return
        val current = maxOf(file.local?.downloadedSize ?: 0L, 0L)
        if (current > lastTrackedDownloadedBytes) {
            val delta = current - lastTrackedDownloadedBytes
            lastTrackedDownloadedBytes = current
            downloadManager.recordStreamedBytesIfCellular(delta)
        }
    }

    private fun emitProgressState(
        downloadManager: TelegramDownloadManager?,
        tdFile: TdApi.File,
        title: String,
        buffering: Boolean
    ) {
        downloadManager?.updateStreamBufferState(
            TelegramStreamBufferState(
                sourceToken = sourceToken,
                fileId = activeFileId,
                title = title,
                totalBytes = maxOf(totalFileSize, tdFile.size, tdFile.expectedSize),
                downloadedBytes = computeDownloadedAmount(tdFile),
                requestedOffset = readPosition,
                isBuffering = buffering,
                isLocalPlayback = isOfflinePinned && tdFile.local?.isDownloadingCompleted == true,
                isLowStorageWarning = downloadManager.isLowStorage.value
            )
        )
    }

    private fun computeDownloadedAmount(file: TdApi.File): Long {
        val loc = file.local ?: return 0L
        if (loc.isDownloadingCompleted) return maxOf(file.size, file.expectedSize, loc.downloadedSize)
        return maxOf(loc.downloadedPrefixSize, loc.downloadedSize, 0L)
    }

    private fun hasBytesAvailable(file: TdApi.File, offset: Long, minBytesNeeded: Long): Boolean {
        val loc = file.local ?: return false
        val path = loc.path?.takeIf { it.isNotBlank() } ?: return false
        val f = File(path)
        if (!f.exists()) return false
        if (loc.isDownloadingCompleted) return true
        val start = loc.downloadOffset
        val end = start + loc.downloadedPrefixSize
        val targetEnd = offset + minBytesNeeded.coerceAtLeast(1L)
        return offset >= start && end >= targetEnd
    }

    private fun availableBytesAt(file: TdApi.File?, offset: Long, diskFile: File?): Long {
        if (diskFile == null || !diskFile.exists()) return 0L
        val loc = file?.local ?: return 0L
        if (loc.isDownloadingCompleted) {
            return (diskFile.length() - offset).coerceAtLeast(0L)
        }
        val start = loc.downloadOffset
        val end = start + loc.downloadedPrefixSize
        if (offset < start || offset >= end) return 0L
        val diskLen = diskFile.length()
        val safeEnd = minOf(end, diskLen)
        return (safeEnd - offset).coerceAtLeast(0L)
    }

    private fun mapToStreamException(err: Throwable?, fallbackMsg: String): TelegramStreamException {
        if (err is TelegramStreamException) return err
        if (err is TdApiException) {
            return TelegramStreamException(
                message = err.message,
                isFileUnavailable = err.isFileUnavailable,
                isExpired = err.isFileReferenceExpired,
                floodWaitSeconds = err.floodWaitSeconds,
                isNetworkError = err.isNetworkError,
                cause = err
            )
        }
        return TelegramStreamException(
            message = err?.message?.takeIf { it.isNotBlank() } ?: fallbackMsg,
            isNetworkError = true,
            cause = err
        )
    }

    private fun <T> runBlockingSafely(
        dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        block: suspend () -> T
    ): T {
        return try {
            runBlocking(dispatcher) { block() }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Telegram stream interrupted.")
        } catch (e: CancellationException) {
            throw InterruptedIOException("Telegram stream cancelled.")
        }
    }

    @OptIn(UnstableApi::class)
    class Factory(
        private val clientManagerProvider: () -> TelegramClientManager,
        private val daoProvider: () -> PixashDao,
        private val downloadManagerProvider: (() -> TelegramDownloadManager)? = null,
        private val preferencesRepositoryProvider: (() -> PreferencesRepository)? = null
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            TelegramDataSource(
                clientManagerProvider = clientManagerProvider,
                daoProvider = daoProvider,
                downloadManagerProvider = downloadManagerProvider,
                preferencesRepositoryProvider = preferencesRepositoryProvider
            )
    }

    companion object {
        private val NEXT_SOURCE_TOKEN = AtomicLong(0L)
        private const val INITIAL_BUFFER_BYTES = 192L * 1024L
        private const val READ_REBUFFER_BYTES = 64L * 1024L
        private const val CATCHUP_WINDOW_BYTES = 256L * 1024L
        const val LOOKAHEAD_WINDOW_BYTES = 28L * 1024L * 1024L // 28 MB (20-40 MB window)
        private const val LOOKAHEAD_REFILL_THRESHOLD_BYTES = 8L * 1024L * 1024L
        private const val OPEN_TIMEOUT_MS = 22_000L
        private const val READ_TIMEOUT_MS = 20_000L
    }
}

fun computeStreamLookaheadLimit(readPosition: Long, totalSize: Long): Long {
    val defaultWindow = TelegramDataSource.LOOKAHEAD_WINDOW_BYTES
    if (totalSize <= 0L) return defaultWindow
    val remaining = (totalSize - readPosition.coerceAtLeast(0L)).coerceAtLeast(1L)
    return minOf(defaultWindow, remaining).coerceAtLeast(1L)
}

@OptIn(UnstableApi::class)
class RoutingDataSourceFactory(
    private val defaultFactory: DataSource.Factory,
    private val telegramFactory: TelegramDataSource.Factory
) : DataSource.Factory {

    override fun createDataSource(): DataSource {
        return RoutingDataSource(
            defaultFactory = defaultFactory,
            telegramFactory = telegramFactory
        )
    }

    private class RoutingDataSource(
        private val defaultFactory: DataSource.Factory,
        private val telegramFactory: TelegramDataSource.Factory
    ) : DataSource {
        private val transferListeners = ArrayList<TransferListener>()
        private var activeDataSource: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            transferListeners.add(transferListener)
            activeDataSource?.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val isTelegram = dataSpec.uri.scheme.equals("tg", ignoreCase = true)
            val delegate = if (isTelegram) {
                telegramFactory.createDataSource()
            } else {
                defaultFactory.createDataSource()
            }
            transferListeners.forEach { delegate.addTransferListener(it) }
            activeDataSource = delegate
            return delegate.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeDataSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = activeDataSource?.uri

        override fun getResponseHeaders(): Map<String, List<String>> {
            return activeDataSource?.responseHeaders ?: emptyMap()
        }

        override fun close() {
            try {
                activeDataSource?.close()
            } finally {
                activeDataSource = null
            }
        }
    }
}

fun extractTelegramStreamException(error: Throwable?): TelegramStreamException? {
    var cursor = error
    var depth = 0
    while (cursor != null && depth < 12) {
        if (cursor is TelegramStreamException) return cursor
        if (cursor is TdApiException) {
            return TelegramStreamException(
                message = cursor.message,
                isFileUnavailable = cursor.isFileUnavailable,
                isExpired = cursor.isFileReferenceExpired,
                floodWaitSeconds = cursor.floodWaitSeconds,
                isNetworkError = cursor.isNetworkError,
                cause = cursor
            )
        }
        cursor = cursor.cause
        depth++
    }
    return null
}
