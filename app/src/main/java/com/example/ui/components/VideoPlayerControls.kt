package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Crop169
import androidx.compose.material.icons.rounded.Crop32
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.CropOriginal
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.VideoDecoderMode
import com.example.data.model.formatDuration
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashCyan
import com.example.ui.theme.PixashMagenta
import com.example.ui.viewmodel.VideoPlayerUiState
import com.example.ui.viewmodel.formatSeekTimestamp
import com.example.util.VideoFramePreviewExtractor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun VideoClearGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current

    val fillColor = if (highlighted) {
        Color(0xE01A1F2B)
    } else {
        Color(0xCC141418)
    }
    val borderColor = if (highlighted) {
        glass.accentGlow.copy(alpha = 0.65f)
    } else {
        Color.White.copy(alpha = 0.18f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillColor)
            .border(1.dp, borderColor, shape),
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoClearGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    highlighted: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "video_btn_scale"
    )

    val fillColor = if (highlighted) Color(0xE01A1F2B) else Color(0xC8141418)
    val borderColor = if (highlighted) glass.accentGlow.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.20f)

    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(fillColor)
            .drawWithContent {
                drawContent()
                if (isPressed) {
                    drawRect(Color.White.copy(alpha = 0.14f))
                }
            }
            .border(1.dp, borderColor, CircleShape)
            .then(clickMod),
        contentAlignment = Alignment.Center,
        content = content
    )
}

fun aspectRatioIcon(mode: AspectRatioMode): ImageVector = when (mode) {
    AspectRatioMode.FIT -> Icons.Rounded.AspectRatio
    AspectRatioMode.FILL -> Icons.Rounded.Fullscreen
    AspectRatioMode.STRETCH -> Icons.Rounded.OpenInFull
    AspectRatioMode.RATIO_16_9 -> Icons.Rounded.Crop169
    AspectRatioMode.RATIO_4_3 -> Icons.Rounded.Crop32
    AspectRatioMode.RATIO_21_9 -> Icons.Rounded.CropLandscape
    AspectRatioMode.ORIGINAL -> Icons.Rounded.CropOriginal
}

