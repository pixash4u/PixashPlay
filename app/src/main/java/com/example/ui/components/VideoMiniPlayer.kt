package com.example.ui.components

import android.view.LayoutInflater
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.VideoMiniPlayerStyle
import com.example.data.model.formatDuration
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.VideoPlayerUiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun VideoMiniPlayer(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    positionMsFlow: StateFlow<Long>,
    customizeConfig: PlayerCustomizeConfig,
    isLibraryRouteActive: Boolean,
    isWideScreen: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = uiState.mediaItem ?: return
    val livePosMs by positionMsFlow.collectAsStateWithLifecycle()
    val totalDurMs = maxOf(
        uiState.durationMs.takeIf { it > 0L } ?: 0L,
        item.durationMs.takeIf { it > 0L } ?: 0L,
        1L
    )
    val progressFrac = (livePosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)

    when (uiState.videoMiniPlayerStyle) {
        VideoMiniPlayerStyle.DOCKED -> DockedVideoMiniPlayer(
            uiState = uiState,
            exoPlayer = exoPlayer,
            livePosMs = livePosMs,
            totalDurMs = totalDurMs,
            progressFrac = progressFrac,
            customizeConfig = customizeConfig,
            isLibraryRouteActive = isLibraryRouteActive,
            isWideScreen = isWideScreen,
            onExpand = onExpand,
            onTogglePlayPause = onTogglePlayPause,
            onClose = onClose,
            modifier = modifier
        )

        VideoMiniPlayerStyle.FLOATING -> FloatingVideoMiniPlayer(
            uiState = uiState,
            exoPlayer = exoPlayer,
            progressFrac = progressFrac,
            isLibraryRouteActive = isLibraryRouteActive,
            isWideScreen = isWideScreen,
            onExpand = onExpand,
            onTogglePlayPause = onTogglePlayPause,
            onClose = onClose,
            modifier = modifier
        )
    }
}

