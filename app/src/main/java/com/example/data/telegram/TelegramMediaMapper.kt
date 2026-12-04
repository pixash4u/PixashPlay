package com.example.data.telegram

import android.util.Base64
import com.example.data.local.TelegramChannelEntity
import com.example.data.local.TelegramMediaEntity
import com.example.data.local.TelegramPlayedItemEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.TelegramPlayedSortOption
import com.example.data.model.VirtualFolders
import com.example.data.model.resolveResolutionBadge
import org.drinkless.tdlib.TdApi
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TelegramPlaybackTarget(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val sizeBytes: Long,
    val mimeType: String,
    val fileName: String
)

private val TELEGRAM_VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "m4v", "webm", "avi", "mov", "ts", "m2ts", "mts", "3gp", "flv", "wmv", "mpg", "mpeg", "vob"
)

private val TELEGRAM_AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "wma", "alac", "aiff", "ape", "dsf"
)

fun isPlayableTelegramDocument(fileName: String, mimeType: String): Boolean {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val mime = mimeType.trim().lowercase()
    if (ext in TELEGRAM_VIDEO_EXTENSIONS || ext in TELEGRAM_AUDIO_EXTENSIONS) return true
    return mime.startsWith("video/") ||
        mime.startsWith("audio/") ||
        mime == "application/x-matroska" ||
        mime == "application/ogg" ||
        mime == "application/mp4"
}

fun isVideoTelegramMedia(fileName: String, mimeType: String): Boolean {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val mime = mimeType.trim().lowercase()
    if (ext in TELEGRAM_AUDIO_EXTENSIONS) return false
    if (ext in TELEGRAM_VIDEO_EXTENSIONS) return true
    if (mime.startsWith("audio/") || mime == "application/ogg") return false
    return mime.startsWith("video/") || mime == "application/x-matroska"
}

fun inferTelegramMimeType(fileName: String, rawMime: String, isVideo: Boolean): String {
    val cleanMime = rawMime.trim().lowercase()
    if (cleanMime.isNotBlank() && cleanMime != "application/octet-stream") {
        return cleanMime
    }
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "mkv" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "ts", "m2ts", "mts" -> "video/mp2t"
        "3gp" -> "video/3gpp"
        "mp3" -> "audio/mpeg"
        "flac" -> "audio/flac"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        else -> if (isVideo) "video/mp4" else "audio/mpeg"
    }
}

fun buildTelegramUri(
    chatId: Long,
    messageId: Long,
    fileId: Int,
    sizeBytes: Long,
    mimeType: String,
    fileName: String
): String {
    val encMime = URLEncoder.encode(mimeType, "UTF-8")
    val encName = URLEncoder.encode(fileName, "UTF-8")
    return "tg://file/$fileId?chatId=$chatId&msgId=$messageId&size=$sizeBytes&mime=$encMime&name=$encName"
}

fun parseTelegramUri(rawUri: String): TelegramPlaybackTarget? {
    val trimmed = rawUri.trim()
    if (!trimmed.startsWith("tg://", ignoreCase = true)) return null
    val withoutQuery = trimmed.substringBefore('?')
    val fileId = withoutQuery.substringAfterLast('/').toIntOrNull() ?: return null
    val query = trimmed.substringAfter('?', "")
    val params = if (query.isBlank()) {
        emptyMap()
    } else {
        query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }
    return TelegramPlaybackTarget(
        chatId = params["chatId"]?.toLongOrNull() ?: 0L,
        messageId = params["msgId"]?.toLongOrNull() ?: 0L,
        fileId = fileId,
        sizeBytes = params["size"]?.toLongOrNull() ?: 0L,
        mimeType = params["mime"]?.takeIf { it.isNotBlank() } ?: "video/mp4",
        fileName = params["name"].orEmpty()
    )
}

fun extractTelegramMediaFromMessage(
    message: TdApi.Message,
    channelTitle: String
): TelegramMediaEntity? {
    return extractTelegramMediaFromContent(
        chatId = message.chatId,
        messageId = message.id,
        dateSec = message.date.toLong(),
        content = message.content,
        channelTitle = channelTitle
    )
}

