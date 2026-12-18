package com.example.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.formatDuration
import com.example.playback.SleepTimerOption
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.UpNextVideoItem
import com.example.ui.viewmodel.VideoPlayerUiState
import java.util.Locale
import kotlin.math.abs

@Composable
fun VideoPortraitDetailSection(
    uiState: VideoPlayerUiState,
    resolvedDurationMs: Long,
    onOpenTracks: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenMediaInfo: () -> Unit,
    onSelectUpNext: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalPixashColors.current
    val accent = MaterialTheme.colorScheme.primary
    val item = uiState.mediaItem
    val details = uiState.liveMediaDetails

    val hasTracksActive = uiState.externalSubtitlesEnabled ||
        uiState.embeddedSubtitleTracks.any { it.isSelected } ||
        uiState.audioEffects.eqEnabled ||
        uiState.audioEffects.monoEnabled ||
        uiState.audioEffects.audioDelayMs != 0L ||
        uiState.subtitleDelayMs != 0L
    val hasSpeedChanged = abs(uiState.playbackSpeed - 1f) > 0.03f
    val hasEffectsActive = uiState.videoEffects.isActive && !uiState.thermalEffectsDisabled
    val hasSleepActive = uiState.sleepTimerOption != SleepTimerOption.OFF || uiState.stopAfterThisVideo

    val infoChips = remember(
        uiState.videoWidth,
        uiState.videoHeight,
        details,
        item,
        resolvedDurationMs,
        uiState.audioTracks
    ) {
        buildList<String> {
            val w = details?.width?.takeIf { it > 0 } ?: uiState.videoWidth
            val h = details?.height?.takeIf { it > 0 } ?: uiState.videoHeight
            if (w > 0 && h > 0) {
                val shortSide = minOf(w, h)
                val tier = when {
                    shortSide >= 2100 -> "4K"
                    shortSide >= 1400 -> "2K"
                    else -> "${shortSide}p"
                }
                add("$tier • ${w}×$h")
            }
            val fmt = details?.format
                ?.takeIf { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }
                ?: item?.mimeType?.substringAfter('/')?.uppercase(Locale.US)
            if (!fmt.isNullOrBlank()) add(fmt)

            val sizeBytes = item?.sizeBytes?.takeIf { it > 0L } ?: details?.sizeBytes?.takeIf { it > 0L }
            if (sizeBytes != null) {
                add(Formatter.formatShortFileSize(context, sizeBytes))
            }
            if (resolvedDurationMs > 0L) {
                add(formatDuration(resolvedDurationMs))
            }
            val langs = uiState.audioTracks
                .mapNotNull { track ->
                    track.language?.trim()?.takeIf { it.isNotEmpty() && !it.equals("und", ignoreCase = true) }
                        ?.uppercase(Locale.US)
                }
                .distinct()
            val langSummary = when {
                langs.isNotEmpty() -> "Audio: ${langs.joinToString(", ")}"
                !details?.audioLanguage.isNullOrBlank() &&
                    !details?.audioLanguage.equals("Unknown", ignoreCase = true) -> "Audio: ${details?.audioLanguage}"
                uiState.audioTracks.size > 1 -> "${uiState.audioTracks.size} audio tracks"
                else -> null
            }
            if (langSummary != null) add(langSummary)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 24.dp)
            .testTag("video_portrait_detail_page")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = item?.title ?: "Video",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("video_portrait_title")
            )

            // Quick action chip row: Tracks, Speed, Effects, Sleep timer, More
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("video_portrait_quick_chips"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PortraitActionChip(
                    icon = Icons.Rounded.Subtitles,
                    label = "Tracks",
                    selected = hasTracksActive,
                    accent = accent,
                    testTag = "video_portrait_chip_tracks",
                    onClick = onOpenTracks
                )
                PortraitActionChip(
                    icon = Icons.Rounded.Speed,
                    label = if (hasSpeedChanged) {
                        String.format(Locale.US, "%.2gx", uiState.playbackSpeed)
                    } else "Speed",
                    selected = hasSpeedChanged,
                    accent = accent,
                    testTag = "video_portrait_chip_speed",
                    onClick = onOpenSpeed
                )
                PortraitActionChip(
                    icon = Icons.Rounded.AutoAwesome,
                    label = stringResource(R.string.video_effects),
                    selected = hasEffectsActive,
                    accent = accent,
                    testTag = "video_portrait_chip_effects",
                    onClick = onOpenEffects
                )
                PortraitActionChip(
                    icon = Icons.Rounded.Bedtime,
                    label = if (uiState.sleepTimerOption != SleepTimerOption.OFF) {
                        "${(uiState.sleepRemainingSeconds / 60).coerceAtLeast(1)}m"
                    } else {
                        stringResource(R.string.sleep_timer)
                    },
                    selected = hasSleepActive,
                    accent = accent,
                    testTag = "video_portrait_chip_sleep",
                    onClick = onOpenSleepTimer
                )
                PortraitActionChip(
                    icon = Icons.Rounded.MoreHoriz,
                    label = "More",
                    selected = false,
                    accent = accent,
                    testTag = "video_portrait_chip_more",
                    onClick = onOpenMore
                )
            }

            // Compact info card: resolution, format, size, length, audio languages
            if (infoChips.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMediaInfo)
                        .testTag("video_portrait_info_row")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Media info",
                            tint = glass.accentGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = infoChips.joinToString("  •  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        // Up Next section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("video_up_next_section"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.up_next),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (uiState.upNextVideos.isNotEmpty()) {
                    Text(
                        text = "${uiState.upNextVideos.size} videos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.upNextVideos.isEmpty()) {
                Text(
                    text = "No more videos in this series or folder",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                uiState.upNextVideos.forEach { upNext ->
                    UpNextVideoRow(
                        item = upNext,
                        accent = accent,
                        onClick = { onSelectUpNext(upNext.mediaItem) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PortraitActionChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val container = if (selected) {
        accent.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
    }
    val borderColor = if (selected) {
        accent.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }
    val contentColor = if (selected) accent else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(container)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun UpNextVideoRow(
    item: UpNextVideoItem,
    accent: Color,
    onClick: () -> Unit
) {
    val video = item.mediaItem
    val progressFraction = if (item.durationMs > 0L && item.lastPositionMs > 0L) {
        (item.lastPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("video_up_next_item_${video.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(136.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
        ) {
            MediaArtworkThumb(
                uri = item.thumbnailUri ?: video.uri,
                mediaId = video.id,
                isVideo = true,
                contentDescription = item.displayTitle,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 10.dp
            )

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (item.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White
                    )
                }
            }

            if (progressFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFraction)
                            .background(accent)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.displayTitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val badgeText = item.badge.takeIf { it.isNotBlank() }
                if (badgeText != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
