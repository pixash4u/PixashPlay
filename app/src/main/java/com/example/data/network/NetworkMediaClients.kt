package com.example.data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Base64
import android.util.Xml
import com.example.data.local.NetworkSourceEntity
import com.example.data.model.NetworkEntry
import com.example.data.model.NetworkProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class StreamType {
    DIRECT_HTTP,
    HLS,
    DASH,
    RTSP,
    WEBDAV,
    FTP,
    SMB
}

fun classifyStreamType(url: String): StreamType {
    val clean = url.trim().lowercase()
    val pathNoQuery = clean.substringBefore('?').substringBefore('#')
    return when {
        clean.startsWith("rtsp://") -> StreamType.RTSP
        clean.startsWith("ftp://") -> StreamType.FTP
        clean.startsWith("smb://") -> StreamType.SMB
        pathNoQuery.endsWith(".m3u8") || clean.contains("format=m3u8") -> StreamType.HLS
        pathNoQuery.endsWith(".mpd") -> StreamType.DASH
        else -> StreamType.DIRECT_HTTP
    }
}

fun inferMediaInfoFromFileName(name: String): Pair<Boolean, String> {
    val ext = name.substringAfterLast('.', "").lowercase()
    val audioExts = setOf("mp3", "flac", "aac", "m4a", "wav", "ogg", "opus", "wma", "alac", "aiff")
    return if (ext in audioExts) {
        val mime = when (ext) {
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "aac" -> "audio/aac"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            else -> "audio/*"
        }
        false to mime
    } else {
        val mime = when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "ts", "m2ts" -> "video/mp2t"
            "3gp" -> "video/3gpp"
            "m3u8" -> "application/x-mpegURL"
            else -> "video/*"
        }
        true to mime
    }
}

private val SUPPORTED_MEDIA_EXTENSIONS = setOf(
    "mp4", "m4v", "mkv", "webm", "avi", "mov", "flv", "wmv", "3gp", "ts", "m2ts", "mpg", "mpeg", "m3u8",
    "mp3", "flac", "aac", "m4a", "wav", "ogg", "opus", "wma", "alac"
)

fun isPlayableFileName(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in SUPPORTED_MEDIA_EXTENSIONS
}

data class DiscoveredLanHost(
    val name: String,
    val host: String,
    val port: Int,
    val protocol: NetworkProtocol
)

object LanDiscoveryHelper {
    fun discoverServices(context: Context): Flow<DiscoveredLanHost> = callbackFlow {
        val nsd = runCatching {
            context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
        }.getOrNull()

        if (nsd == null) {
            close()
            return@callbackFlow
        }

        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        val services = listOf(
            "_smb._tcp." to NetworkProtocol.SMB,
            "_webdav._tcp." to NetworkProtocol.WEBDAV,
            "_http._tcp." to NetworkProtocol.WEBDAV,
            "_ftp._tcp." to NetworkProtocol.FTP
        )

        services.forEach { (serviceType, protocol) ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String?) = Unit
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val hostAddr = info.host?.hostAddress ?: return
                                trySend(
                                    DiscoveredLanHost(
                                        name = info.serviceName.ifBlank { hostAddr },
                                        host = hostAddr,
                                        port = if (info.port > 0) info.port else protocol.defaultPort,
                                        protocol = protocol
                                    )
                                )
                            }
                        })
                    }
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String?) = Unit
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                    runCatching { nsd.stopServiceDiscovery(this) }
                }
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
                    runCatching { nsd.stopServiceDiscovery(this) }
                }
            }
            listeners.add(listener)
            runCatching {
                nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            }
        }

        awaitClose {
            listeners.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
        }
    }
}

object NetworkShareBrowser {

    suspend fun browse(
        source: NetworkSourceEntity,
        relativePath: String
    ): Result<List<NetworkEntry>> = withContext(Dispatchers.IO) {
        val protocol = runCatching { NetworkProtocol.valueOf(source.protocol) }
            .getOrDefault(NetworkProtocol.WEBDAV)
        val cleanPath = "/" + relativePath.trim('/')
        when (protocol) {
            NetworkProtocol.WEBDAV -> browseWebDav(source, cleanPath)
            NetworkProtocol.FTP -> FtpClient.listDirectory(source, cleanPath)
            NetworkProtocol.SMB -> SmbClient.listDirectory(source, cleanPath)
        }
    }

