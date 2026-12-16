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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.ripple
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
import androidx.compose.ui.graphics.Shadow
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
import com.example.data.model.VideoPlayerControlsMode
import com.example.data.model.formatDuration
import com.example.playback.SleepTimerOption
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashCyan
import com.example.ui.theme.PixashMagenta
import com.example.ui.viewmodel.OrientationMode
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoOverlayIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    iconTint: Color? = null,
    onLongClick: (() -> Unit)? = null
) {
    val glass = LocalPixashColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "overlay_icon_scale"
    )
    val resolvedTint = iconTint ?: if (highlighted) glass.accentGlow else Color.White

    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 22.dp, color = Color.White),
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(23.dp)
        )
        if (highlighted) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(glass.accentGlow)
            )
        }
    }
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
    onCycleOrientation: () -> Unit = {},
    onOpenSpeedSheet: () -> Unit,
    onOpenTracksSheet: () -> Unit = {},
    onOpenSleepDialog: () -> Unit = {},
    onOpenAudioSheet: () -> Unit,
    onOpenSubtitlesSheet: () -> Unit,
    onOpenEffectsSheet: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onOpenJumpDialog: () -> Unit,
    onEnterPip: () -> Unit,
    onShowTooltip: (String) -> Unit,
    onInteraction: () -> Unit = {}
) {
    val context = LocalContext.current
    val glass = LocalPixashColors.current
    val hasActiveTracksHighlight = uiState.externalSubtitlesEnabled ||
        uiState.embeddedSubtitleTracks.any { it.isSelected } ||
        uiState.audioEffects.eqEnabled ||
        uiState.audioEffects.monoEnabled ||
        uiState.audioEffects.audioDelayMs != 0L ||
        uiState.subtitleDelayMs != 0L

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft edge gradients behind top & bottom bars — no card boxes
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.42f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(132.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.48f)
                        )
                    )
                )
        )

        // 1. SLIM SINGLE-ROW TOP BAR (Back + Title/Info + max 3 icons: Tracks, PiP, More)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .height(46.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoOverlayIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = {
                    onInteraction()
                    onBack()
                },
                modifier = Modifier.testTag("video_back_button")
            )

            Spacer(Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.mediaItem?.title ?: "Video",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.72f),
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
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 1f),
                            blurRadius = 3f
                        )
                    ),
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoOverlayIconButton(
                    icon = Icons.Rounded.Subtitles,
                    contentDescription = "Tracks (Audio & Subtitles)",
                    highlighted = hasActiveTracksHighlight,
                    onClick = {
                        onInteraction()
                        onOpenTracksSheet()
                    },
                    onLongClick = {
                        onInteraction()
                        onShowTooltip("Audio & subtitle tracks")
                    },
                    modifier = Modifier.testTag("video_tracks_button")
                )

                VideoOverlayIconButton(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = stringResource(R.string.pip_mode),
                    onClick = {
                        onInteraction()
                        onEnterPip()
                    },
                    onLongClick = {
                        onInteraction()
                        onShowTooltip(context.getString(R.string.pip_mode))
                    },
                    modifier = Modifier.testTag("video_pip_button")
                )

                VideoOverlayIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    highlighted = moreMenuOpen || uiState.isNightModeEnabled || uiState.backgroundAudioOnly,
                    onClick = {
                        onInteraction()
                        onOpenMoreMenu()
                    },
                    onLongClick = {
                        onInteraction()
                        onShowTooltip("More options")
                    },
                    modifier = Modifier.testTag("video_more_menu_button")
                )
            }
        }

        // 2. COMPACT CENTER TRANSPORT CONTROLS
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
                        onClick = {
                            onInteraction()
                            onPreviousVideo()
                        },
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
                        onClick = {
                            onInteraction()
                            onSeekBy(-10_000L)
                        },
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
                                onClick = {
                                    onInteraction()
                                    onTogglePlayPause()
                                }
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
                        onClick = {
                            onInteraction()
                            onSeekBy(10_000L)
                        },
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
                        onClick = {
                            onInteraction()
                            onNextVideo()
                        },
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
                                .clickable {
                                    onInteraction()
                                    onStepFrame(false)
                                }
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
                                .clickable {
                                    onInteraction()
                                    onStepFrame(true)
                                }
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

        // 3. SLIM BOTTOM SEEKBAR + ICON-ONLY ACTION ROW (no glass card box, driven by playerControlsMode)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            VideoSeekScrubberPanel(
                uiState = uiState,
                positionMsFlow = positionMsFlow,
                isSeekingFromGesture = isSeekingFromGesture,
                gestureSeekPreviewMs = gestureSeekPreviewMs,
                onScrubbingChanged = onScrubbingChanged,
                onSeekTo = onSeekTo,
                onSetPositionUpdatesPaused = onSetPositionUpdatesPaused,
                onOpenJumpDialog = {
                    onInteraction()
                    onOpenJumpDialog()
                },
                onInteraction = onInteraction,
                bottomActionRow = {
                    VideoBottomActionRow(
                        uiState = uiState,
                        hasActiveTracksHighlight = hasActiveTracksHighlight,
                        onToggleLock = {
                            onInteraction()
                            onToggleLock()
                        },
                        onCycleAspectRatio = {
                            onInteraction()
                            onCycleAspectRatio()
                        },
                        onResetAspectRatio = {
                            onInteraction()
                            onResetAspectRatio()
                        },
                        onOpenSpeedSheet = {
                            onInteraction()
                            onOpenSpeedSheet()
                        },
                        onCycleAbRepeat = {
                            onInteraction()
                            onCycleAbRepeat()
                        },
                        onCycleOrientation = {
                            onInteraction()
                            onCycleOrientation()
                        },
                        onOpenTracksSheet = {
                            onInteraction()
                            onOpenTracksSheet()
                        },
                        onOpenAudioSheet = {
                            onInteraction()
                            onOpenAudioSheet()
                        },
                        onOpenSubtitlesSheet = {
                            onInteraction()
                            onOpenSubtitlesSheet()
                        },
                        onOpenEffectsSheet = {
                            onInteraction()
                            onOpenEffectsSheet()
                        },
                        onOpenSleepDialog = {
                            onInteraction()
                            onOpenSleepDialog()
                        },
                        onOpenMoreMenu = {
                            onInteraction()
                            onOpenMoreMenu()
                        },
                        onShowTooltip = { tip ->
                            onInteraction()
                            onShowTooltip(tip)
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun VideoBottomActionRow(
    uiState: VideoPlayerUiState,
    hasActiveTracksHighlight: Boolean,
    onToggleLock: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onResetAspectRatio: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onCycleAbRepeat: () -> Unit,
    onCycleOrientation: () -> Unit,
    onOpenTracksSheet: () -> Unit,
    onOpenAudioSheet: () -> Unit,
    onOpenSubtitlesSheet: () -> Unit,
    onOpenEffectsSheet: () -> Unit,
    onOpenSleepDialog: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val context = LocalContext.current
    val mode = uiState.playerControlsMode

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .testTag("video_bottom_action_row_${mode.name.lowercase()}")
    ) {
        val useScroll = when (mode) {
            VideoPlayerControlsMode.MINIMAL -> false
            VideoPlayerControlsMode.STANDARD -> maxWidth < 360.dp
            VideoPlayerControlsMode.FULL -> maxWidth < 430.dp
        }
        val rowMod = if (useScroll) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

        Row(
            modifier = rowMod,
            horizontalArrangement = if (useScroll) Arrangement.spacedBy(4.dp) else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Common 5 icons: Lock, Aspect, Speed, A-B Repeat, Rotate Screen
            VideoOverlayIconButton(
                icon = Icons.Rounded.LockOpen,
                contentDescription = stringResource(R.string.lock_screen),
                onClick = onToggleLock,
                onLongClick = { onShowTooltip("Lock controls") },
                modifier = Modifier.testTag("video_lock_button")
            )

            VideoOverlayIconButton(
                icon = aspectRatioIcon(uiState.aspectRatioMode),
                contentDescription = "${stringResource(R.string.aspect_ratio)}: ${uiState.aspectRatioMode.label}",
                highlighted = uiState.aspectRatioMode != AspectRatioMode.FIT,
                onClick = onCycleAspectRatio,
                onLongClick = onResetAspectRatio,
                modifier = Modifier.testTag("video_aspect_button")
            )

            VideoOverlayIconButton(
                icon = Icons.Rounded.Speed,
                contentDescription = stringResource(R.string.playback_speed),
                highlighted = abs(uiState.playbackSpeed - 1f) > 0.03f,
                onClick = onOpenSpeedSheet,
                onLongClick = {
                    val fmt = String.format(Locale.US, "%.2gx", uiState.playbackSpeed)
                    onShowTooltip("Speed $fmt")
                },
                modifier = Modifier.testTag("video_speed_button")
            )

            VideoOverlayIconButton(
                icon = Icons.Rounded.Repeat,
                contentDescription = stringResource(R.string.ab_repeat),
                highlighted = uiState.abRepeatAMs != null,
                onClick = onCycleAbRepeat,
                onLongClick = {
                    val abTip = when {
                        uiState.abRepeatAMs == null -> "A-B Repeat (tap to set A)"
                        uiState.abRepeatBMs == null -> "Tap to set B point"
                        else -> "A-B Loop active (tap to clear)"
                    }
                    onShowTooltip(abTip)
                },
                modifier = Modifier.testTag("video_ab_quick_button")
            )

            VideoOverlayIconButton(
                icon = Icons.Rounded.ScreenRotation,
                contentDescription = stringResource(R.string.rotate_screen),
                highlighted = uiState.orientationMode != OrientationMode.AUTO,
                onClick = onCycleOrientation,
                onLongClick = { onShowTooltip("Screen orientation: ${uiState.orientationMode.label}") },
                modifier = Modifier.testTag("video_rotate_button")
            )

            when (mode) {
                VideoPlayerControlsMode.MINIMAL -> {
                    // 6th icon: More
                }
                VideoPlayerControlsMode.STANDARD -> {
                    // Adds Tracks + Sleep timer before More (total 8)
                    VideoOverlayIconButton(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = "Tracks",
                        highlighted = hasActiveTracksHighlight,
                        onClick = onOpenTracksSheet,
                        onLongClick = { onShowTooltip("Audio & subtitle tracks") },
                        modifier = Modifier.testTag("video_bottom_tracks_button")
                    )
                    VideoOverlayIconButton(
                        icon = Icons.Rounded.Bedtime,
                        contentDescription = stringResource(R.string.sleep_timer),
                        highlighted = uiState.sleepTimerOption != SleepTimerOption.OFF || uiState.stopAfterThisVideo,
                        onClick = onOpenSleepDialog,
                        onLongClick = { onShowTooltip(context.getString(R.string.sleep_timer)) },
                        modifier = Modifier.testTag("video_bottom_sleep_button")
                    )
                }
                VideoPlayerControlsMode.FULL -> {
                    // Adds Audio, Subtitles, Video Effects, Sleep timer before More (total 10)
                    VideoOverlayIconButton(
                        icon = Icons.Rounded.Audiotrack,
                        contentDescription = stringResource(R.string.audio_tracks),
                        highlighted = uiState.audioEffects.eqEnabled || uiState.audioEffects.monoEnabled || uiState.audioEffects.audioDelayMs != 0L,
                        onClick = onOpenAudioSheet,
                        onLongClick = { onShowTooltip("Audio track & EQ") },
                        modifier = Modifier.testTag("video_audio_pill")
                    )
                    VideoOverlayIconButton(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = stringResource(R.string.subtitles),
                        highlighted = uiState.externalSubtitlesEnabled || uiState.embeddedSubtitleTracks.any { it.isSelected },
                        onClick = onOpenSubtitlesSheet,
                        onLongClick = { onShowTooltip(context.getString(R.string.subtitles)) },
                        modifier = Modifier.testTag("video_subtitles_pill")
                    )
                    VideoOverlayIconButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.video_effects),
                        highlighted = uiState.videoEffects.isActive,
                        onClick = onOpenEffectsSheet,
                        onLongClick = { onShowTooltip(context.getString(R.string.video_effects)) },
                        modifier = Modifier.testTag("video_effects_pill")
                    )
                    VideoOverlayIconButton(
                        icon = Icons.Rounded.Bedtime,
                        contentDescription = stringResource(R.string.sleep_timer),
                        highlighted = uiState.sleepTimerOption != SleepTimerOption.OFF || uiState.stopAfterThisVideo,
                        onClick = onOpenSleepDialog,
                        onLongClick = { onShowTooltip(context.getString(R.string.sleep_timer)) },
                        modifier = Modifier.testTag("video_bottom_sleep_button")
                    )
                }
            }

            VideoOverlayIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.video_tools),
                onClick = onOpenMoreMenu,
                onLongClick = { onShowTooltip("More options") },
                modifier = Modifier.testTag("video_bottom_more_button")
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
    onInteraction: () -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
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
                    .background(Color.White.copy(alpha = 0.16f))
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), offset = Offset(0f, 1f), blurRadius = 3f)
                ),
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
                        onInteraction()
                        if (!scrubbing) onSetPositionUpdatesPaused(true)
                        scrubbing = true
                        scrubFrac = it.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        onInteraction()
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), offset = Offset(0f, 1f), blurRadius = 3f)
                ),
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
