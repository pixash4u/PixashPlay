package com.example.ui.components

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.example.util.VideoFramePreviewExtractor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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
import com.example.ui.viewmodel.ExoPlayerSurfaceCoordinator
import com.example.ui.viewmodel.VideoPlayerUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MINI_CONTROLS_AUTO_HIDE_MS = 3_000L
private const val FLOATING_MINI_MIN_WIDTH_FRACTION = 0.35f
private const val FLOATING_MINI_MAX_WIDTH_FRACTION = 0.65f
private const val FLOATING_MINI_FLICK_STASH_VELOCITY_PX = 900f

data class FloatingMiniPlacement(
    val alignEnd: Boolean,
    val alignBottom: Boolean,
    val isEdgeStashed: Boolean
)

fun resolveFloatingMiniSnapAndStash(
    curX: Float,
    curY: Float,
    boxW: Float,
    boxH: Float,
    containerW: Float,
    containerH: Float,
    velocityX: Float
): FloatingMiniPlacement {
    val safeW = containerW.coerceAtLeast(1f)
    val safeH = containerH.coerceAtLeast(1f)
    val centerX = curX + boxW / 2f
    val centerY = curY + boxH / 2f
    val alignBottom = centerY >= safeH / 2f

    if (velocityX <= -FLOATING_MINI_FLICK_STASH_VELOCITY_PX || curX < -boxW * 0.30f) {
        return FloatingMiniPlacement(
            alignEnd = false,
            alignBottom = alignBottom,
            isEdgeStashed = true
        )
    }
    if (velocityX >= FLOATING_MINI_FLICK_STASH_VELOCITY_PX || curX > safeW - boxW * 0.70f) {
        return FloatingMiniPlacement(
            alignEnd = true,
            alignBottom = alignBottom,
            isEdgeStashed = true
        )
    }

    return FloatingMiniPlacement(
        alignEnd = centerX >= safeW / 2f,
        alignBottom = alignBottom,
        isEdgeStashed = false
    )
}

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
    onGeometryChanged: (alignEnd: Boolean, alignBottom: Boolean, widthFraction: Float) -> Unit = { _, _, _ -> },
    fallbackThumbUri: String? = null,
    onAttachCompatSurface: (TextureView) -> Unit = {},
    onUpdateCompatSurfaceSize: (Int, Int) -> Unit = { _, _ -> },
    onDetachCompatSurface: (TextureView) -> Unit = {},
    onReportSurfaceError: (String) -> Unit = {},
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
            fallbackThumbUri = fallbackThumbUri,
            onAttachCompatSurface = onAttachCompatSurface,
            onUpdateCompatSurfaceSize = onUpdateCompatSurfaceSize,
            onDetachCompatSurface = onDetachCompatSurface,
            onReportSurfaceError = onReportSurfaceError,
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
            fallbackThumbUri = fallbackThumbUri,
            onAttachCompatSurface = onAttachCompatSurface,
            onUpdateCompatSurfaceSize = onUpdateCompatSurfaceSize,
            onDetachCompatSurface = onDetachCompatSurface,
            onReportSurfaceError = onReportSurfaceError,
            onExpand = onExpand,
            onTogglePlayPause = onTogglePlayPause,
            onClose = onClose,
            onGeometryChanged = onGeometryChanged,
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
    fallbackThumbUri: String?,
    onAttachCompatSurface: (TextureView) -> Unit,
    onUpdateCompatSurfaceSize: (Int, Int) -> Unit,
    onDetachCompatSurface: (TextureView) -> Unit,
    onReportSurfaceError: (String) -> Unit,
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
                            fallbackThumbUri = fallbackThumbUri,
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                            onAttachCompatSurface = onAttachCompatSurface,
                            onUpdateCompatSurfaceSize = onUpdateCompatSurfaceSize,
                            onDetachCompatSurface = onDetachCompatSurface,
                            onReportSurfaceError = onReportSurfaceError,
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
    fallbackThumbUri: String?,
    onAttachCompatSurface: (TextureView) -> Unit,
    onUpdateCompatSurfaceSize: (Int, Int) -> Unit,
    onDetachCompatSurface: (TextureView) -> Unit,
    onReportSurfaceError: (String) -> Unit,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    onGeometryChanged: (alignEnd: Boolean, alignBottom: Boolean, widthFraction: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val density = LocalDensity.current
    if (uiState.mediaItem == null) return

    val safeSideDp = 12.dp
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                start = safeSideDp,
                end = safeSideDp,
                top = 38.dp,
                bottom = if (isLibraryRouteActive && !isWideScreen) 92.dp else 12.dp
            )
    ) {
        val maxContainerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val maxContainerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val safeSidePx = with(density) { safeSideDp.toPx() }
        val peekWidthPx = with(density) { 32.dp.toPx() }

        var widthFraction by remember {
            mutableFloatStateOf(
                uiState.floatingMiniWidthFraction.coerceIn(
                    FLOATING_MINI_MIN_WIDTH_FRACTION,
                    FLOATING_MINI_MAX_WIDTH_FRACTION
                )
            )
        }
        var alignEnd by remember { mutableStateOf(uiState.floatingMiniAlignEnd) }
        var alignBottom by remember { mutableStateOf(uiState.floatingMiniAlignBottom) }

        LaunchedEffect(uiState.floatingMiniWidthFraction) {
            widthFraction = uiState.floatingMiniWidthFraction.coerceIn(
                FLOATING_MINI_MIN_WIDTH_FRACTION,
                FLOATING_MINI_MAX_WIDTH_FRACTION
            )
        }
        LaunchedEffect(uiState.floatingMiniAlignEnd, uiState.floatingMiniAlignBottom) {
            alignEnd = uiState.floatingMiniAlignEnd
            alignBottom = uiState.floatingMiniAlignBottom
        }

        val screenWidthDp = maxWidth.value + (safeSideDp.value * 2f)
        val boxWidthDp = (screenWidthDp * widthFraction.coerceIn(
            FLOATING_MINI_MIN_WIDTH_FRACTION,
            FLOATING_MINI_MAX_WIDTH_FRACTION
        )).coerceIn(132f, maxWidth.value.coerceAtLeast(132f))
        val boxHeightDp = boxWidthDp * 9f / 16f
        val boxWidthPx = with(density) { boxWidthDp.dp.toPx() }
        val boxHeightPx = with(density) { boxHeightDp.dp.toPx() }

        var isEdgeStashed by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragY by remember { mutableFloatStateOf(0f) }
        var controlsVisible by remember { mutableStateOf(true) }
        var interactionTick by remember { mutableIntStateOf(0) }

        LaunchedEffect(controlsVisible, uiState.isPlaying, interactionTick, isEdgeStashed) {
            if (controlsVisible && uiState.isPlaying && !isEdgeStashed) {
                delay(MINI_CONTROLS_AUTO_HIDE_MS)
                controlsVisible = false
            }
        }

        val snapTargetX = when {
            isEdgeStashed && !alignEnd -> -safeSidePx - boxWidthPx + peekWidthPx
            isEdgeStashed && alignEnd -> maxContainerW + safeSidePx - peekWidthPx
            alignEnd -> (maxContainerW - boxWidthPx).coerceAtLeast(0f)
            else -> 0f
        }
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
        val currentEdgeStashed by rememberUpdatedState(isEdgeStashed)

        Box(
            modifier = Modifier
                .offset { IntOffset(animX.roundToInt(), animY.roundToInt()) }
                .width(boxWidthDp.dp)
                .height(boxHeightDp.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(12.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .pointerInput(boxWidthDp, maxContainerW, maxContainerH) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var startedDrag = false
                            var didPinch = false
                            var curX = currentSnapX
                            var curY = currentSnapY
                            val touchSlop = viewConfiguration.touchSlop
                            var totalMove = 0f
                            val velocityTracker = VelocityTracker()

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (startedDrag) {
                                        val vx = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                                        isDragging = false
                                        if (currentEdgeStashed) {
                                            val draggedInward = (!alignEnd && vx > 400f) ||
                                                (alignEnd && vx < -400f) ||
                                                (curX >= -currentBoxW * 0.20f && curX <= currentMaxW - currentBoxW * 0.80f)
                                            if (draggedInward) {
                                                isEdgeStashed = false
                                                controlsVisible = true
                                                interactionTick++
                                                val centerX = curX + currentBoxW / 2f
                                                val centerY = curY + currentBoxH / 2f
                                                alignEnd = centerX >= currentMaxW / 2f
                                                alignBottom = centerY >= currentMaxH / 2f
                                            } else {
                                                val centerY = curY + currentBoxH / 2f
                                                alignBottom = centerY >= currentMaxH / 2f
                                            }
                                        } else {
                                            val placement = resolveFloatingMiniSnapAndStash(
                                                curX = curX,
                                                curY = curY,
                                                boxW = currentBoxW,
                                                boxH = currentBoxH,
                                                containerW = currentMaxW,
                                                containerH = currentMaxH,
                                                velocityX = vx
                                            )
                                            alignEnd = placement.alignEnd
                                            alignBottom = placement.alignBottom
                                            isEdgeStashed = placement.isEdgeStashed
                                            if (!isEdgeStashed) {
                                                interactionTick++
                                            }
                                        }
                                        onGeometryChanged(alignEnd, alignBottom, widthFraction)
                                    } else if (didPinch) {
                                        onGeometryChanged(alignEnd, alignBottom, widthFraction)
                                    }
                                    break
                                }

                                if (pressed.size >= 2) {
                                    isDragging = false
                                    val zoom = event.calculateZoom()
                                    if (zoom != 1f) {
                                        didPinch = true
                                        widthFraction = (widthFraction * zoom).coerceIn(
                                            FLOATING_MINI_MIN_WIDTH_FRACTION,
                                            FLOATING_MINI_MAX_WIDTH_FRACTION
                                        )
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
                                        curY = (curY + pan.y).coerceIn(
                                            -16f,
                                            (currentMaxH - currentBoxH + 16f).coerceAtLeast(0f)
                                        )
                                        dragX = curX
                                        dragY = curY
                                        velocityTracker.addPosition(
                                            pressed[0].uptimeMillis,
                                            Offset(curX, curY)
                                        )
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
                    .clickable {
                        when {
                            isEdgeStashed -> {
                                isEdgeStashed = false
                                controlsVisible = true
                                interactionTick++
                            }
                            !controlsVisible -> {
                                controlsVisible = true
                                interactionTick++
                            }
                            else -> onExpand()
                        }
                    }
                    .testTag("video_mini_player_floating")
            ) {
                MiniVideoSurface(
                    uiState = uiState,
                    exoPlayer = exoPlayer,
                    fallbackThumbUri = fallbackThumbUri,
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                    onAttachCompatSurface = onAttachCompatSurface,
                    onUpdateCompatSurfaceSize = onUpdateCompatSurfaceSize,
                    onDetachCompatSurface = onDetachCompatSurface,
                    onReportSurfaceError = onReportSurfaceError,
                    modifier = Modifier.fillMaxSize()
                )

                // Thin 3dp live progress bar at the very bottom (no title text)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.24f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFrac)
                            .background(glass.accentGlow)
                    )
                }

                // Controls overlay: auto-hides after 3s, Top-Left Play/Pause & Top-Right Close
                AnimatedVisibility(
                    visible = controlsVisible && !isEdgeStashed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.22f)
                                    )
                                )
                            )
                    ) {
                        IconButton(
                            onClick = {
                                interactionTick++
                                onTogglePlayPause()
                            },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 4.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("video_mini_play_pause")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f)),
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
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("video_mini_close")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f)),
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
                }

                // Stashed edge peek handle
                if (isEdgeStashed) {
                    Box(
                        modifier = Modifier
                            .align(if (alignEnd) Alignment.CenterStart else Alignment.CenterEnd)
                            .minimumInteractiveComponentSize()
                            .clickable {
                                isEdgeStashed = false
                                controlsVisible = true
                                interactionTick++
                            }
                            .testTag("video_mini_stash_handle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.78f))
                                .border(
                                    width = 1.dp,
                                    color = glass.accentGlow.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (alignEnd) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                                contentDescription = stringResource(R.string.expand_mini_player),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Expand pill just above top-right corner outside the 12.dp card clip
            AnimatedVisibility(
                visible = controlsVisible && !isEdgeStashed,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = (-36).dp)
            ) {
                IconButton(
                    onClick = onExpand,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_mini_expand")
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color(0xFF16161B).copy(alpha = 0.92f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = stringResource(R.string.expand_mini_player),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SystemPipVideoOverlay(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    fallbackThumbUri: String? = null,
    onAttachCompatSurface: (TextureView) -> Unit = {},
    onUpdateCompatSurfaceSize: (Int, Int) -> Unit = { _, _ -> },
    onDetachCompatSurface: (TextureView) -> Unit = {},
    onReportSurfaceError: (String) -> Unit = {},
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
            fallbackThumbUri = fallbackThumbUri,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
            onAttachCompatSurface = onAttachCompatSurface,
            onUpdateCompatSurfaceSize = onUpdateCompatSurfaceSize,
            onDetachCompatSurface = onDetachCompatSurface,
            onReportSurfaceError = onReportSurfaceError,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MiniVideoSurface(
    uiState: VideoPlayerUiState,
    exoPlayer: ExoPlayer?,
    fallbackThumbUri: String?,
    resizeMode: Int,
    onAttachCompatSurface: (TextureView) -> Unit,
    onUpdateCompatSurfaceSize: (Int, Int) -> Unit,
    onDetachCompatSurface: (TextureView) -> Unit,
    onReportSurfaceError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val item = uiState.mediaItem
    val currentExoPlayer by rememberUpdatedState(exoPlayer)
    val currentMiniPlayerActive by rememberUpdatedState(uiState.isMiniPlayerActive)
    val currentInPipMode by rememberUpdatedState(uiState.isInPipMode)
    val currentMediaItem by rememberUpdatedState(item)

    val showThumbnailLayer = !uiState.hasRenderedFirstFrame ||
        uiState.videoSurfaceError != null ||
        uiState.backgroundAudioOnly ||
        (exoPlayer == null && !uiState.isUsingCompatibilityEngine)

    val extractedFrame by produceState<Bitmap?>(
        initialValue = null,
        item?.uri,
        showThumbnailLayer,
        fallbackThumbUri
    ) {
        val videoUri = item?.uri ?: return@produceState
        if (!showThumbnailLayer) return@produceState
        if (!fallbackThumbUri.isNullOrBlank()) return@produceState
        val posMs = uiState.positionMs.coerceAtLeast(1_000L)
        value = VideoFramePreviewExtractor.extractThumbnail(
            context = context,
            mediaUri = videoUri,
            positionMs = posMs
        ) ?: VideoFramePreviewExtractor.extractThumbnail(
            context = context,
            mediaUri = videoUri,
            positionMs = 0L
        )
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // Real thumbnail layer shown until the first frame renders or when a surface/codec issue occurs
        if (showThumbnailLayer) {
            MiniFallbackThumbnail(
                title = item?.title.orEmpty(),
                fallbackThumbUri = fallbackThumbUri,
                extractedFrame = extractedFrame,
                showLoadingSpinner = !uiState.hasRenderedFirstFrame &&
                    uiState.videoSurfaceError == null &&
                    !uiState.backgroundAudioOnly &&
                    (exoPlayer != null || uiState.isUsingCompatibilityEngine),
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!uiState.backgroundAudioOnly && uiState.videoSurfaceError == null) {
            if (uiState.isUsingCompatibilityEngine) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            isOpaque = false
                            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                                if (v.width > 0 && v.height > 0) {
                                    onUpdateCompatSurfaceSize(v.width, v.height)
                                }
                            }
                            runCatching { onAttachCompatSurface(this) }
                                .onFailure { err ->
                                    onReportSurfaceError("libVLC mini attach failed: ${err.message ?: err::class.java.simpleName}")
                                }
                        }
                    },
                    update = { tv ->
                        runCatching {
                            onAttachCompatSurface(tv)
                            if (tv.width > 0 && tv.height > 0) {
                                onUpdateCompatSurfaceSize(tv.width, tv.height)
                            }
                        }.onFailure { err ->
                            onReportSurfaceError("libVLC mini update failed: ${err.message ?: err::class.java.simpleName}")
                        }
                    },
                    onRelease = { tv ->
                        runCatching { onDetachCompatSurface(tv) }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("video_mini_surface_compat")
                )
            } else if (exoPlayer != null) {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(
                            R.layout.pixash_video_player_view,
                            null,
                            false
                        ) as PlayerView).apply {
                            useController = false
                            useArtwork = false
                            setKeepContentOnPlayerReset(true)
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            subtitleView?.visibility = View.GONE
                            runCatching {
                                ExoPlayerSurfaceCoordinator.attach(
                                    player = exoPlayer,
                                    view = this,
                                    resizeMode = resizeMode
                                )
                            }.onFailure { err ->
                                onReportSurfaceError("ExoPlayer mini attach failed: ${err.message ?: err::class.java.simpleName}")
                            }
                        }
                    },
                    update = { pv ->
                        pv.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        pv.setKeepContentOnPlayerReset(true)
                        runCatching {
                            ExoPlayerSurfaceCoordinator.attach(
                                player = exoPlayer,
                                view = pv,
                                resizeMode = resizeMode
                            )
                        }.onFailure { err ->
                            onReportSurfaceError("ExoPlayer mini update failed: ${err.message ?: err::class.java.simpleName}")
                        }
                    },
                    onRelease = { pv ->
                        val forceClear = !currentMiniPlayerActive &&
                            !currentInPipMode &&
                            currentMediaItem == null
                        ExoPlayerSurfaceCoordinator.detach(
                            view = pv,
                            player = currentExoPlayer,
                            forceClearSurface = forceClear
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("video_mini_surface_exo")
                )
            }
        }
    }
}

@Composable
private fun MiniFallbackThumbnail(
    title: String,
    fallbackThumbUri: String?,
    extractedFrame: Bitmap?,
    showLoadingSpinner: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val safeBmp = extractedFrame?.takeIf { !it.isRecycled }

    Box(
        modifier = modifier
            .background(glass.folderTintBg)
            .testTag("video_mini_fallback_thumb"),
        contentAlignment = Alignment.Center
    ) {
        when {
            !fallbackThumbUri.isNullOrBlank() -> {
                AsyncImage(
                    model = fallbackThumbUri,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            safeBmp != null -> {
                Image(
                    bitmap = safeBmp.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = title,
                    tint = glass.folderTintIcon,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        if (showLoadingSpinner) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = Color.White,
                    modifier = Modifier
                        .size(16.dp)
                        .testTag("video_mini_loading_indicator")
                )
            }
        }
    }
}
