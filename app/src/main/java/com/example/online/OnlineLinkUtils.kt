package com.example.online

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64 as AndroidBase64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

object OnlineLinkUtils {

    private val UNSUPPORTED_HOST_REASONS = listOf(
        "mega.nz" to "MEGA links use encrypted browser downloads and cannot play directly in Pixash Play.",
        "mega.co.nz" to "MEGA links use encrypted browser downloads and cannot play directly in Pixash Play.",
        "youtube.com" to "YouTube links cannot be played directly. Please share a direct cloud media link instead.",
        "youtu.be" to "YouTube links cannot be played directly. Please share a direct cloud media link instead.",
        "music.youtube.com" to "YouTube Music links cannot be played directly.",
        "vimeo.com" to "Vimeo web links cannot be streamed directly here.",
        "tiktok.com" to "TikTok links cannot be streamed directly here.",
        "instagram.com" to "Instagram links cannot be streamed directly here.",
        "facebook.com" to "Facebook links cannot be streamed directly here.",
        "fb.watch" to "Facebook links cannot be streamed directly here.",
        "photos.google.com" to "Google Photos web links do not provide direct playable media URLs.",
        "twitter.com" to "X/Twitter post links cannot be played directly.",
        "x.com" to "X/Twitter post links cannot be played directly.",
        "spotify.com" to "Spotify links cannot be played directly in Pixash Play."
    )

