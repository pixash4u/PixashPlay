package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemModel
import com.example.data.model.SeriesCollection
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoChapter
import com.example.data.model.VideoClassification
import com.example.data.model.VideoCollectionDetail
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.VideoViewMode
import com.example.data.model.VideosCollectionsData
import com.example.data.model.formatDuration
import com.example.data.model.resolveEffectiveVideoColumns
import com.example.data.video.VideoTrackScanner
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MediaArtworkThumb
import com.example.ui.components.ObserveVisibleVideoThumb
import com.example.ui.components.ObserveVisibleVideoTracks
import com.example.ui.components.VideoClassificationBadge
import com.example.ui.components.VideoLargeCard
import com.example.ui.components.VideoOttListRowCard
import com.example.ui.components.VideoPosterCard
import com.example.ui.components.blockParentModeSwipe
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta
import com.example.util.ChapterParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun VideoCollectionDetailContent(
    detail: VideoCollectionDetail,
    collections: VideosCollectionsData,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String> = emptySet(),
    thumbOption: VideoThumbnailPositionOption,
    folderViewMode: VideoViewMode,
    folderCardShape: VideoCardShape = VideoCardShape.LANDSCAPE_16_9,
    folderCardsPerRow: Int = 0,
    bottomPadding: Dp,
    handleBackPress: Boolean = true,
    onBack: () -> Unit,
    onPlayVideoQueue: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onToggleWatchLater: (MediaItemModel) -> Unit = {},
    onShareVideo: (MediaItemModel) -> Unit = {},
    onMoreClick: (MediaItemModel) -> Unit,
    onToggleUseFrameOverride: (MediaItemModel) -> Unit,
    onChangeFolderViewMode: (VideoViewMode) -> Unit,
    onChangeFolderCardShape: (VideoCardShape) -> Unit = {},
    onChangeFolderCardsPerRow: (Int) -> Unit = {},
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {}
) {
    BackHandler(enabled = handleBackPress) { onBack() }

    when (detail) {
        is VideoCollectionDetail.Series -> {
            val series = collections.series.firstOrNull { it.key == detail.seriesKey }
            if (series == null) {
                LaunchedEffect(Unit) { onBack() }
                return
            }
            SeriesDetailScreen(
                series = series,
                favoriteUris = favoriteUris,
                watchLaterUris = watchLaterUris,
                thumbOption = thumbOption,
                bottomPadding = bottomPadding,
                onBack = onBack,
                onPlayEpisode = { episode ->
                    onPlayVideoQueue(episode.mediaItem, series.allEpisodesOrdered.map { it.mediaItem })
                },
                onToggleFavorite = onToggleFavorite,
                onToggleWatchLater = onToggleWatchLater,
                onShareVideo = onShareVideo,
                onMoreClick = onMoreClick,
                onRequestAutoThumb = onRequestAutoThumb,
                onRequestAutoTracks = onRequestAutoTracks
            )
        }

        is VideoCollectionDetail.Movie -> {
            val movie = collections.enrichedByUri[detail.mediaUri]
            if (movie == null) {
                LaunchedEffect(Unit) { onBack() }
                return
            }
            MovieDetailScreen(
                movie = movie,
                isFavorite = movie.mediaItem.uri in favoriteUris,
                isWatchLater = movie.mediaItem.uri in watchLaterUris,
                thumbOption = thumbOption,
                bottomPadding = bottomPadding,
                onBack = onBack,
                onPlay = {
                    val queue = collections.movies.map { it.mediaItem }.ifEmpty { listOf(movie.mediaItem) }
                    onPlayVideoQueue(movie.mediaItem, queue)
                },
                onToggleFavorite = { onToggleFavorite(movie.mediaItem) },
                onToggleWatchLater = { onToggleWatchLater(movie.mediaItem) },
                onShare = { onShareVideo(movie.mediaItem) },
                onMoreClick = { onMoreClick(movie.mediaItem) },
                onToggleUseFrameOverride = { onToggleUseFrameOverride(movie.mediaItem) },
                onRequestAutoThumb = onRequestAutoThumb,
                onRequestAutoTracks = onRequestAutoTracks
            )
        }

        is VideoCollectionDetail.Folder -> {
            val folder = collections.folders.firstOrNull { it.path == detail.folderPath }
            if (folder == null) {
                LaunchedEffect(Unit) { onBack() }
                return
            }
            FolderVideosDetailScreen(
                title = folder.name,
                subtitle = "${folder.itemCount} videos · ${formatDuration(folder.totalDurationMs)}",
                videos = folder.videos,
                favoriteUris = favoriteUris,
                thumbOption = thumbOption,
                viewMode = folderViewMode,
                cardShape = folderCardShape,
                cardsPerRow = folderCardsPerRow,
                bottomPadding = bottomPadding,
                onBack = onBack,
                onPlayVideo = { item ->
                    onPlayVideoQueue(item.mediaItem, folder.videos.map { it.mediaItem })
                },
                onToggleFavorite = onToggleFavorite,
                onMoreClick = onMoreClick,
                onChangeViewMode = onChangeFolderViewMode,
                onChangeCardShape = onChangeFolderCardShape,
                onChangeCardsPerRow = onChangeFolderCardsPerRow,
                onRequestAutoThumb = onRequestAutoThumb,
                onRequestAutoTracks = onRequestAutoTracks
            )
        }

        is VideoCollectionDetail.AllVideos -> {
            val list = if (detail.onlyUnsure) collections.unsureItems else collections.allEnriched
            val totalDur = list.sumOf { it.mediaItem.durationMs }
            FolderVideosDetailScreen(
                title = detail.title,
                subtitle = "${list.size} videos · ${formatDuration(totalDur)}",
                videos = list,
                favoriteUris = favoriteUris,
                thumbOption = thumbOption,
                viewMode = folderViewMode,
                cardShape = folderCardShape,
                cardsPerRow = folderCardsPerRow,
                bottomPadding = bottomPadding,
                onBack = onBack,
                onPlayVideo = { item ->
                    onPlayVideoQueue(item.mediaItem, list.map { it.mediaItem })
                },
                onToggleFavorite = onToggleFavorite,
                onMoreClick = onMoreClick,
                onChangeViewMode = onChangeFolderViewMode,
                onChangeCardShape = onChangeFolderCardShape,
                onChangeCardsPerRow = onChangeFolderCardsPerRow,
                onRequestAutoThumb = onRequestAutoThumb,
                onRequestAutoTracks = onRequestAutoTracks
            )
        }

        VideoCollectionDetail.ContinueWatching -> {
            val list = collections.continueWatching
            val totalDur = list.sumOf { it.mediaItem.durationMs }
            FolderVideosDetailScreen(
                title = "Continue watching",
                subtitle = "${list.size} videos · ${formatDuration(totalDur)}",
                videos = list,
                favoriteUris = favoriteUris,
                thumbOption = thumbOption,
                viewMode = folderViewMode,
                cardShape = folderCardShape,
                cardsPerRow = folderCardsPerRow,
                bottomPadding = bottomPadding,
                onBack = onBack,
                onPlayVideo = { item ->
                    onPlayVideoQueue(item.mediaItem, list.map { it.mediaItem })
                },
                onToggleFavorite = onToggleFavorite,
                onMoreClick = onMoreClick,
                onChangeViewMode = onChangeFolderViewMode,
                onChangeCardShape = onChangeFolderCardShape,
                onChangeCardsPerRow = onChangeFolderCardsPerRow,
                onRequestAutoThumb = onRequestAutoThumb,
                onRequestAutoTracks = onRequestAutoTracks
            )
        }
    }
}