fun extractTelegramMediaFromContent(
    chatId: Long,
    messageId: Long,
    dateSec: Long,
    content: TdApi.MessageContent?,
    channelTitle: String
): TelegramMediaEntity? {
    if (content == null) return null
    val key = "${chatId}_${messageId}"

    return when (content) {
        is TdApi.MessageVideo -> {
            val video = content.video ?: return null
            val file = video.video ?: return null
            val caption = content.caption?.text?.trim().orEmpty()
            val fileName = video.fileName.orEmpty().ifBlank { "video_${messageId}.mp4" }
            val title = caption.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
                ?: fileName.substringBeforeLast('.').ifBlank { fileName }
            val mime = inferTelegramMimeType(fileName, video.mimeType.orEmpty(), isVideo = true)
            val thumbFile = video.thumbnail?.file
            val thumbPath = thumbFile?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
            val localPath = file.local?.path?.takeIf { it.isNotBlank() && file.local?.isDownloadingCompleted == true && File(it).exists() }
            val miniB64 = video.minithumbnail?.data?.takeIf { it.isNotEmpty() }?.let {
                Base64.encodeToString(it, Base64.NO_WRAP)
            }
            TelegramMediaEntity(
                messageKey = key,
                chatId = chatId,
                messageId = messageId,
                fileId = file.id,
                remoteUniqueId = file.remote?.uniqueId.orEmpty(),
                title = title,
                caption = caption,
                fileName = fileName,
                mimeType = mime,
                isVideo = true,
                durationSec = video.duration.coerceAtLeast(0),
                sizeBytes = maxOf(file.size, file.expectedSize, 0L),
                dateSec = dateSec,
                width = video.width,
                height = video.height,
                thumbnailPath = thumbPath,
                thumbnailFileId = thumbFile?.id ?: 0,
                miniThumbnailBase64 = miniB64,
                localFilePath = localPath,
                isDownloaded = localPath != null,
                channelTitle = channelTitle
            )
        }

        is TdApi.MessageAudio -> {
            val audio = content.audio ?: return null
            val file = audio.audio ?: return null
            val caption = content.caption?.text?.trim().orEmpty()
            val fileName = audio.fileName.orEmpty().ifBlank { "audio_${messageId}.mp3" }
            val rawTitle = audio.title.orEmpty().trim()
            val performer = audio.performer.orEmpty().trim()
            val title = when {
                rawTitle.isNotBlank() && performer.isNotBlank() -> "$performer - $rawTitle"
                rawTitle.isNotBlank() -> rawTitle
                caption.isNotBlank() -> caption.lineSequence().firstOrNull().orEmpty()
                else -> fileName.substringBeforeLast('.').ifBlank { fileName }
            }
            val mime = inferTelegramMimeType(fileName, audio.mimeType.orEmpty(), isVideo = false)
            val thumbFile = audio.albumCoverThumbnail?.file
            val thumbPath = thumbFile?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
            val localPath = file.local?.path?.takeIf { it.isNotBlank() && file.local?.isDownloadingCompleted == true && File(it).exists() }
            val miniB64 = audio.albumCoverMinithumbnail?.data?.takeIf { it.isNotEmpty() }?.let {
                Base64.encodeToString(it, Base64.NO_WRAP)
            }
            TelegramMediaEntity(
                messageKey = key,
                chatId = chatId,
                messageId = messageId,
                fileId = file.id,
                remoteUniqueId = file.remote?.uniqueId.orEmpty(),
                title = title,
                caption = caption.ifBlank { performer },
                fileName = fileName,
                mimeType = mime,
                isVideo = false,
                durationSec = audio.duration.coerceAtLeast(0),
                sizeBytes = maxOf(file.size, file.expectedSize, 0L),
                dateSec = dateSec,
                thumbnailPath = thumbPath,
                thumbnailFileId = thumbFile?.id ?: 0,
                miniThumbnailBase64 = miniB64,
                localFilePath = localPath,
                isDownloaded = localPath != null,
                channelTitle = channelTitle
            )
        }

        is TdApi.MessageDocument -> {
            val doc = content.document ?: return null
            val fileName = doc.fileName.orEmpty()
            val rawMime = doc.mimeType.orEmpty()
            if (!isPlayableTelegramDocument(fileName, rawMime)) return null
            val file = doc.document ?: return null
            val isVideo = isVideoTelegramMedia(fileName, rawMime)
            val caption = content.caption?.text?.trim().orEmpty()
            val title = caption.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
                ?: fileName.substringBeforeLast('.').ifBlank { fileName }
            val mime = inferTelegramMimeType(fileName, rawMime, isVideo = isVideo)
            val thumbFile = doc.thumbnail?.file
            val thumbPath = thumbFile?.local?.path?.takeIf { it.isNotBlank() && File(it).exists() }
            val localPath = file.local?.path?.takeIf { it.isNotBlank() && file.local?.isDownloadingCompleted == true && File(it).exists() }
            val miniB64 = doc.minithumbnail?.data?.takeIf { it.isNotEmpty() }?.let {
                Base64.encodeToString(it, Base64.NO_WRAP)
            }
            TelegramMediaEntity(
                messageKey = key,
                chatId = chatId,
                messageId = messageId,
                fileId = file.id,
                remoteUniqueId = file.remote?.uniqueId.orEmpty(),
                title = title,
                caption = caption,
                fileName = fileName,
                mimeType = mime,
                isVideo = isVideo,
                durationSec = 0,
                sizeBytes = maxOf(file.size, file.expectedSize, 0L),
                dateSec = dateSec,
                thumbnailPath = thumbPath,
                thumbnailFileId = thumbFile?.id ?: 0,
                miniThumbnailBase64 = miniB64,
                localFilePath = localPath,
                isDownloaded = localPath != null,
                channelTitle = channelTitle
            )
        }

        else -> null
    }
}

