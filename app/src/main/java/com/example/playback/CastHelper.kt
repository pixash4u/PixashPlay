package com.example.playback

import android.content.Context
import android.content.Intent
import android.media.MediaRouter
import android.net.wifi.WifiManager
import android.provider.Settings
import android.util.Xml
import com.example.data.model.CastDeviceInfo
import com.example.data.model.CastDeviceKind
import com.example.data.model.MediaItemModel
import com.example.data.network.LocalStreamProxyServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL

object CastHelper {

    suspend fun discoverCastDevices(context: Context): List<CastDeviceInfo> = withContext(Dispatchers.IO) {
        val found = linkedMapOf<String, CastDeviceInfo>()

        // 1. Inspect Android system MediaRouter routes (Bluetooth/Cast audio & presentation displays)
        runCatching {
            val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
            if (router != null) {
                for (i in 0 until router.routeCount) {
                    val route = router.getRouteAt(i)
                    val name = route.getName(context)?.toString()?.trim().orEmpty()
                    if (name.isNotBlank() && !name.equals("Phone", ignoreCase = true) && !name.equals("Tablet", ignoreCase = true)) {
                        val desc = route.description?.toString().orEmpty().ifBlank { "System media route" }
                        found["router:$name"] = CastDeviceInfo(
                            id = "router:$name",
                            name = name,
                            subtitle = desc,
                            kind = CastDeviceKind.SYSTEM_ROUTER
                        )
                    }
                }
            }
        }

        // 2. SSDP M-SEARCH for DLNA / UPnP MediaRenderer TVs on local Wi-Fi
        val wifiMgr = runCatching {
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        }.getOrNull()
        val mLock = runCatching { wifiMgr?.createMulticastLock("pixash_ssdp")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()

        try {
            val locations = linkedSetOf<String>()
            val searchPayload = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 2\r\n" +
                    "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
                ).toByteArray(Charsets.UTF_8)

            DatagramSocket().use { sock ->
                sock.soTimeout = 1600
                val group = InetAddress.getByName("239.255.255.250")
                sock.send(DatagramPacket(searchPayload, searchPayload.size, group, 1900))
                val buf = ByteArray(2048)
                val deadline = System.currentTimeMillis() + 1800L
                while (System.currentTimeMillis() < deadline) {
                    val pkt = DatagramPacket(buf, buf.size)
                    val got = runCatching {
                        sock.receive(pkt)
                        true
                    }.getOrDefault(false)
                    if (!got) break
                    val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val loc = text.lineSequence()
                        .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                        ?.substringAfter(':')
                        ?.trim()
                    if (!loc.isNullOrBlank()) {
                        locations.add(loc)
                    }
                }
            }

            locations.forEach { locationUrl ->
                resolveDlnaDevice(locationUrl)?.let { dev ->
                    found[dev.id] = dev
                }
            }
        } finally {
            runCatching { if (mLock?.isHeld == true) mLock.release() }
        }

        // Always include quick shortcut to Android System Wireless Cast / Screen Mirroring
        found["system:wireless_cast"] = CastDeviceInfo(
            id = "system:wireless_cast",
            name = "Wireless Display / Chromecast Screen",
            subtitle = "Open Android Cast & Mirroring settings",
            kind = CastDeviceKind.WIRELESS_DISPLAY
        )

        found.values.toList()
    }

