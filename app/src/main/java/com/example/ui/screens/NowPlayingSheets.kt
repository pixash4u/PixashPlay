package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.model.LyricsTextSize
import com.example.data.model.MediaItemModel
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.repository.MediaDetailsInfo
import com.example.online.OnlinePost
import com.example.playback.EqualizerUiState
import com.example.ui.components.LiquidGlassBottomSheet
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSlider
import com.example.ui.components.MediaArtworkThumb
import com.example.ui.viewmodel.LyricsUiState
import kotlin.math.roundToInt

@Immutable
data class OnlineTrackMeta(
    val postId: String,
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val comments: List<String> = emptyList(),
    val videoVersionUrl: String? = null,
    val relatedPosts: List<OnlinePost> = emptyList()
)

enum class NowPlayingSheetTab(val label: String) {
    UP_NEXT("UP NEXT"),
    LYRICS("LYRICS"),
    RELATED("RELATED")
}

val DefaultNowPlayingBackdropColor = Color(0xFF141110)

/**
 * Mixes a Palette-extracted RGB color into near-black (~8%–12% HSL lightness,
 * ~30%–40% saturation for chromatic artwork; keeps neutral grays unsaturated)
 * so white typography and subtle translucent controls always read crisply.
 */
fun darkenForNowPlayingBackdrop(rgb: Int): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rgb, hsl)
    hsl[1] = if (hsl[1] < 0.08f) hsl[1].coerceAtMost(0.08f) else hsl[1].coerceIn(0.30f, 0.40f)
    hsl[2] = hsl[2].coerceIn(0.08f, 0.12f)
    val darkened = ColorUtils.HSLToColor(hsl)
    return Color(
        red = AndroidColor.red(darkened),
        green = AndroidColor.green(darkened),
        blue = AndroidColor.blue(darkened),
        alpha = 255
    )
}

