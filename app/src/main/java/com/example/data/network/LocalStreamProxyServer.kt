package com.example.data.network

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.repository.PreferencesRepository
import com.example.data.telegram.TelegramClientManager
import com.example.data.telegram.TelegramDownloadManager
import com.example.util.CrashLogManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LocalStreamProxyServer(
    private val appContext: Context,
    private val telegramClientManagerProvider: (() -> TelegramClientManager)? = null,
    private val telegramDownloadManagerProvider: (() -> TelegramDownloadManager)? = null,
    private val preferencesRepositoryProvider: (() -> PreferencesRepository)? = null
) {

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null

    @Volatile
    var port: Int = 0
        private set

    fun ensureStarted(): Int {
        if (running.get() && serverSocket != null && serverSocket?.isClosed == false && port > 0) {
            return port
        }
        synchronized(this) {
            if (running.get() && serverSocket != null && serverSocket?.isClosed == false && port > 0) {
                return port
            }
            val ss = ServerSocket(0, 16, InetAddress.getByName("0.0.0.0"))
            serverSocket = ss
            port = ss.localPort
            running.set(true)
            workerPool = Executors.newCachedThreadPool()
            acceptThread = Thread({
                while (running.get() && !ss.isClosed) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    workerPool?.submit { handleClient(client) }
                }
            }, "PixashStreamProxy").apply {
                isDaemon = true
                start()
            }
            CrashLogManager.logEvent(appContext, "ProxyServer", "Started on port=$port")
            return port
        }
    }

    fun buildHlsProxyUrl(m3u8Url: String): String {
        val p = ensureStarted()
        val enc = URLEncoder.encode(m3u8Url, "UTF-8")
        return "http://127.0.0.1:$p/hls?url=$enc"
    }

    fun buildFtpProxyUrl(ftpUrl: String): String {
        val p = ensureStarted()
        val enc = URLEncoder.encode(ftpUrl, "UTF-8")
        return "http://127.0.0.1:$p/ftp?url=$enc"
    }

    fun buildSmbProxyUrl(smbUrl: String): String {
        val p = ensureStarted()
        val enc = URLEncoder.encode(smbUrl, "UTF-8")
        return "http://127.0.0.1:$p/smb?url=$enc"
    }

    fun buildHttpAuthProxyUrl(targetUrl: String, username: String, password: String): String {
        val p = ensureStarted()
        val encUrl = URLEncoder.encode(targetUrl, "UTF-8")
        val token = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val encAuth = URLEncoder.encode(token, "UTF-8")
        return "http://127.0.0.1:$p/proxy?url=$encUrl&auth=$encAuth"
    }

    fun buildTelegramProxyUrl(
        fileId: Int,
        sizeBytes: Long,
        mimeType: String,
        fileName: String = ""
    ): String {
        val p = ensureStarted()
        val encMime = URLEncoder.encode(mimeType.ifBlank { "video/mp4" }, "UTF-8")
        val encName = URLEncoder.encode(fileName, "UTF-8")
        return "http://127.0.0.1:$p/tg?fileId=$fileId&size=$sizeBytes&mime=$encMime&name=$encName"
    }

    suspend fun buildLanUrlForLocalMedia(uriString: String, mimeType: String): String? =
        withContext(Dispatchers.IO) {
            val p = ensureStarted()
            val ip = resolveLocalWifiIpv4() ?: return@withContext null
            val enc = URLEncoder.encode(uriString, "UTF-8")
            val encMime = URLEncoder.encode(mimeType.ifBlank { "video/mp4" }, "UTF-8")
            "http://$ip:$p/local?uri=$enc&mime=$encMime"
        }

    fun stop() {
        val wasRunning = running.getAndSet(false)
        val oldPort = port
        runCatching { serverSocket?.close() }
        serverSocket = null
        port = 0
        runCatching { workerPool?.shutdownNow() }
        workerPool = null
        if (wasRunning || oldPort > 0) {
            CrashLogManager.logEvent(appContext, "ProxyServer", "Stopped (port=$oldPort)")
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 20_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val reqLine = reader.readLine() ?: return
            val parts = reqLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val fullTarget = parts[1]

            var rangeHeader: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                if (line.startsWith("Range:", ignoreCase = true)) {
                    rangeHeader = line.substringAfter(':').trim()
                }
            }

            val pathOnly = fullTarget.substringBefore('?')
            val queryParams = parseQueryParams(fullTarget.substringAfter('?', ""))
            val out = BufferedOutputStream(sock.getOutputStream())

            when (pathOnly) {
                "/hls" -> {
                    val m3u8Url = queryParams["url"] ?: return
                    serveHlsAsMpegTs(m3u8Url, method, out)
                }
                "/ftp" -> {
                    val ftpUrl = queryParams["url"] ?: return
                    serveFtpStream(ftpUrl, method, rangeHeader, out)
                }
                "/smb" -> {
                    val smbUrl = queryParams["url"] ?: return
                    serveSmbStream(smbUrl, method, rangeHeader, out)
                }
                "/proxy" -> {
                    val url = queryParams["url"] ?: return
                    val auth = queryParams["auth"].orEmpty()
                    serveHttpAuthProxy(url, auth, method, rangeHeader, out)
                }
                "/local" -> {
                    val uriStr = queryParams["uri"] ?: return
                    val mime = queryParams["mime"] ?: "video/mp4"
                    serveLocalContentUri(uriStr, mime, method, rangeHeader, out)
                }
                "/tg" -> {
                    val fileId = queryParams["fileId"]?.toIntOrNull() ?: return
                    val hintSize = queryParams["size"]?.toLongOrNull() ?: 0L
                    val mime = queryParams["mime"] ?: "video/mp4"
                    serveTelegramStream(fileId, hintSize, mime, method, rangeHeader, out)
                }
                else -> {
                    out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
                    out.flush()
                }
            }
        }
    }

    private fun serveHlsAsMpegTs(m3u8Url: String, method: String, out: OutputStream) {
        out.write(
            ("HTTP/1.1 200 OK\r\n" +
                "Content-Type: video/mp2t\r\n" +
                "Accept-Ranges: none\r\n" +
                "Connection: close\r\n\r\n").toByteArray()
        )
        out.flush()
        if (method == "HEAD") return

        val seenSegments = HashSet<String>()
        var mediaPlaylistUrl = resolveHlsVariantPlaylist(m3u8Url) ?: return
        var emptyLoops = 0

        while (running.get() && emptyLoops < 3) {
            val playlistText = fetchText(mediaPlaylistUrl) ?: break
            val baseUri = URI(mediaPlaylistUrl)
            val lines = playlistText.lineSequence().map { it.trim() }.toList()
            val segments = lines.filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { baseUri.resolve(it).toString() }
            val isEndList = lines.any { it.startsWith("#EXT-X-ENDLIST", ignoreCase = true) }

            var streamedAny = false
            for (segUrl in segments) {
                if (!running.get()) break
                if (segUrl in seenSegments) continue
                seenSegments.add(segUrl)
                streamedAny = true
                runCatching {
                    val conn = (URL(segUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 15000
                    }
                    conn.inputStream.use { inp ->
                        inp.copyTo(out, 32 * 1024)
                    }
                    out.flush()
                }.onFailure {
                    return
                }
            }

            if (isEndList) break
            if (!streamedAny) {
                emptyLoops++
                Thread.sleep(2000L)
            } else {
                emptyLoops = 0
                Thread.sleep(1500L)
            }
            mediaPlaylistUrl = mediaPlaylistUrl
        }
    }

    private fun resolveHlsVariantPlaylist(urlStr: String): String? {
        val text = fetchText(urlStr) ?: return null
        val base = URI(urlStr)
        val lines = text.lineSequence().map { it.trim() }.toList()
        var bestUrl: String? = null
        var bestBandwidth = -1L
        var pendingBw = -1L
        for (line in lines) {
            if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                val bwMatch = Regex("BANDWIDTH=(\\d+)").find(line)
                pendingBw = bwMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            } else if (line.isNotEmpty() && !line.startsWith("#") && pendingBw >= 0L) {
                if (pendingBw >= bestBandwidth) {
                    bestBandwidth = pendingBw
                    bestUrl = base.resolve(line).toString()
                }
                pendingBw = -1L
            }
        }
        return bestUrl ?: urlStr
    }

    private fun fetchText(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "Pixash/1.0")
        }
        conn.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()

    private fun serveFtpStream(
        ftpUrl: String,
        method: String,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val parsed = FtpClient.parseFtpUri(ftpUrl) ?: return
        val totalSize = FtpClient.querySize(parsed)
        val (start, end) = parseRangeHeader(rangeHeader, totalSize)

        val headers = StringBuilder()
        if (rangeHeader != null && totalSize > 0L) {
            val contentLen = (end - start + 1).coerceAtLeast(0L)
            headers.append("HTTP/1.1 206 Partial Content\r\n")
            headers.append("Content-Range: bytes $start-$end/$totalSize\r\n")
            headers.append("Content-Length: $contentLen\r\n")
        } else {
            headers.append("HTTP/1.1 200 OK\r\n")
            if (totalSize > 0L) headers.append("Content-Length: $totalSize\r\n")
        }
        val (_, mime) = inferMediaInfoFromFileName(parsed.path)
        headers.append("Content-Type: $mime\r\n")
        headers.append("Accept-Ranges: bytes\r\n")
        headers.append("Connection: close\r\n\r\n")
        out.write(headers.toString().toByteArray())
        out.flush()
        if (method == "HEAD") return

        val opened = FtpClient.openFileStream(parsed, start) ?: return
        opened.second.use { inp ->
            copyBounded(inp, out, if (end >= start && totalSize > 0) (end - start + 1) else Long.MAX_VALUE)
        }
    }

    private fun serveSmbStream(
        smbUrl: String,
        method: String,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val opened = SmbClient.openFileStream(smbUrl, 0L) ?: run {
            out.write("HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n".toByteArray())
            out.flush()
            return
        }
        val totalSize = opened.first
        if (rangeHeader != null && totalSize > 0L) {
            opened.second.close()
            val (start, end) = parseRangeHeader(rangeHeader, totalSize)
            val ranged = SmbClient.openFileStream(smbUrl, start) ?: return
            val contentLen = (end - start + 1).coerceAtLeast(0L)
            val (_, mime) = inferMediaInfoFromFileName(smbUrl)
            val headers = "HTTP/1.1 206 Partial Content\r\n" +
                "Content-Range: bytes $start-$end/$totalSize\r\n" +
                "Content-Length: $contentLen\r\n" +
                "Content-Type: $mime\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n"
            out.write(headers.toByteArray())
            out.flush()
            if (method == "HEAD") {
                ranged.second.close()
                return
            }
            ranged.second.use { copyBounded(it, out, contentLen) }
        } else {
            val (_, mime) = inferMediaInfoFromFileName(smbUrl)
            val lenLine = if (totalSize > 0L) "Content-Length: $totalSize\r\n" else ""
            val headers = "HTTP/1.1 200 OK\r\n$lenLine" +
                "Content-Type: $mime\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n"
            out.write(headers.toByteArray())
            out.flush()
            if (method == "HEAD") {
                opened.second.close()
                return
            }
            opened.second.use { copyBounded(it, out, if (totalSize > 0L) totalSize else Long.MAX_VALUE) }
        }
    }

    private fun serveHttpAuthProxy(
        targetUrl: String,
        authToken: String,
        method: String,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = 20000
            if (authToken.isNotBlank()) {
                setRequestProperty("Authorization", "Basic $authToken")
            }
            if (!rangeHeader.isNullOrBlank()) {
                setRequestProperty("Range", rangeHeader)
            }
        }
        val code = conn.responseCode
        val msg = conn.responseMessage ?: "OK"
        val headers = StringBuilder("HTTP/1.1 $code $msg\r\n")
        conn.headerFields.forEach { (k, vals) ->
            if (k != null && !k.equals("Transfer-Encoding", true) && vals.isNotEmpty()) {
                headers.append("$k: ${vals.first()}\r\n")
            }
        }
        headers.append("Connection: close\r\n\r\n")
        out.write(headers.toString().toByteArray())
        out.flush()
        if (method != "HEAD" && code in 200..299) {
            runCatching {
                conn.inputStream.use { inp ->
                    inp.copyTo(out, 32 * 1024)
                    out.flush()
                }
            }
        }
    }

    private fun serveLocalContentUri(
        uriStr: String,
        mime: String,
        method: String,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val uri = Uri.parse(uriStr)
        val pfd = runCatching {
            appContext.contentResolver.openAssetFileDescriptor(uri, "r")
        }.getOrNull() ?: run {
            out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
            out.flush()
            return
        }

        pfd.use { afd ->
            val totalSize = afd.length.takeIf { it > 0L }
                ?: (uri.path?.let { File(it).length() } ?: -1L)
            val (start, end) = parseRangeHeader(rangeHeader, totalSize)
            val headers = StringBuilder()
            if (rangeHeader != null && totalSize > 0L) {
                headers.append("HTTP/1.1 206 Partial Content\r\n")
                headers.append("Content-Range: bytes $start-$end/$totalSize\r\n")
                headers.append("Content-Length: ${(end - start + 1).coerceAtLeast(0L)}\r\n")
            } else {
                headers.append("HTTP/1.1 200 OK\r\n")
                if (totalSize > 0L) headers.append("Content-Length: $totalSize\r\n")
            }
            headers.append("Content-Type: $mime\r\n")
            headers.append("Accept-Ranges: bytes\r\n")
            headers.append("Connection: close\r\n\r\n")
            out.write(headers.toString().toByteArray())
            out.flush()
            if (method == "HEAD") return

            afd.createInputStream().use { inp ->
                var toSkip = start
                while (toSkip > 0L) {
                    val skipped = inp.skip(toSkip)
                    if (skipped <= 0L) break
                    toSkip -= skipped
                }
                copyBounded(inp, out, if (totalSize > 0 && end >= start) (end - start + 1) else Long.MAX_VALUE)
            }
        }
    }

    private fun serveTelegramStream(
        fileId: Int,
        hintSize: Long,
        mime: String,
        method: String,
        rangeHeader: String?,
        out: OutputStream
    ) {
        val manager = telegramClientManagerProvider?.invoke() ?: run {
            out.write("HTTP/1.1 503 Service Unavailable\r\nConnection: close\r\n\r\n".toByteArray())
            out.flush()
            return
        }
        val downloadManager = telegramDownloadManagerProvider?.invoke()
        val wifiOnly = runBlocking {
            runCatching { preferencesRepositoryProvider?.invoke()?.preferencesFlow?.first()?.streamTelegramWifiOnly }.getOrNull() ?: false
        }
        if (downloadManager != null && !downloadManager.isStreamAllowed(wifiOnly, isLocalOfflineFile = false)) {
            out.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n".toByteArray())
            out.flush()
            return
        }
        val (reqStart, reqEndHint) = parseRangeHeader(rangeHeader, hintSize)
        val initialFile = runBlocking {
            manager.ensureFileAvailableForStreaming(
                fileId = fileId,
                offset = reqStart,
                minBytesNeeded = 64L * 1024L,
                timeoutMs = 20_000L
            )
        } ?: run {
            out.write("HTTP/1.1 504 Gateway Timeout\r\nConnection: close\r\n\r\n".toByteArray())
            out.flush()
            return
        }

        val totalSize = maxOf(initialFile.size, initialFile.expectedSize, hintSize)
        val (start, end) = parseRangeHeader(rangeHeader, totalSize)
        val headers = StringBuilder()
        if (rangeHeader != null && totalSize > 0L) {
            headers.append("HTTP/1.1 206 Partial Content\r\n")
            headers.append("Content-Range: bytes $start-$end/$totalSize\r\n")
            headers.append("Content-Length: ${(end - start + 1).coerceAtLeast(0L)}\r\n")
        } else {
            headers.append("HTTP/1.1 200 OK\r\n")
            if (totalSize > 0L) headers.append("Content-Length: $totalSize\r\n")
        }
        headers.append("Content-Type: $mime\r\n")
        headers.append("Accept-Ranges: bytes\r\n")
        headers.append("Connection: close\r\n\r\n")
        out.write(headers.toString().toByteArray())
        out.flush()
        if (method == "HEAD") return

        var filePath = initialFile.local?.path ?: return
        var diskFile = File(filePath)
        if (!diskFile.exists()) return

        val targetEndExclusive = if (totalSize > 0L && end >= start) end + 1L else Long.MAX_VALUE
        var cursor = start
        var lastTrackedDownloaded = maxOf(initialFile.local?.downloadedSize ?: 0L, 0L)
        var lastRolloverCheckMs = 0L
        val buf = ByteArray(64 * 1024)
        var raf: RandomAccessFile? = RandomAccessFile(diskFile, "r")
        try {
            while (running.get() && cursor < targetEndExclusive) {
                val maxRead = if (targetEndExclusive == Long.MAX_VALUE) {
                    buf.size
                } else {
                    minOf(buf.size.toLong(), targetEndExclusive - cursor).toInt()
                }
                if (maxRead <= 0) break

                val nowMs = System.currentTimeMillis()
                if (nowMs - lastRolloverCheckMs >= 1_200L && downloadManager != null) {
                    lastRolloverCheckMs = nowMs
                    val checkFile = runBlocking { manager.getFile(fileId).getOrNull() }
                    val usedNow = checkFile?.local?.downloadedSize ?: 0L
                    if (usedNow > lastTrackedDownloaded) {
                        downloadManager.recordStreamedBytesIfCellular(usedNow - lastTrackedDownloaded)
                        lastTrackedDownloaded = usedNow
                    }
                    val effectiveLimit = runBlocking { downloadManager.getEffectiveTempLimitBytes() }
                    if (usedNow > effectiveLimit) {
                        runCatching { raf?.close() }
                        raf = null
                        runBlocking { manager.cancelAndDeleteFile(fileId, filePath) }
                        lastTrackedDownloaded = 0L
                        val reloaded = runBlocking {
                            manager.ensureFileAvailableForStreaming(
                                fileId = fileId,
                                offset = cursor,
                                minBytesNeeded = 1L,
                                timeoutMs = 15_000L
                            )
                        } ?: break
                        filePath = reloaded.local?.path ?: break
                        diskFile = File(filePath)
                        if (!diskFile.exists()) break
                        raf = RandomAccessFile(diskFile, "r")
                    }
                }

                val latest = runBlocking {
                    manager.ensureFileAvailableForStreaming(
                        fileId = fileId,
                        offset = cursor,
                        minBytesNeeded = 1L,
                        timeoutMs = 15_000L
                    )
                } ?: break

                val newPath = latest.local?.path?.takeIf { it.isNotBlank() }
                if (newPath != null && newPath != filePath) {
                    val f = File(newPath)
                    if (f.exists()) {
                        runCatching { raf?.close() }
                        filePath = newPath
                        diskFile = f
                        raf = RandomAccessFile(f, "r")
                    }
                }

                val local = latest.local ?: break
                if (local.downloadedSize > lastTrackedDownloaded) {
                    downloadManager?.recordStreamedBytesIfCellular(local.downloadedSize - lastTrackedDownloaded)
                    lastTrackedDownloaded = local.downloadedSize
                }
                val availableEnd = if (local.isDownloadingCompleted) {
                    if (totalSize > 0L) totalSize else diskFile.length()
                } else {
                    local.downloadOffset + local.downloadedPrefixSize
                }
                val canReadNow = (availableEnd - cursor).toInt().coerceAtMost(maxRead)
                if (canReadNow <= 0) {
                    if (local.isDownloadingCompleted) break
                    Thread.sleep(50L)
                    continue
                }

                val activeRaf = raf ?: break
                activeRaf.seek(cursor)
                val read = activeRaf.read(buf, 0, canReadNow)
                if (read <= 0) {
                    if (local.isDownloadingCompleted) break
                    Thread.sleep(50L)
                    continue
                }
                val wrote = runCatching {
                    out.write(buf, 0, read)
                    out.flush()
                    true
                }.getOrDefault(false)
                if (!wrote) break
                cursor += read
            }
        } finally {
            runCatching { raf?.close() }
            downloadManager?.flushPendingMobileDataBytes()
        }
        if (reqEndHint >= 0L) Unit
    }

    private fun copyBounded(inp: InputStream, out: OutputStream, maxBytes: Long) {
        val buf = ByteArray(32 * 1024)
        var remaining = maxBytes
        while (remaining > 0L && running.get()) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val r = runCatching { inp.read(buf, 0, toRead) }.getOrDefault(-1)
            if (r <= 0) break
            runCatching {
                out.write(buf, 0, r)
                out.flush()
            }.onFailure { return }
            if (maxBytes != Long.MAX_VALUE) {
                remaining -= r
            }
        }
    }

    private fun parseRangeHeader(rangeHeader: String?, totalSize: Long): Pair<Long, Long> {
        if (rangeHeader == null || !rangeHeader.startsWith("bytes=", ignoreCase = true)) {
            val end = if (totalSize > 0L) totalSize - 1 else -1L
            return 0L to end
        }
        val spec = rangeHeader.substringAfter('=').substringBefore(',').trim()
        val parts = spec.split('-')
        val start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
        val rawEnd = parts.getOrNull(1)?.toLongOrNull()
        val end = when {
            rawEnd != null && totalSize > 0L -> minOf(rawEnd, totalSize - 1)
            rawEnd != null -> rawEnd
            totalSize > 0L -> totalSize - 1
            else -> -1L
        }
        return start.coerceAtLeast(0L) to end
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun resolveLocalWifiIpv4(): String? = runCatching {
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (ifaces.hasMoreElements()) {
            val nif = ifaces.nextElement()
            if (nif.isLoopback || !nif.isUp) continue
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    return addr.hostAddress
                }
            }
        }
        null
    }.getOrNull()
}
