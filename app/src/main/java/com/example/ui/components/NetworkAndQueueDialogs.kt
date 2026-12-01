package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.NetworkSourceEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.model.CastDeviceInfo
import com.example.data.model.CastDeviceKind
import com.example.data.model.MediaItemModel
import com.example.data.model.NetworkEntry
import com.example.data.model.NetworkProtocol
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.network.DiscoveredLanHost
import com.example.ui.theme.LocalPixashColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoQueueBottomSheet(
    queue: List<MediaItemModel>,
    currentIndex: Int,
    onJumpToIndex: (Int) -> Unit,
    onReorder: (Int, Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onDismiss: () -> Unit,
    useVideoOverlayPanel: Boolean = false
) {
    val rowHeightPx = with(LocalDensity.current) { 70.dp.toPx() }

    @Composable
    fun QueueBody(showHeader: Boolean) {
        val glass = LocalPixashColors.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            if (showHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = glass.accentGlow)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Video Queue",
                            style = MaterialTheme.typography.headlineSmall,
                            color = glass.textPrimary
                        )
                        Text(
                            text = "${queue.size} videos • Drag handle to reorder",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    if (queue.size > 1) {
                        TextButton(onClick = onClearQueue) {
                            Text("Clear", color = glass.secondaryAccentGlow)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (queue.isEmpty()) {
                Text(
                    text = "No videos in queue. Use the 3-dot menu on any video to Play Next or Add to Queue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { idx, item -> "${item.uri}_$idx" },
                        contentType = { _, _ -> "video_queue_row" }
                    ) { index, item ->
                        val isCurrent = index == currentIndex
                        var dragAccum by remember(queue.size, index) { mutableFloatStateOf(0f) }

                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_queue_item_$index"),
                            shape = RoundedCornerShape(16.dp),
                            glowAccent = isCurrent,
                            onClick = { onJumpToIndex(index) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Drag to reorder",
                                    tint = glass.textSecondary,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .padding(4.dp)
                                        .pointerInput(index, queue.size) {
                                            var curIdx = index
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    curIdx = index
                                                    dragAccum = 0f
                                                },
                                                onVerticalDrag = { _, dragAmount ->
                                                    dragAccum += dragAmount
                                                    if (dragAccum > rowHeightPx && curIdx < queue.lastIndex) {
                                                        onReorder(curIdx, curIdx + 1)
                                                        curIdx++
                                                        dragAccum -= rowHeightPx
                                                    } else if (dragAccum < -rowHeightPx && curIdx > 0) {
                                                        onReorder(curIdx, curIdx - 1)
                                                        curIdx--
                                                        dragAccum += rowHeightPx
                                                    }
                                                }
                                            )
                                        }
                                )

                                Spacer(Modifier.width(6.dp))

                                MediaArtworkThumb(
                                    uri = item.albumArtUri,
                                    mediaId = item.id,
                                    isVideo = true,
                                    contentDescription = item.title,
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 10.dp
                                )

                                Spacer(Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCurrent) glass.accentGlow else glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isCurrent) "Playing now • ${formatDuration(item.durationMs)}"
                                        else formatDuration(item.durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCurrent) glass.accentGlow else glass.textSecondary,
                                        maxLines = 1
                                    )
                                }

                                IconButton(
                                    onClick = { if (index > 0) onReorder(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Move up",
                                        tint = if (index > 0) glass.textSecondary else glass.textSecondary.copy(alpha = 0.25f)
                                    )
                                }
                                IconButton(
                                    onClick = { if (index < queue.lastIndex) onReorder(index, index + 1) },
                                    enabled = index < queue.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Move down",
                                        tint = if (index < queue.lastIndex) glass.textSecondary else glass.textSecondary.copy(alpha = 0.25f)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveAt(index) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove from queue",
                                        tint = glass.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (useVideoOverlayPanel) {
        VideoPlayerOverlayPanel(
            title = "Video Queue (${queue.size})",
            headerIcon = Icons.Rounded.QueueMusic,
            headerAction = {
                if (queue.size > 1) {
                    val glass = LocalPixashColors.current
                    TextButton(onClick = onClearQueue) {
                        Text("Clear", color = glass.secondaryAccentGlow)
                    }
                }
            },
            onDismiss = onDismiss,
            testTag = "video_queue_sheet"
        ) {
            QueueBody(showHeader = false)
        }
    } else {
        LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
            QueueBody(showHeader = true)
        }
    }
}

@Composable
fun HistoryDialog(
    history: List<PlaybackHistoryEntity>,
    onPlayHistoryItem: (PlaybackHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
                .testTag("history_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Playback History",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (history.isNotEmpty()) {
                    IconButton(onClick = onClearHistory) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear history",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (history.isEmpty()) {
                Text(
                    text = "Nothing played yet. Songs and videos you play appear here with resume positions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = history,
                        key = { it.mediaUri },
                        contentType = { "history_row" }
                    ) { entry ->
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            onClick = {
                                onDismiss()
                                onPlayHistoryItem(entry)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MediaArtworkThumb(
                                    uri = entry.albumArtUri,
                                    mediaId = entry.mediaId,
                                    isVideo = entry.isVideo,
                                    contentDescription = entry.title,
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 10.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(if (entry.isVideo) "Video" else "Audio")
                                            if (entry.lastPositionMs > 0L) {
                                                append(" • Resume ${formatDuration(entry.lastPositionMs)}")
                                            }
                                            if (entry.durationMs > 0L) {
                                                append(" / ${formatDuration(entry.durationMs)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.accentGlow,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = glass.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LiquidGlassPill(
                    selected = true,
                    onClick = onDismiss,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.onSelectedContainer,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CastDeviceDialog(
    devices: List<CastDeviceInfo>,
    isDiscovering: Boolean,
    activeDeviceName: String?,
    onRefresh: () -> Unit,
    onSelectDevice: (CastDeviceInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LaunchedEffect(Unit) {
        onRefresh()
    }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
                .testTag("cast_device_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Cast, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Cast to TV",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefresh) {
                    if (isDiscovering) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = glass.accentGlow)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan TVs", tint = glass.textPrimary)
                    }
                }
            }

            if (!activeDeviceName.isNullOrBlank()) {
                Text(
                    text = "Active: $activeDeviceName",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentGlow,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = devices,
                    key = { it.id },
                    contentType = { "cast_device_row" }
                ) { dev ->
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            onSelectDevice(dev)
                            onDismiss()
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (dev.kind) {
                                    CastDeviceKind.DLNA_UPNP -> Icons.Rounded.Tv
                                    else -> Icons.Rounded.Cast
                                },
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dev.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = dev.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LiquidGlassPill(
                    selected = true,
                    onClick = onDismiss,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.onSelectedContainer,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkStreamDialog(
    recentStreams: List<String>,
    savedSources: List<NetworkSourceEntity>,
    browsingSource: NetworkSourceEntity?,
    browsingPath: String,
    networkEntries: List<NetworkEntry>,
    isLoadingNetwork: Boolean,
    networkError: String?,
    discoveredLanHosts: List<DiscoveredLanHost>,
    isDiscoveringLan: Boolean,
    onPlayStreamUrl: (String) -> Unit,
    onRemoveRecentStream: (String) -> Unit,
    onSaveAndBrowseSource: (
        name: String,
        protocol: NetworkProtocol,
        host: String,
        port: Int,
        basePath: String,
        username: String,
        password: String,
        useTls: Boolean
    ) -> Unit,
    onBrowseSource: (NetworkSourceEntity, String) -> Unit,
    onCloseBrowser: () -> Unit,
    onDeleteSource: (Long) -> Unit,
    onPlayNetworkEntry: (NetworkEntry, NetworkSourceEntity?) -> Unit,
    onScanLan: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Open URL, 1 = LAN Shares

    var urlInput by remember { mutableStateOf("") }
    var selectedProtocol by remember { mutableStateOf(NetworkProtocol.SMB) }
    var serverName by remember { mutableStateOf("") }
    var serverHost by remember { mutableStateOf("") }
    var serverPort by remember { mutableStateOf("445") }
    var serverBasePath by remember { mutableStateOf("/") }
    var serverUser by remember { mutableStateOf("") }
    var serverPass by remember { mutableStateOf("") }
    var serverUseTls by remember { mutableStateOf(false) }

    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lan, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Network Stream & LAN",
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassPill(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("network_tab_url")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Link,
                            contentDescription = null,
                            tint = if (selectedTab == 0) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Stream URL",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedTab == 0) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
                LiquidGlassPill(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("network_tab_lan")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.WifiFind,
                            contentDescription = null,
                            tint = if (selectedTab == 1) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SMB / FTP / WebDAV",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedTab == 1) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (selectedTab == 0) {
                Text(
                    text = "Play HTTP, HTTPS, HLS (.m3u8), DASH (.mpd), or RTSP streams",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    label = { Text("https://... or rtsp://...") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("network_url_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("http://", "https://", "rtsp://").forEach { prefix ->
                        LiquidGlassPill(
                            selected = urlInput.startsWith(prefix, ignoreCase = true),
                            onClick = {
                                if (!urlInput.startsWith(prefix, ignoreCase = true)) {
                                    urlInput = prefix + urlInput.removePrefix("http://").removePrefix("https://").removePrefix("rtsp://")
                                }
                            },
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = prefix,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val canPlayUrl = urlInput.trim().length > 6
                LiquidGlassPill(
                    selected = canPlayUrl,
                    onClick = {
                        val trimmed = urlInput.trim()
                        if (trimmed.length > 6) {
                            onPlayStreamUrl(trimmed)
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("play_network_url_btn")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (canPlayUrl) glass.onSelectedContainer else glass.textSecondary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Play Stream",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canPlayUrl) glass.onSelectedContainer else glass.textSecondary
                        )
                    }
                }

                if (recentStreams.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Recent Streams",
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.accentGlow
                    )
                    Spacer(Modifier.height(8.dp))
                    recentStreams.forEach { recent ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onPlayStreamUrl(recent)
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = recent,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemoveRecentStream(recent) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = glass.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else {
                // LAN Shares / Browser
                if (browsingSource != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            val trimmed = browsingPath.trim('/')
                            if (trimmed.contains('/')) {
                                val parent = "/" + trimmed.substringBeforeLast('/')
                                onBrowseSource(browsingSource, parent)
                            } else {
                                onCloseBrowser()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up", tint = glass.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = browsingSource.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = browsingPath,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentGlow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onBrowseSource(browsingSource, browsingPath) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = glass.textPrimary)
                        }
                    }

                    HorizontalDivider(color = glass.glassOpaqueBorder.copy(alpha = 0.35f))
                    Spacer(Modifier.height(8.dp))

                    when {
                        isLoadingNetwork -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = glass.accentGlow)
                            }
                        }
                        networkError != null && networkEntries.isEmpty() -> {
                            Text(
                                text = networkError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                networkEntries.forEach { entry ->
                                    LiquidGlassSurface(
                                        shape = RoundedCornerShape(14.dp),
                                        onClick = {
                                            if (entry.isDirectory) {
                                                onBrowseSource(browsingSource, entry.path)
                                            } else {
                                                onPlayNetworkEntry(entry, browsingSource)
                                                onDismiss()
                                            }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    entry.isDirectory -> Icons.Rounded.Folder
                                                    entry.isVideo -> Icons.Rounded.VideoFile
                                                    else -> Icons.Rounded.AudioFile
                                                },
                                                contentDescription = null,
                                                tint = if (entry.isDirectory) glass.secondaryAccentGlow else glass.accentGlow
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = glass.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!entry.isDirectory && entry.sizeBytes > 0L) {
                                                    Text(
                                                        text = formatFileSize(entry.sizeBytes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = glass.textSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Saved Servers + NSD Discovery + Add Server Form
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saved Shares",
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.accentGlow,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onScanLan) {
                            if (isDiscoveringLan) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = glass.accentGlow)
                                Spacer(Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text("Scan LAN")
                        }
                    }

                    if (discoveredLanHosts.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            discoveredLanHosts.forEach { host ->
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = {
                                        selectedProtocol = host.protocol
                                        serverName = host.name
                                        serverHost = host.host
                                        serverPort = host.port.toString()
                                    },
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(
                                        text = "${host.name} (${host.protocol.label})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.accentGlow,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    savedSources.forEach { src ->
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            shape = RoundedCornerShape(14.dp),
                            onClick = { onBrowseSource(src, src.basePath) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Lan, contentDescription = null, tint = glass.accentGlow)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.name, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${src.protocol} • ${src.host}:${src.port}${src.basePath}", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onDeleteSource(src.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove server", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Connect SMB / FTP / WebDAV Server",
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NetworkProtocol.entries.forEach { proto ->
                            val sel = selectedProtocol == proto
                            LiquidGlassPill(
                                selected = sel,
                                onClick = {
                                    selectedProtocol = proto
                                    serverPort = proto.defaultPort.toString()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                            ) {
                                Text(
                                    text = proto.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sel) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = serverHost,
                            onValueChange = { serverHost = it },
                            singleLine = true,
                            label = { Text("Host / IP") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = serverPort,
                            onValueChange = { serverPort = it.filter(Char::isDigit).take(5) },
                            singleLine = true,
                            label = { Text("Port") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = serverName,
                            onValueChange = { serverName = it },
                            singleLine = true,
                            label = { Text("Label (optional)") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = serverBasePath,
                            onValueChange = { serverBasePath = it },
                            singleLine = true,
                            label = { Text(if (selectedProtocol == NetworkProtocol.SMB) "Share (/Movies)" else "Base Path (/)") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = serverUser,
                            onValueChange = { serverUser = it },
                            singleLine = true,
                            label = { Text("Username") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = serverPass,
                            onValueChange = { serverPass = it },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            label = { Text("Password") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (selectedProtocol == NetworkProtocol.WEBDAV) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Use HTTPS (TLS)", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary, modifier = Modifier.weight(1f))
                            Switch(checked = serverUseTls, onCheckedChange = { serverUseTls = it })
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    val canConnect = serverHost.isNotBlank()
                    LiquidGlassPill(
                        selected = canConnect,
                        onClick = {
                            if (canConnect) {
                                onSaveAndBrowseSource(
                                    serverName,
                                    selectedProtocol,
                                    serverHost,
                                    serverPort.toIntOrNull() ?: selectedProtocol.defaultPort,
                                    serverBasePath,
                                    serverUser,
                                    serverPass,
                                    serverUseTls
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (canConnect) glass.onSelectedContainer else glass.textSecondary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Save & Connect",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (canConnect) glass.onSelectedContainer else glass.textSecondary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}