    private fun resolveDlnaDevice(locationUrl: String): CastDeviceInfo? = runCatching {
        val conn = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
        }
        val xmlBytes = conn.inputStream.use { it.readBytes() }
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var friendlyName = ""
        var inService = false
        var serviceType = ""
        var controlUrl = ""
        var avTransportControlUrl: String? = null
        var tag = ""

        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name?.lowercase().orEmpty()
                    if (tag == "service") {
                        inService = true
                        serviceType = ""
                        controlUrl = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    val t = parser.text.orEmpty().trim()
                    if (t.isNotEmpty()) {
                        when {
                            tag == "friendlyname" && friendlyName.isBlank() -> friendlyName = t
                            inService && tag == "servicetype" -> serviceType = t
                            inService && tag == "controlurl" -> controlUrl = t
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name?.lowercase() == "service") {
                        inService = false
                        if (serviceType.contains("AVTransport", ignoreCase = true) && controlUrl.isNotBlank()) {
                            avTransportControlUrl = URI(locationUrl).resolve(controlUrl).toString()
                        }
                    }
                    tag = ""
                }
            }
            ev = parser.next()
        }

        val finalControl = avTransportControlUrl ?: return null
        val host = URI(locationUrl).host ?: locationUrl
        CastDeviceInfo(
            id = "dlna:$finalControl",
            name = friendlyName.ifBlank { "Smart TV ($host)" },
            subtitle = "DLNA Renderer • $host",
            kind = CastDeviceKind.DLNA_UPNP,
            controlUrl = finalControl
        )
    }.getOrNull()

    suspend fun castMediaToDevice(
        context: Context,
        device: CastDeviceInfo,
        media: MediaItemModel?,
        proxyServer: LocalStreamProxyServer
    ): Result<String> = withContext(Dispatchers.IO) {
        when (device.kind) {
            CastDeviceKind.WIRELESS_DISPLAY, CastDeviceKind.SYSTEM_ROUTER -> {
                withContext(Dispatchers.Main) {
                    openSystemCastSettings(context)
                }
                Result.success("Opened Android Cast menu — pick your TV or Chromecast")
            }
            CastDeviceKind.DLNA_UPNP -> {
                val ctrlUrl = device.controlUrl ?: return@withContext Result.failure(IllegalStateException("Missing DLNA control URL"))
                val item = media ?: return@withContext Result.failure(IllegalStateException("Play or select a video/song to cast"))
                val playUrl = if (item.uri.startsWith("http://") || item.uri.startsWith("https://")) {
                    item.uri
                } else {
                    proxyServer.buildLanUrlForLocalMedia(item.uri, item.mimeType)
                        ?: return@withContext Result.failure(IllegalStateException("Connect to the same Wi-Fi network as your TV to cast local files."))
                }
                sendSoapAvTransport(
                    controlUrl = ctrlUrl,
                    action = "SetAVTransportURI",
                    bodyXml = """
                        <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                            <InstanceID>0</InstanceID>
                            <CurrentURI>${escapeXml(playUrl)}</CurrentURI>
                            <CurrentURIMetaData></CurrentURIMetaData>
                        </u:SetAVTransportURI>
                    """.trimIndent()
                ).getOrElse { return@withContext Result.failure(it) }

                sendSoapAvTransport(
                    controlUrl = ctrlUrl,
                    action = "Play",
                    bodyXml = """
                        <u:Play xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                            <InstanceID>0</InstanceID>
                            <Speed>1</Speed>
                        </u:Play>
                    """.trimIndent()
                ).getOrElse { return@withContext Result.failure(it) }

                Result.success("Casting \"${item.title}\" to ${device.name}")
            }
        }
    }

    private fun sendSoapAvTransport(controlUrl: String, action: String, bodyXml: String): Result<Unit> = runCatching {
        val envelope = """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                <s:Body>$bodyXml</s:Body>
            </s:Envelope>
        """.trimIndent()

        val conn = (URL(controlUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 5000
            doOutput = true
            setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            setRequestProperty("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#$action\"")
        }
        conn.outputStream.use { it.write(envelope.toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code !in 200..299) {
            error("TV returned HTTP $code for $action")
        }
    }

    fun openSystemOutputSwitcher(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val opened = runCatching {
                val mr2 = android.media.MediaRouter2.getInstance(context)
                mr2.showSystemOutputSwitcher()
            }.getOrDefault(false)
            if (opened) return true
        }
        val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(castIntent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(btIntent)
                true
            }.getOrDefault(false)
        }
    }

    fun openSystemCastSettings(context: Context) {
        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(castIntent) }.onFailure {
            val wifiDisplayIntent = Intent("android.settings.WIFI_DISPLAY_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(wifiDisplayIntent) }
        }
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
