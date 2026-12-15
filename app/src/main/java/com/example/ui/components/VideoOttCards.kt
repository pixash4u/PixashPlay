package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MediaItemModel
import com.example.data.model.SeriesCollection
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoClassification
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoFolderCollection
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta

fun formatVideoQualityLabel(item: MediaItemModel): String {
    val maxDim = maxOf(item.width, item.height)
    val minDim = minOf(item.width, item.height)
    return when {
        maxDim >= 3840 || minDim >= 2160 -> "4K"
        maxDim >= 1920 || minDim >= 1080 -> "1080p"
        maxDim >= 1280 || minDim >= 720 -> "720p"
        maxDim >= 854 || minDim >= 480 -> "480p"
        maxDim > 0 -> "${minDim.takeIf { it > 0 } ?: maxDim}p"
        else -> item.formatLabel.takeIf { it.isNotBlank() }.orEmpty()
    }
}

fun buildVideoQualityAndSizeLine(item: MediaItemModel): String {
    val quality = formatVideoQualityLabel(item)
    val size = if (item.sizeBytes > 0L) item.formattedSize else ""
    return when {
        quality.isNotBlank() && size.isNotBlank() -> "$quality • $size"
        quality.isNotBlank() -> quality
        size.isNotBlank() -> size
        item.durationMs > 0L -> item.formattedDuration
        else -> ""
    }
}

fun buildVideoOttMetaLine(item: VideoEnrichedItem): String {
    val parts = buildList {
        if (item.effectiveYear > 0) add(item.effectiveYear.toString())
        val secondary = item.seasonEpisodeLabel.takeIf { it.isNotBlank() }
            ?: item.shortDurationLabel.takeIf { item.mediaItem.durationMs > 0L }
        if (!secondary.isNullOrBlank()) add(secondary)
        if (item.certification.isNotBlank() && item.qualityBadge.isNotBlank()) {
            add(item.qualityBadge)
        }
    }
    return if (parts.isNotEmpty()) {
        parts.joinToString(" · ")
    } else {
        buildVideoQualityAndSizeLine(item.mediaItem)
    }
}

@Composable
fun ObserveVisibleVideoThumb(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    cardShape: VideoCardShape = VideoCardShape.POSTER_2_3,
    onRequestAutoThumb: (MediaItemModel) -> Unit
) {
    val isScrolling = LocalIsListScrolling.current
    val needsTimelineThumb = when (cardShape) {
        VideoCardShape.LANDSCAPE_16_9 ->
            item.useVideoFrameOverride || item.backdropLocalPath.isNullOrBlank()
        VideoCardShape.POSTER_2_3 -> !item.isShowingPoster
    }
    LaunchedEffect(
        item.mediaItem.uri,
        isScrolling,
        item.hasManualCustomThumb,
        needsTimelineThumb,
        item.autoThumbPath,
        thumbOption
    ) {
        if (!isScrolling && !item.hasManualCustomThumb && needsTimelineThumb && item.autoThumbPath.isNullOrBlank()) {
            onRequestAutoThumb(item.mediaItem)
        }
    }
}

@Composable
fun ObserveVisibleVideoTracks(
    item: VideoEnrichedItem,
    onRequestAutoTracks: (MediaItemModel) -> Unit
) {
    val isScrolling = LocalIsListScrolling.current
    LaunchedEffect(
        item.mediaItem.uri,
        isScrolling,
        item.tracksScanned
    ) {
        if (!isScrolling && !item.tracksScanned) {
            onRequestAutoTracks(item.mediaItem)
        }
    }
}

