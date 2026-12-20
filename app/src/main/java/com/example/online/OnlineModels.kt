package com.example.online

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.example.data.local.OnlinePostCacheEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

const val ONLINE_ADMIN_SEED_EMAIL = "pixash4u@gmail.com"
const val ONLINE_FEED_PAGE_SIZE = 20
const val ONLINE_MAX_TITLE_LENGTH = 120
const val ONLINE_MAX_DESCRIPTION_LENGTH = 1000
const val ONLINE_MAX_THUMBNAIL_BYTES = 30_000
const val ONLINE_MAX_THUMBNAIL_B64_CHARS = 39_999
const val ONLINE_THUMB_WIDTH = 320
const val ONLINE_THUMB_HEIGHT = 180

enum class OnlineMediaType(val wireValue: String, val label: String) {
    VIDEO("video", "Video"),
    AUDIO("audio", "Audio");

    companion object {
        fun fromWire(raw: String?): OnlineMediaType =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: VIDEO
    }
}

enum class OnlineProvider(val wireValue: String, val label: String) {
    DRIVE("drive", "Google Drive"),
    DROPBOX("dropbox", "Dropbox"),
    ONEDRIVE("onedrive", "OneDrive"),
    DIRECT("direct", "Direct link"),
    OTHER("other", "Other");