    private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "ts", "3gp", "m3u8", "mpd")
    private val AUDIO_EXTENSIONS = setOf("mp3", "aac", "flac", "ogg", "opus", "m4a", "wav")

    private val DRIVE_FILE_ID_REGEX = Regex("""/file/d/([a-zA-Z0-9_-]{10,})""")
    private val DRIVE_QUERY_ID_REGEX = Regex("""[?&]id=([a-zA-Z0-9_-]{10,})""")

    fun normalizeLink(rawInput: String): LinkNormalizationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return LinkNormalizationResult.Rejected("Paste a link to a cloud-hosted video or audio file.")
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return LinkNormalizationResult.Rejected("That does not look like a valid URL.")
        }
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") {
            return LinkNormalizationResult.Rejected("Only http:// and https:// links are supported.")
        }
        val host = uri.host?.lowercase().orEmpty().removePrefix("www.")
        if (host.isBlank()) {
            return LinkNormalizationResult.Rejected("That URL is missing a website domain.")
        }

        UNSUPPORTED_HOST_REASONS.firstOrNull { (blockedHost, _) ->
            host == blockedHost || host.endsWith(".$blockedHost")
        }?.let { (_, reason) ->
            return LinkNormalizationResult.Rejected(reason)
        }

        // Google Drive
        if (host == "drive.google.com" || host == "drive.usercontent.google.com" || host == "docs.google.com") {
            val fileId = extractDriveFileId(trimmed)
                ?: return LinkNormalizationResult.Rejected(
                    "Could not find a Google Drive file ID. Share the file link (e.g. drive.google.com/file/d/.../view)."
                )
            val direct = "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
            return LinkNormalizationResult.Normalized(
                sourceUrl = trimmed,
                playUrl = direct,
                provider = OnlineProvider.DRIVE,
                suggestedType = null,
                suggestedMimeType = null
            )
        }

        // Dropbox
        if (host == "dropbox.com" || host.endsWith(".dropbox.com") || host == "dl.dropboxusercontent.com") {
            val normalized = normalizeDropboxUrl(trimmed, host)
            val (type, mime) = detectTypeAndMimeFromPath(uri.path.orEmpty())
            return LinkNormalizationResult.Normalized(
                sourceUrl = trimmed,
                playUrl = normalized,
                provider = OnlineProvider.DROPBOX,
                suggestedType = type,
                suggestedMimeType = mime
            )
        }

        // OneDrive
        if (host == "1drv.ms" || host == "onedrive.live.com" || host.endsWith(".onedrive.live.com")) {
            val encoded = encodeOneDriveShareToken(trimmed)
            val direct = "https://api.onedrive.com/v1.0/shares/$encoded/root/content"
            return LinkNormalizationResult.Normalized(
                sourceUrl = trimmed,
                playUrl = direct,
                provider = OnlineProvider.ONEDRIVE,
                suggestedType = null,
                suggestedMimeType = null
            )
        }

        // Direct or Other HTTP/HTTPS media links
        val (type, mime) = detectTypeAndMimeFromPath(uri.path.orEmpty())
        val provider = if (type != null) OnlineProvider.DIRECT else OnlineProvider.OTHER
        return LinkNormalizationResult.Normalized(
            sourceUrl = trimmed,
            playUrl = trimmed,
            provider = provider,
            suggestedType = type,
            suggestedMimeType = mime
        )
    }

    internal fun extractDriveFileId(url: String): String? {
        DRIVE_FILE_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.let { return it }
        DRIVE_QUERY_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    internal fun normalizeDropboxUrl(url: String, host: String): String {
        if (host == "dl.dropboxusercontent.com") return url
        val uri = URI(url)
        val rawQuery = uri.rawQuery.orEmpty()
        val params = linkedMapOf<String, String>()
        if (rawQuery.isNotBlank()) {
            rawQuery.split("&").forEach { pair ->
                if (pair.isBlank()) return@forEach
                val idx = pair.indexOf('=')
                if (idx >= 0) {
                    val k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                    val v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                    params[k] = v
                } else {
                    params[URLDecoder.decode(pair, StandardCharsets.UTF_8.name())] = ""
                }
            }
        }
        if (params["raw"] != "1") {
            params["dl"] = "1"
        }
        val queryString = params.entries.joinToString("&") { (k, v) ->
            val ek = URLEncoder.encode(k, StandardCharsets.UTF_8.name())
            if (v.isEmpty()) ek else "$ek=${URLEncoder.encode(v, StandardCharsets.UTF_8.name())}"
        }
        val portPart = if (uri.port != -1) ":${uri.port}" else ""
        val pathPart = uri.rawPath.orEmpty()
        return "${uri.scheme}://${uri.host}$portPart$pathPart?$queryString"
    }

    internal fun encodeOneDriveShareToken(shareUrl: String): String {
        val base64Url = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(shareUrl.toByteArray(StandardCharsets.UTF_8))
        return "u!$base64Url"
    }

    fun detectTypeAndMimeFromPath(path: String): Pair<OnlineMediaType?, String?> {
        val lower = path.lowercase().substringBefore('?').substringBefore('#')
        val ext = lower.substringAfterLast('.', "")
        return when (ext) {
            "mp4", "m4v" -> OnlineMediaType.VIDEO to "video/mp4"
            "mkv" -> OnlineMediaType.VIDEO to "video/x-matroska"
            "webm" -> OnlineMediaType.VIDEO to "video/webm"
            "mov" -> OnlineMediaType.VIDEO to "video/quicktime"
            "avi" -> OnlineMediaType.VIDEO to "video/x-msvideo"
            "m3u8" -> OnlineMediaType.VIDEO to "application/vnd.apple.mpegurl"
            "mpd" -> OnlineMediaType.VIDEO to "application/dash+xml"
            "ts" -> OnlineMediaType.VIDEO to "video/mp2t"
            "mp3" -> OnlineMediaType.AUDIO to "audio/mpeg"
            "aac" -> OnlineMediaType.AUDIO to "audio/aac"
            "flac" -> OnlineMediaType.AUDIO to "audio/flac"
            "ogg", "opus" -> OnlineMediaType.AUDIO to "audio/ogg"
            "m4a" -> OnlineMediaType.AUDIO to "audio/mp4"
            "wav" -> OnlineMediaType.AUDIO to "audio/wav"
            else -> when {
                ext in VIDEO_EXTENSIONS -> OnlineMediaType.VIDEO to "video/*"
                ext in AUDIO_EXTENSIONS -> OnlineMediaType.AUDIO to "audio/*"
                else -> null to null
            }
        }
    }

    fun classifyContentType(contentType: String): OnlineMediaType? {
        val lower = contentType.lowercase().substringBefore(';').trim()
        return when {
            lower.startsWith("video/") -> OnlineMediaType.VIDEO
            lower.startsWith("audio/") -> OnlineMediaType.AUDIO
            lower == "application/vnd.apple.mpegurl" || lower == "application/x-mpegurl" || lower == "application/dash+xml" ->
                OnlineMediaType.VIDEO
            lower == "application/ogg" -> OnlineMediaType.AUDIO
            else -> null
        }
    }

    fun mapHttpStatusToError(httpCode: Int, contentType: String): String {
        val lowerCt = contentType.lowercase()
        return when {
            httpCode == 401 || httpCode == 403 ->
                "Access denied (HTTP $httpCode). Make sure the file is shared as \"Anyone with the link\"."
            httpCode == 404 ->
                "File not found (HTTP 404). Check that the link is still active."
            httpCode == 429 ->
                "Download quota exceeded (HTTP 429). Try again later or use another host."
            httpCode >= 500 ->
                "Host server error (HTTP $httpCode). Try again shortly."
            httpCode in 200..299 && lowerCt.contains("text/html") ->
                "This link returned a web page instead of a media file (it may require sign-in, be private, or have hit a quota limit)."
            httpCode in 200..299 && lowerCt.isNotBlank() &&
                classifyContentType(lowerCt) == null &&
                !lowerCt.startsWith("application/octet-stream") ->
                "Not a playable media file (content type: $contentType)."
            else -> "Could not verify link (HTTP $httpCode)."
        }
    }

    suspend fun testLink(playUrl: String): LinkCheckResult = withContext(Dispatchers.IO) {
        val normalized = normalizeLink(playUrl)
        val targetUrl = when (normalized) {
            is LinkNormalizationResult.Normalized -> normalized.playUrl
            is LinkNormalizationResult.Rejected -> {
                return@withContext LinkCheckResult(
                    reachable = false,
                    message = "Link rejected",
                    errorDetail = normalized.reason
                )
            }
        }
        try {
            val headConn = openConnection(targetUrl, method = "HEAD", rangeHeader = null)
            val headCode = headConn.responseCode
            val headCt = headConn.contentType.orEmpty()
            val headLen = headConn.contentLengthLong
            val headAcceptRanges = headConn.getHeaderField("Accept-Ranges").orEmpty()
            headConn.disconnect()

            if (headCode in 200..299 && !headCt.lowercase().contains("text/html")) {
                val detected = classifyContentType(headCt)
                    ?: detectTypeAndMimeFromPath(runCatching { URI(targetUrl).path.orEmpty() }.getOrDefault("")).first
                val isMediaLike = detected != null || headCt.lowercase().startsWith("application/octet-stream") || headCt.isBlank()
                if (!isMediaLike) {
                    return@withContext LinkCheckResult(
                        reachable = false,
                        httpCode = headCode,
                        contentType = headCt,
                        contentLengthBytes = headLen,
                        message = "Not a media file",
                        errorDetail = mapHttpStatusToError(headCode, headCt)
                    )
                }
                val supportsRange = headAcceptRanges.contains("bytes", ignoreCase = true)
                return@withContext LinkCheckResult(
                    reachable = true,
                    httpCode = headCode,
                    contentType = headCt,
                    contentLengthBytes = headLen,
                    supportsRangeRequests = supportsRange,
                    detectedType = detected,
                    message = if (supportsRange) "Link ready (seeking supported)" else "Link reachable"
                )
            }

            // Fallback: Range GET (some hosts reject HEAD or only reveal headers on GET)
            val getConn = openConnection(targetUrl, method = "GET", rangeHeader = "bytes=0-1023")
            val getCode = getConn.responseCode
            val getCt = getConn.contentType.orEmpty()
            val contentRange = getConn.getHeaderField("Content-Range").orEmpty()
            val getAcceptRanges = getConn.getHeaderField("Accept-Ranges").orEmpty()
            val getLen = parseTotalSizeFromRange(contentRange) ?: getConn.contentLengthLong
            getConn.inputStream?.close()
            getConn.disconnect()

            val supportsRange = getCode == 206 || getAcceptRanges.contains("bytes", ignoreCase = true) || contentRange.isNotBlank()
            if (getCode in 200..299 || getCode == 206) {
                val lowerCt = getCt.lowercase()
                if (lowerCt.contains("text/html")) {
                    return@withContext LinkCheckResult(
                        reachable = false,
                        httpCode = getCode,
                        contentType = getCt,
                        contentLengthBytes = getLen,
                        message = "Not a direct media link",
                        errorDetail = mapHttpStatusToError(getCode, getCt)
                    )
                }
                val detected = classifyContentType(getCt)
                    ?: detectTypeAndMimeFromPath(runCatching { URI(targetUrl).path.orEmpty() }.getOrDefault("")).first
                if (detected == null && lowerCt.isNotBlank() && !lowerCt.startsWith("application/octet-stream")) {
                    return@withContext LinkCheckResult(
                        reachable = false,
                        httpCode = getCode,
                        contentType = getCt,
                        contentLengthBytes = getLen,
                        message = "Not a media file",
                        errorDetail = mapHttpStatusToError(getCode, getCt)
                    )
                }
                LinkCheckResult(
                    reachable = true,
                    httpCode = getCode,
                    contentType = getCt,
                    contentLengthBytes = getLen,
                    supportsRangeRequests = supportsRange,
                    detectedType = detected,
                    message = if (supportsRange) "Link ready (seeking supported)" else "Link reachable"
                )
            } else {
                LinkCheckResult(
                    reachable = false,
                    httpCode = getCode,
                    contentType = getCt,
                    message = "Link check failed",
                    errorDetail = mapHttpStatusToError(getCode, getCt)
                )
            }
        } catch (e: Exception) {
            LinkCheckResult(
                reachable = false,
                message = "Could not reach link",
                errorDetail = e.message ?: "Network error while checking the URL."
            )
        }
    }

    private fun openConnection(urlString: String, method: String, rangeHeader: String?): HttpURLConnection {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = true
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "PixashPlay/1.2 (Android)")
            if (rangeHeader != null) {
                setRequestProperty("Range", rangeHeader)
            }
        }
        return conn
    }

    private fun parseTotalSizeFromRange(contentRange: String): Long? {
        val totalPart = contentRange.substringAfter('/', "").trim()
        return totalPart.takeIf { it.isNotEmpty() && it != "*" }?.toLongOrNull()
    }

    suspend fun compressThumbnailToBase64(context: Context, imageUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(imageUri)
                    ?: throw IllegalStateException("Could not open selected image.")
                val decoded = inputStream.use { BitmapFactory.decodeStream(it) }
                    ?: throw IllegalStateException("Could not decode selected image.")
                val scaled = scaleBitmapToFit(decoded, ONLINE_THUMB_WIDTH, ONLINE_THUMB_HEIGHT)
                if (scaled !== decoded) decoded.recycle()

                var quality = 78
                var bytes = ByteArray(0)
                while (quality >= 20) {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                    if (bytes.size <= ONLINE_MAX_THUMBNAIL_BYTES) break
                    quality -= 10
                }
                scaled.recycle()
                if (bytes.isEmpty() || bytes.size > ONLINE_MAX_THUMBNAIL_BYTES) {
                    throw IllegalStateException("Image could not be compressed under 30 KB.")
                }
                val b64 = AndroidBase64.encodeToString(bytes, AndroidBase64.NO_WRAP)
                if (b64.length >= ONLINE_MAX_THUMBNAIL_B64_CHARS) {
                    throw IllegalStateException("Compressed thumbnail exceeded the Firestore limit.")
                }
                b64
            }
        }

    private fun scaleBitmapToFit(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        val srcW = src.width.coerceAtLeast(1)
        val srcH = src.height.coerceAtLeast(1)
        val ratio = minOf(maxW.toFloat() / srcW, maxH.toFloat() / srcH, 1f)
        val targetW = (srcW * ratio).toInt().coerceAtLeast(1)
        val targetH = (srcH * ratio).toInt().coerceAtLeast(1)
        return if (targetW == srcW && targetH == srcH) src else Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    fun decodeThumbnailBytes(thumbnailB64: String?): ByteArray? {
        if (thumbnailB64.isNullOrBlank()) return null
        return runCatching { AndroidBase64.decode(thumbnailB64, AndroidBase64.DEFAULT) }.getOrNull()
    }
}