    fun buildAuthHeader(username: String, password: String): String? {
        if (username.isBlank() && password.isBlank()) return null
        val raw = "$username:$password".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    private fun browseWebDav(
        source: NetworkSourceEntity,
        cleanPath: String
    ): Result<List<NetworkEntry>> = runCatching {
        val scheme = if (source.useTls) "https" else "http"
        val normalizedBase = "/" + source.basePath.trim('/')
        val combinedPath = when {
            cleanPath == "/" -> normalizedBase
            normalizedBase == "/" -> cleanPath
            cleanPath.startsWith(normalizedBase) -> cleanPath
            else -> "$normalizedBase$cleanPath"
        }.replace("//", "/")
        val urlStr = "$scheme://${source.host}:${source.port}${combinedPath.trimEnd('/')}/"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "PROPFIND"
            setRequestProperty("Depth", "1")
            setRequestProperty("Content-Type", "application/xml; charset=utf-8")
            buildAuthHeader(source.username, source.password)?.let {
                setRequestProperty("Authorization", it)
            }
            doOutput = true
        }
        val body = """<?xml version="1.0" encoding="utf-8" ?><D:propfind xmlns:D="DAV:"><D:prop><D:displayname/><D:getcontentlength/><D:resourcetype/></D:prop></D:propfind>"""
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

        val code = conn.responseCode
        if (code !in 200..299) {
            error("WebDAV server returned HTTP $code")
        }
        val xmlBytes = conn.inputStream.use { it.readBytes() }
        parseWebDavPropfind(xmlBytes, scheme, source, combinedPath)
    }

    fun parseWebDavPropfind(
        xmlBytes: ByteArray,
        scheme: String,
        source: NetworkSourceEntity,
        requestedPath: String
    ): List<NetworkEntry> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val entries = mutableListOf<NetworkEntry>()
        var inResponse = false
        var href = ""
        var displayName = ""
        var size = 0L
        var isDir = false
        var currentTag = ""

