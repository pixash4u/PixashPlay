package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoRepeatMode
import com.example.playback.SleepTimerOption
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta
import com.example.ui.theme.videoDarkGlassColors
import com.example.ui.viewmodel.OrientationMode
import com.example.ui.viewmodel.VideoPlayerUiState
import kotlin.math.roundToInt

private val VideoPanelSolidBg = Color(0xFF18181D)
private val VideoPanelItemBg = Color(0xFF222229)

@Composable
fun VideoPlayerOverlayPanel(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "video_overlay_panel",
    scrimAlpha: Float = 0.56f,
    headerIcon: ImageVector? = null,
    headerAction: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onDismiss)

    val darkVideoColors = remember { videoDarkGlassColors() }
    CompositionLocalProvider(LocalPixashColors provides darkVideoColors) {
        val glass = LocalPixashColors.current
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag(testTag)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("${testTag}_scrim")
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isLandscape = maxWidth > maxHeight
                val panelShape = if (isLandscape) {
                    RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                } else {
                    RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                }
                val panelModifier = if (isLandscape) {
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(minOf(400.dp, maxWidth * 0.48f))
                        .fillMaxHeight()
                        .clip(panelShape)
                        .background(VideoPanelSolidBg)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), panelShape)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(max = maxHeight * 0.85f)
                        .clip(panelShape)
                        .background(VideoPanelSolidBg)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), panelShape)
                        .navigationBarsPadding()
                }

                Column(
                    modifier = panelModifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    if (!isLandscape) {
                        Box(
                            modifier = Modifier
                                .padding(top = 10.dp, bottom = 2.dp)
                                .align(Alignment.CenterHorizontally)
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f))
                        )
                    } else {
                        Spacer(Modifier.height(6.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (headerIcon != null) {
                            Icon(
                                imageVector = headerIcon,
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        headerAction()
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("video_overlay_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = Color.White
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun VideoMoreMenuOverlay(
    uiState: VideoPlayerUiState,
    zoomScale: Float = 1f,
    onResetPinchZoom: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    onTakeScreenshot: () -> Unit,
    onCycleOrientation: () -> Unit,
    onOpenEffectsSheet: () -> Unit,
    onApplyFilterPreset: (VideoFilterPreset) -> Unit = {},
    onToggleFlipH: () -> Unit = {},
    onToggleFlipV: () -> Unit = {},
    onRotateVideo90: () -> Unit = {},
    onOpenAspectRatioSheet: () -> Unit = {},
    onToggleNightMode: () -> Unit,
    onNightDimChange: (Float) -> Unit = {},
    onToggleBackgroundAudio: () -> Unit,
    onOpenCast: () -> Unit,
    onToggleDecoderMode: () -> Unit = {},
    onToggleAutoPip: () -> Unit = {},
    onPopOutPip: () -> Unit = {},
    onToggleCompatibilityEngine: () -> Unit,
    onOpenAudioSheet: () -> Unit = {},
    onVolumePercentChange: (Int) -> Unit = {},
    onOpenSubtitlesSheet: () -> Unit = {},
    onLoadExternalSubtitle: () -> Unit = {},
    onOpenOnlineSubtitleSearch: () -> Unit = {},
    onOpenChaptersSheet: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenJumpDialog: () -> Unit,
    onOpenSleepDialog: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetAbPointA: () -> Unit = {},
    onSetAbPointB: () -> Unit = {},
    onClearAbRepeat: () -> Unit = {},
    onToggleShuffle: () -> Unit,
    onToggleStopAfterVideo: () -> Unit = {},
    onToggleBackgroundFill: () -> Unit = {},
    onStepFrameBack: () -> Unit = {},
    onStepFrameForward: () -> Unit = {},
    onOpenMediaInfoDialog: () -> Unit,
    onShareVideo: () -> Unit = {},
    onDeleteVideo: () -> Unit = {},
    onSetAsRingtone: (() -> Unit)? = null,
    onOpenToolsSheet: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current

    VideoPlayerOverlayPanel(
        title = "More Options",
        onDismiss = onDismiss,
        scrimAlpha = 0.18f,
        testTag = "video_more_menu_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. PLAYBACK GROUP
            MoreMenuGroupHeader("Playback")
            VideoMoreActionRow(
                icon = if (uiState.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                label = if (uiState.isLocked) {
                    stringResource(R.string.unlock_screen)
                } else {
                    stringResource(R.string.lock_screen)
                },
                checked = uiState.isLocked,
                testTag = "video_more_lock_button",
                onClick = {
                    onDismiss()
                    onToggleLock()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Bedtime,
                label = if (uiState.sleepTimerOption != SleepTimerOption.OFF) {
                    val mins = (uiState.sleepRemainingSeconds / 60).coerceAtLeast(1)
                    "${stringResource(R.string.sleep_timer)} • ${mins}m"
                } else stringResource(R.string.sleep_timer),
                checked = uiState.sleepTimerOption != SleepTimerOption.OFF,
                testTag = "video_more_sleep_button",
                onClick = {
                    onDismiss()
                    onOpenSleepDialog()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Repeat,
                label = uiState.repeatMode.label,
                checked = uiState.repeatMode != VideoRepeatMode.OFF,
                testTag = "video_more_repeat_button",
                onClick = onCycleRepeat
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VideoPanelItemBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("video_more_ab_repeat_row"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val abStatus = when {
                    uiState.abRepeatAMs != null && uiState.abRepeatBMs != null ->
                        "A ${com.example.data.model.formatDuration(uiState.abRepeatAMs)} • B ${com.example.data.model.formatDuration(uiState.abRepeatBMs)}"
                    uiState.abRepeatAMs != null ->
                        "A ${com.example.data.model.formatDuration(uiState.abRepeatAMs)} • B not set"
                    else -> "Off"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Repeat, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ab_repeat),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = abStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.abRepeatAMs != null) glass.accentGlow else Color.White.copy(alpha = 0.6f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiquidGlassPill(
                        selected = uiState.abRepeatAMs != null,
                        onClick = onSetAbPointA,
                        modifier = Modifier.weight(1f).height(32.dp).testTag("video_more_ab_set_a")
                    ) {
                        Text(
                            text = "Set A",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.abRepeatAMs != null) glass.onSelectedContainer else Color.White
                        )
                    }
                    LiquidGlassPill(
                        selected = uiState.abRepeatBMs != null,
                        onClick = onSetAbPointB,
                        modifier = Modifier.weight(1f).height(32.dp).testTag("video_more_ab_set_b")
                    ) {
                        Text(
                            text = "Set B",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.abRepeatBMs != null) glass.onSelectedContainer else Color.White
                        )
                    }
                    LiquidGlassPill(
                        selected = false,
                        onClick = onClearAbRepeat,
                        modifier = Modifier.weight(1f).height(32.dp).testTag("video_more_ab_clear")
                    ) {
                        Text("Clear", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            VideoMoreActionRow(
                icon = Icons.Rounded.Shuffle,
                label = if (uiState.shuffleEnabled) "Shuffle • On" else "Shuffle",
                checked = uiState.shuffleEnabled,
                testTag = "video_more_shuffle_button",
                onClick = onToggleShuffle
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.StopCircle,
                label = if (uiState.stopAfterThisVideo) "Stop after this video • On" else "Stop after this video",
                checked = uiState.stopAfterThisVideo,
                testTag = "video_more_stop_after_button",
                onClick = onToggleStopAfterVideo
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Schedule,
                label = stringResource(R.string.jump_to_time),
                testTag = "video_more_jump_button",
                onClick = {
                    onDismiss()
                    onOpenJumpDialog()
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassPill(
                    selected = false,
                    onClick = onStepFrameBack,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("video_more_step_back_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FastRewind, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Step -1F", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                LiquidGlassPill(
                    selected = false,
                    onClick = onStepFrameForward,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("video_more_step_forward_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Step +1F", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
            VideoMoreActionRow(
                icon = Icons.Rounded.Bookmarks,
                label = "Bookmarks & Chapters",
                testTag = "video_more_chapters_button",
                onClick = {
                    onDismiss()
                    onOpenChaptersSheet()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.QueueMusic,
                label = "Video Queue (${uiState.playlist.size})",
                testTag = "video_more_queue_button",
                onClick = {
                    onDismiss()
                    onOpenQueueSheet()
                }
            )

            MoreMenuDivider()

            // 2. AUDIO GROUP
            MoreMenuGroupHeader("Audio")
            VideoMoreActionRow(
                icon = Icons.Rounded.Audiotrack,
                label = "Audio Track, EQ & Sync",
                checked = uiState.audioEffects.eqEnabled || uiState.audioEffects.monoEnabled || uiState.audioEffects.audioDelayMs != 0L,
                testTag = "video_more_audio_eq_button",
                onClick = {
                    onDismiss()
                    onOpenAudioSheet()
                }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VideoPanelItemBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (uiState.volumePercent > 100) "Volume Boost" else "Volume",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${uiState.volumePercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.accentGlow
                    )
                }
                val maxVol = uiState.volumeBoostOption.maxPercent.coerceAtLeast(100).toFloat()
                LiquidGlassSlider(
                    value = uiState.volumePercent.toFloat().coerceIn(0f, maxVol),
                    onValueChange = { onVolumePercentChange(it.roundToInt()) },
                    valueRange = 0f..maxVol,
                    accentColor = glass.accentGlow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_more_volume_slider")
                )
            }

            MoreMenuDivider()

            // 3. SUBTITLES GROUP
            MoreMenuGroupHeader("Subtitles")
            VideoMoreActionRow(
                icon = Icons.Rounded.Subtitles,
                label = "Subtitles, Delay & Style",
                checked = uiState.externalSubtitlesEnabled || uiState.embeddedSubtitleTracks.any { it.isSelected },
                testTag = "video_more_subtitles_button",
                onClick = {
                    onDismiss()
                    onOpenSubtitlesSheet()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.FileOpen,
                label = if (uiState.externalSubtitlesEnabled && uiState.externalSubtitleName != null) {
                    "Local Sub: ${uiState.externalSubtitleName}"
                } else "Load Local Subtitle File",
                checked = uiState.externalSubtitlesEnabled,
                testTag = "video_more_load_sub_button",
                onClick = {
                    onDismiss()
                    onLoadExternalSubtitle()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Search,
                label = "Search Online Subtitles",
                testTag = "video_more_online_sub_button",
                onClick = {
                    onDismiss()
                    onOpenOnlineSubtitleSearch()
                }
            )

            MoreMenuDivider()

            // 4. VIDEO GROUP
            MoreMenuGroupHeader("Video")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VideoFilterPreset.entries.forEach { preset ->
                    val selected = uiState.videoEffects.preset == preset
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onApplyFilterPreset(preset) },
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("video_more_preset_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) glass.onSelectedContainer else Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
            VideoMoreActionRow(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.video_effects),
                checked = uiState.videoEffects.isActive,
                testTag = "video_more_effects_button",
                onClick = {
                    onDismiss()
                    onOpenEffectsSheet()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.AspectRatio,
                label = "Background fill (blur letterbox)",
                checked = uiState.videoEffects.backgroundFillEnabled,
                testTag = "video_more_background_fill_button",
                onClick = onToggleBackgroundFill
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LiquidGlassPill(
                    selected = uiState.videoEffects.flipHorizontal,
                    onClick = onToggleFlipH,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag("video_more_flip_h")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Flip,
                            contentDescription = null,
                            tint = if (uiState.videoEffects.flipHorizontal) glass.onSelectedContainer else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Flip H",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.videoEffects.flipHorizontal) glass.onSelectedContainer else Color.White
                        )
                    }
                }
                LiquidGlassPill(
                    selected = uiState.videoEffects.flipVertical,
                    onClick = onToggleFlipV,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag("video_more_flip_v")
                ) {
                    Text(
                        "Flip V",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.videoEffects.flipVertical) glass.onSelectedContainer else Color.White
                    )
                }
                LiquidGlassPill(
                    selected = uiState.videoEffects.rotationDegrees != 0,
                    onClick = onRotateVideo90,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag("video_more_rotate_90")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.RotateRight,
                            contentDescription = null,
                            tint = if (uiState.videoEffects.rotationDegrees != 0) glass.onSelectedContainer else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "${uiState.videoEffects.rotationDegrees}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.videoEffects.rotationDegrees != 0) glass.onSelectedContainer else Color.White
                        )
                    }
                }
            }
            VideoMoreActionRow(
                icon = Icons.Rounded.AspectRatio,
                label = "${stringResource(R.string.aspect_ratio)} (${uiState.aspectRatioMode.label})",
                testTag = "video_more_aspect_button",
                onClick = {
                    onDismiss()
                    onOpenAspectRatioSheet()
                }
            )
            if (zoomScale > 1.04f) {
                VideoMoreActionRow(
                    icon = Icons.Rounded.ZoomOutMap,
                    label = "Reset Pinch Zoom (${String.format(java.util.Locale.US, "%.1fx", zoomScale)})",
                    checked = true,
                    testTag = "video_more_reset_zoom_button",
                    onClick = {
                        onResetPinchZoom()
                        onDismiss()
                    }
                )
            }
            VideoMoreActionRow(
                icon = Icons.Rounded.ScreenRotation,
                label = "Rotate Screen (${uiState.orientationMode.label})",
                checked = uiState.orientationMode != OrientationMode.AUTO,
                testTag = "video_more_rotate_screen_button",
                onClick = {
                    onDismiss()
                    onCycleOrientation()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Memory,
                label = if (uiState.decoderMode == VideoDecoderMode.SOFTWARE) "Decoder: Software (SW)" else "Decoder: Hardware (HW)",
                checked = uiState.decoderMode == VideoDecoderMode.SOFTWARE,
                testTag = "video_more_decoder_button",
                onClick = onToggleDecoderMode
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Videocam,
                label = if (uiState.isUsingCompatibilityEngine) {
                    "Compatibility engine (libVLC) • On"
                } else {
                    "Play with compatibility engine (libVLC)"
                },
                checked = uiState.isUsingCompatibilityEngine,
                testTag = "video_more_compat_engine_button",
                onClick = {
                    onDismiss()
                    onToggleCompatibilityEngine()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.PictureInPictureAlt,
                label = if (uiState.autoPipEnabled) "Auto Picture-in-Picture • On" else "Auto Picture-in-Picture • Off",
                checked = uiState.autoPipEnabled,
                testTag = "video_more_auto_pip_button",
                onClick = onToggleAutoPip
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.OpenInNew,
                label = stringResource(R.string.pop_out_window),
                testTag = "video_more_popout_pip_button",
                onClick = {
                    onDismiss()
                    onPopOutPip()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.DarkMode,
                label = stringResource(R.string.night_mode),
                checked = uiState.isNightModeEnabled,
                testTag = "video_more_night_mode_button",
                onClick = onToggleNightMode
            )
            if (uiState.isNightModeEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VideoPanelItemBg)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Night dim",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(uiState.nightDimAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentGlow
                        )
                    }
                    LiquidGlassSlider(
                        value = uiState.nightDimAlpha.coerceIn(0.15f, 0.85f),
                        onValueChange = onNightDimChange,
                        valueRange = 0.15f..0.85f,
                        accentColor = glass.accentGlow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_more_night_dim_slider")
                    )
                }
            }

            MoreMenuDivider()

            // 5. TOOLS GROUP
            MoreMenuGroupHeader("Tools")
            VideoMoreActionRow(
                icon = Icons.Rounded.CameraAlt,
                label = stringResource(R.string.take_screenshot),
                testTag = "video_more_screenshot_button",
                onClick = {
                    onDismiss()
                    onTakeScreenshot()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Cast,
                label = stringResource(R.string.cast_to_tv),
                testTag = "video_more_cast_button",
                onClick = {
                    onDismiss()
                    onOpenCast()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Headphones,
                label = stringResource(R.string.background_audio_play),
                checked = uiState.backgroundAudioOnly,
                testTag = "video_more_bg_audio_button",
                onClick = {
                    onDismiss()
                    onToggleBackgroundAudio()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Info,
                label = stringResource(R.string.menu_video_details),
                testTag = "video_more_info_button",
                onClick = {
                    onDismiss()
                    onOpenMediaInfoDialog()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Share,
                label = "Share",
                testTag = "video_more_share_button",
                onClick = {
                    onDismiss()
                    onShareVideo()
                }
            )
            if (onSetAsRingtone != null && uiState.mediaItem?.isVideo == false) {
                VideoMoreActionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    label = "Set as ringtone",
                    testTag = "video_more_ringtone_button",
                    onClick = {
                        onDismiss()
                        onSetAsRingtone()
                    }
                )
            }
            VideoMoreActionRow(
                icon = Icons.Rounded.Delete,
                label = "Delete",
                tintColor = PixashMagenta,
                testTag = "video_more_delete_button",
                onClick = {
                    onDismiss()
                    onDeleteVideo()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Tune,
                label = "All Video Tools",
                testTag = "video_more_all_tools_button",
                onClick = {
                    onDismiss()
                    onOpenToolsSheet()
                }
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MoreMenuGroupHeader(title: String) {
    val glass = LocalPixashColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = glass.accentGlow,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun MoreMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 6.dp),
        color = Color.White.copy(alpha = 0.12f)
    )
}

@Composable
private fun VideoMoreActionRow(
    icon: ImageVector,
    label: String,
    checked: Boolean = false,
    tintColor: Color? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val glass = LocalPixashColors.current
    val resolvedTint = tintColor ?: if (checked) glass.accentGlow else Color.White.copy(alpha = 0.86f)
    val resolvedText = tintColor ?: if (checked) glass.accentGlow else Color.White
    val baseMod = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .background(if (checked) VideoPanelItemBg else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)

    Row(
        modifier = if (testTag != null) baseMod.testTag(testTag) else baseMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = resolvedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = glass.accentGlow,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