fun telegramMediaToModel(entity: TelegramMediaEntity): MediaItemModel {
    val tgUri = buildTelegramUri(
        chatId = entity.chatId,
        messageId = entity.messageId,
        fileId = entity.fileId,
        sizeBytes = entity.sizeBytes,
        mimeType = entity.mimeType,
        fileName = entity.fileName
    )
    val artUri = entity.thumbnailPath?.takeIf { it.isNotBlank() }?.let { UriStringHelper.toFileUri(it) }
    val formatLabel = resolveResolutionBadge(entity.width, entity.height, entity.fileName.ifBlank { entity.mimeType })
        .ifBlank { if (entity.isVideo) "VIDEO" else "AUDIO" }

    return MediaItemModel(
        id = entity.messageId,
        uri = tgUri,
        title = entity.title,
        artist = entity.channelTitle.ifBlank { "Telegram" },
        album = entity.fileName,
        albumArtUri = artUri,
        durationMs = entity.durationSec.toLong() * 1000L,
        sizeBytes = entity.sizeBytes,
        dateAddedSec = entity.dateSec,
        folderName = entity.channelTitle.ifBlank { "Telegram" },
        folderPath = "tg://chat/${entity.chatId}",
        mimeType = entity.mimeType,
        width = entity.width,
        height = entity.height,
        isVideo = entity.isVideo,
        formatLabel = formatLabel,
        filePath = if (entity.isOfflinePinned && entity.isDownloaded) entity.localFilePath.orEmpty() else "",
        displayName = entity.fileName
    )
}

private object UriStringHelper {
    fun toFileUri(path: String): String =
        if (path.startsWith("file://")) path else File(path).toURI().toString()
}

fun telegramPlayedItemToModel(entity: TelegramPlayedItemEntity): MediaItemModel {
    val tgUri = buildTelegramUri(
        chatId = entity.chatId,
        messageId = entity.messageId,
        fileId = entity.fileId,
        sizeBytes = entity.sizeBytes,
        mimeType = entity.mimeType,
        fileName = entity.fileName
    )
    val artUri = entity.thumbnailPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { UriStringHelper.toFileUri(it) }
    val fmt = entity.formatLabel.ifBlank {
        resolveResolutionBadge(0, 0, entity.fileName.ifBlank { entity.mimeType })
            .ifBlank { if (entity.isVideo) "VIDEO" else "AUDIO" }
    }
    return MediaItemModel(
        id = entity.messageId,
        uri = tgUri,
        title = entity.title,
        artist = entity.channelTitle.ifBlank { "Telegram" },
        album = entity.fileName.ifBlank { entity.channelTitle.ifBlank { "Telegram" } },
        albumArtUri = artUri,
        durationMs = entity.durationSec.toLong() * 1000L,
        sizeBytes = entity.sizeBytes,
        dateAddedSec = if (entity.dateSec > 0L) entity.dateSec else entity.addedAt / 1000L,
        folderName = entity.channelTitle.ifBlank { "Telegram" },
        folderPath = if (entity.isVideo) VirtualFolders.TELEGRAM_VIDEOS_PATH else VirtualFolders.TELEGRAM_SONGS_PATH,
        mimeType = entity.mimeType,
        width = 0,
        height = 0,
        isVideo = entity.isVideo,
        formatLabel = fmt,
        filePath = "",
        displayName = entity.fileName
    )
}

