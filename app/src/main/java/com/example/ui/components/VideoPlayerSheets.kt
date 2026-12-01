package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoBookmark
import com.example.data.model.VideoChapter
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoRepeatMode
import com.example.data.model.formatDuration
import com.example.playback.SleepTimerOption
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.VolumeBoostWarning
import com.example.ui.viewmodel.VideoPlayerUiState
import com.example.ui.viewmodel.formatSeekTimestamp
import com.example.ui.viewmodel.parseJumpTimestampToMs
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
    var sliderSpeed by remember(currentSpeed) { mutableFloatStateOf(currentSpeed.coerceIn(0.25f, 4.0f)) }

    VideoPlayerOverlayPanel(
        title = stringResource(R.string.playback_speed),
        headerIcon = Icons.Rounded.Speed,
        headerAction = {
            LiquidGlassSurface(
                shape = RoundedCornerShape(50),
                glowAccent = true
            ) {
                Text(
                    text = String.format(Locale.US, "%.2fx", sliderSpeed),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        },
        onDismiss = onDismiss,
        testTag = "video_speed_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "0.25x to 4.00x • Audio pitch preserved",
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary
            )

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassIconButton(
                    onClick = {
                        val next = (sliderSpeed - 0.05f).coerceIn(0.25f, 4.0f)
                        sliderSpeed = next
                        onSelectSpeed(next)
                    },
                    size = 40.dp,
                    modifier = Modifier.testTag("video_speed_minus_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Slower", tint = glass.textPrimary)
                }

                LiquidGlassSlider(
                    value = sliderSpeed,
                    onValueChange = { raw ->
                        val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)
                        sliderSpeed = snapped
                        onSelectSpeed(snapped)
                    },
                    valueRange = 0.25f..4.0f,
                    accentColor = glass.accentGlow,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("video_speed_slider")
                )

                LiquidGlassIconButton(
                    onClick = {
                        val next = (sliderSpeed + 0.05f).coerceIn(0.25f, 4.0f)
                        sliderSpeed = next
                        onSelectSpeed(next)
                    },
                    size = 40.dp,
                    modifier = Modifier.testTag("video_speed_plus_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Faster", tint = glass.textPrimary)
                }
            }

            Spacer(Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                presets.forEach { preset ->
                    val selected = abs(preset - sliderSpeed) < 0.03f
                    LiquidGlassPill(
                        selected = selected,
                        onClick = {
                            sliderSpeed = preset
                            onSelectSpeed(preset)
                        },
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("video_speed_preset_$preset")
                    ) {
                        Text(
                            text = if (preset == 1.0f) "1.0x Normal" else "${preset}x",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoAspectRatioSheet(
    currentMode: AspectRatioMode,
    zoomScale: Float,
    onSelectMode: (AspectRatioMode) -> Unit,
    onResetZoom: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    VideoPlayerOverlayPanel(
        title = stringResource(R.string.aspect_ratio),
        headerIcon = Icons.Rounded.AspectRatio,
        onDismiss = onDismiss,
        testTag = "video_aspect_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AspectRatioMode.entries.forEach { mode ->
                    val selected = mode == currentMode
                    LiquidGlassPill(
                        selected = selected,
                        onClick = {
                            onSelectMode(mode)
                            onDismiss()
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("aspect_ratio_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }

            if (zoomScale > 1.04f) {
                Spacer(Modifier.height(16.dp))
                LiquidGlassSurface(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ZoomOutMap, contentDescription = null, tint = glass.secondaryAccentGlow)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Custom Pinch Zoom: ${String.format(Locale.US, "%.2fx", zoomScale)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            onResetZoom()
                            onDismiss()
                        }) {
                            Text("Reset", color = glass.accentGlow)
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoToolsSheet(
    uiState: VideoPlayerUiState,
    onSetAbPointA: () -> Unit,
    onSetAbPointB: () -> Unit,
    onClearAbRepeat: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleStopAfterVideo: () -> Unit,
    onStepFrameBack: () -> Unit,
    onStepFrameForward: () -> Unit,
    onOpenJumpToTime: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleBackgroundAudio: () -> Unit,
    onToggleNightMode: () -> Unit,
    onNightDimChange: (Float) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onAutoPipChange: (Boolean) -> Unit,
    onDecoderModeChange: (VideoDecoderMode) -> Unit,
    onToggleCompatibilityEngine: () -> Unit = {},
    onOpenChaptersBookmarks: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onOpenCast: () -> Unit = {},
    onOpenMediaInfo: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    VideoPlayerOverlayPanel(
        title = stringResource(R.string.video_tools),
        onDismiss = onDismiss,
        testTag = "video_tools_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. A-B Repeat Loop
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Repeat, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ab_repeat),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.abRepeatAMs != null || uiState.abRepeatBMs != null) {
                            TextButton(onClick = onClearAbRepeat) {
                                Text("Clear", color = glass.secondaryAccentGlow)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val aLabel = uiState.abRepeatAMs?.let { "A: ${formatSeekTimestamp(it)}" } ?: "Set A"
                        val bLabel = uiState.abRepeatBMs?.let { "B: ${formatSeekTimestamp(it)}" } ?: "Set B"
                        LiquidGlassPill(
                            selected = uiState.abRepeatAMs != null,
                            onClick = onSetAbPointA,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("ab_set_a_button")
                        ) {
                            Text(
                                aLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (uiState.abRepeatAMs != null) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                        LiquidGlassPill(
                            selected = uiState.abRepeatBMs != null,
                            onClick = onSetAbPointB,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("ab_set_b_button")
                        ) {
                            Text(
                                bLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (uiState.abRepeatBMs != null) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }
                }
            }

            // 2. Playlist Playback Modes (Repeat / Shuffle / Stop After Video)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val repeatIcon = if (uiState.repeatMode == VideoRepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                }
                ToolTilePill(
                    icon = repeatIcon,
                    label = uiState.repeatMode.label,
                    active = uiState.repeatMode != VideoRepeatMode.OFF,
                    onClick = onCycleRepeatMode,
                    modifier = Modifier.weight(1f).testTag("video_repeat_pill")
                )
                ToolTilePill(
                    icon = Icons.Rounded.Shuffle,
                    label = if (uiState.shuffleEnabled) "Shuffle On" else "Shuffle",
                    active = uiState.shuffleEnabled,
                    onClick = onToggleShuffle,
                    modifier = Modifier.weight(1f).testTag("video_shuffle_pill")
                )
            }

            // 3. Precision Navigation (Jump to Time + Frame Step Back/Forward)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolTilePill(
                    icon = Icons.Rounded.Schedule,
                    label = stringResource(R.string.jump_to_time),
                    active = false,
                    onClick = {
                        onDismiss()
                        onOpenJumpToTime()
                    },
                    modifier = Modifier.weight(1.2f).testTag("jump_to_time_button")
                )
                ToolTilePill(
                    icon = Icons.Rounded.FastRewind,
                    label = "-1 Frame",
                    active = false,
                    onClick = onStepFrameBack,
                    modifier = Modifier.weight(0.9f).testTag("step_frame_back_button")
                )
                ToolTilePill(
                    icon = Icons.Rounded.FastForward,
                    label = "+1 Frame",
                    active = false,
                    onClick = onStepFrameForward,
                    modifier = Modifier.weight(0.9f).testTag("step_frame_forward_button")
                )
            }

            // 4. Background Audio Play, Sleep Timer, Stop After Video
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolTilePill(
                    icon = Icons.Rounded.Headphones,
                    label = if (uiState.backgroundAudioOnly) "Audio Mode On" else "Audio Only",
                    active = uiState.backgroundAudioOnly,
                    onClick = {
                        onToggleBackgroundAudio()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("video_background_audio_button")
                )
                ToolTilePill(
                    icon = Icons.Rounded.Bedtime,
                    label = if (uiState.sleepRemainingSeconds > 0) {
                        val m = uiState.sleepRemainingSeconds / 60
                        val s = uiState.sleepRemainingSeconds % 60
                        String.format(Locale.US, "Timer %d:%02d", m, s)
                    } else if (uiState.sleepTimerOption == SleepTimerOption.END_OF_TRACK) {
                        "End of Video"
                    } else {
                        "Sleep Timer"
                    },
                    active = uiState.sleepTimerOption != SleepTimerOption.OFF,
                    onClick = {
                        onDismiss()
                        onOpenSleepTimer()
                    },
                    modifier = Modifier.weight(1f).testTag("video_sleep_timer_button")
                )
            }

            ToolTilePill(
                icon = Icons.Rounded.StopCircle,
                label = stringResource(R.string.stop_after_video),
                active = uiState.stopAfterThisVideo,
                onClick = onToggleStopAfterVideo,
                modifier = Modifier.fillMaxWidth().testTag("stop_after_video_button")
            )

            // 4b. Chapters & Bookmarks / Video Queue / Cast to TV / Media Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolTilePill(
                    icon = Icons.Rounded.Bookmarks,
                    label = if (uiState.chapters.isNotEmpty() || uiState.bookmarks.isNotEmpty()) {
                        "Chapters (${uiState.chapters.size + uiState.bookmarks.size})"
                    } else {
                        "Chapters & Marks"
                    },
                    active = uiState.bookmarks.isNotEmpty(),
                    onClick = {
                        onDismiss()
                        onOpenChaptersBookmarks()
                    },
                    modifier = Modifier.weight(1f).testTag("video_chapters_bookmarks_button")
                )
                ToolTilePill(
                    icon = Icons.Rounded.QueueMusic,
                    label = "Queue (${uiState.playlist.size})",
                    active = uiState.playlist.size > 1,
                    onClick = {
                        onDismiss()
                        onOpenQueue()
                    },
                    modifier = Modifier.weight(1f).testTag("video_tools_queue_button")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolTilePill(
                    icon = Icons.Rounded.Cast,
                    label = "Cast to TV",
                    active = false,
                    onClick = {
                        onDismiss()
                        onOpenCast()
                    },
                    modifier = Modifier.weight(1f).testTag("video_tools_cast_button")
                )
                ToolTilePill(
                    icon = Icons.Rounded.Info,
                    label = "Media Info",
                    active = false,
                    onClick = {
                        onDismiss()
                        onOpenMediaInfo()
                    },
                    modifier = Modifier.weight(1f).testTag("video_tools_info_button")
                )
            }

            // 5. Volume (100% default, optional Boost cap from Settings > Video > Volume boost)
            val maxVolPercent = uiState.volumeBoostOption.maxPercent
            val isBoosted = uiState.volumePercent > 100
            val volAccent = if (isBoosted) VolumeBoostWarning else glass.accentGlow
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = volAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (maxVolPercent > 100) "Volume (Boost up to $maxVolPercent%)" else "Volume",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (isBoosted) {
                                "${uiState.volumePercent}% BOOST"
                            } else {
                                "${uiState.volumePercent}%"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = volAccent
                        )
                    }
                    LiquidGlassSlider(
                        value = uiState.volumePercent.coerceIn(0, maxVolPercent).toFloat(),
                        onValueChange = { onVolumePercentChange(it.roundToInt()) },
                        valueRange = 0f..maxVolPercent.toFloat(),
                        accentColor = volAccent,
                        modifier = Modifier.testTag("volume_boost_slider")
                    )
                }
            }

            // 6. Night Mode + Dimmer Filter
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.night_mode),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.isNightModeEnabled,
                            onCheckedChange = { onToggleNightMode() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = glass.accentGlow.copy(alpha = 0.72f),
                                checkedBorderColor = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("video_night_mode_switch")
                        )
                    }
                    if (uiState.isNightModeEnabled) {
                        Text(
                            text = "Screen Dim Filter: ${(uiState.nightDimAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                        LiquidGlassSlider(
                            value = uiState.nightDimAlpha,
                            onValueChange = onNightDimChange,
                            valueRange = 0.15f..0.80f,
                            accentColor = glass.auroraViolet
                        )
                    }
                }
            }

            // 7. Auto PiP & Decoder Selection
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.auto_pip),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.autoPipEnabled,
                            onCheckedChange = onAutoPipChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = glass.accentGlow.copy(alpha = 0.72f),
                                checkedBorderColor = Color.White.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("video_auto_pip_switch")
                        )
                    }

                    HorizontalDivider(color = glass.glassBorderEdge.copy(alpha = 0.45f))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = glass.secondaryAccentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.decoder_mode),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoDecoderMode.entries.forEach { mode ->
                            val selected = !uiState.isUsingCompatibilityEngine && uiState.decoderMode == mode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onDecoderModeChange(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("video_decoder_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }
                    ToolTilePill(
                        icon = Icons.Rounded.Videocam,
                        label = if (uiState.isUsingCompatibilityEngine) {
                            "Compatibility engine (libVLC) • On"
                        } else {
                            "Play with compatibility engine"
                        },
                        active = uiState.isUsingCompatibilityEngine,
                        onClick = {
                            onDismiss()
                            onToggleCompatibilityEngine()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_tools_compat_engine_button")
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ToolTilePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    LiquidGlassPill(
        selected = active,
        onClick = onClick,
        modifier = modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) glass.onSelectedContainer else glass.accentGlow,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) glass.onSelectedContainer else glass.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun JumpToTimeDialog(
    currentPositionMs: Long,
    durationMs: Long,
    onJumpToTime: (String) -> Boolean,
    onJumpOffsetMs: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var input by remember {
        mutableStateOf(
            if (durationMs >= 3600_000L) {
                val totalSec = currentPositionMs / 1000L
                String.format(
                    Locale.US,
                    "%02d:%02d:%02d",
                    totalSec / 3600L,
                    (totalSec % 3600L) / 60L,
                    totalSec % 60L
                )
            } else {
                formatSeekTimestamp(currentPositionMs)
            }
        )
    }
    val parsedPreview = remember(input, durationMs) {
        parseJumpTimestampToMs(input, if (durationMs > 0L) durationMs else Long.MAX_VALUE)
    }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.jump_to_time),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Video length: ${formatDuration(durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = input,
                onValueChange = { raw ->
                    if (raw.length <= 10 && raw.all { it.isDigit() || it == ':' }) {
                        input = raw
                    }
                },
                singleLine = true,
                label = { Text(stringResource(R.string.jump_to_time_hint)) },
                placeholder = { Text("00:01:30") },
                isError = input.isNotBlank() && parsedPreview == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("jump_time_input")
            )

            if (parsedPreview != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Target: ${formatSeekTimestamp(parsedPreview)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentGlow
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("-1m" to -60_000L, "+1m" to 60_000L, "+5m" to 300_000L).forEach { (lbl, offset) ->
                    LiquidGlassPill(
                        onClick = {
                            onJumpOffsetMs(offset)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                LiquidGlassPill(
                    selected = parsedPreview != null,
                    onClick = if (parsedPreview != null) {
                        { if (onJumpToTime(input)) onDismiss() }
                    } else null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .testTag("jump_time_confirm")
                ) {
                    Text(
                        text = "Jump",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (parsedPreview != null) glass.onSelectedContainer else glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VideoSleepTimerDialog(
    current: SleepTimerOption,
    remainingSeconds: Int,
    stopAfterThisVideo: Boolean,
    onSelectOption: (SleepTimerOption) -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onToggleStopAfterVideo: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val initialMins = remember(current, remainingSeconds) {
        when {
            remainingSeconds > 0 -> ((remainingSeconds + 59) / 60).coerceIn(1, 180)
            current.minutes > 0 -> current.minutes
            else -> 30
        }
    }
    var selectedMinutes by remember { mutableIntStateOf(initialMins) }
    var minutesInput by remember { mutableStateOf(initialMins.toString()) }
    var endOfVideoSelected by remember { mutableStateOf(current == SleepTimerOption.END_OF_TRACK) }
    val parsedInputMinutes = minutesInput.toIntOrNull()?.takeIf { it in 1..240 }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = glass.secondaryAccentGlow)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Video Sleep Timer",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = if (remainingSeconds > 0) {
                                "Pauses video in ${remainingSeconds / 60}:${String.format(Locale.US, "%02d", remainingSeconds % 60)}"
                            } else {
                                "Video playback will pause when timer ends"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 15, 30).forEach { mins ->
                        val active = !endOfVideoSelected && parsedInputMinutes == mins
                        LiquidGlassPill(
                            selected = active,
                            onClick = {
                                endOfVideoSelected = false
                                selectedMinutes = mins
                                minutesInput = mins.toString()
                            },
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text(
                                "${mins}m",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(45, 60, 90).forEach { mins ->
                        val active = !endOfVideoSelected && parsedInputMinutes == mins
                        LiquidGlassPill(
                            selected = active,
                            onClick = {
                                endOfVideoSelected = false
                                selectedMinutes = mins
                                minutesInput = mins.toString()
                            },
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text(
                                "${mins}m",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }
                    LiquidGlassPill(
                        selected = endOfVideoSelected,
                        onClick = { endOfVideoSelected = true },
                        modifier = Modifier.weight(1.3f).height(38.dp)
                    ) {
                        Text(
                            "End Video",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (endOfVideoSelected) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = { raw ->
                        val filtered = raw.filter(Char::isDigit).take(3)
                        minutesInput = filtered
                        endOfVideoSelected = false
                        filtered.toIntOrNull()?.let { v ->
                            if (v > 0) selectedMinutes = v.coerceIn(1, 240)
                        }
                    },
                    singleLine = true,
                    label = { Text("Custom minutes (1–240)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LiquidGlassSlider(
                    value = selectedMinutes.coerceIn(1, 120).toFloat(),
                    onValueChange = {
                        val m = it.toInt().coerceIn(1, 120)
                        selectedMinutes = m
                        minutesInput = m.toString()
                        endOfVideoSelected = false
                    },
                    valueRange = 1f..120f,
                    accentColor = glass.secondaryAccentGlow
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleStopAfterVideo() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.stop_after_video),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = stopAfterThisVideo,
                        onCheckedChange = { onToggleStopAfterVideo() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = glass.accentGlow.copy(alpha = 0.72f),
                            checkedBorderColor = Color.White.copy(alpha = 0.6f)
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))
                val canStart = endOfVideoSelected || parsedInputMinutes != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (current != SleepTimerOption.OFF) {
                        TextButton(onClick = {
                            onSelectOption(SleepTimerOption.OFF)
                            onDismiss()
                        }) {
                            Text(stringResource(R.string.sleep_timer_turn_off), color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel), color = glass.textSecondary)
                        }
                        LiquidGlassPill(
                            selected = canStart,
                            onClick = if (canStart) {
                                {
                                    if (endOfVideoSelected) {
                                        onSelectOption(SleepTimerOption.END_OF_TRACK)
                                        onDismiss()
                                    } else if (parsedInputMinutes != null) {
                                        onSelectMinutes(parsedInputMinutes)
                                        onDismiss()
                                    }
                                }
                            } else null,
                            modifier = Modifier.minimumInteractiveComponentSize().height(40.dp)
                        ) {
                            Text(
                                text = if (endOfVideoSelected) "At End" else "Start (${parsedInputMinutes ?: selectedMinutes}m)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (canStart) glass.onSelectedContainer else glass.textSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixashSettingsSheet(
    decoderMode: VideoDecoderMode,
    autoPipEnabled: Boolean,
    themeMode: ThemeMode,
    subtitleSize: SubtitleSizeOption,
    onSelectDecoderMode: (VideoDecoderMode) -> Unit,
    onSetAutoPip: (Boolean) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSubtitleSize: (SubtitleSizeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )

            // Video Decoder Setting
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.decoder_mode),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                    }
                    VideoDecoderMode.entries.forEach { mode ->
                        val selected = mode == decoderMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                glass.accentGlow.copy(alpha = if (glass.isDark) 0.36f else 0.65f),
                                                glass.secondaryAccentGlow.copy(alpha = if (glass.isDark) 0.24f else 0.45f)
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (selected) Color.White.copy(alpha = 0.72f) else glass.glassBorderEdge.copy(alpha = 0.35f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectDecoderMode(mode) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_decoder_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = glass.accentGlow)
                            }
                        }
                    }
                }
            }

            // Auto Picture-in-Picture
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null, tint = glass.secondaryAccentGlow, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auto_pip),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "Enter PiP automatically when leaving active video",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    Switch(
                        checked = autoPipEnabled,
                        onCheckedChange = onSetAutoPip,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = glass.accentGlow.copy(alpha = 0.72f),
                            checkedBorderColor = Color.White.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("settings_auto_pip_switch")
                    )
                }
            }

            // Theme Mode
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Appearance Theme",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = mode == themeMode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectThemeMode(mode) },
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Text(
                                    text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Default Subtitle Size
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.subtitle_size),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubtitleSizeOption.entries.forEach { size ->
                            val selected = size == subtitleSize
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectSubtitleSize(size) },
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Text(
                                    text = size.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoChaptersBookmarksSheet(
    chapters: List<VideoChapter>,
    bookmarks: List<VideoBookmark>,
    currentPositionMs: Long,
    onJumpToMs: (Long) -> Unit,
    onAddBookmark: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var bookmarkLabel by remember { mutableStateOf("") }

    VideoPlayerOverlayPanel(
        title = "Chapters & Bookmarks",
        headerIcon = Icons.Rounded.Bookmarks,
        onDismiss = onDismiss,
        testTag = "video_chapters_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quick add bookmark at current position
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Add bookmark at ${formatSeekTimestamp(currentPositionMs)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.accentGlow
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = bookmarkLabel,
                            onValueChange = { if (it.length <= 48) bookmarkLabel = it },
                            placeholder = { Text("Label (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                onAddBookmark(bookmarkLabel)
                                bookmarkLabel = ""
                            },
                            modifier = Modifier
                                .size(width = 56.dp, height = 50.dp)
                                .testTag("add_bookmark_confirm_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save bookmark", tint = glass.onSelectedContainer)
                        }
                    }
                }
            }

            if (bookmarks.isNotEmpty()) {
                Text(
                    text = "Saved Bookmarks (${bookmarks.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary
                )
                bookmarks.forEach { bm ->
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        onClick = {
                            onJumpToMs(bm.positionMs)
                            onDismiss()
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(glass.secondaryAccentGlow.copy(alpha = 0.25f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = formatSeekTimestamp(bm.positionMs),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.secondaryAccentGlow
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = bm.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteBookmark(bm.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Remove bookmark",
                                    tint = glass.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (chapters.isNotEmpty()) {
                Text(
                    text = "Embedded Chapters (${chapters.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary
                )
                chapters.forEachIndexed { idx, ch ->
                    val isCurrent = currentPositionMs >= ch.startMs &&
                        (ch.endMs <= 0L || currentPositionMs < ch.endMs)
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        glowAccent = isCurrent,
                        onClick = {
                            onJumpToMs(ch.startMs)
                            onDismiss()
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.List,
                                contentDescription = null,
                                tint = if (isCurrent) glass.accentGlow else glass.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = ch.title.ifBlank { "Chapter ${idx + 1}" },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (isCurrent) glass.accentGlow else glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatSeekTimestamp(ch.startMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCurrent) glass.accentGlow else glass.textSecondary
                            )
                        }
                    }
                }
            } else if (bookmarks.isEmpty()) {
                Text(
                    text = "No embedded MKV/MP4 chapters found in this video. Use the box above to drop your own timeline bookmarks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