@Composable
private fun rememberPressScaleModifier(
    interactionSource: MutableInteractionSource
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ott_card_press_scale"
    )
    return Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun VideoOverlayChip(
    text: String,
    backgroundColor: Color = Color.Black.copy(alpha = 0.72f),
    textColor: Color = Color.White,
    borderColor: Color = Color.White.copy(alpha = 0.14f),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(backgroundColor)
            .border(0.6.dp, borderColor, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun VideoAudioLanguageChipsRow(
    languages: List<String>,
    maxCount: Int = 3,
    modifier: Modifier = Modifier
) {
    if (languages.isEmpty()) return
    val glass = LocalPixashColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        languages.take(maxCount).forEach { code ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(glass.cardElevated)
                    .border(0.6.dp, glass.dividerColor, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = glass.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (languages.size > maxCount) {
            Text(
                text = "+${languages.size - maxCount}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = glass.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun VideoClassificationBadge(
    classification: VideoClassification,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val bgColor = when (classification) {
        VideoClassification.MOVIE -> glass.selectedContainer.copy(alpha = 0.88f)
        VideoClassification.SERIES_EPISODE -> glass.folderTintIcon.copy(alpha = 0.86f)
        VideoClassification.COMBINED_SERIES -> glass.secondaryAccentGlow.copy(alpha = 0.86f)
        VideoClassification.UNSURE -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.86f)
        VideoClassification.OTHER -> Color.Black.copy(alpha = 0.68f)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 5.dp else 6.dp))
            .background(bgColor)
            .padding(
                horizontal = if (compact) 5.dp else 6.dp,
                vertical = if (compact) 1.5.dp else 2.dp
            )
    ) {
        Text(
            text = classification.shortBadge,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 9.sp else 11.sp,
                lineHeight = if (compact) 11.sp else 14.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun VideoHeroBannerCard(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, VideoCardShape.LANDSCAPE_16_9, onRequestAutoThumb)
    ObserveVisibleVideoTracks(item, onRequestAutoTracks)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("videos_hero_banner"),
        shape = RoundedCornerShape(18.dp),
        elevated = true
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.5f)
        ) {
            MediaArtworkThumb(
                uri = item.preferredDetailBackdropUri ?: item.preferredCardArtUri,
                mediaId = item.mediaItem.id,
                isVideo = true,
                contentDescription = item.displayTitle,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 18.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.48f),
                                Color.Black.copy(alpha = 0.92f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(glass.accentGlow.copy(alpha = 0.90f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (item.lastPositionMs > 1_000L) "CONTINUE WATCHING" else "FEATURED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.onSelectedContainer
                    )
                }
                VideoClassificationBadge(classification = item.classification)
                if (item.certification.isNotBlank()) {
                    VideoOverlayChip(text = item.certification)
                } else if (item.qualityBadge.isNotBlank()) {
                    VideoOverlayChip(text = item.qualityBadge)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = buildList {
                    if (item.effectiveYear > 0) add(item.effectiveYear.toString())
                    if (item.mediaItem.durationMs > 0L) add(item.shortDurationLabel)
                    if (item.genres.isNotBlank()) add(item.genres.substringBefore(" • "))
                    if (item.rating > 0f) add("★ %.1f".format(item.rating))
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.watchedFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { item.watchedFraction },
                        color = glass.accentGlow,
                        trackColor = Color.White.copy(alpha = 0.24f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPill(
                        selected = true,
                        onClick = onPlayClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_play_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (item.lastPositionMs > 1_000L) "Resume" else "Play",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.onSelectedContainer
                            )
                        }
                    }

                    LiquidGlassPill(
                        selected = false,
                        onClick = onDetailsClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_details_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = glass.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Details",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoContinueWatchingCard(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onMoreClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, VideoCardShape.LANDSCAPE_16_9, onRequestAutoThumb)
    ObserveVisibleVideoTracks(item, onRequestAutoTracks)

    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = rememberPressScaleModifier(interactionSource)
    val cornerRadius = 14.dp

    Column(
        modifier = modifier
            .then(scaleModifier)
            .clip(RoundedCornerShape(cornerRadius))
            .background(glass.cardColor)
            .border(1.dp, glass.dividerColor, RoundedCornerShape(cornerRadius))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onMoreClick
            )
            .testTag("continue_watching_card_${item.mediaItem.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(glass.cardElevated)
        ) {
            MediaArtworkThumb(
                uri = item.cardArtForShape(VideoCardShape.LANDSCAPE_16_9),
                mediaId = item.mediaItem.id,
                isVideo = true,
                contentDescription = item.displayTitle,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 0.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.45f)
                            )
                        )
                    )
            )

            VideoClassificationBadge(
                classification = item.classification,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable(onClick = onRemoveClick)
                    .testTag("continue_watching_remove_${item.mediaItem.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove ${item.displayTitle} from Continue watching",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }

            if (item.seasonEpisodeLabel.isNotBlank()) {
                VideoOverlayChip(
                    text = item.seasonEpisodeLabel,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 7.dp)
                )
            }

            if (item.mediaItem.durationMs > 0L) {
                VideoOverlayChip(
                    text = item.shortDurationLabel,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 7.dp)
                )
            }

            LinearProgressIndicator(
                progress = { item.watchedFraction.coerceIn(0.03f, 1f) },
                color = glass.accentGlow,
                trackColor = Color.White.copy(alpha = 0.24f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.displayTitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 15.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val rem = item.remainingTimeLabel.ifBlank { item.shortDurationLabel }
                Text(
                    text = rem,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = glass.accentGlow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.audioLanguages.isNotEmpty()) {
                    VideoAudioLanguageChipsRow(
                        languages = item.audioLanguages,
                        maxCount = 2
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoPosterCard(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    isFavorite: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {},
    modifier: Modifier = Modifier,
    cardShape: VideoCardShape = VideoCardShape.POSTER_2_3
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, cardShape, onRequestAutoThumb)
    ObserveVisibleVideoTracks(item, onRequestAutoTracks)

    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = rememberPressScaleModifier(interactionSource)
    val aspect = if (cardShape == VideoCardShape.LANDSCAPE_16_9) 16f / 9f else 2f / 3f
    val cornerRadius = 14.dp

    Column(
        modifier = modifier
            .then(scaleModifier)
            .clip(RoundedCornerShape(cornerRadius))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("video_poster_card_${item.mediaItem.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(cornerRadius))
                .background(glass.cardColor)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) glass.accentGlow else glass.dividerColor,
                    shape = RoundedCornerShape(cornerRadius)
                )
        ) {
            MediaArtworkThumb(
                uri = item.cardArtForShape(cardShape),
                mediaId = item.mediaItem.id,
                isVideo = true,
                contentDescription = item.displayTitle,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = cornerRadius
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.24f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f)
                            )
                        )
                    )
            )

            // Top-left: Type badge (Movie / Series / Unsure)
            VideoClassificationBadge(
                classification = item.classification,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )

            // Top-right: Checkmark in multi-select OR Certification / Quality badge
            if (isMultiSelectMode) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (isSelected) glass.accentGlow else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                )
            } else {
                val topRightBadge = item.certification.ifBlank { item.qualityBadge }
                if (topRightBadge.isNotBlank()) {
                    VideoOverlayChip(
                        text = topRightBadge,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
            }

            // Bottom-left: Season/episode pill (S01, S01E02, Full Season)
            if (item.seasonEpisodeLabel.isNotBlank()) {
                VideoOverlayChip(
                    text = item.seasonEpisodeLabel,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = if (item.watchedFraction > 0.02f) 7.dp else 6.dp)
                )
            }

            // Bottom-right: Short length
            if (item.mediaItem.durationMs > 0L) {
                VideoOverlayChip(
                    text = item.shortDurationLabel,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = if (item.watchedFraction > 0.02f) 7.dp else 6.dp)
                )
            }

            if (item.watchedFraction > 0.02f) {
                LinearProgressIndicator(
                    progress = { item.watchedFraction },
                    color = glass.accentGlow,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (item.audioLanguages.isNotEmpty()) {
            VideoAudioLanguageChipsRow(
                languages = item.audioLanguages,
                maxCount = 3,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = item.displayTitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 15.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = glass.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Favorite",
                    tint = PixashMagenta,
                    modifier = Modifier
                        .padding(start = 3.dp, top = 2.dp)
                        .size(12.dp)
                )
            }
            if (!isMultiSelectMode) {
                Box(
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMoreClick)
                        .testTag("video_card_more_${item.mediaItem.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options for ${item.displayTitle}",
                        tint = glass.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        val subtitle = buildVideoOttMetaLine(item)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp
                ),
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoLargeCard(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    isFavorite: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, VideoCardShape.LANDSCAPE_16_9, onRequestAutoThumb)
    ObserveVisibleVideoTracks(item, onRequestAutoTracks)

    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = rememberPressScaleModifier(interactionSource)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .then(if (isSelected) Modifier.border(2.dp, glass.accentGlow, RoundedCornerShape(14.dp)) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("video_large_card_${item.mediaItem.id}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                MediaArtworkThumb(
                    uri = item.preferredDetailBackdropUri ?: item.preferredCardArtUri,
                    mediaId = item.mediaItem.id,
                    isVideo = true,
                    contentDescription = item.displayTitle,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp
                )

                VideoClassificationBadge(
                    classification = item.classification,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )

                val topRightBadge = item.certification.ifBlank { item.qualityBadge }
                if (topRightBadge.isNotBlank()) {
                    VideoOverlayChip(
                        text = topRightBadge,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }

                if (item.seasonEpisodeLabel.isNotBlank()) {
                    VideoOverlayChip(
                        text = item.seasonEpisodeLabel,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    )
                }

                if (item.mediaItem.durationMs > 0L) {
                    VideoOverlayChip(
                        text = item.shortDurationLabel,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    )
                }

                if (item.watchedFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { item.watchedFraction },
                        color = glass.accentGlow,
                        trackColor = Color.White.copy(alpha = 0.28f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (item.audioLanguages.isNotEmpty()) {
                        VideoAudioLanguageChipsRow(languages = item.audioLanguages, maxCount = 4)
                    }
                    Text(
                        text = item.displayTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (item.effectiveYear > 0) add(item.effectiveYear.toString())
                        if (item.genres.isNotBlank()) add(item.genres.substringBefore(" • "))
                        if (item.mediaItem.folderName.isNotBlank()) add(item.mediaItem.folderName)
                        if (item.mediaItem.sizeBytes > 0L) add(item.mediaItem.formattedSize)
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isMultiSelectMode) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) PixashMagenta else glass.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = glass.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoOttListRowCard(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    isFavorite: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    badgeOverride: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, VideoCardShape.LANDSCAPE_16_9, onRequestAutoThumb)
    ObserveVisibleVideoTracks(item, onRequestAutoTracks)

    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = rememberPressScaleModifier(interactionSource)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .then(if (isSelected) Modifier.border(2.dp, glass.accentGlow, RoundedCornerShape(14.dp)) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("video_list_card_${item.mediaItem.id}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(glass.cardColor)
            ) {
                MediaArtworkThumb(
                    uri = item.cardArtForShape(VideoCardShape.LANDSCAPE_16_9),
                    mediaId = item.mediaItem.id,
                    isVideo = true,
                    contentDescription = item.displayTitle,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 9.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp)
                ) {
                    if (!badgeOverride.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(glass.selectedContainer.copy(alpha = 0.88f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = badgeOverride,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = glass.onSelectedContainer
                            )
                        }
                    } else {
                        VideoClassificationBadge(classification = item.classification, compact = true)
                    }
                }
                if (item.mediaItem.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.shortDurationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp
                            ),
                            color = Color.White
                        )
                    }
                }
                if (item.watchedFraction > 0.02f) {
                    LinearProgressIndicator(
                        progress = { item.watchedFraction },
                        color = glass.accentGlow,
                        trackColor = Color.White.copy(alpha = 0.28f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = glass.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val info = buildVideoOttMetaLine(item)
                    if (info.isNotBlank()) {
                        Text(
                            text = info,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp
                            ),
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (item.audioLanguages.isNotEmpty()) {
                        VideoAudioLanguageChipsRow(languages = item.audioLanguages, maxCount = 2)
                    }
                }
            }

            if (isMultiSelectMode) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (isSelected) glass.accentGlow else glass.textSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            } else {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) PixashMagenta else glass.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SeriesPosterCard(
    series: SeriesCollection,
    thumbOption: VideoThumbnailPositionOption,
    onClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {},
    modifier: Modifier = Modifier,
    cardShape: VideoCardShape = VideoCardShape.POSTER_2_3
) {
    val glass = LocalPixashColors.current
    series.allEpisodesOrdered.firstOrNull()?.let { rep ->
        ObserveVisibleVideoThumb(rep, thumbOption, cardShape, onRequestAutoThumb)
        ObserveVisibleVideoTracks(rep, onRequestAutoTracks)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = rememberPressScaleModifier(interactionSource)
    val aspect = if (cardShape == VideoCardShape.LANDSCAPE_16_9) 16f / 9f else 2f / 3f
    val artUri = if (cardShape == VideoCardShape.LANDSCAPE_16_9) {
        series.backdropUri ?: series.posterUri
    } else {
        series.posterUri ?: series.backdropUri
    }
    val cornerRadius = 14.dp

    Column(
        modifier = modifier
            .then(scaleModifier)
            .clip(RoundedCornerShape(cornerRadius))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = {}
            )
            .testTag("series_poster_card_${series.key}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(cornerRadius))
                .background(glass.cardColor)
                .border(1.dp, glass.dividerColor, RoundedCornerShape(cornerRadius))
        ) {
            MediaArtworkThumb(
                uri = artUri,
                mediaId = series.allEpisodesOrdered.firstOrNull()?.mediaItem?.id ?: 0L,
                isVideo = true,
                contentDescription = series.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = cornerRadius
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.24f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f)
                            )
                        )
                    )
            )

            VideoClassificationBadge(
                classification = if (series.isCombinedOnly) {
                    VideoClassification.COMBINED_SERIES
                } else {
                    VideoClassification.SERIES_EPISODE
                },
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )

            val topRight = series.certification.ifBlank {
                series.rating.takeIf { it > 0f }?.let { "★ %.1f".format(it) }.orEmpty()
            }
            if (topRight.isNotBlank()) {
                VideoOverlayChip(
                    text = topRight,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }

            if (series.seasonRangeLabel.isNotBlank()) {
                VideoOverlayChip(
                    text = series.seasonRangeLabel,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                )
            }

            VideoOverlayChip(
                text = "${series.episodeCount} Ep",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        if (series.audioLanguages.isNotEmpty()) {
            VideoAudioLanguageChipsRow(
                languages = series.audioLanguages,
                maxCount = 3,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }

        Text(
            text = series.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                lineHeight = 15.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = glass.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val sub = buildList {
            if (series.year > 0) add(series.year.toString())
            if (series.seasonRangeLabel.isNotBlank()) add(series.seasonRangeLabel)
            add("${series.episodeCount} Ep")
        }.joinToString(" · ")
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(1.dp))
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp
                ),
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoFolderOttCard(
    folder: VideoFolderCollection,
    thumbOption: VideoThumbnailPositionOption,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    folder.videos.take(4).forEach { v ->
        ObserveVisibleVideoThumb(v, thumbOption, VideoCardShape.LANDSCAPE_16_9, onRequestAutoThumb)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = rememberPressScaleModifier(interactionSource)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onMoreClick
            )
            .testTag("video_folder_ott_${folder.path}"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 2x2 Cover Mosaic (16:9)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(glass.cardColor)
            ) {
                val uris = folder.collageArtUris
                if (uris.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = folder.name,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                } else if (uris.size == 1) {
                    MediaArtworkThumb(
                        uri = uris[0],
                        mediaId = folder.videos.firstOrNull()?.mediaItem?.id ?: 0L,
                        isVideo = true,
                        contentDescription = folder.name,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 0.dp
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            MosaicTile(
                                uri = uris.getOrNull(0),
                                mediaId = folder.videos.getOrNull(0)?.mediaItem?.id ?: 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            MosaicTile(
                                uri = uris.getOrNull(1),
                                mediaId = folder.videos.getOrNull(1)?.mediaItem?.id ?: 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            MosaicTile(
                                uri = uris.getOrNull(2) ?: uris.getOrNull(0),
                                mediaId = folder.videos.getOrNull(2)?.mediaItem?.id ?: 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            MosaicTile(
                                uri = uris.getOrNull(3) ?: uris.getOrNull(1),
                                mediaId = folder.videos.getOrNull(3)?.mediaItem?.id ?: 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                VideoOverlayChip(
                    text = "${folder.itemCount} videos",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(onClick = onMoreClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Folder options",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = glass.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append(formatDuration(folder.totalDurationMs))
                    if (folder.totalSizeBytes > 0L) {
                        append(" · ")
                        append(formatFileSize(folder.totalSizeBytes))
                    }
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp
                    ),
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MosaicTile(
    uri: String?,
    mediaId: Long,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    if (uri.isNullOrBlank()) {
        Box(
            modifier = modifier.background(glass.cardColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = glass.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp)
            )
        }
    } else {
        MediaArtworkThumb(
            uri = uri,
            mediaId = mediaId,
            isVideo = true,
            contentDescription = "Folder preview thumbnail",
            modifier = modifier,
            cornerRadius = 0.dp
        )
    }
}
