package com.example.data.telegram

import android.content.Context
import com.example.data.local.PixashDao
import com.example.data.local.TelegramChannelEntity
import com.example.data.local.TelegramMediaEntity
import com.example.data.network.LocalStreamProxyServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class TelegramPageCursor(
    val nextVideoFromId: Long = 0L,
    val nextAudioFromId: Long = 0L,
    val nextDocFromId: Long = 0L,
    val videoExhausted: Boolean = false,
    val audioExhausted: Boolean = false,
    val docExhausted: Boolean = false
) {
    val hasMore: Boolean get() = !videoExhausted || !audioExhausted || !docExhausted
}

data class TelegramSyncChannelAlert(
    val chatId: Long,
    val channelTitle: String,
    val newCount: Int
)

class TelegramRepository(
    private val appContext: Context,
    private val dao: PixashDao,
    private val clientManager: TelegramClientManager
) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pageCursors = ConcurrentHashMap<Long, TelegramPageCursor>()
    private val requestedThumbFileIds = Collections.synchronizedSet(HashSet<Int>())
    private val syncMutex = Mutex()

    @Volatile
    private var activeViewingChatId: Long? = null

    @Volatile
    private var liveCollectorStarted: Boolean = false

    private val _hasMoreForActiveChat = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val hasMoreByChatFlow: StateFlow<Map<Long, Boolean>> = _hasMoreForActiveChat.asStateFlow()

    fun observeChannels(): Flow<List<TelegramChannelEntity>> = dao.observeTelegramChannels()

    fun observeMediaForChat(chatId: Long): Flow<List<TelegramMediaEntity>> =
        dao.observeTelegramMediaForChat(chatId)

    fun observeAllMedia(): Flow<List<TelegramMediaEntity>> = dao.observeAllTelegramMedia()

    fun observeOfflineAndDownloaded(): Flow<List<TelegramMediaEntity>> =
        dao.observeTelegramOfflineAndDownloaded()

    suspend fun getMediaByKey(messageKey: String): TelegramMediaEntity? =
        dao.getTelegramMediaByKey(messageKey)

    suspend fun getMediaByFileId(fileId: Int): TelegramMediaEntity? =
        dao.getTelegramMediaByFileId(fileId)

    suspend fun getMediaByMessage(chatId: Long, messageId: Long): TelegramMediaEntity? =
        dao.getTelegramMediaByMessage(chatId, messageId)

    suspend fun getMessageLink(chatId: Long, messageId: Long): Result<String> =
        clientManager.getMessageLink(chatId, messageId)

    fun setActiveViewingChat(chatId: Long?) {
        activeViewingChatId = chatId
    }

    fun ensureLiveUpdatesAttached() {
        if (liveCollectorStarted) return
        synchronized(this) {
            if (liveCollectorStarted) return
            liveCollectorStarted = true
        }
        ioScope.launch {
            clientManager.liveEvents.collect { event ->
                handleLiveEvent(event)
            }
        }
    }

    private suspend fun handleLiveEvent(event: TelegramLiveEvent) {
        when (event) {
            is TelegramLiveEvent.NewMessage -> {
                val msg = event.message
                val existingChannel = dao.getTelegramChannel(msg.chatId) ?: return
                val extracted = extractTelegramMediaFromMessage(msg, existingChannel.title) ?: return
                dao.upsertTelegramMediaItem(extracted)
                if (extracted.thumbnailFileId > 0 && extracted.thumbnailPath == null) {
                    requestThumbnailDownloadOnce(extracted.thumbnailFileId)
                }
                val isCurrentlyOpen = activeViewingChatId == msg.chatId
                val updatedChannel = existingChannel.copy(
                    lastMessageDateSec = maxOf(existingChannel.lastMessageDateSec, extracted.dateSec),
                    lastMediaTitle = extracted.title,
                    mediaCountCached = existingChannel.mediaCountCached + 1,
                    newFilesCount = if (isCurrentlyOpen) 0 else existingChannel.newFilesCount + 1,
                    hasUnseen = !isCurrentlyOpen,
                    updatedAt = System.currentTimeMillis()
                )
                dao.upsertTelegramChannel(updatedChannel)
            }

            is TelegramLiveEvent.MessageContentChanged -> {
                val existingChannel = dao.getTelegramChannel(event.chatId)
                val channelTitle = existingChannel?.title.orEmpty()
                val extracted = extractTelegramMediaFromContent(
                    chatId = event.chatId,
                    messageId = event.messageId,
                    dateSec = System.currentTimeMillis() / 1000L,
                    content = event.newContent,
                    channelTitle = channelTitle
                )
                if (extracted != null) {
                    dao.upsertTelegramMediaItem(extracted)
                } else {
                    dao.deleteTelegramMessages(event.chatId, listOf(event.messageId))
                }
            }

            is TelegramLiveEvent.MessagesDeleted -> {
                if (event.messageIds.isNotEmpty()) {
                    dao.deleteTelegramMessages(event.chatId, event.messageIds.toList())
                }
            }

            is TelegramLiveEvent.FileUpdated -> {
                val file = event.file
                val local = file.local ?: return
                val path = local.path?.takeIf { it.isNotBlank() } ?: return
                if (local.isDownloadingCompleted && File(path).exists()) {
                    val diskFile = File(path)
                    val isThumbnail = path.contains("${File.separator}thumbnails${File.separator}") ||
                        path.contains("${File.separator}profile_photos${File.separator}")
                    if (isThumbnail) {
                        if (diskFile.length() <= MAX_THUMBNAIL_BYTES) {
                            dao.updateTelegramThumbnailPathByFileId(file.id, path)
                            dao.updateTelegramAvatarPathByFileId(file.id, path)
                            pruneThumbnailCacheIfNeeded()
                        } else {
                            runCatching {
                                clientManager.cancelAndDeleteFile(file.id, path)
                            }
                        }
                    }
                }
            }

            is TelegramLiveEvent.ChatTitleOrPhotoUpdated -> {
                val chat = clientManager.send(TdApi.GetChat(event.chatId)).getOrNull() ?: return
                val existing = dao.getTelegramChannel(chat.id) ?: return
                val avatarFile = chat.photo?.small
                val avatarPath = avatarFile?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
                if (avatarFile != null && avatarPath == null) {
                    requestThumbnailDownloadOnce(avatarFile.id, priority = 4)
                }
                dao.upsertTelegramChannel(
                    existing.copy(
                        title = chat.title.ifBlank { existing.title },
                        avatarFileId = avatarFile?.id ?: existing.avatarFileId,
                        avatarLocalPath = avatarPath ?: existing.avatarLocalPath,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun refreshChannels(): Result<List<TelegramChannelEntity>> = syncMutex.withLock {
        if (!clientManager.ensureStarted()) {
            return Result.failure(IllegalStateException("Telegram API credentials not configured."))
        }
        val auth = clientManager.awaitReady()
        if (auth !is TelegramAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram to refresh channels."))
        }

        // Load main chat list in TDLib
        clientManager.send(TdApi.LoadChats(TdApi.ChatListMain(), 100))
        val chatsRes = clientManager.send(TdApi.GetChats(TdApi.ChatListMain(), 100))
        val chats = chatsRes.getOrElse { return Result.failure(it) }
        val existingMap = dao.getTelegramChannelsSnapshot().associateBy { it.chatId }

        val resultChannels = ArrayList<TelegramChannelEntity>()
        val ids = chats.chatIds ?: LongArray(0)
        for (chatId in ids) {
            val chat = clientManager.send(TdApi.GetChat(chatId)).getOrNull() ?: continue
            val chatTypeLabel = classifyChat(chat, auth.userId) ?: continue
            val displayTitle = if (chatTypeLabel == "SAVED") "Saved Messages" else chat.title.ifBlank { "Telegram Chat" }
            val existing = existingMap[chat.id]
            val avatarFile = chat.photo?.small
            val avatarPath = avatarFile?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
            if (avatarFile != null && avatarPath == null) {
                requestThumbnailDownloadOnce(avatarFile.id, priority = 4)
            }
            val lastMsgMedia = chat.lastMessage?.let { extractTelegramMediaFromMessage(it, displayTitle) }
            val tdPinned = chat.positions?.any { it.list is TdApi.ChatListMain && it.isPinned } == true
            val cachedCount = dao.getTelegramMediaCount(chat.id)
            val entity = TelegramChannelEntity(
                chatId = chat.id,
                title = displayTitle,
                chatType = chatTypeLabel,
                isPinned = existing?.isPinned ?: tdPinned,
                isFavorite = existing?.isFavorite ?: tdPinned,
                avatarLocalPath = avatarPath ?: existing?.avatarLocalPath,
                avatarFileId = avatarFile?.id ?: 0,
                newFilesCount = existing?.newFilesCount ?: 0,
                hasUnseen = existing?.hasUnseen ?: false,
                lastMessageDateSec = maxOf(
                    existing?.lastMessageDateSec ?: 0L,
                    chat.lastMessage?.date?.toLong() ?: 0L
                ),
                lastMediaTitle = lastMsgMedia?.title ?: existing?.lastMediaTitle,
                mediaCountCached = maxOf(existing?.mediaCountCached ?: 0, cachedCount),
                updatedAt = System.currentTimeMillis()
            )
            resultChannels.add(entity)
        }
        if (resultChannels.isNotEmpty()) {
            dao.upsertTelegramChannels(resultChannels)
        }
        return Result.success(resultChannels)
    }

    private fun classifyChat(chat: TdApi.Chat, myUserId: Long): String? {
        return when (val t = chat.type) {
            is TdApi.ChatTypeSupergroup -> if (t.isChannel) "CHANNEL" else "GROUP"
            is TdApi.ChatTypeBasicGroup -> "GROUP"
            is TdApi.ChatTypePrivate -> if (myUserId != 0L && t.userId == myUserId) "SAVED" else null
            else -> null
        }
    }

    suspend fun loadMediaPage(
        chatId: Long,
        query: String = "",
        reset: Boolean = false
    ): Result<Int> {
        if (!clientManager.ensureStarted()) {
            return Result.failure(IllegalStateException("Telegram API credentials not configured."))
        }
        val auth = clientManager.awaitReady()
        if (auth !is TelegramAuthState.Ready) {
            return Result.failure(IllegalStateException("Sign in to Telegram first."))
        }
        if (reset) {
            pageCursors.remove(chatId)
        }

        val currentCursor = pageCursors[chatId] ?: TelegramPageCursor()
        if (!currentCursor.hasMore && !reset) {
            return Result.success(0)
        }

        val channelTitle = dao.getTelegramChannel(chatId)?.title.orEmpty()
        val collected = ArrayList<TelegramMediaEntity>()
        var nextCursor = currentCursor

        if (!nextCursor.videoExhausted) {
            val res = clientManager.send(
                TdApi.SearchChatMessages(
                    chatId,
                    null,
                    query.trim(),
                    null,
                    nextCursor.nextVideoFromId,
                    0,
                    PAGE_SIZE,
                    TdApi.SearchMessagesFilterVideo()
                )
            )
            res.onFailure { err -> return Result.failure(err) }
            val msgs = res.getOrNull()?.messages.orEmpty()
            if (msgs.isEmpty()) {
                nextCursor = nextCursor.copy(videoExhausted = true)
            } else {
                val oldestId = msgs.minOf { it.id }
                val exhausted = oldestId == nextCursor.nextVideoFromId || msgs.size < PAGE_SIZE
                nextCursor = nextCursor.copy(
                    nextVideoFromId = oldestId,
                    videoExhausted = exhausted
                )
                msgs.mapNotNullTo(collected) { extractTelegramMediaFromMessage(it, channelTitle) }
            }
        }

        if (!nextCursor.audioExhausted) {
            val res = clientManager.send(
                TdApi.SearchChatMessages(
                    chatId,
                    null,
                    query.trim(),
                    null,
                    nextCursor.nextAudioFromId,
                    0,
                    PAGE_SIZE,
                    TdApi.SearchMessagesFilterAudio()
                )
            )
            res.onFailure { err -> return Result.failure(err) }
            val msgs = res.getOrNull()?.messages.orEmpty()
            if (msgs.isEmpty()) {
                nextCursor = nextCursor.copy(audioExhausted = true)
            } else {
                val oldestId = msgs.minOf { it.id }
                val exhausted = oldestId == nextCursor.nextAudioFromId || msgs.size < PAGE_SIZE
                nextCursor = nextCursor.copy(
                    nextAudioFromId = oldestId,
                    audioExhausted = exhausted
                )
                msgs.mapNotNullTo(collected) { extractTelegramMediaFromMessage(it, channelTitle) }
            }
        }

        if (!nextCursor.docExhausted) {
            val res = clientManager.send(
                TdApi.SearchChatMessages(
                    chatId,
                    null,
                    query.trim(),
                    null,
                    nextCursor.nextDocFromId,
                    0,
                    PAGE_SIZE,
                    TdApi.SearchMessagesFilterDocument()
                )
            )
            res.onFailure { err -> return Result.failure(err) }
            val msgs = res.getOrNull()?.messages.orEmpty()
            if (msgs.isEmpty()) {
                nextCursor = nextCursor.copy(docExhausted = true)
            } else {
                val oldestId = msgs.minOf { it.id }
                val exhausted = oldestId == nextCursor.nextDocFromId || msgs.size < PAGE_SIZE
                nextCursor = nextCursor.copy(
                    nextDocFromId = oldestId,
                    docExhausted = exhausted
                )
                msgs.mapNotNullTo(collected) { extractTelegramMediaFromMessage(it, channelTitle) }
            }
        }

        pageCursors[chatId] = nextCursor
        _hasMoreForActiveChat.value = _hasMoreForActiveChat.value + (chatId to nextCursor.hasMore)

        if (collected.isNotEmpty()) {
            dao.upsertTelegramMedia(collected)
            collected.take(30).forEach { item ->
                if (item.thumbnailFileId > 0 && item.thumbnailPath == null) {
                    requestThumbnailDownloadOnce(item.thumbnailFileId, priority = 2)
                }
            }
            val totalCount = dao.getTelegramMediaCount(chatId)
            val newest = collected.maxByOrNull { it.dateSec }
            dao.getTelegramChannel(chatId)?.let { ch ->
                dao.upsertTelegramChannel(
                    ch.copy(
                        mediaCountCached = maxOf(ch.mediaCountCached, totalCount),
                        lastMessageDateSec = maxOf(ch.lastMessageDateSec, newest?.dateSec ?: 0L),
                        lastMediaTitle = newest?.title ?: ch.lastMediaTitle,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        return Result.success(collected.size)
    }

    suspend fun toggleChannelPinned(chatId: Long) {
        val current = dao.getTelegramChannel(chatId) ?: return
        dao.setTelegramChannelPinned(chatId, !current.isPinned)
    }

    suspend fun markChannelSeen(chatId: Long) {
        dao.clearTelegramChannelUnseen(chatId)
    }

    suspend fun clearAllCacheOnLogout() {
        pageCursors.clear()
        _hasMoreForActiveChat.value = emptyMap()
        requestedThumbFileIds.clear()
        dao.clearAllTelegramData()
    }

    suspend fun upsertResolvedMedia(entity: TelegramMediaEntity) {
        dao.upsertTelegramMediaItem(entity)
        dao.updatePlayedTelegramMetadata(
            messageKey = entity.messageKey,
            fileId = entity.fileId,
            title = entity.title,
            durationSec = entity.durationSec,
            sizeBytes = entity.sizeBytes
        )
    }

    fun requestThumbnailDownloadOnce(fileId: Int, priority: Int = 2, knownSizeBytes: Long = 0L) {
        if (fileId <= 0) return
        if (knownSizeBytes > MAX_THUMBNAIL_BYTES) return
        if (requestedThumbFileIds.add(fileId)) {
            clientManager.requestSmallFileDownload(fileId, priority)
        }
    }

    private fun pruneThumbnailCacheIfNeeded() {
        val tdCacheRoot = File(appContext.cacheDir, "tdlib_files")
        if (!tdCacheRoot.exists()) return
        val thumbFiles = listOf("thumbnails", "profile_photos")
            .map { File(tdCacheRoot, it) }
            .filter { it.exists() && it.isDirectory }
            .flatMap { dir -> dir.walkTopDown().filter { it.isFile }.toList() }
            .sortedBy { it.lastModified() }
        var total = thumbFiles.sumOf { it.length() }
        if (total <= MAX_THUMBNAIL_CACHE_BYTES) return
        for (f in thumbFiles) {
            if (total <= MAX_THUMBNAIL_CACHE_BYTES) break
            val len = f.length()
            if (runCatching { f.delete() }.getOrDefault(false)) {
                total = (total - len).coerceAtLeast(0L)
            }
        }
    }

    fun resolvePlayableUri(rawUri: String, proxyServer: LocalStreamProxyServer): String {
        val parsed = parseTelegramUri(rawUri) ?: return rawUri
        return proxyServer.buildTelegramProxyUrl(
            fileId = parsed.fileId,
            sizeBytes = parsed.sizeBytes,
            mimeType = parsed.mimeType,
            fileName = parsed.fileName
        )
    }

    suspend fun checkFollowedChannelsForSync(): List<TelegramSyncChannelAlert> {
        if (!clientManager.hasPersistedSession()) return emptyList()
        if (!clientManager.ensureStarted()) return emptyList()
        val auth = clientManager.awaitReady(timeoutMs = 15_000L)
        if (auth !is TelegramAuthState.Ready) return emptyList()

        val channels = dao.getTelegramChannelsSnapshot()
        if (channels.isEmpty()) {
            refreshChannels()
        }
        val targets = dao.getTelegramChannelsSnapshot()
            .let { all ->
                val pinned = all.filter { it.isPinned || it.isFavorite }
                if (pinned.isNotEmpty()) pinned else all.filter { it.chatType == "CHANNEL" }.take(10)
            }

        val alerts = ArrayList<TelegramSyncChannelAlert>()
        for (channel in targets) {
            val latestKnownId = dao.getLatestTelegramMessageId(channel.chatId) ?: 0L
            val res = clientManager.send(TdApi.GetChatHistory(channel.chatId, 0L, 0, 25, false))
            val messages = res.getOrNull()?.messages.orEmpty()
            if (messages.isEmpty()) continue

            val newMedia = messages
                .filter { it.id > latestKnownId }
                .mapNotNull { extractTelegramMediaFromMessage(it, channel.title) }

            if (newMedia.isNotEmpty()) {
                dao.upsertTelegramMedia(newMedia)
                val newest = newMedia.maxByOrNull { it.dateSec }
                dao.upsertTelegramChannel(
                    channel.copy(
                        newFilesCount = channel.newFilesCount + newMedia.size,
                        hasUnseen = true,
                        lastMessageDateSec = maxOf(channel.lastMessageDateSec, newest?.dateSec ?: 0L),
                        lastMediaTitle = newest?.title ?: channel.lastMediaTitle,
                        mediaCountCached = channel.mediaCountCached + newMedia.size,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                if (latestKnownId > 0L) {
                    alerts.add(
                        TelegramSyncChannelAlert(
                            chatId = channel.chatId,
                            channelTitle = channel.title,
                            newCount = newMedia.size
                        )
                    )
                }
            }
        }
        return alerts
    }

    companion object {
        const val PAGE_SIZE = 50
        const val MAX_THUMBNAIL_BYTES: Long = 24_576L // ~20 KB max thumbnail size
        const val MAX_THUMBNAIL_CACHE_BYTES: Long = 20L * 1024L * 1024L // 20 MB bounded cache
    }
}
