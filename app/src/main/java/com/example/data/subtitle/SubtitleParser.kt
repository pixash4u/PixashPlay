package com.example.data.subtitle

import android.content.Context
import android.net.Uri
import com.example.data.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

object SubtitleParser {

    private val timeRegex = Regex(
        """(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[,.](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{1,2}):(\d{2})[,.](\d{3})"""
    )
    private val assTimeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[.:](\d{1,3})""")
    private val htmlTagRegex = Regex("""<[^>]*>""")
    private val assOverrideRegex = Regex("""\{[^}]*\}""")

    suspend fun parseFromUri(context: Context, uri: Uri): Result<List<SubtitleCue>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                } ?: error("Unable to open subtitle stream")
                val cues = parseText(content)
                if (cues.isEmpty()) error("No subtitle cues found")
                cues
            }
        }

    fun parseText(raw: String): List<SubtitleCue> {
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        if (looksLikeAssOrSsa(cleaned)) {
            val assCues = parseAssOrSsa(cleaned)
            if (assCues.isNotEmpty()) return assCues
        }

        val blocks = cleaned.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SubtitleCue>()

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true)) continue
            if (lines.first().startsWith("NOTE", ignoreCase = true)) continue

            val timeLineIndex = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeLineIndex == -1) continue

            val match = timeRegex.find(lines[timeLineIndex]) ?: continue
            val startMs = parseTimestampMs(
                hours = match.groupValues[1],
                minutes = match.groupValues[2],
                seconds = match.groupValues[3],
                millis = match.groupValues[4]
            )
            val endMs = parseTimestampMs(
                hours = match.groupValues[5],
                minutes = match.groupValues[6],
                seconds = match.groupValues[7],
                millis = match.groupValues[8]
            )

            val textLines = lines.drop(timeLineIndex + 1)
            if (textLines.isEmpty()) continue

            val text = textLines.joinToString("\n")
                .replace(htmlTagRegex, "")
                .trim()

            if (text.isNotEmpty() && endMs > startMs) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = text))
            }
        }

        return cues.sortedBy { it.startMs }
    }

    private fun looksLikeAssOrSsa(content: String): Boolean {
        return content.contains("[Events]", ignoreCase = true) ||
            content.contains("[Script Info]", ignoreCase = true) ||
            content.lines().any { it.trimStart().startsWith("Dialogue:", ignoreCase = true) }
    }

    fun parseAssOrSsa(raw: String): List<SubtitleCue> {
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        val lines = cleaned.lines()
        val cues = mutableListOf<SubtitleCue>()

        var inEvents = false
        var formatFields: List<String>? = null
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith(";")) continue

            if (line.startsWith("[") && line.endsWith("]")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }

            if (line.startsWith("Format:", ignoreCase = true) && (inEvents || formatFields == null)) {
                val fields = line.substringAfter(":").split(",").map { it.trim().lowercase() }
                if (fields.contains("start") && fields.contains("end") && fields.contains("text")) {
                    formatFields = fields
                    startIdx = fields.indexOf("start")
                    endIdx = fields.indexOf("end")
                    textIdx = fields.indexOf("text")
                }
                continue
            }

            if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(":").trimStart()
                val expectedCols = (maxOf(startIdx, endIdx, textIdx) + 1).coerceAtLeast(10)
                val parts = payload.split(",", limit = expectedCols)
                if (parts.size <= maxOf(startIdx, endIdx, textIdx)) continue

                val startMs = parseAssTimestampMs(parts[startIdx].trim()) ?: continue
                val endMs = parseAssTimestampMs(parts[endIdx].trim()) ?: continue
                if (endMs <= startMs) continue

                val rawText = parts[textIdx]
                val cleanText = rawText
                    .replace(assOverrideRegex, "")
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .replace("\\h", " ")
                    .replace(htmlTagRegex, "")
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                    .trim()

                if (cleanText.isNotEmpty()) {
                    cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = cleanText))
                }
            }
        }

        return cues.sortedBy { it.startMs }
    }

    private fun parseAssTimestampMs(raw: String): Long? {
        val m = assTimeRegex.find(raw) ?: return null
        val h = m.groupValues[1].toLongOrNull() ?: return null
        val min = m.groupValues[2].toLongOrNull() ?: return null
        val sec = m.groupValues[3].toLongOrNull() ?: return null
        val fracStr = m.groupValues[4]
        val frac = fracStr.toLongOrNull() ?: return null
        val millis = when (fracStr.length) {
            1 -> frac * 100L
            2 -> frac * 10L
            else -> frac.coerceIn(0L, 999L)
        }
        return ((h * 3600L) + (min * 60L) + sec) * 1000L + millis
    }

    private fun parseTimestampMs(
        hours: String,
        minutes: String,
        seconds: String,
        millis: String
    ): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }

    fun findActiveCue(cues: List<SubtitleCue>, positionMs: Long, delayMs: Long): String? {
        if (cues.isEmpty()) return null
        val adjusted = positionMs - delayMs
        val active = mutableListOf<String>()
        for (cue in cues) {
            if (cue.startMs > adjusted) break
            if (adjusted in cue.startMs..cue.endMs) {
                if (cue.text !in active) active.add(cue.text)
            }
        }
        return if (active.isEmpty()) null else active.joinToString("\n")
    }
}
