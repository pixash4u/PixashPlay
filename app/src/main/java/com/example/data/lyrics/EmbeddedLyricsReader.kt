package com.example.data.lyrics

import android.content.Context
import android.net.Uri
import com.example.data.model.MediaItemModel
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset

/**
 * Lightweight ID3v2 reader for embedded USLT (unsynchronized plain lyrics)
 * and SYLT (synchronized lyrics) frames. Never throws and caps reads to keep playback snappy.
 */
object EmbeddedLyricsReader {

    private const val MAX_TAG_BYTES = 512 * 1024 // 512 KB cap

    fun readEmbeddedLyrics(context: Context, item: MediaItemModel): ParsedLrc? {
        return runCatching {
            val stream = openAudioInputStream(context, item) ?: return null
            stream.use { readFromStream(it) }
        }.getOrNull()
    }

    private fun openAudioInputStream(context: Context, item: MediaItemModel): InputStream? {
        if (item.filePath.isNotBlank()) {
            val f = File(item.filePath)
            if (f.exists() && f.isFile && f.canRead()) {
                return f.inputStream()
            }
        }
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return null
        if (uri.scheme == "http" || uri.scheme == "https") return null
        return context.contentResolver.openInputStream(uri)
    }

    internal fun readFromStream(input: InputStream): ParsedLrc? {
        val header = ByteArray(10)
        if (readFully(input, header) < 10) return null
        if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
            return null
        }
        val majorVersion = header[3].toInt() and 0xFF
        if (majorVersion !in 3..4) return null
        val flags = header[5].toInt() and 0xFF
        val tagSize = readSyncSafeInt(header, 6)
        if (tagSize <= 0 || tagSize > MAX_TAG_BYTES) return null

        val tagBytes = ByteArray(tagSize)
        val actualRead = readFully(input, tagBytes)
        if (actualRead < 10) return null

        var offset = 0
        // Skip optional extended header
        if ((flags and 0x40) != 0 && offset + 4 <= actualRead) {
            val extSize = if (majorVersion == 4) {
                readSyncSafeInt(tagBytes, offset)
            } else {
                readBigEndianInt(tagBytes, offset)
            }
            offset += extSize.coerceAtLeast(0)
        }

        var plainLyrics: String? = null
        var syncedLines: List<LrcLine> = emptyList()

        while (offset + 10 <= actualRead) {
            val frameId = String(tagBytes, offset, 4, Charsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (majorVersion == 4) {
                readSyncSafeInt(tagBytes, offset + 4)
            } else {
                readBigEndianInt(tagBytes, offset + 4)
            }
            val payloadStart = offset + 10
            if (frameSize <= 0 || payloadStart + frameSize > actualRead) break

            when (frameId) {
                "SYLT" -> {
                    val parsed = parseSyltFrame(tagBytes, payloadStart, frameSize)
                    if (parsed.isNotEmpty()) {
                        syncedLines = parsed
                    }
                }
                "USLT" -> {
                    val text = parseUsltFrame(tagBytes, payloadStart, frameSize)
                    if (!text.isNullOrBlank() && plainLyrics == null) {
                        plainLyrics = text
                    }
                }
            }
            offset = payloadStart + frameSize
        }

        return when {
            syncedLines.isNotEmpty() -> ParsedLrc(
                lines = syncedLines.sortedBy { it.timestampMs },
                plainText = plainLyrics,
                sourceName = "Embedded synced"
            )
            !plainLyrics.isNullOrBlank() -> {
                val asLrc = LrcParser.parse(plainLyrics, sourceName = "Embedded")
                if (asLrc.isSynced) asLrc
                else LrcParser.fromPlainText(plainLyrics, sourceName = "Embedded")
            }
            else -> null
        }
    }

    private fun parseUsltFrame(data: ByteArray, start: Int, size: Int): String? {
        if (size < 5) return null
        val encoding = data[start].toInt() and 0xFF
        val charset = charsetForEncoding(encoding)
        val isWide = encoding == 1 || encoding == 2
        val end = start + size
        // Skip encoding (1 byte) + language (3 bytes)
        var pos = start + 4
        // Skip content descriptor (null-terminated)
        pos = skipNullTerminated(data, pos, end, isWide)
        if (pos >= end) return null
        return decodeText(data, pos, end - pos, charset).trim().takeIf { it.isNotEmpty() }
    }

    private fun parseSyltFrame(data: ByteArray, start: Int, size: Int): List<LrcLine> {
        if (size < 7) return emptyList()
        val encoding = data[start].toInt() and 0xFF
        val charset = charsetForEncoding(encoding)
        val isWide = encoding == 1 || encoding == 2
        val end = start + size
        // encoding (1) + lang (3) + timestamp format (1) + content type (1)
        val tsFormat = data[start + 4].toInt() and 0xFF
        if (tsFormat != 2) return emptyList() // only milliseconds supported
        var pos = start + 6
        pos = skipNullTerminated(data, pos, end, isWide)

        val result = mutableListOf<LrcLine>()
        while (pos < end) {
            val textStart = pos
            val nullPos = findNullTerminator(data, pos, end, isWide)
            if (nullPos < 0) break
            val lineText = decodeText(data, textStart, nullPos - textStart, charset)
                .replace("\r", "")
                .replace("\n", " ")
                .trim()
            val tsStart = nullPos + if (isWide) 2 else 1
            if (tsStart + 4 > end) break
            val tsMs = readBigEndianUInt(data, tsStart)
            if (lineText.isNotEmpty()) {
                result.add(LrcLine(timestampMs = tsMs, text = lineText))
            }
            pos = tsStart + 4
        }
        return result
    }

    private fun charsetForEncoding(encoding: Int): Charset = when (encoding) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    private fun decodeText(data: ByteArray, start: Int, length: Int, charset: Charset): String {
        if (length <= 0) return ""
        return String(data, start, length, charset).removePrefix("\uFEFF")
    }

    private fun findNullTerminator(data: ByteArray, start: Int, end: Int, isWide: Boolean): Int {
        var i = start
        if (isWide) {
            while (i + 1 < end) {
                if (data[i].toInt() == 0 && data[i + 1].toInt() == 0) return i
                i += 2
            }
        } else {
            while (i < end) {
                if (data[i].toInt() == 0) return i
                i++
            }
        }
        return -1
    }

    private fun skipNullTerminated(data: ByteArray, start: Int, end: Int, isWide: Boolean): Int {
        val nullPos = findNullTerminator(data, start, end, isWide)
        return if (nullPos < 0) end else nullPos + if (isWide) 2 else 1
    }

    private fun readSyncSafeInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun readBigEndianInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readBigEndianUInt(data: ByteArray, offset: Int): Long {
        return readBigEndianInt(data, offset).toLong() and 0xFFFFFFFFL
    }

    private fun readFully(input: InputStream, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val count = input.read(target, total, target.size - total)
            if (count <= 0) break
            total += count
        }
        return total
    }
}