fun sortAndFilterTelegramPlayedItems(
    items: List<TelegramPlayedItemEntity>,
    sortOption: TelegramPlayedSortOption,
    selectedChatId: Long?,
    query: String = ""
): List<TelegramPlayedItemEntity> {
    val cleanQuery = query.trim().lowercase()
    val filtered = items.filter { item ->
        val matchesChat = selectedChatId == null || item.chatId == selectedChatId
        val matchesQuery = cleanQuery.isBlank() ||
            item.title.lowercase().contains(cleanQuery) ||
            item.channelTitle.lowercase().contains(cleanQuery) ||
            item.fileName.lowercase().contains(cleanQuery)
        matchesChat && matchesQuery
    }
    return when (sortOption) {
        TelegramPlayedSortOption.LAST_PLAYED -> filtered.sortedWith(
            compareByDescending<TelegramPlayedItemEntity> { it.lastPlayedAt }
                .thenByDescending { it.addedAt }
        )
        TelegramPlayedSortOption.NAME -> filtered.sortedWith(
            compareBy<TelegramPlayedItemEntity> { it.title.lowercase() }
                .thenByDescending { it.lastPlayedAt }
        )
        TelegramPlayedSortOption.CHANNEL -> filtered.sortedWith(
            compareBy<TelegramPlayedItemEntity> { it.channelTitle.lowercase() }
                .thenByDescending { it.lastPlayedAt }
        )
        TelegramPlayedSortOption.DATE_ADDED -> filtered.sortedWith(
            compareByDescending<TelegramPlayedItemEntity> { it.addedAt }
                .thenByDescending { it.lastPlayedAt }
        )
    }
}

fun sortAndFilterTelegramChannels(
    channels: List<TelegramChannelEntity>,
    query: String
): List<TelegramChannelEntity> {
    val cleanQuery = query.trim().lowercase()
    val filtered = if (cleanQuery.isBlank()) {
        channels
    } else {
        channels.filter { it.title.lowercase().contains(cleanQuery) }
    }
    return filtered.sortedWith(
        compareByDescending<TelegramChannelEntity> { it.isPinned || it.isFavorite }
            .thenByDescending { it.hasUnseen }
            .thenByDescending { it.lastMessageDateSec }
            .thenBy { it.title.lowercase() }
    )
}

fun sortAndFilterTelegramMedia(
    items: List<TelegramMediaEntity>,
    sortOption: SortOption,
    sortOrder: SortOrder,
    query: String
): List<TelegramMediaEntity> {
    val cleanQuery = query.trim().lowercase()
    val filtered = if (cleanQuery.isBlank()) {
        items
    } else {
        items.filter {
            it.title.lowercase().contains(cleanQuery) ||
                it.fileName.lowercase().contains(cleanQuery) ||
                it.caption.lowercase().contains(cleanQuery) ||
                it.channelTitle.lowercase().contains(cleanQuery)
        }
    }
    val comparator = when (sortOption) {
        SortOption.NAME -> compareBy<TelegramMediaEntity> { it.title.lowercase() }
            .thenByDescending { it.dateSec }
        SortOption.SIZE -> compareBy<TelegramMediaEntity> { it.sizeBytes }
            .thenByDescending { it.dateSec }
        SortOption.DURATION -> compareBy<TelegramMediaEntity> { it.durationSec }
            .thenByDescending { it.dateSec }
        SortOption.DATE -> compareBy<TelegramMediaEntity> { it.dateSec }
            .thenBy { it.messageId }
    }
    val ordered = if (sortOrder == SortOrder.DESC) {
        filtered.sortedWith(comparator.reversed())
    } else {
        filtered.sortedWith(comparator)
    }
    return ordered
}

fun formatTelegramDate(dateSec: Long): String {
    if (dateSec <= 0L) return ""
    val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return fmt.format(Date(dateSec * 1000L))
}

fun parseFloodWaitSeconds(errorMessage: String?): Int? {
    if (errorMessage.isNullOrBlank()) return null
    val match = Regex("(?:FLOOD_WAIT_|retry after\\s+)(\\d+)", RegexOption.IGNORE_CASE).find(errorMessage)
    return match?.groupValues?.getOrNull(1)?.toIntOrNull()
}

fun isNetworkTdError(code: Int, message: String?): Boolean {
    val lower = message?.lowercase().orEmpty()
    return code == 0 ||
        code == 408 ||
        code == 502 ||
        code == 503 ||
        code == 504 ||
        lower.contains("timeout") ||
        lower.contains("network") ||
        lower.contains("connection") ||
        lower.contains("failed to connect") ||
        lower.contains("not signed in")
}

fun isFileUnavailableTdError(code: Int, message: String?): Boolean {
    val lower = message?.lowercase().orEmpty()
    return code == 404 ||
        lower.contains("file_id_invalid") ||
        lower.contains("file_part_") ||
        lower.contains("file not found") ||
        lower.contains("message_id_invalid") ||
        lower.contains("chat_not_found") ||
        lower.contains("channel_private") ||
        lower.contains("not available")
}

fun buildFallbackTelegramMessageLink(chatId: Long, messageId: Long): String? {
    if (messageId <= 0L) return null
    val tdMsgId = messageId shr 20
    val resolvedMsgId = if (tdMsgId > 0L) tdMsgId else messageId
    return if (chatId <= -1_000_000_000_000L) {
        val channelId = -chatId - 1_000_000_000_000L
        if (channelId > 0L) "https://t.me/c/$channelId/$resolvedMsgId" else null
    } else null
}