@Composable
fun VideoCompactControlsOverlay(
    uiState: VideoPlayerUiState,
    positionMsFlow: StateFlow<Long>? = null,
    isSeekingFromGesture: Boolean,
    gestureSeekPreviewMs: Long,
    moreMenuOpen: Boolean,
    onOpenMoreMenu: () -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetPositionUpdatesPaused: (Boolean) -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onStepFrame: (Boolean) -> Unit,
    onToggleLock: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onResetAspectRatio: () -> Unit,
    onCycleAbRepeat: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenAudioSheet: () -> Unit,
    onOpenSubtitlesSheet: () -> Unit,
    onOpenEffectsSheet: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onOpenJumpDialog: () -> Unit,
    onEnterPip: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val context = LocalContext.current
    val glass = LocalPixashColors.current

    Box(modifier = Modifier.fillMaxSize()) {
        // Very soft edge scrims behind top & bottom controls so icons stay crisp on bright video
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(84.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(112.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.36f)
                        )
                    )
                )
        )

        // 1. SLIM SINGLE-ROW TOP BAR (44–48dp, no big container)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .height(46.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoClearGlassIconButton(
                onClick = onBack,
                size = 36.dp,
                modifier = Modifier.testTag("video_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.mediaItem?.title ?: "Video",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 1f),
                            blurRadius = 4f
                        )
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val resText = if (uiState.videoWidth > 16 && uiState.videoHeight > 16) {
                    "${uiState.videoWidth}×${uiState.videoHeight}"
                } else null
                val decBadge = when {
                    uiState.isUsingCompatibilityEngine -> "VLC"
                    uiState.decoderMode == VideoDecoderMode.SOFTWARE -> "SW"
                    else -> "HW"
                }
                val queueBadge = if (uiState.playlist.size > 1) "${uiState.currentIndex + 1}/${uiState.playlist.size}" else null
                val infoLine = listOfNotNull(
                    resText,
                    uiState.mediaItem?.formatLabel?.takeIf { it.isNotBlank() },
                    decBadge,
                    queueBadge
                ).joinToString(" • ")
                Text(
                    text = infoLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = Color.Black.copy(alpha = 0.6f),
                            offset = Offset(0f, 1f),
                            blurRadius = 3f
                        )
                    ),
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoClearGlassIconButton(
                    onClick = onOpenSubtitlesSheet,
                    size = 36.dp,
                    highlighted = uiState.externalSubtitlesEnabled || uiState.embeddedSubtitleTracks.any { it.isSelected },
                    modifier = Modifier.testTag("video_tracks_button")
                ) {
                    Icon(
                        Icons.Rounded.Subtitles,
                        contentDescription = stringResource(R.string.subtitles),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                VideoClearGlassIconButton(
                    onClick = onOpenAudioSheet,
                    size = 36.dp,
                    highlighted = uiState.audioEffects.eqEnabled || uiState.audioEffects.monoEnabled || uiState.audioEffects.audioDelayMs != 0L,
                    modifier = Modifier.testTag("video_top_audio_button")
                ) {
                    Icon(
                        Icons.Rounded.Audiotrack,
                        contentDescription = stringResource(R.string.audio_tracks),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                VideoClearGlassIconButton(
                    onClick = onEnterPip,
                    size = 36.dp,
                    modifier = Modifier.testTag("video_pip_button")
                ) {
                    Icon(
                        Icons.Rounded.PictureInPictureAlt,
                        contentDescription = stringResource(R.string.pip_mode),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                VideoClearGlassIconButton(
                    onClick = onOpenMoreMenu,
                    size = 36.dp,
                    highlighted = moreMenuOpen || uiState.isNightModeEnabled || uiState.backgroundAudioOnly,
                    modifier = Modifier.testTag("video_more_menu_button")
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 2. COMPACT CENTER TRANSPORT CONTROLS (Play/Pause 56dp, Skip/Prev/Next 40dp)
        if (!uiState.backgroundAudioOnly) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoClearGlassIconButton(
                        onClick = onPreviousVideo,
                        size = 40.dp,
                        modifier = Modifier.testTag("video_prev_button")
                    ) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous video",
                            tint = if (uiState.hasPreviousVideo) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    VideoClearGlassIconButton(
                        onClick = { onSeekBy(-10_000L) },
                        size = 40.dp
                    ) {
                        Icon(
                            Icons.Rounded.Replay10,
                            contentDescription = "Rewind 10s",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    val playInteraction = remember { MutableInteractionSource() }
                    val playPressed by playInteraction.collectIsPressedAsState()
                    val playScale by animateFloatAsState(
                        targetValue = if (playPressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                        label = "video_play_orb_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                ambientColor = glass.accentGlow.copy(alpha = 0.35f),
                                spotColor = glass.accentGlow.copy(alpha = 0.45f)
                            )
                            .clip(CircleShape)
                            .background(Color(0xDD1A1D26))
                            .border(
                                1.2.dp,
                                glass.accentGlow.copy(alpha = 0.65f),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = playInteraction,
                                indication = null,
                                onClick = onTogglePlayPause
                            )
                            .testTag("video_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    VideoClearGlassIconButton(
                        onClick = { onSeekBy(10_000L) },
                        size = 40.dp
                    ) {
                        Icon(
                            Icons.Rounded.Forward10,
                            contentDescription = "Forward 10s",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    VideoClearGlassIconButton(
                        onClick = onNextVideo,
                        size = 40.dp,
                        modifier = Modifier.testTag("video_next_button")
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Next video",
                            tint = if (uiState.hasNextVideo) Color.White else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !uiState.isPlaying,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(150))
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoClearGlassSurface(
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(28.dp)
                                .clickable { onStepFrame(false) }
                                .testTag("video_frame_back_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.FastRewind, contentDescription = stringResource(R.string.frame_step_back), tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("-1F", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                        VideoClearGlassSurface(
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(28.dp)
                                .clickable { onStepFrame(true) }
                                .testTag("video_frame_forward_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("+1F", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Rounded.FastForward, contentDescription = stringResource(R.string.frame_step_forward), tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // 3. SLIM BOTTOM 2-ROW CLEAR-GLASS PANEL (Seekbar row + Icon-only button row)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            VideoSeekScrubberPanel(
                uiState = uiState,
                positionMsFlow = positionMsFlow,
                isSeekingFromGesture = isSeekingFromGesture,
                gestureSeekPreviewMs = gestureSeekPreviewMs,
                onScrubbingChanged = onScrubbingChanged,
                onSeekTo = onSeekTo,
                onSetPositionUpdatesPaused = onSetPositionUpdatesPaused,
                onOpenJumpDialog = onOpenJumpDialog,
                bottomActionRow = {
                    // Bottom Row (2): Single row of compact icon-only controls (long-press = tooltip; aspect long-press = Fit)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VideoClearGlassIconButton(
                            onClick = onToggleLock,
                            onLongClick = { onShowTooltip("Lock controls") },
                            size = 34.dp,
                            modifier = Modifier.testTag("video_lock_button")
                        ) {
                            Icon(
                                Icons.Rounded.LockOpen,
                                contentDescription = stringResource(R.string.lock_screen),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onCycleAspectRatio,
                            onLongClick = onResetAspectRatio,
                            size = 34.dp,
                            highlighted = uiState.aspectRatioMode != AspectRatioMode.FIT,
                            modifier = Modifier.testTag("video_aspect_button")
                        ) {
                            Icon(
                                aspectRatioIcon(uiState.aspectRatioMode),
                                contentDescription = "${stringResource(R.string.aspect_ratio)}: ${uiState.aspectRatioMode.label}",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onOpenSpeedSheet,
                            onLongClick = {
                                val fmt = String.format(Locale.US, "%.2gx", uiState.playbackSpeed)
                                onShowTooltip("Speed $fmt")
                            },
                            size = 34.dp,
                            highlighted = abs(uiState.playbackSpeed - 1f) > 0.03f,
                            modifier = Modifier.testTag("video_speed_button")
                        ) {
                            Icon(
                                Icons.Rounded.Speed,
                                contentDescription = stringResource(R.string.playback_speed),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onCycleAbRepeat,
                            onLongClick = {
                                val abTip = when {
                                    uiState.abRepeatAMs == null -> "A-B Repeat (tap to set A)"
                                    uiState.abRepeatBMs == null -> "Tap to set B point"
                                    else -> "A-B Loop active (tap to clear)"
                                }
                                onShowTooltip(abTip)
                            },
                            size = 34.dp,
                            highlighted = uiState.abRepeatAMs != null,
                            modifier = Modifier.testTag("video_ab_quick_button")
                        ) {
                            Icon(
                                Icons.Rounded.Repeat,
                                contentDescription = stringResource(R.string.ab_repeat),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onOpenSubtitlesSheet,
                            onLongClick = { onShowTooltip(context.getString(R.string.subtitles)) },
                            size = 34.dp,
                            highlighted = uiState.externalSubtitlesEnabled || uiState.embeddedSubtitleTracks.any { it.isSelected },
                            modifier = Modifier.testTag("video_subtitles_pill")
                        ) {
                            Icon(
                                Icons.Rounded.Subtitles,
                                contentDescription = stringResource(R.string.subtitles),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onOpenAudioSheet,
                            onLongClick = { onShowTooltip("Audio track & EQ") },
                            size = 34.dp,
                            highlighted = uiState.audioEffects.eqEnabled || uiState.audioEffects.monoEnabled || uiState.audioEffects.audioDelayMs != 0L,
                            modifier = Modifier.testTag("video_audio_pill")
                        ) {
                            Icon(
                                Icons.Rounded.Audiotrack,
                                contentDescription = stringResource(R.string.audio_tracks),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onOpenEffectsSheet,
                            onLongClick = { onShowTooltip(context.getString(R.string.video_effects)) },
                            size = 34.dp,
                            highlighted = uiState.videoEffects.isActive,
                            modifier = Modifier.testTag("video_effects_pill")
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = stringResource(R.string.video_effects),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        VideoClearGlassIconButton(
                            onClick = onOpenToolsSheet,
                            onLongClick = { onShowTooltip(context.getString(R.string.video_tools)) },
                            size = 34.dp,
                            modifier = Modifier.testTag("video_more_tools_button")
                        ) {
                            Icon(
                                Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.video_tools),
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun VideoSeekScrubberPanel(
    uiState: VideoPlayerUiState,
    positionMsFlow: StateFlow<Long>?,
    isSeekingFromGesture: Boolean,
    gestureSeekPreviewMs: Long,
    onScrubbingChanged: (Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetPositionUpdatesPaused: (Boolean) -> Unit,
    onOpenJumpDialog: () -> Unit,
    bottomActionRow: @Composable () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val glass = LocalPixashColors.current
    val livePositionMs = if (positionMsFlow != null) {
        val collected by positionMsFlow.collectAsStateWithLifecycle()
        collected
    } else {
        uiState.positionMs
    }
    val fallbackItemDur = uiState.mediaItem?.durationMs?.takeIf { it > 0L } ?: 0L
    val liveDurationMs by rememberUpdatedState(
        maxOf(
            uiState.durationMs.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L,
            fallbackItemDur
        )
    )
    val totalDur = liveDurationMs.coerceAtLeast(1L)
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFrac by remember { mutableFloatStateOf(0f) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val sliderVal = when {
        scrubbing -> scrubFrac
        isSeekingFromGesture -> (gestureSeekPreviewMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
        else -> (livePositionMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
    }
    val scrubTargetMs = if (liveDurationMs > 0L) {
        (scrubFrac.coerceIn(0f, 1f) * liveDurationMs).toLong().coerceIn(0L, liveDurationMs)
    } else 0L

    LaunchedEffect(scrubbing, scrubTargetMs, uiState.mediaItem?.uri) {
        val mediaUri = uiState.mediaItem?.uri
        if (!scrubbing || mediaUri == null) {
            previewBitmap = null
            return@LaunchedEffect
        }
        delay(45L)
        previewBitmap = VideoFramePreviewExtractor.extractThumbnail(
            context = context,
            mediaUri = mediaUri,
            positionMs = scrubTargetMs
        )
    }

    LaunchedEffect(scrubbing) {
        onScrubbingChanged(scrubbing)
        if (!scrubbing) {
            VideoFramePreviewExtractor.release()
        }
    }
    DisposableEffect(Unit) {
        onDispose { onScrubbingChanged(false) }
    }

    if (scrubbing) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        ) {
            val thumbW = 140.dp
            val maxOffsetPx = with(density) { (maxWidth - thumbW).coerceAtLeast(0.dp).toPx() }
            val offsetPx = (scrubFrac.coerceIn(0f, 1f) * maxOffsetPx).roundToInt()
            val matchingChapter = uiState.chapters.lastOrNull { ch ->
                scrubTargetMs >= ch.startMs && (ch.endMs <= 0L || scrubTargetMs < ch.endMs)
            }

            VideoClearGlassSurface(
                shape = RoundedCornerShape(12.dp),
                highlighted = true,
                modifier = Modifier
                    .offset { IntOffset(offsetPx, 0) }
                    .width(thumbW)
                    .testTag("timeline_thumbnail_preview")
            ) {
                Column(
                    modifier = Modifier.padding(5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.68f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBitmap
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = PixashCyan.copy(alpha = 0.7f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = formatSeekTimestamp(scrubTargetMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                    if (matchingChapter != null) {
                        Text(
                            text = matchingChapter.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    VideoClearGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (uiState.abRepeatAMs != null && totalDur > 0L) {
                val startFrac = (uiState.abRepeatAMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
                val endFrac = ((uiState.abRepeatBMs ?: livePositionMs).toFloat() / totalDur.toFloat()).coerceIn(startFrac, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 42.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    if (endFrac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(endFrac)
                                .fillMaxHeight()
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxWidth(((endFrac - startFrac) / endFrac).coerceIn(0.02f, 1f))
                                    .fillMaxHeight()
                                    .background(Brush.horizontalGradient(listOf(PixashCyan, PixashMagenta)))
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(
                        when {
                            scrubbing -> scrubTargetMs
                            isSeekingFromGesture -> gestureSeekPreviewMs
                            else -> livePositionMs
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenJumpDialog)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSlider(
                        value = sliderVal,
                        onValueChange = {
                            if (!scrubbing) onSetPositionUpdatesPaused(true)
                            scrubbing = true
                            scrubFrac = it.coerceIn(0f, 1f)
                        },
                        onValueChangeFinished = {
                            scrubbing = false
                            val dur = liveDurationMs
                            if (dur > 0L) {
                                val target = (scrubFrac.coerceIn(0f, 1f) * dur).toLong().coerceIn(0L, dur)
                                onSeekTo(target)
                            }
                            onSetPositionUpdatesPaused(false)
                        },
                        accentColor = glass.accentGlow,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if ((uiState.chapters.isNotEmpty() || uiState.bookmarks.isNotEmpty()) && totalDur > 0L) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp)
                                .height(8.dp)
                        ) {
                            val cy = size.height / 2f
                            uiState.chapters.forEach { ch ->
                                val frac = (ch.startMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
                                drawCircle(
                                    color = glass.accentGlow,
                                    radius = 2.dp.toPx(),
                                    center = Offset(frac * size.width, cy)
                                )
                            }
                            uiState.bookmarks.forEach { bm ->
                                val frac = (bm.positionMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
                                drawCircle(
                                    color = glass.secondaryAccentGlow,
                                    radius = 2.8.dp.toPx(),
                                    center = Offset(frac * size.width, cy)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = formatDuration(totalDur),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenJumpDialog)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            bottomActionRow()
        }
    }
}
