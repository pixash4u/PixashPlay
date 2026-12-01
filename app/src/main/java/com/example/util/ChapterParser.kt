package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.VideoChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

object ChapterParser {

    private const val MAX_METADATA_CHUNK_BYTES = 4 * 1024 * 1024 // 4 MB safety cap
    private const val MAX_SEQUENTIAL_MP4_SCAN_BYTES = 8L * 1024L * 1024L

    suspend fun parseFromUri(context: Context, uri: Uri): List<VideoChapter> = withContext(Dispatchers.IO) {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "smb" || scheme == "ftp") {
            return@withContext emptyList()
        }
        runCatching {
            val afd = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r") }.getOrNull()
            if (afd != null) {
                afd.use { desc ->
                    FileInputStream(desc.fileDescriptor).use { fis ->
                        val ch = fis.channel
                        val baseOffset = desc.startOffset.coerceAtLeast(0L)
                        val declaredLength = desc.length
                        if (baseOffset > 0L) ch.position(baseOffset)
                        val probe = ByteArray(12)
                        val probeBuf = ByteBuffer.wrap(probe)
                        var read = 0
                        while (probeBuf.hasRemaining()) {
                            val r = ch.read(probeBuf)
                            if (r <= 0) break
                            read += r
                        }
                        if (read >= 8) {
                            ch.position(baseOffset)
                            if (probe[0] == 0x1A.toByte() &&
                                probe[1] == 0x45.toByte() &&
                                probe[2] == 0xDF.toByte() &&
                                probe[3] == 0xA3.toByte()
                            ) {
                                val bis = BufferedInputStream(fis, 32 * 1024)
                                return@withContext scanMkvStreamForChapters(bis)
                            }
                            val boxType = String(probe, 4, 4, Charsets.US_ASCII)
                            if (boxType == "ftyp" || boxType == "moov" || boxType == "free" || boxType == "wide" || boxType == "mdat") {
                                val endOffset = if (declaredLength > 0L) baseOffset + declaredLength else ch.size()
                                return@withContext scanMp4ChannelForChapters(ch, baseOffset, endOffset)
                            }
                        }
                        return@withContext emptyList()
                    }
                }
            }

            context.contentResolver.openInputStream(uri)?.use { raw ->
                val bis = BufferedInputStream(raw, 32 * 1024)
                bis.mark(16)
                val header = ByteArray(12)
                val read = readFullyUpTo(bis, header)
                bis.reset()
                if (read < 8) return@use emptyList()

                // Check EBML signature 0x1A 0x45 0xDF 0xA3 (MKV / WebM)
                if (header[0] == 0x1A.toByte() &&
                    header[1] == 0x45.toByte() &&
                    header[2] == 0xDF.toByte() &&
                    header[3] == 0xA3.toByte()
                ) {
                    return@use scanMkvStreamForChapters(bis)
                }

                // Check ISO BMFF (MP4 / M4V / MOV)
                val boxType = String(header, 4, 4, Charsets.US_ASCII)
                if (boxType == "ftyp" || boxType == "moov" || boxType == "free" || boxType == "wide" || boxType == "mdat") {
                    return@use scanMp4StreamForChapters(bis)
                }

                emptyList()
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun scanMp4ChannelForChapters(
        channel: FileChannel,
        baseOffset: Long,
        endOffset: Long
    ): List<VideoChapter> {
        var pos = baseOffset
        var boxesVisited = 0
        val headerBuf = ByteBuffer.allocate(16)
        while (pos + 8 <= endOffset && boxesVisited < 128) {
            boxesVisited++
            headerBuf.clear()
            headerBuf.limit(8)
            channel.position(pos)
            if (readChannelFully(channel, headerBuf) < 8) break
            headerBuf.flip()
            var size = headerBuf.int.toLong() and 0xFFFFFFFFL
            val typeBytes = ByteArray(4)
            headerBuf.get(typeBytes)
            val type = String(typeBytes, Charsets.US_ASCII)
            var headerBytes = 8L
            if (size == 1L) {
                headerBuf.clear()
                headerBuf.limit(8)
                if (readChannelFully(channel, headerBuf) < 8) break
                headerBuf.flip()
                size = headerBuf.long
                headerBytes = 16L
            } else if (size == 0L) {
                size = endOffset - pos
            }
            if (size < headerBytes) break
            val payloadSize = size - headerBytes

            if (type == "moov") {
                if (payloadSize in 1..MAX_METADATA_CHUNK_BYTES) {
                    val moovBytes = ByteArray(payloadSize.toInt())
                    val buf = ByteBuffer.wrap(moovBytes)
                    if (readChannelFully(channel, buf) == moovBytes.size) {
                        val found = findMp4BoxRecursive(moovBytes, 0, moovBytes.size, "chpl")
                        if (found != null) {
                            return parseMp4Chpl(found)
                        }
                    }
                }
                break
            } else {
                pos += size
            }
        }
        return emptyList()
    }

    private fun readChannelFully(channel: FileChannel, buf: ByteBuffer): Int {
        var total = 0
        while (buf.hasRemaining()) {
            val r = channel.read(buf)
            if (r < 0) break
            total += r
        }
        return total
    }

    private fun scanMp4StreamForChapters(input: InputStream): List<VideoChapter> {
        var bytesScanned = 0L
        while (bytesScanned < MAX_SEQUENTIAL_MP4_SCAN_BYTES) {
            val header = readExactOrNull(input, 8) ?: break
            var size = ((header[0].toLong() and 0xFF) shl 24) or
                ((header[1].toLong() and 0xFF) shl 16) or
                ((header[2].toLong() and 0xFF) shl 8) or
                (header[3].toLong() and 0xFF)
            val type = String(header, 4, 4, Charsets.US_ASCII)
            var headerBytes = 8L
            if (size == 1L) {
                val ext = readExactOrNull(input, 8) ?: break
                size = ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
                headerBytes = 16L
            }
            if (size <= headerBytes && size != 0L) break
            val payloadSize = if (size == 0L) -1L else (size - headerBytes)

            if (type == "moov") {
                if (payloadSize in 1..MAX_METADATA_CHUNK_BYTES) {
                    val moovBytes = readExactOrNull(input, payloadSize.toInt()) ?: break
                    val found = findMp4BoxRecursive(moovBytes, 0, moovBytes.size, "chpl")
                    if (found != null) {
                        return parseMp4Chpl(found)
                    }
                }
                break
            } else {
                if (payloadSize < 0L) break
                if (!skipFully(input, payloadSize)) break
                bytesScanned += headerBytes + payloadSize
            }
        }
        return emptyList()
    }

    private fun findMp4BoxRecursive(
        data: ByteArray,
        start: Int,
        end: Int,
        targetType: String
    ): ByteArray? {
        var offset = start
        while (offset + 8 <= end) {
            val size32 = ((data[offset].toLong() and 0xFF) shl 24) or
                ((data[offset + 1].toLong() and 0xFF) shl 16) or
                ((data[offset + 2].toLong() and 0xFF) shl 8) or
                (data[offset + 3].toLong() and 0xFF)
            val type = String(data, offset + 4, 4, Charsets.US_ASCII)
            val boxSize = if (size32 == 1L && offset + 16 <= end) {
                ByteBuffer.wrap(data, offset + 8, 8).order(ByteOrder.BIG_ENDIAN).long.toInt()
            } else {
                size32.toInt()
            }
            val headerLen = if (size32 == 1L) 16 else 8
            if (boxSize < headerLen || offset + boxSize > end) break
            val payloadStart = offset + headerLen
            val boxEnd = offset + boxSize

            if (type == targetType) {
                return data.copyOfRange(payloadStart, boxEnd)
            }
            if (type == "udta" || type == "moov" || type == "meta") {
                val childStart = if (type == "meta") payloadStart + 4 else payloadStart
                if (childStart < boxEnd) {
                    val nested = findMp4BoxRecursive(data, childStart, boxEnd, targetType)
                    if (nested != null) return nested
                }
            }
            offset = boxEnd
        }
        return null
    }

    fun parseMp4Chpl(payload: ByteArray): List<VideoChapter> {
        if (payload.size < 6) return emptyList()
        val version = payload[0].toInt() and 0xFF
        var pos = if (version == 1) 8 else 4
        if (pos >= payload.size) return emptyList()

        val count = payload[pos].toInt() and 0xFF
        pos += 1
        if (count == 0) return emptyList()

        val out = mutableListOf<VideoChapter>()
        val buf = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        for (i in 0 until count) {
            if (pos + 9 > payload.size) break
            val pts100Ns = buf.getLong(pos)
            pos += 8
            val titleLen = payload[pos].toInt() and 0xFF
            pos += 1
            if (pos + titleLen > payload.size) break
            val title = String(payload, pos, titleLen, Charsets.UTF_8)
                .trim()
                .ifBlank { "Chapter ${i + 1}" }
            pos += titleLen
            val startMs = (pts100Ns / 10_000L).coerceAtLeast(0L)
            out.add(VideoChapter(title = title, startMs = startMs))
        }
        return fillChapterEnds(out)
    }

    private fun scanMkvStreamForChapters(input: InputStream): List<VideoChapter> {
        var elementsSeen = 0
        while (elementsSeen < 512) {
            elementsSeen++
            val id = readEbmlId(input) ?: break
            val size = readEbmlSize(input) ?: break

            when (id) {
                0x1A45DFA3L -> { // EBML header -> skip
                    if (size > 0L && !skipFully(input, size)) return emptyList()
                }
                0x18538067L -> { // Segment -> descend directly into its children
                    continue
                }
                0x1043A770L -> { // Chapters
                    if (size in 1..MAX_METADATA_CHUNK_BYTES) {
                        val chapterBytes = readExactOrNull(input, size.toInt()) ?: return emptyList()
                        return parseMkvChapters(chapterBytes)
                    } else {
                        return emptyList()
                    }
                }
                0x1F43B675L -> { // Cluster -> stop scanning for Chapters unless at top; skip once just in case
                    if (size <= 0L || !skipFully(input, size)) return emptyList()
                }
                else -> {
                    if (size < 0L) return emptyList()
                    if (!skipFully(input, size)) return emptyList()
                }
            }
        }
        return emptyList()
    }

    fun parseMkvChapters(chaptersPayload: ByteArray): List<VideoChapter> {
        val chapters = mutableListOf<VideoChapter>()
        parseEbmlContainer(chaptersPayload, 0, chaptersPayload.size) { id, start, len ->
            if (id == 0x45B9L) { // EditionEntry
                parseEbmlContainer(chaptersPayload, start, start + len) { edId, edStart, edLen ->
                    if (edId == 0xB6L) { // ChapterAtom
                        var startMs = -1L
                        var endMs = 0L
                        var title = ""
                        parseEbmlContainer(chaptersPayload, edStart, edStart + edLen) { atomId, aStart, aLen ->
                            when (atomId) {
                                0x91L -> startMs = readUnsignedBigEndian(chaptersPayload, aStart, aLen) / 1_000_000L
                                0x92L -> endMs = readUnsignedBigEndian(chaptersPayload, aStart, aLen) / 1_000_000L
                                0x80L -> { // ChapterDisplay
                                    parseEbmlContainer(chaptersPayload, aStart, aStart + aLen) { dId, dStart, dLen ->
                                        if (dId == 0x85L && title.isBlank()) {
                                            title = String(chaptersPayload, dStart, dLen, Charsets.UTF_8).trim()
                                        }
                                    }
                                }
                            }
                        }
                        if (startMs >= 0L) {
                            chapters.add(
                                VideoChapter(
                                    title = title.ifBlank { "Chapter ${chapters.size + 1}" },
                                    startMs = startMs,
                                    endMs = endMs
                                )
                            )
                        }
                    }
                }
            }
        }
        return fillChapterEnds(chapters)
    }

    private fun parseEbmlContainer(
        data: ByteArray,
        start: Int,
        end: Int,
        onElement: (id: Long, payloadStart: Int, payloadLen: Int) -> Unit
    ) {
        var pos = start
        val safeEnd = end.coerceAtMost(data.size)
        while (pos < safeEnd) {
            val idRes = decodeVint(data, pos, safeEnd, maskLeadingBit = false) ?: break
            pos = idRes.second
            val sizeRes = decodeVint(data, pos, safeEnd, maskLeadingBit = true) ?: break
            pos = sizeRes.second
            val len = sizeRes.first.toInt().coerceAtLeast(0)
            if (pos + len > safeEnd) break
            onElement(idRes.first, pos, len)
            pos += len
        }
    }

    private fun decodeVint(
        data: ByteArray,
        offset: Int,
        end: Int,
        maskLeadingBit: Boolean
    ): Pair<Long, Int>? {
        if (offset >= end) return null
        val first = data[offset].toInt() and 0xFF
        if (first == 0) return null
        var mask = 0x80
        var length = 1
        while (length <= 8 && (first and mask) == 0) {
            mask = mask ushr 1
            length++
        }
        if (length > 8 || offset + length > end) return null
        var value = (if (maskLeadingBit) (first and (mask - 1)) else first).toLong()
        for (i in 1 until length) {
            value = (value shl 8) or (data[offset + i].toInt() and 0xFF).toLong()
        }
        return value to (offset + length)
    }

    private fun readEbmlId(input: InputStream): Long? {
        val first = input.read()
        if (first < 0) return null
        if (first == 0) return null
        var mask = 0x80
        var length = 1
        while (length <= 4 && (first and mask) == 0) {
            mask = mask ushr 1
            length++
        }
        if (length > 4) return null
        var value = first.toLong()
        for (i in 1 until length) {
            val b = input.read()
            if (b < 0) return null
            value = (value shl 8) or b.toLong()
        }
        return value
    }

    private fun readEbmlSize(input: InputStream): Long? {
        val first = input.read()
        if (first < 0) return null
        if (first == 0) return null
        var mask = 0x80
        var length = 1
        while (length <= 8 && (first and mask) == 0) {
            mask = mask ushr 1
            length++
        }
        if (length > 8) return null
        var value = (first and (mask - 1)).toLong()
        var allOnes = value == (mask - 1).toLong()
        for (i in 1 until length) {
            val b = input.read()
            if (b < 0) return null
            if (b != 0xFF) allOnes = false
            value = (value shl 8) or b.toLong()
        }
        return if (allOnes) -1L else value
    }

    private fun readUnsignedBigEndian(data: ByteArray, start: Int, len: Int): Long {
        var result = 0L
        val safeLen = len.coerceIn(0, 8)
        for (i in 0 until safeLen) {
            result = (result shl 8) or (data[start + i].toInt() and 0xFF).toLong()
        }
        return result
    }

    private fun fillChapterEnds(list: List<VideoChapter>): List<VideoChapter> {
        if (list.isEmpty()) return emptyList()
        val sorted = list.sortedBy { it.startMs }
        return sorted.mapIndexed { idx, chapter ->
            if (chapter.endMs > chapter.startMs) {
                chapter
            } else {
                val nextStart = sorted.getOrNull(idx + 1)?.startMs ?: chapter.endMs
                chapter.copy(endMs = nextStart)
            }
        }
    }

    private fun readExactOrNull(input: InputStream, count: Int): ByteArray? {
        if (count < 0) return null
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val r = input.read(buf, offset, count - offset)
            if (r < 0) return null
            offset += r
        }
        return buf
    }

    private fun readFullyUpTo(input: InputStream, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val r = input.read(target, total, target.size - total)
            if (r < 0) break
            total += r
        }
        return total
    }

    private fun skipFully(input: InputStream, bytesToSkip: Long): Boolean {
        var remaining = bytesToSkip
        val scratch = ByteArray(8192)
        while (remaining > 0L) {
            val skipped = try {
                input.skip(remaining)
            } catch (_: EOFException) {
                0L
            }
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val r = input.read(scratch, 0, minOf(remaining, scratch.size.toLong()).toInt())
                if (r < 0) return false
                remaining -= r
            }
        }
        return true
    }
}
