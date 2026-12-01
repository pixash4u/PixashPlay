package com.example.data.subtitle

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

data class OnlineSubtitleResult(
    val id: String,
    val title: String,
    val language: String,
    val format: String,
    val downloadUrl: String,
    val source: String
)

object SubtitleSearchRepository {

    private val junkTagsRegex = Regex(
        """\b(2160p|1080p|720p|480p|4k|8k|hdr|dv|x264|x265|h264|h265|hevc|av1|aac|ac3|dts|web[-.]?dl|webrip|bluray|bdrip|brrip|hdrip|dvdrip|remux|yify|yts|rarbg|extended|uncut)\b""",
        RegexOption.IGNORE_CASE
    )

    fun buildCleanQueryFromTitle(rawTitle: String): String {
        val noExt = rawTitle.substringBeforeLast('.')
        val spaced = noExt.replace('.', ' ').replace('_', ' ')
        val cleaned = junkTagsRegex.replace(spaced, " ")
            .replace(Regex("""\[[^\]]*\]|\([^)]*\)"""), " ")
            .replace(Regex("""\s+-\s+|\s+-$|^-\s+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '_')
        return cleaned.ifBlank { noExt.trim() }
    }

    suspend fun searchSubtitles(
        query: String,
        languageCode: String = "en"
    ): Result<List<OnlineSubtitleResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

        val collected = mutableListOf<OnlineSubtitleResult>()
        var lastError: Throwable? = null

        // Primary public subtitle search endpoint (Wyzie / OpenSubtitles mirror, keyless)
        runCatching {
            val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
            val langParam = if (languageCode.isNotBlank() && languageCode != "all") {
                "&language=${URLEncoder.encode(languageCode, "UTF-8")}"
            } else {
                ""
            }
            val url = "https://sub.wyzie.ru/search?query=$encodedQuery$langParam"
            val body = httpGetString(url)
            collected += parseWyzieResults(body)
        }.onFailure { lastError = it }

        // Fallback legacy OpenSubtitles REST search (keyless with standard user agent)
        if (collected.isEmpty()) {
            runCatching {
                val slug = URLEncoder.encode(trimmed.lowercase(Locale.US), "UTF-8")
                val langSegment = if (languageCode.isNotBlank() && languageCode != "all") {
                    "/sublanguageid-${mapIso2ToOpenSubLang(languageCode)}"
                } else {
                    ""
                }
                val url = "https://rest.opensubtitles.org/search$langSegment/query-$slug"
                val body = httpGetString(url, userAgent = "TemporaryUserAgent")
                collected += parseLegacyOpenSubtitlesResults(body)
            }.onFailure { lastError = it }
        }

        if (collected.isNotEmpty()) {
            Result.success(collected.distinctBy { it.downloadUrl })
        } else if (lastError != null) {
            Result.failure(lastError!!)
        } else {
            Result.success(emptyList())
        }
    }

    suspend fun downloadSubtitleToCache(
        context: Context,
        item: OnlineSubtitleResult
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = httpGetBytes(item.downloadUrl, userAgent = "TemporaryUserAgent")
            val text = extractSubtitleText(bytes, item.format)
            if (text.isBlank()) error("Downloaded subtitle was empty")

            val subsDir = File(context.filesDir, "subtitles").apply { mkdirs() }
            val ext = item.format.lowercase(Locale.US).takeIf { it in setOf("srt", "vtt", "ass", "ssa") } ?: "srt"
            val safeBase = item.title.replace(Regex("""[^a-zA-Z0-9._ -]"""), "_").take(48).ifBlank { "subtitle" }
            val outFile = File(subsDir, "${safeBase}_${item.language}.$ext")
            outFile.writeText(text, Charsets.UTF_8)
            Uri.fromFile(outFile) to outFile.name
        }
    }

    private fun parseWyzieResults(json: String): List<OnlineSubtitleResult> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val arr = JSONArray(trimmed)
        val out = mutableListOf<OnlineSubtitleResult>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = obj.optString("url").ifBlank { continue }
            val display = obj.optString("display").ifBlank { obj.optString("fileName", "Subtitle") }
            val lang = obj.optString("language", "en")
            val fmt = obj.optString("format", "srt").lowercase(Locale.US)
            out += OnlineSubtitleResult(
                id = obj.optString("id", "wyzie_$i"),
                title = display,
                language = lang,
                format = fmt.ifBlank { "srt" },
                downloadUrl = url,
                source = obj.optString("source", "Online")
            )
        }
        return out
    }

    private fun parseLegacyOpenSubtitlesResults(json: String): List<OnlineSubtitleResult> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val arr = JSONArray(trimmed)
        val out = mutableListOf<OnlineSubtitleResult>()
        for (i in 0 until minOf(arr.length(), 25)) {
            val obj: JSONObject = arr.optJSONObject(i) ?: continue
            val dlUrl = obj.optString("SubDownloadLink").ifBlank { continue }
            val name = obj.optString("SubFileName").ifBlank {
                obj.optString("MovieName", "Subtitle")
            }
            val lang = obj.optString("ISO639").ifBlank { obj.optString("LanguageName", "en") }
            val fmt = obj.optString("SubFormat", "srt").lowercase(Locale.US)
            out += OnlineSubtitleResult(
                id = obj.optString("IDSubtitleFile", "os_$i"),
                title = name,
                language = lang,
                format = fmt,
                downloadUrl = dlUrl,
                source = "OpenSubtitles"
            )
        }
        return out
    }

    private fun extractSubtitleText(bytes: ByteArray, preferredFormat: String): String {
        if (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) {
            // GZIP (.gz from OpenSubtitles SubDownloadLink)
            return GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
        }
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            // ZIP archive
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val lower = entry.name.lowercase(Locale.US)
                    if (!entry.isDirectory && (lower.endsWith(".srt") || lower.endsWith(".vtt") || lower.endsWith(".ass") || lower.endsWith(".ssa") || lower.endsWith(".$preferredFormat"))) {
                        return zis.bufferedReader(Charsets.UTF_8).readText()
                    }
                    entry = zis.nextEntry
                }
            }
        }
        return bytes.toString(Charsets.UTF_8)
    }

    private fun httpGetString(url: String, userAgent: String = "Pixash/1.0"): String {
        return httpGetBytes(url, userAgent).toString(Charsets.UTF_8)
    }

    private fun httpGetBytes(urlString: String, userAgent: String = "Pixash/1.0"): ByteArray {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 11000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code from subtitle service")
            }
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun mapIso2ToOpenSubLang(iso2: String): String = when (iso2.lowercase(Locale.US)) {
        "en" -> "eng"
        "es" -> "spa"
        "fr" -> "fre"
        "de" -> "ger"
        "hi" -> "hin"
        "bn" -> "ben"
        "ar" -> "ara"
        "ja" -> "jpn"
        "ko" -> "kor"
        "zh" -> "chi"
        "pt" -> "por"
        else -> "eng"
    }
}