    companion object {
        fun fromWire(raw: String?): OnlineProvider =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class OnlineVisibility(val wireValue: String, val label: String) {
    PUBLIC("public", "Public"),
    PRIVATE("private", "Only me");

    companion object {
        fun fromWire(raw: String?): OnlineVisibility =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PUBLIC
    }
}

enum class OnlinePostStatus(val wireValue: String, val label: String) {
    PENDING("pending", "Pending review"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    REMOVED("removed", "Removed");

    companion object {
        fun fromWire(raw: String?): OnlinePostStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class OnlineReportReason(val wireValue: String, val label: String) {
    COPYRIGHT("copyright", "Copyright"),
    ILLEGAL("illegal", "Illegal content"),
    ADULT("adult", "Adult / NSFW"),
    SPAM("spam", "Spam"),
    BROKEN_LINK("broken link", "Broken link"),
    OTHER("other", "Other");

    companion object {
        fun fromWire(raw: String?): OnlineReportReason =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Immutable
data class OnlinePost(
    val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val showName: Boolean = true,
    val type: OnlineMediaType = OnlineMediaType.VIDEO,
    val title: String = "",
    val description: String = "",
    val sourceUrl: String = "",
    val playUrl: String = "",
    val provider: OnlineProvider = OnlineProvider.DIRECT,
    val visibility: OnlineVisibility = OnlineVisibility.PUBLIC,
    val status: OnlinePostStatus = OnlinePostStatus.PENDING,
    val thumbnailB64: String? = null,
    val durationMs: Long = 0L,
    val mimeType: String = "",
    val tags: List<String> = emptyList(),
    val language: String = "",
    val reportCount: Int = 0,
    val rightsConfirmed: Boolean = true,
    val playCount: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    val displayPosterLabel: String
        get() = if (showName && ownerName.isNotBlank()) "Posted by $ownerName" else "Anonymous"

    fun toCacheEntity(feedBucket: String): OnlinePostCacheEntity = OnlinePostCacheEntity(
        postId = id,
        feedBucket = feedBucket,
        ownerUid = ownerUid,
        ownerName = ownerName,
        showName = showName,
        type = type.wireValue,
        title = title,
        description = description,
        sourceUrl = sourceUrl,
        playUrl = playUrl,
        provider = provider.wireValue,
        visibility = visibility.wireValue,
        status = status.wireValue,
        thumbnailB64 = thumbnailB64,
        durationMs = durationMs,
        mimeType = mimeType,
        tagsCsv = tags.joinToString(","),
        language = language,
        reportCount = reportCount,
        rightsConfirmed = rightsConfirmed,
        playCount = playCount,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

fun OnlinePostCacheEntity.toOnlinePost(): OnlinePost = OnlinePost(
    id = postId,
    ownerUid = ownerUid,
    ownerName = ownerName,
    showName = showName,
    type = OnlineMediaType.fromWire(type),
    title = title,
    description = description,
    sourceUrl = sourceUrl,
    playUrl = playUrl,
    provider = OnlineProvider.fromWire(provider),
    visibility = OnlineVisibility.fromWire(visibility),
    status = OnlinePostStatus.fromWire(status),
    thumbnailB64 = thumbnailB64,
    durationMs = durationMs,
    mimeType = mimeType,
    tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
    language = language,
    reportCount = reportCount,
    rightsConfirmed = rightsConfirmed,
    playCount = playCount,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs
)

@Keep
@IgnoreExtraProperties
data class OnlinePostDto(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val showName: Boolean = true,
    val type: String = OnlineMediaType.VIDEO.wireValue,
    val title: String = "",
    val description: String = "",
    val sourceUrl: String = "",
    val playUrl: String = "",
    val provider: String = OnlineProvider.DIRECT.wireValue,
    val visibility: String = OnlineVisibility.PUBLIC.wireValue,
    val status: String = OnlinePostStatus.PENDING.wireValue,
    val thumbnailB64: String? = null,
    val durationMs: Long? = 0L,
    val mimeType: String? = "",
    val tags: List<String>? = emptyList(),
    val language: String? = "",
    val reportCount: Int = 0,
    val rightsConfirmed: Boolean = true,
    val playCount: Int? = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toDomain(docId: String = id): OnlinePost = OnlinePost(
        id = docId.ifBlank { id },
        ownerUid = ownerUid,
        ownerName = ownerName,
        showName = showName,
        type = OnlineMediaType.fromWire(type),
        title = title,
        description = description,
        sourceUrl = sourceUrl,
        playUrl = playUrl,
        provider = OnlineProvider.fromWire(provider),
        visibility = OnlineVisibility.fromWire(visibility),
        status = OnlinePostStatus.fromWire(status),
        thumbnailB64 = thumbnailB64,
        durationMs = durationMs ?: 0L,
        mimeType = mimeType.orEmpty(),
        tags = tags.orEmpty(),
        language = language.orEmpty(),
        reportCount = reportCount,
        rightsConfirmed = rightsConfirmed,
        playCount = playCount ?: 0,
        createdAtMs = createdAt?.toDate()?.time ?: 0L,
        updatedAtMs = updatedAt?.toDate()?.time ?: 0L
    )
}

@Immutable
data class OnlineReport(
    val id: String = "",
    val postId: String = "",
    val reporterUid: String = "",
    val reason: OnlineReportReason = OnlineReportReason.OTHER,
    val note: String = "",
    val createdAtMs: Long = 0L,
    val handled: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class OnlineReportDto(
    @DocumentId val id: String = "",
    val postId: String = "",
    val reporterUid: String = "",
    val reason: String = OnlineReportReason.OTHER.wireValue,
    val note: String? = "",
    val createdAt: Timestamp? = null,
    val handled: Boolean = false
) {
    fun toDomain(docId: String = id): OnlineReport = OnlineReport(
        id = docId.ifBlank { id },
        postId = postId,
        reporterUid = reporterUid,
        reason = OnlineReportReason.fromWire(reason),
        note = note.orEmpty(),
        createdAtMs = createdAt?.toDate()?.time ?: 0L,
        handled = handled
    )
}

@Immutable
data class OnlineUserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "user",
    val blocked: Boolean = false,
    val postCount: Int = 0,
    val createdAtMs: Long = 0L
) {
    val isAdmin: Boolean get() = role == "admin"
}

sealed interface LinkNormalizationResult {
    data class Normalized(
        val sourceUrl: String,
        val playUrl: String,
        val provider: OnlineProvider,
        val suggestedType: OnlineMediaType?,
        val suggestedMimeType: String?
    ) : LinkNormalizationResult

    data class Rejected(val reason: String) : LinkNormalizationResult
}

@Immutable
data class LinkCheckResult(
    val reachable: Boolean,
    val httpCode: Int = 0,
    val contentType: String = "",
    val contentLengthBytes: Long = -1L,
    val supportsRangeRequests: Boolean = false,
    val detectedType: OnlineMediaType? = null,
    val message: String = "",
    val errorDetail: String? = null
)

@Immutable
data class OnlinePostDraft(
    val existingPostId: String? = null,
    val sourceUrl: String = "",
    val playUrl: String = "",
    val provider: OnlineProvider = OnlineProvider.DIRECT,
    val type: OnlineMediaType = OnlineMediaType.VIDEO,
    val title: String = "",
    val description: String = "",
    val visibility: OnlineVisibility = OnlineVisibility.PUBLIC,
    val showName: Boolean = true,
    val tagsText: String = "",
    val language: String = "",
    val thumbnailB64: String? = null,
    val durationMs: Long = 0L,
    val mimeType: String = "",
    val rightsConfirmed: Boolean = false
)

object OnlineFeedBuckets {
    const val PUBLIC = "PUBLIC"
    const val MINE = "MINE"
}