        val reqNorm = "/" + requestedPath.trim('/')
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name?.lowercase().orEmpty()
                    currentTag = tag
                    if (tag == "response") {
                        inResponse = true
                        href = ""
                        displayName = ""
                        size = 0L
                        isDir = false
                    } else if (inResponse && tag == "collection") {
                        isDir = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inResponse) {
                        val txt = parser.text.orEmpty().trim()
                        if (txt.isNotEmpty()) {
                            when (currentTag) {
                                "href" -> href = txt
                                "displayname" -> displayName = txt
                                "getcontentlength" -> size = txt.toLongOrNull() ?: 0L
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name?.lowercase().orEmpty()
                    if (tag == "response" && inResponse) {
                        inResponse = false
                        val decodedPath = runCatching {
                            val parsed = if (href.startsWith("http")) URI(href).path else href
                            URLDecoder.decode(parsed ?: href, "UTF-8")
                        }.getOrDefault(href)
                        val normHref = "/" + decodedPath.trim('/')
                        if (normHref != reqNorm && decodedPath.isNotBlank()) {
                            val cleanName = displayName.ifBlank {
                                normHref.trimEnd('/').substringAfterLast('/').ifBlank { "Folder" }
                            }
                            if (isDir || href.endsWith("/") || isPlayableFileName(cleanName)) {
                                val (isVid, mime) = inferMediaInfoFromFileName(cleanName)
                                val fullUri = "$scheme://${source.host}:${source.port}${normHref}${if (isDir) "/" else ""}"
                                entries.add(
                                    NetworkEntry(
                                        name = cleanName,
                                        path = normHref,
                                        uri = fullUri,
                                        isDirectory = isDir || href.endsWith("/"),
                                        sizeBytes = size,
                                        isVideo = isVid,
                                        mimeType = mime
                                    )
                                )
                            }
                        }
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }

        return entries.sortedWith(compareBy<NetworkEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }
}

object FtpClient {

    data class FtpParsedUri(
        val host: String,
        val port: Int,
        val user: String,
        val pass: String,
        val path: String
    )

    fun parseFtpUri(uriStr: String): FtpParsedUri? {
        val uri = runCatching { URI(uriStr) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 21
        val userInfo = uri.userInfo.orEmpty()
        val user = if (userInfo.contains(':')) userInfo.substringBefore(':') else userInfo.ifBlank { "anonymous" }
        val pass = if (userInfo.contains(':')) userInfo.substringAfter(':') else "anonymous@"
        val path = uri.path?.ifBlank { "/" } ?: "/"
        return FtpParsedUri(host, port, user, pass, path)
    }

    fun buildFtpUri(source: NetworkSourceEntity, path: String): String {
        val creds = if (source.username.isNotBlank()) {
            val u = URLEncoder.encode(source.username, "UTF-8")
            val p = URLEncoder.encode(source.password, "UTF-8")
            "$u:$p@"
        } else ""
        val clean = "/" + path.trimStart('/')
        return "ftp://$creds${source.host}:${source.port}$clean"
    }

    fun listDirectory(source: NetworkSourceEntity, path: String): Result<List<NetworkEntry>> = runCatching {
        val socket = Socket()
        socket.connect(InetSocketAddress(source.host, source.port), 8000)
        socket.soTimeout = 10000
        socket.use { ctrl ->
            val reader = BufferedReader(InputStreamReader(ctrl.getInputStream(), Charsets.UTF_8))
            val out = BufferedOutputStream(ctrl.getOutputStream())
            expectCode(reader, setOf(220))
            val user = source.username.ifBlank { "anonymous" }
            val pass = source.password.ifBlank { "anonymous@" }
            sendCommand(out, "USER $user")
            val userCode = readReply(reader).first
            if (userCode == 331) {
                sendCommand(out, "PASS $pass")
                expectCode(reader, setOf(230, 202))
            }
            sendCommand(out, "TYPE I")
            expectCode(reader, setOf(200))

            val targetDir = "/" + path.trim('/')
            sendCommand(out, "CWD $targetDir")
            expectCode(reader, setOf(250))

            val dataSocket = openPassiveSocket(ctrl, out, reader, source.host)
            sendCommand(out, "LIST")
            val preCode = readReply(reader).first
            if (preCode !in setOf(125, 150)) error("FTP LIST failed with code $preCode")

            val lines = dataSocket.use { ds ->
                BufferedReader(InputStreamReader(ds.getInputStream(), Charsets.UTF_8)).readLines()
            }
            readReply(reader)
            runCatching { sendCommand(out, "QUIT") }

            parseFtpListLines(lines, targetDir, source)
        }
    }

    fun querySize(parsed: FtpParsedUri): Long {
        return runCatching {
            val ctrl = Socket()
            ctrl.connect(InetSocketAddress(parsed.host, parsed.port), 6000)
            ctrl.soTimeout = 6000
            ctrl.use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val out = BufferedOutputStream(sock.getOutputStream())
                readReply(reader)
                sendCommand(out, "USER ${parsed.user}")
                if (readReply(reader).first == 331) {
                    sendCommand(out, "PASS ${parsed.pass}")
                    readReply(reader)
                }
                sendCommand(out, "TYPE I")
                readReply(reader)
                sendCommand(out, "SIZE ${parsed.path}")
                val (code, msg) = readReply(reader)
                runCatching { sendCommand(out, "QUIT") }
                if (code == 213) msg.trim().toLongOrNull() ?: -1L else -1L
            }
        }.getOrDefault(-1L)
    }

    fun openFileStream(parsed: FtpParsedUri, offset: Long): Pair<Socket, InputStream>? {
        return runCatching {
            val ctrl = Socket()
            ctrl.connect(InetSocketAddress(parsed.host, parsed.port), 8000)
            ctrl.soTimeout = 15000
            val reader = BufferedReader(InputStreamReader(ctrl.getInputStream(), Charsets.UTF_8))
            val out = BufferedOutputStream(ctrl.getOutputStream())
            expectCode(reader, setOf(220))
            sendCommand(out, "USER ${parsed.user}")
            if (readReply(reader).first == 331) {
                sendCommand(out, "PASS ${parsed.pass}")
                expectCode(reader, setOf(230, 202))
            }
            sendCommand(out, "TYPE I")
            expectCode(reader, setOf(200))

            val dataSocket = openPassiveSocket(ctrl, out, reader, parsed.host)
            if (offset > 0L) {
                sendCommand(out, "REST $offset")
                expectCode(reader, setOf(350))
            }
            sendCommand(out, "RETR ${parsed.path}")
            val code = readReply(reader).first
            if (code !in setOf(125, 150)) {
                runCatching { dataSocket.close() }
                runCatching { ctrl.close() }
                error("FTP RETR failed: $code")
            }

            val wrapped = object : InputStream() {
                private val raw = dataSocket.getInputStream()
                override fun read(): Int = raw.read()
                override fun read(b: ByteArray, off: Int, len: Int): Int = raw.read(b, off, len)
                override fun close() {
                    runCatching { raw.close() }
                    runCatching { dataSocket.close() }
                    runCatching { ctrl.close() }
                }
            }
            dataSocket to wrapped
        }.getOrNull()
    }

    private fun openPassiveSocket(
        ctrl: Socket,
        out: BufferedOutputStream,
        reader: BufferedReader,
        fallbackHost: String
    ): Socket {
        sendCommand(out, "PASV")
        val (code, msg) = readReply(reader)
        if (code != 227) error("FTP PASV failed ($code): $msg")
        val inside = msg.substringAfter('(').substringBefore(')')
        val nums = inside.split(',').mapNotNull { it.trim().toIntOrNull() }
        if (nums.size != 6) error("Invalid PASV response: $msg")
        val ip = "${nums[0]}.${nums[1]}.${nums[2]}.${nums[3]}"
        val port = (nums[4] shl 8) or nums[5]
        val sock = Socket()
        return try {
            sock.connect(InetSocketAddress(ip, port), 6000)
            sock
        } catch (_: Exception) {
            Socket().apply { connect(InetSocketAddress(fallbackHost, port), 6000) }
        }
    }

    private fun sendCommand(out: OutputStream, cmd: String) {
        out.write("$cmd\r\n".toByteArray(Charsets.UTF_8))
        out.flush()
    }

    private fun expectCode(reader: BufferedReader, accepted: Set<Int>): Pair<Int, String> {
        val reply = readReply(reader)
        if (reply.first !in accepted) {
            error("FTP unexpected code ${reply.first}: ${reply.second}")
        }
        return reply
    }

    private fun readReply(reader: BufferedReader): Pair<Int, String> {
        val first = reader.readLine() ?: throw EOFException("FTP connection closed")
        if (first.length < 3) return 0 to first
        val code = first.substring(0, 3).toIntOrNull() ?: 0
        if (first.length >= 4 && first[3] == '-') {
            val sb = StringBuilder(first.substring(4))
            while (true) {
                val next = reader.readLine() ?: break
                sb.append('\n').append(next)
                if (next.startsWith("$code ")) break
            }
            return code to sb.toString()
        }
        return code to first.drop(4)
    }

    private fun parseFtpListLines(
        lines: List<String>,
        baseDir: String,
        source: NetworkSourceEntity
    ): List<NetworkEntry> {
        val listRegex = Regex("^([d\\-])([rwxstST\\-]{9})\\s+\\d+\\s+\\S+\\s+\\S+\\s+(\\d+)\\s+\\w+\\s+\\d+\\s+[\\d:]+\\s+(.+)$")
        val entries = mutableListOf<NetworkEntry>()
        lines.forEach { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@forEach
            val m = listRegex.find(line)
            val isDir: Boolean
            val size: Long
            val name: String
            if (m != null) {
                isDir = m.groupValues[1] == "d"
                size = m.groupValues[3].toLongOrNull() ?: 0L
                name = m.groupValues[4].trim()
            } else {
                // Fallback whitespace split
                val tokens = line.split(Regex("\\s+"), limit = 9)
                if (tokens.size < 9) return@forEach
                isDir = tokens[0].startsWith("d")
                size = tokens[4].toLongOrNull() ?: 0L
                name = tokens[8].trim()
            }
            if (name == "." || name == "..") return@forEach
            if (!isDir && !isPlayableFileName(name)) return@forEach
            val childPath = if (baseDir == "/") "/$name" else "$baseDir/$name"
            val (isVid, mime) = inferMediaInfoFromFileName(name)
            entries.add(
                NetworkEntry(
                    name = name,
                    path = childPath,
                    uri = buildFtpUri(source, childPath),
                    isDirectory = isDir,
                    sizeBytes = size,
                    isVideo = isVid,
                    mimeType = mime
                )
            )
        }
        return entries.sortedWith(compareBy<NetworkEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }
}

object SmbClient {

    fun buildSmbUri(source: NetworkSourceEntity, path: String): String {
        val clean = path.trimStart('/')
        return "smb://${source.host}:${source.port}/$clean"
    }

    fun listDirectory(source: NetworkSourceEntity, path: String): Result<List<NetworkEntry>> = runCatching {
        val socket = Socket()
        socket.connect(InetSocketAddress(source.host, source.port), 6000)
        socket.soTimeout = 8000
        socket.use { sock ->
            val out = BufferedOutputStream(sock.getOutputStream())
            val input = BufferedInputStream(sock.getInputStream())

            // Send SMB2 NEGOTIATE packet (SMB2 dialects 0x0202, 0x0210)
            val negBody = buildSmb2NegotiateBody()
            val negPacket = wrapSmb2Packet(command = 0x0000, messageId = 0L, treeId = 0, sessionId = 0L, body = negBody)
            writeNetBiosPacket(out, negPacket)
            val negResp = readNetBiosPacket(input)
            if (negResp.size < 68 || !hasSmb2Magic(negResp)) {
                error("Host did not respond with SMB2")
            }

            // Anonymous / Guest SESSION_SETUP (for shares requiring NTLM auth or SMBv3 encryption, notify clearly)
            val sessBody = buildSmb2SessionSetupBody()
            val sessPacket = wrapSmb2Packet(command = 0x0001, messageId = 1L, treeId = 0, sessionId = 0L, body = sessBody)
            writeNetBiosPacket(out, sessPacket)
            val sessResp = readNetBiosPacket(input)
            val sessStatus = ByteBuffer.wrap(sessResp, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val sessionId = ByteBuffer.wrap(sessResp, 40, 8).order(ByteOrder.LITTLE_ENDIAN).long

            if (sessStatus != 0 && sessStatus != 0xC0000016.toInt()) {
                error("SMB authentication required (error 0x${sessStatus.toUInt().toString(16)}). Use guest SMB2 share or WebDAV/FTP.")
            }

            val clean = path.trim('/')
            val shareName = clean.substringBefore('/', "")
            if (shareName.isBlank()) {
                error("Enter Share Name in Base Path (e.g. /Movies or /Public) to browse SMB2 folders.")
            }
            val subDir = if (clean.contains('/')) clean.substringAfter('/').replace('/', '\\') else ""
            val treePath = "\\\\${source.host}\\$shareName"
            val treePacket = wrapSmb2Packet(
                command = 0x0003,
                messageId = 2L,
                treeId = 0,
                sessionId = sessionId,
                body = buildSmb2TreeConnectBody(treePath)
            )
            writeNetBiosPacket(out, treePacket)
            val treeResp = readNetBiosPacket(input)
            val treeStatus = ByteBuffer.wrap(treeResp, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val treeId = ByteBuffer.wrap(treeResp, 36, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (treeStatus != 0) {
                error("Cannot connect to SMB share \"$shareName\" (code 0x${treeStatus.toUInt().toString(16)}).")
            }

            // CREATE (open directory)
            val createPacket = wrapSmb2Packet(
                command = 0x0005,
                messageId = 3L,
                treeId = treeId,
                sessionId = sessionId,
                body = buildSmb2CreateDirBody(subDir)
            )
            writeNetBiosPacket(out, createPacket)
            val createResp = readNetBiosPacket(input)
            val createStatus = ByteBuffer.wrap(createResp, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (createStatus != 0 || createResp.size < 64 + 80) {
                error("Cannot open SMB directory (code 0x${createStatus.toUInt().toString(16)}).")
            }
            val fileId = createResp.copyOfRange(64 + 64, 64 + 80)

            // QUERY_DIRECTORY (FileBothDirectoryInformation = 0x03)
            val qdPacket = wrapSmb2Packet(
                command = 0x000E,
                messageId = 4L,
                treeId = treeId,
                sessionId = sessionId,
                body = buildSmb2QueryDirBody(fileId)
            )
            writeNetBiosPacket(out, qdPacket)
            val qdResp = readNetBiosPacket(input)
            val qdStatus = ByteBuffer.wrap(qdResp, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (qdStatus != 0 || qdResp.size < 72) {
                return@use emptyList<NetworkEntry>()
            }
            val outBufOffset = ByteBuffer.wrap(qdResp, 64 + 2, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
            val outBufLen = ByteBuffer.wrap(qdResp, 64 + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            parseSmb2DirectoryEntries(qdResp, outBufOffset, outBufLen, source, path)
        }
    }

    private fun parseSmb2DirectoryEntries(
        packet: ByteArray,
        offset: Int,
        len: Int,
        source: NetworkSourceEntity,
        currentPath: String
    ): List<NetworkEntry> {
        if (offset < 64 || offset + len > packet.size) return emptyList()
        val entries = mutableListOf<NetworkEntry>()
        var cursor = offset
        val limit = offset + len
        while (cursor + 94 <= limit) {
            val buf = ByteBuffer.wrap(packet, cursor, limit - cursor).order(ByteOrder.LITTLE_ENDIAN)
            val nextEntryOffset = buf.getInt(0)
            val endOfFile = buf.getLong(40)
            val attrs = buf.getInt(56)
            val nameLen = buf.getInt(60)
            val nameStart = cursor + 94
            if (nameLen > 0 && nameStart + nameLen <= limit) {
                val name = String(packet, nameStart, nameLen, Charsets.UTF_16LE)
                val isDir = (attrs and 0x10) != 0
                if (name != "." && name != ".." && (isDir || isPlayableFileName(name))) {
                    val base = "/" + currentPath.trim('/')
                    val fullPath = if (base == "/") "/$name" else "$base/$name"
                    val (isVid, mime) = inferMediaInfoFromFileName(name)
                    entries.add(
                        NetworkEntry(
                            name = name,
                            path = fullPath,
                            uri = buildSmbUri(source, fullPath),
                            isDirectory = isDir,
                            sizeBytes = endOfFile.coerceAtLeast(0L),
                            isVideo = isVid,
                            mimeType = mime
                        )
                    )
                }
            }
            if (nextEntryOffset <= 0) break
            cursor += nextEntryOffset
        }
        return entries.sortedWith(compareBy<NetworkEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    private fun hasSmb2Magic(pkt: ByteArray): Boolean =
        pkt.size >= 4 && pkt[0] == 0xFE.toByte() && pkt[1] == 'S'.code.toByte() &&
            pkt[2] == 'M'.code.toByte() && pkt[3] == 'B'.code.toByte()

    private fun writeNetBiosPacket(out: OutputStream, payload: ByteArray) {
        val hdr = ByteArray(4)
        hdr[0] = 0
        hdr[1] = ((payload.size ushr 16) and 0xFF).toByte()
        hdr[2] = ((payload.size ushr 8) and 0xFF).toByte()
        hdr[3] = (payload.size and 0xFF).toByte()
        out.write(hdr)
        out.write(payload)
        out.flush()
    }

    private fun readNetBiosPacket(input: InputStream): ByteArray {
        val hdr = ByteArray(4)
        var got = 0
        while (got < 4) {
            val r = input.read(hdr, got, 4 - got)
            if (r < 0) throw EOFException("SMB EOF")
            got += r
        }
        val len = ((hdr[1].toInt() and 0xFF) shl 16) or ((hdr[2].toInt() and 0xFF) shl 8) or (hdr[3].toInt() and 0xFF)
        if (len <= 0 || len > 16 * 1024 * 1024) throw EOFException("Invalid SMB length: $len")
        val body = ByteArray(len)
        var read = 0
        while (read < len) {
            val r = input.read(body, read, len - read)
            if (r < 0) throw EOFException("SMB body EOF")
            read += r
        }
        return body
    }

    private fun wrapSmb2Packet(
        command: Int,
        messageId: Long,
        treeId: Int,
        sessionId: Long,
        body: ByteArray
    ): ByteArray {
        val pkt = ByteBuffer.allocate(64 + body.size).order(ByteOrder.LITTLE_ENDIAN)
        pkt.put(0xFE.toByte()); pkt.put('S'.code.toByte()); pkt.put('M'.code.toByte()); pkt.put('B'.code.toByte())
        pkt.putShort(64) // StructureSize
        pkt.putShort(1)  // CreditCharge
        pkt.putInt(0)    // Status
        pkt.putShort(command.toShort())
        pkt.putShort(1)  // CreditRequest
        pkt.putInt(0)    // Flags
        pkt.putInt(0)    // NextCommand
        pkt.putLong(messageId)
        pkt.putInt(0)    // Reserved
        pkt.putInt(treeId)
        pkt.putLong(sessionId)
        pkt.put(ByteArray(16)) // Signature
        pkt.put(body)
        return pkt.array()
    }

    private fun buildSmb2NegotiateBody(): ByteArray {
        val buf = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(36) // StructureSize
        buf.putShort(2)  // DialectCount
        buf.putShort(1)  // SecurityMode: signing enabled
        buf.putShort(0)
        buf.putInt(0)    // Capabilities
        buf.put(ByteArray(16)) // ClientGuid
        buf.putLong(0L)
        buf.putShort(0x0202)
        buf.putShort(0x0210)
        return buf.array()
    }

    private fun buildSmb2SessionSetupBody(): ByteArray {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(25) // StructureSize
        buf.put(0)       // Flags
        buf.put(1)       // SecurityMode
        buf.putInt(0)    // Capabilities
        buf.putInt(0)    // Channel
        buf.putShort(88) // SecurityBufferOffset
        buf.putShort(0)  // SecurityBufferLength
        buf.putLong(0L)  // PreviousSessionId
        return buf.array()
    }

    private fun buildSmb2TreeConnectBody(uncPath: String): ByteArray {
        val pathBytes = uncPath.toByteArray(Charsets.UTF_16LE)
        val buf = ByteBuffer.allocate(8 + pathBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(9)  // StructureSize
        buf.putShort(0)
        buf.putShort((64 + 8).toShort())
        buf.putShort(pathBytes.size.toShort())
        buf.put(pathBytes)
        return buf.array()
    }

    private fun buildSmb2CreateDirBody(path: String): ByteArray {
        val nameBytes = path.toByteArray(Charsets.UTF_16LE)
        val paddedName = if (nameBytes.isEmpty()) ByteArray(2) else nameBytes
        val buf = ByteBuffer.allocate(56 + paddedName.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(57) // StructureSize
        buf.put(0)
        buf.put(0)       // RequestedOplockLevel
        buf.putInt(2)    // ImpersonationLevel: Impersonation
        buf.putLong(0L)
        buf.putLong(0L)
        buf.putInt(0x00100081) // DesiredAccess: LIST_DIRECTORY | SYNCHRONIZE | READ_ATTR
        buf.putInt(0x10)       // FileAttributes: DIRECTORY
        buf.putInt(0x07)       // ShareAccess: R/W/D
        buf.putInt(1)          // CreateDisposition: FILE_OPEN
        buf.putInt(0x01)       // CreateOptions: DIRECTORY_FILE
        buf.putShort((64 + 56).toShort())
        buf.putShort(nameBytes.size.toShort())
        buf.putInt(0)
        buf.putInt(0)
        buf.put(paddedName)
        return buf.array()
    }

    private fun buildSmb2QueryDirBody(fileId: ByteArray): ByteArray {
        val pattern = "*".toByteArray(Charsets.UTF_16LE)
        val buf = ByteBuffer.allocate(32 + pattern.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(33) // StructureSize
        buf.put(0x03)    // FileBothDirectoryInformation
        buf.put(0x01)    // RESTART_SCANS
        buf.putInt(0)    // FileIndex
        buf.put(fileId)
        buf.putShort((64 + 32).toShort())
        buf.putShort(pattern.size.toShort())
        buf.putInt(65536) // OutputBufferLength
        buf.put(pattern)
        return buf.array()
    }

    private fun buildSmb2CreateFileBody(path: String): ByteArray {
        val nameBytes = path.toByteArray(Charsets.UTF_16LE)
        val paddedName = if (nameBytes.isEmpty()) ByteArray(2) else nameBytes
        val buf = ByteBuffer.allocate(56 + paddedName.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(57)
        buf.put(0)
        buf.put(0)
        buf.putInt(2)
        buf.putLong(0L)
        buf.putLong(0L)
        buf.putInt(0x00120089) // FILE_READ_DATA | READ_EA | READ_ATTR | SYNCHRONIZE
        buf.putInt(0x80)       // FILE_ATTRIBUTE_NORMAL
        buf.putInt(0x01)       // FILE_SHARE_READ
        buf.putInt(1)          // FILE_OPEN
        buf.putInt(0x40)       // FILE_NON_DIRECTORY_FILE
        buf.putShort((64 + 56).toShort())
        buf.putShort(nameBytes.size.toShort())
        buf.putInt(0)
        buf.putInt(0)
        buf.put(paddedName)
        return buf.array()
    }

    private fun buildSmb2ReadBody(fileId: ByteArray, offset: Long, length: Int): ByteArray {
        val buf = ByteBuffer.allocate(49).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(49)
        buf.put(0)
        buf.put(0)
        buf.putInt(length)
        buf.putLong(offset)
        buf.put(fileId)
        buf.putInt(0) // MinimumCount
        buf.putInt(0) // Channel
        buf.putInt(0) // RemainingBytes
        buf.putShort(0) // ReadChannelInfoOffset
        buf.putShort(0) // ReadChannelInfoLength
        buf.put(0)
        return buf.array()
    }

    fun openFileStream(smbUrl: String, startOffset: Long): Pair<Long, InputStream>? = runCatching {
        val uri = URI(smbUrl)
        val host = uri.host ?: return@runCatching null
        val port = if (uri.port > 0) uri.port else 445
        val clean = (uri.path ?: "").trim('/')
        val shareName = clean.substringBefore('/', "")
        val relFile = clean.substringAfter('/', "").replace('/', '\\')
        if (shareName.isBlank() || relFile.isBlank()) return@runCatching null

        val socket = Socket()
        socket.connect(InetSocketAddress(host, port), 6000)
        socket.soTimeout = 12000
        val out = BufferedOutputStream(socket.getOutputStream())
        val input = BufferedInputStream(socket.getInputStream())

        writeNetBiosPacket(out, wrapSmb2Packet(0x0000, 0L, 0, 0L, buildSmb2NegotiateBody()))
        readNetBiosPacket(input)

        writeNetBiosPacket(out, wrapSmb2Packet(0x0001, 1L, 0, 0L, buildSmb2SessionSetupBody()))
        val sessResp = readNetBiosPacket(input)
        val sessionId = ByteBuffer.wrap(sessResp, 40, 8).order(ByteOrder.LITTLE_ENDIAN).long

        writeNetBiosPacket(out, wrapSmb2Packet(0x0003, 2L, 0, sessionId, buildSmb2TreeConnectBody("\\\\$host\\$shareName")))
        val treeResp = readNetBiosPacket(input)
        val treeId = ByteBuffer.wrap(treeResp, 36, 4).order(ByteOrder.LITTLE_ENDIAN).int

        writeNetBiosPacket(out, wrapSmb2Packet(0x0005, 3L, treeId, sessionId, buildSmb2CreateFileBody(relFile)))
        val createResp = readNetBiosPacket(input)
        val createStatus = ByteBuffer.wrap(createResp, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
        if (createStatus != 0 || createResp.size < 64 + 80) {
            runCatching { socket.close() }
            return@runCatching null
        }
        val fileSize = ByteBuffer.wrap(createResp, 64 + 48, 8).order(ByteOrder.LITTLE_ENDIAN).long.coerceAtLeast(0L)
        val fileId = createResp.copyOfRange(64 + 64, 64 + 80)

        var msgId = 4L
        var fileOffset = startOffset.coerceAtLeast(0L)
        val smbStream = object : InputStream() {
            private var chunk = ByteArray(0)
            private var chunkPos = 0

            override fun read(): Int {
                val b = ByteArray(1)
                val r = read(b, 0, 1)
                return if (r <= 0) -1 else (b[0].toInt() and 0xFF)
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (chunkPos >= chunk.size) {
                    if (fileSize > 0L && fileOffset >= fileSize) return -1
                    val toAsk = minOf(65536L, if (fileSize > 0L) fileSize - fileOffset else 65536L).toInt().coerceAtLeast(1)
                    writeNetBiosPacket(out, wrapSmb2Packet(0x0008, msgId++, treeId, sessionId, buildSmb2ReadBody(fileId, fileOffset, toAsk)))
                    val readResp = readNetBiosPacket(input)
                    val status = ByteBuffer.wrap(readResp, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
                    if (status == 0xC0000011.toInt() || status != 0) return -1 // STATUS_END_OF_FILE
                    val dataOffset = readResp[64 + 2].toInt() and 0xFF
                    val dataLen = ByteBuffer.wrap(readResp, 64 + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                    if (dataLen <= 0 || dataOffset + dataLen > readResp.size) return -1
                    chunk = readResp.copyOfRange(dataOffset, dataOffset + dataLen)
                    chunkPos = 0
                    fileOffset += dataLen
                }
                val avail = chunk.size - chunkPos
                val copyLen = minOf(len, avail)
                System.arraycopy(chunk, chunkPos, b, off, copyLen)
                chunkPos += copyLen
                return copyLen
            }

            override fun close() {
                runCatching { socket.close() }
            }
        }
        fileSize to smbStream
    }.getOrNull()
}
