package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemModel
import com.example.data.model.SeriesCollection
import com.example.data.model.VideoClassification
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoFolderCollection
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta

@Composable
fun ObserveVisibleVideoThumb(
    item: VideoEnrichedItem,
    thumbOption: VideoThumbnailPositionOption,
    onRequestAutoThumb: (MediaItemModel) -> Unit
) {
    val isScrolling = LocalIsListScrolling.current
    LaunchedEffect(
        item.mediaItem.uri,
        isScrolling,
        item.hasManualCustomThumb,
        item.isShowingPoster,
        item.autoThumbPath,
        thumbOption
    ) {
        if (!isScrolling && !item.hasManualCustomThumb && !item.isShowingPoster && item.autoThumbPath.isNullOrBlank()) {
            onRequestAutoThumb(item.mediaItem)
        }
    }
}

@Composable
fun VideoClassificationBadge(
    classification: VideoClassification,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val bgColor = when (classification) {
        VideoClassification.MOVIE -> glass.selectedContainer.copy(alpha = 0.86f)
        VideoClassification.SERIES_EPISODE -> glass.folderTintIcon.copy(alpha = 0.85f)
        VideoClassification.COMBINED_SERIES -> glass.secondaryAccentGlow.copy(alpha = 0.86f)
        VideoClassification.UNSURE -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
        VideoClassification.OTHER -> Color.Black.copy(alpha = 0.65f)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = classification.shortBadge,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, onRequestAutoThumb)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("videos_hero_banner"),
        shape = RoundedCornerShape(22.dp),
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
                cornerRadius = 22.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.90f)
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
                        .background(glass.accentGlow.copy(alpha = 0.88f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (item.lastPositionMs > 1_000L) "CONTINUE WATCHING" else "FEATURED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                VideoClassificationBadge(classification = item.classification)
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
                    if (item.mediaItem.durationMs > 0L) add(item.mediaItem.formattedDuration)
                    if (item.genres.isNotBlank()) add(item.genres.substringBefore(" • "))
                    if (item.rating > 0f) add("★ %.1f".format(item.rating))
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.84f),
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
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, onRequestAutoThumb)

    val borderMod = if (isSelected) {
        Modifier.border(2.dp, glass.accentGlow, RoundedCornerShape(16.dp))
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(borderMod)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("video_poster_card_${item.mediaItem.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(glass.cardColor)
        ) {
            MediaArtworkThumb(
                uri = item.preferredCardArtUri,
                mediaId = item.mediaItem.id,
                isVideo = true,
                contentDescription = item.displayTitle,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )

            VideoClassificationBadge(
                classification = item.classification,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            )

            if (isMultiSelectMode) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (isSelected) glass.accentGlow else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(22.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                ) {
                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.50f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.rating > 0f) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFD166),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "%.1f".format(item.rating),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                if (item.mediaItem.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.mediaItem.formattedDuration,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = item.displayTitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isFavorite) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = "Favorite",
                    tint = PixashMagenta,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(14.dp)
                )
            }
        }
        val subtitle = buildString {
            if (item.effectiveYear > 0) append(item.effectiveYear)
            if (item.mediaItem.durationMs > 0L) {
                if (isNotEmpty()) append(" • ")
                append(item.mediaItem.formattedDuration)
            } else if (item.mediaItem.formatLabel.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(item.mediaItem.formatLabel)
            }
        }
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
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
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, onRequestAutoThumb)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.border(2.dp, glass.accentGlow, RoundedCornerShape(18.dp)) else Modifier)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("video_large_card_${item.mediaItem.id}"),
        shape = RoundedCornerShape(18.dp)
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

                if (item.mediaItem.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.mediaItem.formattedDuration,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (item.effectiveYear > 0) add(item.effectiveYear.toString())
                        if (item.genres.isNotBlank()) add(item.genres.substringBefore(" • "))
                        add(item.mediaItem.folderName)
                        if (item.mediaItem.sizeBytes > 0L) add(item.mediaItem.formattedSize)
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    ObserveVisibleVideoThumb(item, thumbOption, onRequestAutoThumb)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.border(2.dp, glass.accentGlow, RoundedCornerShape(16.dp)) else Modifier)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("video_list_card_${item.mediaItem.id}"),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(114.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(glass.cardColor)
            ) {
                MediaArtworkThumb(
                    uri = item.preferredCardArtUri,
                    mediaId = item.mediaItem.id,
                    isVideo = true,
                    contentDescription = item.displayTitle,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 10.dp
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                ) {
                    if (!badgeOverride.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(glass.selectedContainer.copy(alpha = 0.88f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = badgeOverride,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    } else {
                        VideoClassificationBadge(classification = item.classification)
                    }
                }
                if (item.mediaItem.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.70f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = item.mediaItem.formattedDuration,
                            style = MaterialTheme.typography.labelSmall,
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

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val info = buildList {
                    if (item.effectiveYear > 0) add(item.effectiveYear.toString())
                    if (item.mediaItem.formatLabel.isNotBlank()) add(item.mediaItem.formatLabel)
                    if (item.mediaItem.sizeBytes > 0L) add(item.mediaItem.formattedSize)
                }.joinToString(" • ")
                if (info.isNotBlank()) {
                    Text(
                        text = info,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isMultiSelectMode) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (isSelected) glass.accentGlow else glass.textSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(22.dp)
                )
            } else {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) PixashMagenta else glass.textSecondary,
                        modifier = Modifier.size(19.dp)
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
                        modifier = Modifier.size(19.dp)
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
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    series.allEpisodesOrdered.firstOrNull()?.let { rep ->
        ObserveVisibleVideoThumb(rep, thumbOption, onRequestAutoThumb)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = {})
            .testTag("series_poster_card_${series.key}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(glass.cardColor)
        ) {
            MediaArtworkThumb(
                uri = series.posterUri,
                mediaId = series.allEpisodesOrdered.firstOrNull()?.mediaItem?.id ?: 0L,
                isVideo = true,
                contentDescription = series.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
            )

            VideoClassificationBadge(
                classification = if (series.isCombinedOnly) {
                    VideoClassification.COMBINED_SERIES
                } else {
                    VideoClassification.SERIES_EPISODE
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            )

            val epBadge = if (series.seasonCount > 1) {
                "${series.seasonCount}S • ${series.episodeCount} Ep"
            } else {
                "${series.episodeCount} Ep"
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = epBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = series.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = buildString {
            if (series.year > 0) append(series.year)
            if (series.totalDurationMs > 0L) {
                if (isNotEmpty()) append(" • ")
                append(formatDuration(series.totalDurationMs))
            }
        }
        if (sub.isNotBlank()) {
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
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
        ObserveVisibleVideoThumb(v, thumbOption, onRequestAutoThumb)
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onMoreClick)
            .testTag("video_folder_ott_${folder.path}"),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 2x2 Cover Mosaic
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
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
                            modifier = Modifier.size(40.dp)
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

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${folder.itemCount} videos",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append(formatDuration(folder.totalDurationMs))
                        if (folder.totalSizeBytes > 0L) {
                            append(" • ")
                            append(formatFileSize(folder.totalSizeBytes))
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Folder options",
                        tint = glass.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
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