@Composable
private fun DetailMetaChip(
    text: String,
    highlighted: Boolean = false
) {
    val glass = LocalPixashColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) glass.accentGlow.copy(alpha = 0.16f) else glass.cardElevated)
            .border(
                width = 0.8.dp,
                color = if (highlighted) glass.accentGlow.copy(alpha = 0.45f) else glass.dividerColor,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlighted) glass.accentGlow else glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailScreen(
    movie: VideoEnrichedItem,
    isFavorite: Boolean,
    isWatchLater: Boolean,
    thumbOption: VideoThumbnailPositionOption,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onShare: () -> Unit,
    onMoreClick: () -> Unit,
    onToggleUseFrameOverride: () -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    ObserveVisibleVideoThumb(
        item = movie,
        thumbOption = thumbOption,
        cardShape = VideoCardShape.LANDSCAPE_16_9,
        onRequestAutoThumb = onRequestAutoThumb
    )
    ObserveVisibleVideoTracks(movie, onRequestAutoTracks)

    var chapters by remember(movie.mediaItem.uri) { mutableStateOf<List<VideoChapter>>(emptyList()) }
    LaunchedEffect(movie.mediaItem.uri) {
        chapters = withContext(Dispatchers.IO) {
            runCatching { ChapterParser.parseFromUri(context, Uri.parse(movie.mediaItem.uri)) }
                .getOrDefault(emptyList())
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("movie_detail_screen"),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp)
    ) {
        item(key = "movie_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                MediaArtworkThumb(
                    uri = movie.preferredDetailBackdropUri ?: movie.preferredCardArtUri,
                    mediaId = movie.mediaItem.id,
                    isVideo = true,
                    contentDescription = movie.displayTitle,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.38f),
                                    Color.Black.copy(alpha = 0.25f),
                                    glass.backgroundTop.copy(alpha = 0.98f)
                                )
                            )
                        )
                )

                LiquidGlassIconButton(
                    onClick = onBack,
                    size = 44.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .testTag("movie_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = glass.textPrimary
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, glass.dividerColor, RoundedCornerShape(14.dp))
                    ) {
                        MediaArtworkThumb(
                            uri = movie.preferredDetailPosterUri ?: movie.preferredCardArtUri,
                            mediaId = movie.mediaItem.id,
                            isVideo = true,
                            contentDescription = movie.displayTitle,
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 14.dp
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoClassificationBadge(classification = movie.classification)
                        Text(
                            text = movie.displayTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            if (movie.effectiveYear > 0) add(movie.effectiveYear.toString())
                            if (movie.mediaItem.durationMs > 0L) add(movie.shortDurationLabel)
                            if (movie.rating > 0f) add("★ %.1f".format(movie.rating))
                        }
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
        }

        item(key = "movie_actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DetailMetaChip(text = movie.classification.label, highlighted = true)
                    if (movie.effectiveYear > 0) {
                        DetailMetaChip(text = movie.effectiveYear.toString())
                    }
                    if (movie.qualityBadge.isNotBlank()) {
                        DetailMetaChip(text = movie.qualityBadge)
                    }
                    if (movie.certification.isNotBlank()) {
                        DetailMetaChip(text = movie.certification)
                    }
                    if (movie.mediaItem.durationMs > 0L) {
                        DetailMetaChip(text = movie.shortDurationLabel)
                    }
                    if (movie.audioLanguages.isNotEmpty()) {
                        val audioNames = movie.audioLanguages.joinToString(", ") {
                            VideoTrackScanner.languageDisplayName(it)
                        }
                        DetailMetaChip(text = "Audio: $audioNames")
                    }
                    if (movie.subtitleLanguages.isNotEmpty()) {
                        val subNames = movie.subtitleLanguages.joinToString(", ") {
                            VideoTrackScanner.languageDisplayName(it)
                        }
                        DetailMetaChip(text = "Sub: $subNames")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPill(
                        selected = true,
                        onClick = onPlay,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("movie_detail_play")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = glass.onSelectedContainer
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (movie.lastPositionMs > 1_000L) {
                                    "Resume (${formatDuration(movie.lastPositionMs)})"
                                } else {
                                    "Play"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.onSelectedContainer
                            )
                        }
                    }

                    LiquidGlassIconButton(
                        onClick = onToggleWatchLater,
                        size = 48.dp,
                        highlighted = isWatchLater,
                        modifier = Modifier.testTag("movie_detail_watch_later")
                    ) {
                        Icon(
                            imageVector = if (isWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "My List / Watch Later",
                            tint = if (isWatchLater) glass.onSelectedContainer else glass.textPrimary
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = onToggleFavorite,
                        size = 48.dp,
                        modifier = Modifier.testTag("movie_detail_fav")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) PixashMagenta else glass.textPrimary
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = onShare,
                        size = 48.dp,
                        modifier = Modifier.testTag("movie_detail_share")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = glass.textPrimary
                        )
                    }

                    LiquidGlassIconButton(
                        onClick = onMoreClick,
                        size = 48.dp,
                        modifier = Modifier.testTag("movie_detail_more")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = glass.textPrimary
                        )
                    }
                }

                // "Use poster / Use video frame" toggle (when a TMDB poster is cached or toggled)
                if (!movie.hasManualCustomThumb && !movie.posterCardPath.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassPill(
                            selected = !movie.useVideoFrameOverride,
                            onClick = { if (movie.useVideoFrameOverride) onToggleUseFrameOverride() },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("use_poster_toggle")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = if (!movie.useVideoFrameOverride) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Use poster",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (!movie.useVideoFrameOverride) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }

                        LiquidGlassPill(
                            selected = movie.useVideoFrameOverride,
                            onClick = { if (!movie.useVideoFrameOverride) onToggleUseFrameOverride() },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("use_video_frame_toggle")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoFile,
                                    contentDescription = null,
                                    tint = if (movie.useVideoFrameOverride) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Use video frame",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (movie.useVideoFrameOverride) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }
                }

                if (movie.genres.isNotBlank()) {
                    Text(
                        text = movie.genres,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentGlow
                    )
                }

                if (movie.overview.isNotBlank()) {
                    LiquidGlassSurface(shape = RoundedCornerShape(14.dp)) {
                        Text(
                            text = movie.overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                LiquidGlassSurface(shape = RoundedCornerShape(14.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "File details",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        val fileMeta = listOfNotNull(
                            movie.qualityBadge.takeIf { it.isNotBlank() },
                            movie.mediaItem.formatLabel.takeIf { it.isNotBlank() },
                            movie.mediaItem.formattedSize.takeIf { movie.mediaItem.sizeBytes > 0L },
                            movie.mediaItem.folderName.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (fileMeta.isNotBlank()) {
                            Text(
                                text = fileMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        if (movie.mediaItem.displayName.isNotBlank()) {
                            Text(
                                text = movie.mediaItem.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (chapters.isNotEmpty()) {
            item(key = "movie_chapters_header") {
                Text(
                    text = "Chapters (${chapters.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            items(chapters, key = { "${it.startMs}_${it.title}" }) { ch ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { onPlay() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = glass.accentGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatDuration(ch.startMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesDetailScreen(
    series: SeriesCollection,
    favoriteUris: Set<String>,
    watchLaterUris: Set<String>,
    thumbOption: VideoThumbnailPositionOption,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayEpisode: (VideoEnrichedItem) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onToggleWatchLater: (MediaItemModel) -> Unit,
    onShareVideo: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    series.allEpisodesOrdered.firstOrNull()?.let { rep ->
        ObserveVisibleVideoThumb(rep, thumbOption, VideoCardShape.LANDSCAPE_16_9, onRequestAutoThumb)
        ObserveVisibleVideoTracks(rep, onRequestAutoTracks)
    }

    var selectedSeasonNumber by remember(series.key) {
        mutableIntStateOf(series.seasons.firstOrNull()?.seasonNumber ?: 1)
    }
    val activeSeason = series.seasons.firstOrNull { it.seasonNumber == selectedSeasonNumber }
        ?: series.seasons.firstOrNull()

    // Extract chapters for Combined Series files if present
    val combinedItem = remember(series.allEpisodesOrdered) {
        series.allEpisodesOrdered.firstOrNull { it.classification == VideoClassification.COMBINED_SERIES }
    }
    var combinedChapters by remember(combinedItem?.mediaItem?.uri) {
        mutableStateOf<List<VideoChapter>>(emptyList())
    }
    LaunchedEffect(combinedItem?.mediaItem?.uri) {
        val uri = combinedItem?.mediaItem?.uri ?: return@LaunchedEffect
        combinedChapters = withContext(Dispatchers.IO) {
            runCatching { ChapterParser.parseFromUri(context, Uri.parse(uri)) }
                .getOrDefault(emptyList())
        }
    }

    val nextResumeEpisode = remember(series.allEpisodesOrdered) {
        series.allEpisodesOrdered.firstOrNull { it.lastPositionMs > 1_000L && it.watchedFraction < 0.94f }
            ?: series.allEpisodesOrdered.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("series_detail_screen"),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp)
    ) {
        item(key = "series_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(245.dp)
            ) {
                MediaArtworkThumb(
                    uri = series.backdropUri ?: series.posterUri,
                    mediaId = series.allEpisodesOrdered.firstOrNull()?.mediaItem?.id ?: 0L,
                    isVideo = true,
                    contentDescription = series.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.38f),
                                    Color.Black.copy(alpha = 0.28f),
                                    glass.backgroundTop.copy(alpha = 0.98f)
                                )
                            )
                        )
                )

                LiquidGlassIconButton(
                    onClick = onBack,
                    size = 44.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .testTag("series_detail_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = glass.textPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoClassificationBadge(
                        classification = if (series.isCombinedOnly) {
                            VideoClassification.COMBINED_SERIES
                        } else {
                            VideoClassification.SERIES_EPISODE
                        }
                    )
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (series.year > 0) add(series.year.toString())
                        add("${series.seasonCount} season${if (series.seasonCount == 1) "" else "s"}")
                        add("${series.episodeCount} episode${if (series.episodeCount == 1) "" else "s"}")
                        if (series.rating > 0f) add("★ %.1f".format(series.rating))
                    }
                    Text(
                        text = meta.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }

        item(key = "series_controls") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DetailMetaChip(
                        text = if (series.isCombinedOnly) "Combined Series" else "Series",
                        highlighted = true
                    )
                    if (series.year > 0) DetailMetaChip(text = series.year.toString())
                    if (series.seasonRangeLabel.isNotBlank()) DetailMetaChip(text = series.seasonRangeLabel)
                    if (series.certification.isNotBlank()) DetailMetaChip(text = series.certification)
                    if (series.totalDurationMs > 0L) DetailMetaChip(text = formatDuration(series.totalDurationMs))
                    if (series.audioLanguages.isNotEmpty()) {
                        val audioNames = series.audioLanguages.joinToString(", ") {
                            VideoTrackScanner.languageDisplayName(it)
                        }
                        DetailMetaChip(text = "Audio: $audioNames")
                    }
                }

                if (nextResumeEpisode != null) {
                    val epFav = nextResumeEpisode.mediaItem.uri in favoriteUris
                    val epWatchLater = nextResumeEpisode.mediaItem.uri in watchLaterUris
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassPill(
                            selected = true,
                            onClick = { onPlayEpisode(nextResumeEpisode) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("series_play_next_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = glass.onSelectedContainer
                                )
                                Spacer(Modifier.width(6.dp))
                                val label = if (nextResumeEpisode.lastPositionMs > 1_000L) {
                                    "Resume ${nextResumeEpisode.seasonEpisodeLabel.ifBlank { nextResumeEpisode.displayTitle }}"
                                } else {
                                    "Next episode ${nextResumeEpisode.seasonEpisodeLabel.ifBlank { "(${nextResumeEpisode.displayTitle})" }}"
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.onSelectedContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }

                        LiquidGlassIconButton(
                            onClick = { onToggleWatchLater(nextResumeEpisode.mediaItem) },
                            size = 48.dp,
                            highlighted = epWatchLater,
                            modifier = Modifier.testTag("series_detail_watch_later")
                        ) {
                            Icon(
                                imageVector = if (epWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "My List / Watch Later",
                                tint = if (epWatchLater) glass.onSelectedContainer else glass.textPrimary
                            )
                        }

                        LiquidGlassIconButton(
                            onClick = { onToggleFavorite(nextResumeEpisode.mediaItem) },
                            size = 48.dp,
                            modifier = Modifier.testTag("series_detail_fav")
                        ) {
                            Icon(
                                imageVector = if (epFav) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (epFav) PixashMagenta else glass.textPrimary
                            )
                        }

                        LiquidGlassIconButton(
                            onClick = { onShareVideo(nextResumeEpisode.mediaItem) },
                            size = 48.dp,
                            modifier = Modifier.testTag("series_detail_share")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share episode",
                                tint = glass.textPrimary
                            )
                        }

                        LiquidGlassIconButton(
                            onClick = { onMoreClick(nextResumeEpisode.mediaItem) },
                            size = 48.dp,
                            modifier = Modifier.testTag("series_detail_more")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Options",
                                tint = glass.textPrimary
                            )
                        }
                    }
                }

                if (series.genres.isNotBlank()) {
                    Text(
                        text = series.genres,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentGlow
                    )
                }

                if (series.overview.isNotBlank()) {
                    LiquidGlassSurface(shape = RoundedCornerShape(14.dp)) {
                        Text(
                            text = series.overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (series.seasons.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .blockParentModeSwipe()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        series.seasons.forEach { season ->
                            val selected = season.seasonNumber == activeSeason?.seasonNumber
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { selectedSeasonNumber = season.seasonNumber },
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text(
                                    text = "${season.label} (${season.episodes.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        val episodes = activeSeason?.episodes.orEmpty()
        items(
            items = episodes,
            key = { it.item.mediaItem.uri }
        ) { ep ->
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                VideoOttListRowCard(
                    item = ep.item,
                    thumbOption = thumbOption,
                    isFavorite = ep.item.mediaItem.uri in favoriteUris,
                    isMultiSelectMode = false,
                    isSelected = false,
                    badgeOverride = ep.episodeLabel,
                    onClick = { onPlayEpisode(ep.item) },
                    onLongClick = {},
                    onToggleFavorite = { onToggleFavorite(ep.item.mediaItem) },
                    onMoreClick = { onMoreClick(ep.item.mediaItem) },
                    onRequestAutoThumb = onRequestAutoThumb,
                    onRequestAutoTracks = onRequestAutoTracks
                )
            }
        }

        if (combinedChapters.isNotEmpty() && combinedItem != null) {
            item(key = "combined_chapters_hdr") {
                Text(
                    text = "Combined file chapters (${combinedChapters.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            items(combinedChapters, key = { "${it.startMs}_${it.title}" }) { ch ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { onPlayEpisode(combinedItem) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = glass.accentGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = ch.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatDuration(ch.startMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderVideosDetailScreen(
    title: String,
    subtitle: String,
    videos: List<VideoEnrichedItem>,
    favoriteUris: Set<String>,
    thumbOption: VideoThumbnailPositionOption,
    viewMode: VideoViewMode,
    cardShape: VideoCardShape,
    cardsPerRow: Int,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayVideo: (VideoEnrichedItem) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onChangeViewMode: (VideoViewMode) -> Unit,
    onChangeCardShape: (VideoCardShape) -> Unit,
    onChangeCardsPerRow: (Int) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current
    var showFolderLayoutMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("video_folder_detail_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassIconButton(
                onClick = onBack,
                size = 42.dp,
                modifier = Modifier.testTag("video_folder_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = glass.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }

            if (videos.isNotEmpty()) {
                LiquidGlassPill(
                    selected = true,
                    onClick = { onPlayVideo(videos.first()) },
                    modifier = Modifier.height(40.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = glass.onSelectedContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Play all",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .blockParentModeSwipe()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VideoViewMode.entries.forEach { mode ->
                    val selected = mode == viewMode
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onChangeViewMode(mode) },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }

            Box {
                LiquidGlassIconButton(
                    onClick = { showFolderLayoutMenu = true },
                    size = 36.dp,
                    highlighted = showFolderLayoutMenu,
                    modifier = Modifier.testTag("folder_video_view_mode_toggle")
                ) {
                    Icon(
                        imageVector = when (viewMode) {
                            VideoViewMode.POSTER_GRID -> Icons.Rounded.GridView
                            VideoViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
                            VideoViewMode.LARGE_CARDS -> Icons.Rounded.ViewAgenda
                        },
                        contentDescription = "Card layout options",
                        tint = if (showFolderLayoutMenu) glass.onSelectedContainer else glass.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = showFolderLayoutMenu,
                    onDismissRequest = { showFolderLayoutMenu = false },
                    containerColor = glass.cardColor,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = "Card shape",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                    VideoCardShape.entries.forEach { shape ->
                        val selected = shape == cardShape
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = shape.label,
                                    color = if (selected) glass.accentGlow else glass.textPrimary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = glass.accentGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                showFolderLayoutMenu = false
                                onChangeCardShape(shape)
                            },
                            modifier = Modifier.testTag("folder_menu_shape_${shape.name.lowercase()}")
                        )
                    }

                    HorizontalDivider(
                        color = glass.dividerColor,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Text(
                        text = "Cards per row",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                    listOf(
                        0 to "Auto (3 portrait / 4 landscape)",
                        2 to "2 per row",
                        3 to "3 per row",
                        4 to "4 per row",
                        5 to "5 per row"
                    ).forEach { (cols, label) ->
                        val selected = cardsPerRow == cols
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (selected) glass.accentGlow else glass.textPrimary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = glass.accentGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                showFolderLayoutMenu = false
                                onChangeCardsPerRow(cols)
                                if (viewMode != VideoViewMode.POSTER_GRID) {
                                    onChangeViewMode(VideoViewMode.POSTER_GRID)
                                }
                            },
                            modifier = Modifier.testTag("folder_menu_cols_$cols")
                        )
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isLandscapeContainer = maxWidth > maxHeight
            val effectiveCols = resolveEffectiveVideoColumns(cardsPerRow, isLandscapeContainer)
            val cols = when (viewMode) {
                VideoViewMode.POSTER_GRID -> GridCells.Fixed(effectiveCols)
                VideoViewMode.LARGE_CARDS -> if (isLandscapeContainer) GridCells.Fixed(2) else GridCells.Fixed(1)
                VideoViewMode.LIST -> GridCells.Fixed(1)
            }
            LazyVerticalGrid(
                columns = cols,
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 6.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(if (viewMode == VideoViewMode.LIST) 6.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = videos,
                    key = { it.mediaItem.uri }
                ) { item ->
                    when (viewMode) {
                        VideoViewMode.POSTER_GRID -> VideoPosterCard(
                            item = item,
                            thumbOption = thumbOption,
                            isFavorite = item.mediaItem.uri in favoriteUris,
                            isMultiSelectMode = false,
                            isSelected = false,
                            onClick = { onPlayVideo(item) },
                            onLongClick = {},
                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                            onMoreClick = { onMoreClick(item.mediaItem) },
                            onRequestAutoThumb = onRequestAutoThumb,
                            onRequestAutoTracks = onRequestAutoTracks,
                            cardShape = cardShape
                        )
                        VideoViewMode.LARGE_CARDS -> VideoLargeCard(
                            item = item,
                            thumbOption = thumbOption,
                            isFavorite = item.mediaItem.uri in favoriteUris,
                            isMultiSelectMode = false,
                            isSelected = false,
                            onClick = { onPlayVideo(item) },
                            onLongClick = {},
                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                            onMoreClick = { onMoreClick(item.mediaItem) },
                            onRequestAutoThumb = onRequestAutoThumb,
                            onRequestAutoTracks = onRequestAutoTracks
                        )
                        VideoViewMode.LIST -> VideoOttListRowCard(
                            item = item,
                            thumbOption = thumbOption,
                            isFavorite = item.mediaItem.uri in favoriteUris,
                            isMultiSelectMode = false,
                            isSelected = false,
                            onClick = { onPlayVideo(item) },
                            onLongClick = {},
                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                            onMoreClick = { onMoreClick(item.mediaItem) },
                            onRequestAutoThumb = onRequestAutoThumb,
                            onRequestAutoTracks = onRequestAutoTracks
                        )
                    }
                }
            }
        }
    }
}