@Composable
private fun DockedVideoMiniPlayer(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    livePosMs: Long,
    totalDurMs: Long,
    progressFrac: Float,
    customizeConfig: PlayerCustomizeConfig,
    isLibraryRouteActive: Boolean,
    isWideScreen: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val density = LocalDensity.current
    val item = uiState.mediaItem ?: return
    val barRadius = customizeConfig.cornerRoundnessDp.coerceIn(12, 26).dp
    val bottomPadding = if (isLibraryRouteActive && !isWideScreen) 90.dp else 10.dp

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val animX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "docked_mini_drag_x"
    )
    val animY by animateFloatAsState(
        targetValue = dragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "docked_mini_drag_y"
    )
    val dismissThresholdXPx = with(density) { 96.dp.toPx() }
    val dismissThresholdYPx = with(density) { 54.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = bottomPadding),
        contentAlignment = Alignment.BottomCenter
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
                .graphicsLayer {
                    val alphaRatio = maxOf(
                        abs(animX) / dismissThresholdXPx,
                        (animY.coerceAtLeast(0f)) / dismissThresholdYPx
                    ).coerceIn(0f, 1f)
                    alpha = 1f - (alphaRatio * 0.45f)
                }
                .pointerInput(item.id) {
                    detectDragGestures(
                        onDragEnd = {
                            if (abs(dragX) >= dismissThresholdXPx || dragY >= dismissThresholdYPx) {
                                dragX = 0f
                                dragY = 0f
                                onClose()
                            } else {
                                dragX = 0f
                                dragY = 0f
                            }
                        },
                        onDragCancel = {
                            dragX = 0f
                            dragY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount.x
                            dragY = (dragY + dragAmount.y).coerceAtLeast(-16f)
                        }
                    )
                }
                .clickable(onClick = onExpand)
                .testTag("video_mini_player_docked"),
            shape = RoundedCornerShape(barRadius),
            elevated = true,
            opaque = true,
            glowAccent = true
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, top = 7.dp, bottom = 7.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                    ) {
                        MiniVideoSurface(
                            uiState = uiState,
                            exoPlayer = exoPlayer,
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("video_mini_title")
                        )
                        Text(
                            text = "${formatDuration(livePosMs)} / ${formatDuration(totalDurMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_mini_play_pause")
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = glass.textPrimary
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_mini_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = glass.textSecondary
                        )
                    }
                }

                // Live progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(glass.dividerColor.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFrac)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(glass.accentGlow, glass.secondaryAccentGlow)
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingVideoMiniPlayer(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    progressFrac: Float,
    isLibraryRouteActive: Boolean,
    isWideScreen: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val density = LocalDensity.current
    val item = uiState.mediaItem ?: return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = if (isLibraryRouteActive && !isWideScreen) 92.dp else 12.dp
            )
    ) {
        val maxContainerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val maxContainerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        var widthDp by remember { mutableFloatStateOf(212f) }
        val maxAllowedWidthDp = (maxWidth.value * 0.86f).coerceIn(180f, 300f)
        val clampedWidthDp = widthDp.coerceIn(168f, maxAllowedWidthDp)
        val boxWidthPx = with(density) { clampedWidthDp.dp.toPx() }
        val boxHeightPx = boxWidthPx * 9f / 16f

        var alignEnd by remember { mutableStateOf(true) }
        var alignBottom by remember { mutableStateOf(true) }
        var isDragging by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragY by remember { mutableFloatStateOf(0f) }

        val snapTargetX = if (alignEnd) (maxContainerW - boxWidthPx).coerceAtLeast(0f) else 0f
        val snapTargetY = if (alignBottom) (maxContainerH - boxHeightPx).coerceAtLeast(0f) else 0f
        val resolvedX = if (isDragging) dragX else snapTargetX
        val resolvedY = if (isDragging) dragY else snapTargetY

        val animX by animateFloatAsState(
            targetValue = resolvedX,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
            label = "floating_mini_x"
        )
        val animY by animateFloatAsState(
            targetValue = resolvedY,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
            label = "floating_mini_y"
        )

        val currentSnapX by rememberUpdatedState(snapTargetX)
        val currentSnapY by rememberUpdatedState(snapTargetY)
        val currentBoxW by rememberUpdatedState(boxWidthPx)
        val currentBoxH by rememberUpdatedState(boxHeightPx)
        val currentMaxW by rememberUpdatedState(maxContainerW)
        val currentMaxH by rememberUpdatedState(maxContainerH)

        Box(
            modifier = Modifier
                .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
                .width(clampedWidthDp.dp)
                .aspectRatio(16f / 9f)
                .shadow(14.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(1.2.dp, glass.accentGlow.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .pointerInput(maxAllowedWidthDp) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var startedDrag = false
                        var curX = currentSnapX
                        var curY = currentSnapY
                        val touchSlop = viewConfiguration.touchSlop
                        var totalMove = 0f

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                if (startedDrag) {
                                    val dismissOut = curX < -currentBoxW * 0.35f ||
                                        curX > currentMaxW - currentBoxW * 0.65f ||
                                        curY > currentMaxH - currentBoxH * 0.45f
                                    isDragging = false
                                    if (dismissOut) {
                                        onClose()
                                    } else {
                                        val centerX = curX + currentBoxW / 2f
                                        val centerY = curY + currentBoxH / 2f
                                        alignEnd = centerX >= currentMaxW / 2f
                                        alignBottom = centerY >= currentMaxH / 2f
                                    }
                                }
                                break
                            }

                            if (pressed.size >= 2) {
                                isDragging = false
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    widthDp = (widthDp * zoom).coerceIn(168f, maxAllowedWidthDp)
                                }
                                event.changes.forEach { it.consume() }
                            } else {
                                val pan = event.calculatePan()
                                totalMove += pan.getDistance()
                                if (!startedDrag && totalMove > touchSlop) {
                                    startedDrag = true
                                    isDragging = true
                                    curX = currentSnapX
                                    curY = currentSnapY
                                }
                                if (startedDrag) {
                                    curX += pan.x
                                    curY += pan.y
                                    dragX = curX
                                    dragY = curY
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                }
                .clickable(onClick = onExpand)
                .testTag("video_mini_player_floating")
        ) {
            MiniVideoSurface(
                uiState = uiState,
                exoPlayer = exoPlayer,
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                modifier = Modifier.fillMaxSize()
            )

            // Top-right Play/Pause & Close buttons with >=48dp touch targets
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_mini_play_pause")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_mini_close")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            // Bottom title + progress bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFrac)
                            .background(glass.accentGlow)
                    )
                }
            }
        }
    }
}

@Composable
fun SystemPipVideoOverlay(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("system_pip_video_overlay")
    ) {
        MiniVideoSurface(
            uiState = uiState,
            exoPlayer = exoPlayer,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MiniVideoSurface(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    resizeMode: Int,
    modifier: Modifier = Modifier
) {
    val item = uiState.mediaItem
    val currentExoPlayer by rememberUpdatedState(exoPlayer)
    val currentMiniPlayerActive by rememberUpdatedState(uiState.isMiniPlayerActive)
    val currentMediaItem by rememberUpdatedState(item)

    Box(modifier = modifier.background(Color.Black)) {
        if (item != null) {
            MediaArtworkThumb(
                uri = item.uri,
                mediaId = item.id,
                isVideo = true,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 0.dp
            )
        }
        if (exoPlayer != null && !uiState.isUsingCompatibilityEngine && !uiState.backgroundAudioOnly) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(
                        R.layout.pixash_video_player_view,
                        null,
                        false
                    ) as PlayerView).apply {
                        useController = false
                        subtitleView?.visibility = View.GONE
                        this.player = exoPlayer
                        this.resizeMode = resizeMode
                    }
                },
                update = { pv ->
                    if (pv.player !== exoPlayer) pv.player = exoPlayer
                    pv.resizeMode = resizeMode
                },
                onRelease = { pv ->
                    if (!currentMiniPlayerActive && currentMediaItem == null && pv.player === currentExoPlayer) {
                        pv.player = null
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
