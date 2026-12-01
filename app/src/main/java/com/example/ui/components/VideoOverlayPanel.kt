package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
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
import com.example.data.model.VideoRepeatMode
import com.example.playback.SleepTimerOption
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.videoDarkGlassColors
import com.example.ui.viewmodel.OrientationMode
import com.example.ui.viewmodel.VideoPlayerUiState

private val VideoPanelSolidBg = Color(0xFF18181D)
private val VideoPanelItemBg = Color(0xFF222229)

@Composable
fun VideoPlayerOverlayPanel(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "video_overlay_panel",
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
                    .background(Color.Black.copy(alpha = 0.56f))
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
    onTakeScreenshot: () -> Unit,
    onCycleOrientation: () -> Unit,
    onOpenEffectsSheet: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleBackgroundAudio: () -> Unit,
    onOpenCast: () -> Unit,
    onToggleCompatibilityEngine: () -> Unit,
    onOpenChaptersSheet: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenJumpDialog: () -> Unit,
    onOpenSleepDialog: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onOpenMediaInfoDialog: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onDismiss: () -> Unit
) {
    VideoPlayerOverlayPanel(
        title = "More Options",
        onDismiss = onDismiss,
        testTag = "video_more_menu_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VideoMoreActionRow(
                icon = Icons.Rounded.CameraAlt,
                label = stringResource(R.string.take_screenshot),
                onClick = {
                    onDismiss()
                    onTakeScreenshot()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.ScreenRotation,
                label = "Rotate (${uiState.orientationMode.label})",
                checked = uiState.orientationMode != OrientationMode.AUTO,
                onClick = {
                    onDismiss()
                    onCycleOrientation()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.video_effects),
                checked = uiState.videoEffects.isActive,
                onClick = {
                    onDismiss()
                    onOpenEffectsSheet()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.DarkMode,
                label = stringResource(R.string.night_mode),
                checked = uiState.isNightModeEnabled,
                onClick = {
                    onDismiss()
                    onToggleNightMode()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Headphones,
                label = stringResource(R.string.background_audio_play),
                checked = uiState.backgroundAudioOnly,
                onClick = {
                    onDismiss()
                    onToggleBackgroundAudio()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Cast,
                label = stringResource(R.string.cast_to_tv),
                onClick = {
                    onDismiss()
                    onOpenCast()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Videocam,
                label = if (uiState.isUsingCompatibilityEngine) {
                    "Compatibility engine • On"
                } else {
                    "Play with compatibility engine"
                },
                checked = uiState.isUsingCompatibilityEngine,
                testTag = "video_more_compat_engine_button",
                onClick = {
                    onDismiss()
                    onToggleCompatibilityEngine()
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = Color.White.copy(alpha = 0.12f)
            )

            VideoMoreActionRow(
                icon = Icons.Rounded.Bookmarks,
                label = "Chapters & Bookmarks",
                onClick = {
                    onDismiss()
                    onOpenChaptersSheet()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.QueueMusic,
                label = "Video Queue (${uiState.playlist.size})",
                onClick = {
                    onDismiss()
                    onOpenQueueSheet()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Schedule,
                label = stringResource(R.string.jump_to_time),
                onClick = {
                    onDismiss()
                    onOpenJumpDialog()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Bedtime,
                label = stringResource(R.string.sleep_timer),
                checked = uiState.sleepTimerOption != SleepTimerOption.OFF,
                onClick = {
                    onDismiss()
                    onOpenSleepDialog()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Repeat,
                label = uiState.repeatMode.label,
                checked = uiState.repeatMode != VideoRepeatMode.OFF,
                onClick = {
                    onCycleRepeat()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Shuffle,
                label = if (uiState.shuffleEnabled) "Shuffle • On" else "Shuffle",
                checked = uiState.shuffleEnabled,
                onClick = {
                    onToggleShuffle()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Info,
                label = stringResource(R.string.menu_video_details),
                onClick = {
                    onDismiss()
                    onOpenMediaInfoDialog()
                }
            )
            VideoMoreActionRow(
                icon = Icons.Rounded.Tune,
                label = "All Video Tools",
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
private fun VideoMoreActionRow(
    icon: ImageVector,
    label: String,
    checked: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val glass = LocalPixashColors.current
    val baseMod = Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .background(if (checked) VideoPanelItemBg else Color.Transparent)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 11.dp)

    Row(
        modifier = if (testTag != null) baseMod.testTag(testTag) else baseMod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) glass.accentGlow else Color.White.copy(alpha = 0.86f),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (checked) glass.accentGlow else Color.White,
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