@Composable
internal fun NowPlayingQueueOverlay(
    visible: Boolean,
    initialTab: NowPlayingSheetTab,
    currentItem: MediaItemModel,
    isPlaying: Boolean,
    queue: List<MediaItemModel>,
    currentIndex: Int,
    sourceLabel: String,
    backdropColor: Color,
    lyricsState: LyricsUiState,
    relatedTracks: List<MediaItemModel>,
    relatedOnlinePosts: List<OnlinePost>,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItemAt: (Int) -> Unit,
    onShuffleQueue: () -> Unit,
    onClearQueue: () -> Unit,
    onSelectRelatedTrack: (MediaItemModel) -> Unit,
    onSelectRelatedOnlinePost: (OnlinePost) -> Unit,
    onSeekToLine: (Long) -> Unit,
    onPickLyricsFile: () -> Unit,
    onLinkLyricsFolder: () -> Unit,
    onRescanLyrics: () -> Unit,
    onAdjustLyricSync: (Long) -> Unit,
    onResetLyricSync: () -> Unit,
    onSetLyricsTextSize: (LyricsTextSize) -> Unit
) {
    var selectedTab by remember(initialTab, visible) { mutableStateOf(initialTab) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        val lowerTint = remember(backdropColor) {
            Color(
                red = (backdropColor.red * 0.55f).coerceAtLeast(0.03f),
                green = (backdropColor.green * 0.55f).coerceAtLeast(0.03f),
                blue = (backdropColor.blue * 0.55f).coerceAtLeast(0.04f),
                alpha = 1f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragOffsetY.roundToInt().coerceAtLeast(0)) }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(backdropColor, lowerTint)
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("now_playing_queue_sheet")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Drag handle + swipe-down gesture zone + mini song bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetY > 140f) {
                                        dragOffsetY = 0f
                                        onDismiss()
                                    } else {
                                        dragOffsetY = 0f
                                    }
                                },
                                onDragCancel = { dragOffsetY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0f || dragOffsetY > 0f) {
                                        dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                                    }
                                }
                            )
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                    }

                    // Mini song bar at top of sheet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaArtworkThumb(
                            uri = currentItem.albumArtUri,
                            mediaId = currentItem.id,
                            isVideo = false,
                            contentDescription = currentItem.title,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 8.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentItem.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentItem.artist.ifBlank { "Unknown Artist" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.testTag("sheet_mini_play_pause")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("sheet_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // 3 Tabs: UP NEXT | LYRICS | RELATED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NowPlayingSheetTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedTab = tab }
                                .padding(top = 12.dp)
                                .testTag("sheet_tab_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 0.6.sp
                                ),
                                color = if (active) Color.White else Color.White.copy(alpha = 0.56f),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (active) Color.White else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                // Tab content
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "np_sheet_tab_content",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        NowPlayingSheetTab.UP_NEXT -> UpNextQueueTabContent(
                            queue = queue,
                            currentIndex = currentIndex,
                            sourceLabel = sourceLabel,
                            onSkipToIndex = onSkipToQueueIndex,
                            onMoveItem = onMoveQueueItem,
                            onRemoveItemAt = onRemoveQueueItemAt,
                            onShuffleQueue = onShuffleQueue,
                            onClearQueue = onClearQueue
                        )

                        NowPlayingSheetTab.LYRICS -> NowPlayingLyricsView(
                            lyricsState = lyricsState,
                            onSeekToLine = onSeekToLine,
                            onPickLyricsFile = onPickLyricsFile,
                            onLinkLyricsFolder = onLinkLyricsFolder,
                            onRescanLyrics = onRescanLyrics,
                            onAdjustSync = onAdjustLyricSync,
                            onResetSync = onResetLyricSync,
                            onSetTextSize = onSetLyricsTextSize
                        )

                        NowPlayingSheetTab.RELATED -> RelatedTracksTabContent(
                            tracks = relatedTracks,
                            onlinePosts = relatedOnlinePosts,
                            onSelectTrack = onSelectRelatedTrack,
                            onSelectOnlinePost = onSelectRelatedOnlinePost
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpNextQueueTabContent(
    queue: List<MediaItemModel>,
    currentIndex: Int,
    sourceLabel: String,
    onSkipToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItemAt: (Int) -> Unit,
    onShuffleQueue: () -> Unit,
    onClearQueue: () -> Unit
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 64.dp.toPx() }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Playing from header + Shuffle & Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Playing from",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.56f)
                )
                Text(
                    text = sourceLabel.ifBlank { "Queue" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onShuffleQueue,
                enabled = queue.size > 2,
                modifier = Modifier.testTag("queue_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle queue",
                    tint = if (queue.size > 2) Color.White else Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Shuffle",
                    color = if (queue.size > 2) Color.White else Color.White.copy(alpha = 0.35f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            TextButton(
                onClick = onClearQueue,
                enabled = queue.size > 1,
                modifier = Modifier.testTag("queue_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ClearAll,
                    contentDescription = "Clear queue",
                    tint = if (queue.size > 1) Color.White else Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Clear",
                    color = if (queue.size > 1) Color.White else Color.White.copy(alpha = 0.35f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (queue.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Queue is empty",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(
                    items = queue,
                    key = { idx, item -> "${idx}_${item.uri}" }
                ) { index, track ->
                    val isCurrent = index == currentIndex
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                                if (queue.size > 1) {
                                    onRemoveItemAt(index)
                                    true
                                } else {
                                    false
                                }
                            } else {
                                false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = !isCurrent && queue.size > 1,
                        enableDismissFromEndToStart = !isCurrent && queue.size > 1,
                        backgroundContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF7F1D1D).copy(alpha = 0.7f))
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove from queue",
                                    tint = Color.White
                                )
                            }
                        }
                    ) {
                        val isDragging = draggingIndex == index
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragAccumY
                                        alpha = 0.92f
                                        shadowElevation = 8f
                                    }
                                }
                                .background(
                                    if (isCurrent) Color.White.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable { onSkipToIndex(index) }
                                .padding(start = 16.dp, end = 8.dp)
                                .testTag("queue_item_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MediaArtworkThumb(
                                uri = track.albumArtUri,
                                mediaId = track.id,
                                isVideo = false,
                                contentDescription = track.title,
                                modifier = Modifier.size(44.dp),
                                cornerRadius = 8.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist.ifBlank { "Unknown Artist" }} • ${track.formattedDuration}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = if (isCurrent) 0.85f else 0.6f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            // Drag handle to reorder
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .pointerInput(index, queue.size) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingIndex = index
                                                dragAccumY = 0f
                                            },
                                            onDragEnd = {
                                                draggingIndex = -1
                                                dragAccumY = 0f
                                            },
                                            onDragCancel = {
                                                draggingIndex = -1
                                                dragAccumY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumY += dragAmount.y
                                                if (dragAccumY > rowHeightPx * 0.7f && draggingIndex in 0 until queue.lastIndex) {
                                                    val nextIdx = draggingIndex + 1
                                                    onMoveItem(draggingIndex, nextIdx)
                                                    draggingIndex = nextIdx
                                                    dragAccumY -= rowHeightPx
                                                } else if (dragAccumY < -rowHeightPx * 0.7f && draggingIndex > 0) {
                                                    val prevIdx = draggingIndex - 1
                                                    onMoveItem(draggingIndex, prevIdx)
                                                    draggingIndex = prevIdx
                                                    dragAccumY += rowHeightPx
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Reorder track",
                                    tint = Color.White.copy(alpha = 0.55f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NowPlayingLyricsView(
    lyricsState: LyricsUiState,
    onSeekToLine: (Long) -> Unit,
    onPickLyricsFile: () -> Unit,
    onLinkLyricsFolder: () -> Unit,
    onRescanLyrics: () -> Unit,
    onAdjustSync: (Long) -> Unit,
    onResetSync: () -> Unit,
    onSetTextSize: (LyricsTextSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val parsed = lyricsState.parsedLrc
    val listState = rememberLazyListState()
    val textSize = lyricsState.lyricsTextSize

    LaunchedEffect(lyricsState.activeLineIndex, parsed?.isSynced) {
        val activeIdx = lyricsState.activeLineIndex
        if (parsed?.isSynced == true && activeIdx >= 0 && activeIdx < parsed.lines.size) {
            listState.animateScrollToItem(
                index = (activeIdx - 2).coerceAtLeast(0)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("now_playing_lyrics_view")
    ) {
        // Toolbar: source label, text size chips, copy / rescan
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = parsed?.sourceName ?: "Lyrics",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            LyricsTextSize.entries.forEach { sizeOption ->
                val selected = sizeOption == textSize
                val label = when (sizeOption) {
                    LyricsTextSize.SMALL -> "S"
                    LyricsTextSize.MEDIUM -> "M"
                    LyricsTextSize.LARGE -> "L"
                }
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) Color.White.copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .clickable { onSetTextSize(sizeOption) }
                        .testTag("lyrics_size_${sizeOption.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            if (parsed != null && !parsed.isSynced && !parsed.plainText.isNullOrBlank()) {
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Lyrics", parsed.plainText))
                        Toast.makeText(context, "Lyrics copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("lyrics_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            IconButton(
                onClick = onRescanLyrics,
                modifier = Modifier.testTag("lyrics_rescan_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Rescan lyrics",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Sync adjustment row when synced lyrics are loaded
        if (parsed?.isSynced == true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Sync: ${String.format("%.1f", lyricsState.syncDelayMs / 1000f)}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { onAdjustSync(-500L) }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Delay -0.5s", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("0.5s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
                if (lyricsState.syncDelayMs != 0L) {
                    TextButton(onClick = onResetSync) {
                        Text("Reset", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                TextButton(onClick = { onAdjustSync(500L) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Delay +0.5s", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("0.5s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                lyricsState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                parsed == null || !parsed.hasLyrics -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No lyrics found",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Load a local .lrc or .txt lyrics file, link a lyrics folder, or enable online lyrics lookup in Settings > Songs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.68f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onPickLyricsFile,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF111113)
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lyrics_load_file_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Load lyrics file", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onLinkLyricsFolder,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Link lyrics folder", color = Color.White)
                        }
                    }
                }

                parsed.isSynced -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 72.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = parsed.lines,
                            key = { idx, line -> "${idx}_${line.timestampMs}" }
                        ) { index, line ->
                            val isActive = index == lyricsState.activeLineIndex
                            val isPast = lyricsState.activeLineIndex >= 0 && index < lyricsState.activeLineIndex
                            val color by animateColorAsState(
                                targetValue = when {
                                    isActive -> Color.White
                                    isPast -> Color.White.copy(alpha = 0.42f)
                                    else -> Color.White.copy(alpha = 0.62f)
                                },
                                animationSpec = tween(220),
                                label = "lyric_line_color"
                            )
                            Text(
                                text = line.text.ifBlank { "♪" },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (isActive) textSize.activeSp.sp else textSize.lineSp.sp,
                                    lineHeight = (if (isActive) textSize.activeSp * 1.32f else textSize.lineSp * 1.35f).sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = color,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSeekToLine(line.timestampMs) }
                                    .padding(vertical = 4.dp, horizontal = 6.dp)
                                    .testTag("lyric_line_$index")
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 12.dp, bottom = 64.dp)
                    ) {
                        Text(
                            text = parsed.plainText.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = textSize.lineSp.sp,
                                lineHeight = (textSize.lineSp * 1.55f).sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NowPlayingLyricsFullSheet(
    visible: Boolean,
    backdropColor: Color,
    lyricsState: LyricsUiState,
    onDismiss: () -> Unit,
    onSeekToLine: (Long) -> Unit,
    onPickLyricsFile: () -> Unit,
    onLinkLyricsFolder: () -> Unit,
    onRescanLyrics: () -> Unit,
    onAdjustSync: (Long) -> Unit,
    onResetSync: () -> Unit,
    onSetTextSize: (LyricsTextSize) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(240)) { it } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(22f)
    ) {
        val lowerTint = remember(backdropColor) {
            Color(
                red = (backdropColor.red * 0.55f).coerceAtLeast(0.03f),
                green = (backdropColor.green * 0.55f).coerceAtLeast(0.03f),
                blue = (backdropColor.blue * 0.55f).coerceAtLeast(0.04f),
                alpha = 1f
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(backdropColor, lowerTint)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("now_playing_lyrics_fullscreen")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close lyrics", tint = Color.White)
                }
                Text(
                    text = "Lyrics",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
            }
            NowPlayingLyricsView(
                lyricsState = lyricsState,
                onSeekToLine = onSeekToLine,
                onPickLyricsFile = onPickLyricsFile,
                onLinkLyricsFolder = onLinkLyricsFolder,
                onRescanLyrics = onRescanLyrics,
                onAdjustSync = onAdjustSync,
                onResetSync = onResetSync,
                onSetTextSize = onSetTextSize,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RelatedTracksTabContent(
    tracks: List<MediaItemModel>,
    onlinePosts: List<OnlinePost>,
    onSelectTrack: (MediaItemModel) -> Unit,
    onSelectOnlinePost: (OnlinePost) -> Unit
) {
    if (onlinePosts.isNotEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            itemsIndexed(onlinePosts, key = { idx, p -> "post_${idx}_${p.id}" }) { _, post ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectOnlinePost(post) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = post.displayPosterLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        return
    }

    if (tracks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No related songs found",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
    ) {
        itemsIndexed(tracks, key = { idx, t -> "rel_${idx}_${t.uri}" }) { _, track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectTrack(track) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaArtworkThumb(
                    uri = track.albumArtUri,
                    mediaId = track.id,
                    isVideo = false,
                    contentDescription = track.title,
                    modifier = Modifier.size(46.dp),
                    cornerRadius = 8.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist.ifBlank { "Unknown Artist" }} • ${track.formattedDuration}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingCommentsSheet(
    meta: OnlineTrackMeta,
    onDismiss: () -> Unit
) {
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Comments (${meta.commentCount})",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (meta.comments.isEmpty()) {
                Text(
                    text = "No comments yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                meta.comments.forEach { comment ->
                    Text(
                        text = comment,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.playback_speed),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                speeds.forEach { spd ->
                    val selected = kotlin.math.abs(currentSpeed - spd) < 0.01f
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
                            .clickable {
                                onSelectSpeed(spd)
                                onDismiss()
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${spd}x",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) Color(0xFF111113) else Color.White
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingEqualizerSheet(
    state: EqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.equalizer),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = state.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Color.White,
                        checkedThumbColor = Color(0xFF111113)
                    )
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(
                    items = state.presets,
                    key = { idx, name -> "${idx}_$name" }
                ) { index, name ->
                    val selected = index == state.selectedPresetIndex
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onSelectPreset(index) },
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color(0xFF111113) else Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            state.bandLevelsMb.forEachIndexed { idx, level ->
                val freq = state.bandCenterFreqHz.getOrElse(idx) { 1000 }
                val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = freqLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.width(58.dp)
                    )
                    LiquidGlassSlider(
                        value = level.toFloat(),
                        onValueChange = { onBandChange(idx, it.toInt()) },
                        valueRange = state.minBandLevelMb.toFloat()..state.maxBandLevelMb.toFloat(),
                        enabled = state.isEnabled,
                        accentColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${level / 100}dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(42.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.bass_boost), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                Text("${state.bassBoostStrength / 10}%", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
            }
            LiquidGlassSlider(
                value = state.bassBoostStrength.toFloat(),
                onValueChange = { onBassBoostChange(it.toInt()) },
                valueRange = 0f..1000f,
                enabled = state.isEnabled,
                accentColor = Color.White
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.audio_virtualizer), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                Text("${state.virtualizerStrength / 10}%", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
            }
            LiquidGlassSlider(
                value = state.virtualizerStrength.toFloat(),
                onValueChange = { onVirtualizerChange(it.toInt()) },
                valueRange = 0f..1000f,
                enabled = state.isEnabled,
                accentColor = Color.White
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.audio_loudness_enhancer), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
                Text("+${state.loudnessGainMb / 100}dB", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
            }
            LiquidGlassSlider(
                value = state.loudnessGainMb.toFloat(),
                onValueChange = { onLoudnessChange(it.toInt()) },
                valueRange = 0f..1500f,
                enabled = state.isEnabled,
                accentColor = Color.White
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingDetailsSheet(
    item: MediaItemModel,
    details: MediaDetailsInfo?,
    onDismiss: () -> Unit
) {
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Track details",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            DetailRow("Title", item.title)
            DetailRow("Artist", item.artist.ifBlank { "Unknown" })
            DetailRow("Album", item.album.ifBlank { "Unknown" })
            DetailRow("Duration", formatDuration(item.durationMs))
            DetailRow("Format", item.formatLabel.ifBlank { item.mimeType })
            if (item.sizeBytes > 0L) DetailRow("Size", formatFileSize(item.sizeBytes))
            if (item.bitrateKbps > 0) DetailRow("Bitrate", "${item.bitrateKbps} kbps")
            if (item.year > 0) DetailRow("Year", item.year.toString())
            if (item.genre.isNotBlank()) DetailRow("Genre", item.genre)
            details?.filePath?.takeIf { it.isNotBlank() }?.let { DetailRow("Location", it) }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
    }
}
