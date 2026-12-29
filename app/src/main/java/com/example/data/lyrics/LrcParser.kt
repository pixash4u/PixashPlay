package com.example.data.lyrics

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

@Immutable
data class LrcLine(
    val timestampMs: Long,
    val text: String
)

@Immutable
data class ParsedLrc(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val offsetMs: Long = 0L,
    val lines: List<LrcLine> = emptyList(),
    val plainText: String? = null,
    val sourceName: String? = null
) {
    val isSynced: Boolean
        get() = lines.any { it.text.isNotBlank() }

    val hasLyrics: Boolean
        get() = isSynced || !plainText.isNullOrBlank()
}

object LrcParser {

    // Supports [mm:ss], [mm:ss.xx], [mm:ss.xxx], [mm:ss:xx], and [hh:mm:ss.xx]
    private val timestampRegex = Regex(
        """\[(?:(\d{1,2}):)?(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]"""
    )
    private val metadataRegex = Regex(
        """^\[([a-zA-Z]+)\s*:\s*(.*)\]$"""
    )
    private val inlineWordTagRegex = Regex(
        """<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>"""
    )

    fun fromPlainText(raw: String, sourceName: String? = null): ParsedLrc {
        val cleaned = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        return ParsedLrc(
            plainText = cleaned.ifBlank { null },
            sourceName = sourceName
        )
    }

    suspend fun parseFromUri(
        context: Context,
        uri: Uri,
        sourceName: String? = null
    ): Result<ParsedLrc> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            } ?: error("Unable to open lyrics stream")
            val parsed = parse(content, sourceName)
            if (parsed.isSynced) {
                parsed
            } else {
                val plain = fromPlainText(content, sourceName)
                if (!plain.hasLyrics) error("No lyrics found in file")
                plain
            }
        }
    }

    fun parse(raw: String, sourceName: String? = null): ParsedLrc {
        val cleaned = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var offsetMs = 0L
        val rawEntries = mutableListOf<LrcLine>()

        for (rawLine in cleaned.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val timestampMatches = timestampRegex.findAll(line).toList()
            if (timestampMatches.isNotEmpty()) {
                val lastMatchEnd = timestampMatches.last().range.last + 1
                val lyricText = line.substring(lastMatchEnd)
                    .replace(inlineWordTagRegex, "")
                    .trim()

                for (match in timestampMatches) {
                    val tsMs = parseTimestampMs(
                        hours = match.groupValues[1],
                        minutes = match.groupValues[2],
                        seconds = match.groupValues[3],
                        fraction = match.groupValues[4]
                    )
                    if (tsMs != null) {
                        rawEntries.add(LrcLine(timestampMs = tsMs, text = lyricText))
                    }
                }
            } else {
                val metaMatch = metadataRegex.matchEntire(line)
                if (metaMatch != null) {
                    val tag = metaMatch.groupValues[1].lowercase()
                    val value = metaMatch.groupValues[2].trim()
                    when (tag) {
                        "ti" -> if (value.isNotEmpty()) title = value
                        "ar" -> if (value.isNotEmpty()) artist = value
                        "al" -> if (value.isNotEmpty()) album = value
                        "offset" -> offsetMs = value.toLongOrNull() ?: offsetMs
                    }
                }
            }
        }

        val adjustedLines = rawEntries
            .map { entry ->
                // Standard LRC offset: positive shifts lyrics earlier, negative delays them
                entry.copy(timestampMs = (entry.timestampMs - offsetMs).coerceAtLeast(0L))
            }
            .sortedBy { it.timestampMs }

        return ParsedLrc(
            title = title,
            artist = artist,
            album = album,
            offsetMs = offsetMs,
            lines = adjustedLines,
            sourceName = sourceName
        )
    }

    private fun parseTimestampMs(
        hours: String,
        minutes: String,
        seconds: String,
        fraction: String
    ): Long? {
        val h = if (hours.isNotBlank()) hours.toLongOrNull() ?: return null else 0L
        val m = minutes.toLongOrNull() ?: return null
        val s = seconds.toLongOrNull() ?: return null
        if (s >= 60L && hours.isNotBlank()) return null

        val fracMs = when (fraction.length) {
            0 -> 0L
            1 -> (fraction.toLongOrNull() ?: return null) * 100L
            2 -> (fraction.toLongOrNull() ?: return null) * 10L
            else -> fraction.take(3).toLongOrNull() ?: return null
        }

        return ((h * 3600L) + (m * 60L) + s) * 1000L + fracMs
    }

    fun findActiveLineIndex(
        lines: List<LrcLine>,
        positionMs: Long,
        syncDelayMs: Long = 0L
    ): Int {
        if (lines.isEmpty()) return -1
        val adjusted = (positionMs - syncDelayMs).coerceAtLeast(0L)
        if (adjusted < lines.first().timestampMs) return -1

        var low = 0
        var high = lines.lastIndex
        var result = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= adjusted) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
