package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MyListFilter
import com.example.data.model.SeriesCollection
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoClassification
import com.example.data.model.VideoCollectionDetail
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoFilterOption
import com.example.data.model.VideoFolderCollection
import com.example.data.model.VideoNavTab
import com.example.data.model.VideoViewMode
import com.example.data.model.VideosChip
import com.example.data.model.VideosHomeRow
import com.example.data.model.VideosHomeRowType
import com.example.data.model.defaultVideoViewModeForChip
import com.example.data.model.resolveEffectiveVideoColumns
import com.example.data.model.videosChipForNavTab
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LocalIsListScrolling
import com.example.ui.components.SeriesPosterCard
import com.example.ui.components.VideoFolderOttCard
import com.example.ui.components.VideoHeroBannerCard
import com.example.ui.components.VideoLargeCard
import com.example.ui.components.VideoOttListRowCard
import com.example.ui.components.VideoPosterCard
import com.example.ui.components.blockParentModeSwipe
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.PermissionState
import com.example.ui.viewmodel.shouldShowEmptyLibraryState
import androidx.compose.material.icons.rounded.Bookmark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosTabHub(
    uiState: LibraryUiState,
    myListFilter: MyListFilter,
    onSelectMyListFilter: (MyListFilter) -> Unit,
    activeDetail: VideoCollectionDetail?,
    onPushDetail: (VideoCollectionDetail) -> Unit,
    onPopDetail: () -> Unit,
    onSelectNavTab: (VideoNavTab) -> Unit,
    onChangeViewMode: (VideosChip, VideoViewMode) -> Unit,
    onChangeCardShape: (VideosChip, VideoCardShape) -> Unit = { _, _ -> },
    onChangeCardsPerRow: (VideosChip, Int) -> Unit = { _, _ -> },
    onLayoutMenuExpandedChange: (Boolean) -> Unit = {},
    isWide: Boolean,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    videoGridState: LazyGridState,
    homeListState: LazyListState,
    folderGridState: LazyGridState,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onFolderMoreClick: (FolderGroup) -> Unit,
    onSelectVideoFilter: (VideoFilterOption) -> Unit,
    onPlayVideoQueue: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onToggleWatchLater: (MediaItemModel) -> Unit = {},
    onMoreClick: (MediaItemModel) -> Unit,
    onToggleUseFrameOverride: (MediaItemModel) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current
    val collections = uiState.videosCollections
    val activeNavTab = uiState.videoNavTab
    val activeChip = videosChipForNavTab(activeNavTab)
    val currentViewMode = uiState.videoViewModes[activeChip] ?: defaultVideoViewModeForChip(activeChip)
    val currentCardShape = uiState.videoCardShapes[activeChip] ?: VideoCardShape.LANDSCAPE_16_9
    val currentCardsPerRow = uiState.videoCardsPerRow[activeChip] ?: 0
    var showLayoutMenu by remember { mutableStateOf(false) }

    LaunchedEffect(showLayoutMenu) {
        onLayoutMenuExpandedChange(showLayoutMenu)
    }
    DisposableEffect(Unit) {
        onDispose { onLayoutMenuExpandedChange(false) }
    }

    if (activeDetail != null) {
        VideoCollectionDetailContent(
            detail = activeDetail,
            collections = collections,
            favoriteUris = uiState.favoriteUris,
            watchLaterUris = uiState.watchLaterUris,
            thumbOption = uiState.videoThumbnailPosition,
            folderViewMode = uiState.videoViewModes[VideosChip.FOLDERS] ?: VideoViewMode.POSTER_GRID,
            folderCardShape = uiState.videoCardShapes[VideosChip.FOLDERS] ?: VideoCardShape.LANDSCAPE_16_9,
            folderCardsPerRow = uiState.videoCardsPerRow[VideosChip.FOLDERS] ?: 0,
            bottomPadding = bottomPadding,
            handleBackPress = false,
            onBack = onPopDetail,
            onPlayVideoQueue = onPlayVideoQueue,
            onToggleFavorite = onToggleFavorite,
            onToggleWatchLater = onToggleWatchLater,
            onMoreClick = onMoreClick,
            onToggleUseFrameOverride = onToggleUseFrameOverride,
            onChangeFolderViewMode = { mode -> onChangeViewMode(VideosChip.FOLDERS, mode) },
            onChangeFolderCardShape = { shape -> onChangeCardShape(VideosChip.FOLDERS, shape) },
            onChangeFolderCardsPerRow = { cols -> onChangeCardsPerRow(VideosChip.FOLDERS, cols) },
            onRequestAutoThumb = onRequestAutoThumb
        )
        return
    }

    val videoDenied = !uiState.hasVideoAccess && !uiState.isPartialVideoAccess &&
        uiState.permissionState != PermissionState.UNKNOWN
    val showPartialCard = uiState.isPartialVideoAccess && !uiState.hasVideoAccess

    val searchQuery = uiState.videoSearchQuery.trim()
    val filteredAllEnriched = remember(
        collections.allEnriched,
        searchQuery,
        uiState.videoFilter,
        activeNavTab
    ) {
        val nowSec = System.currentTimeMillis() / 1000L
        val weekAgo = nowSec - (7L * 24L * 3600L)
        collections.allEnriched.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.rawFileNameNoExt.contains(searchQuery, ignoreCase = true) ||
                item.mediaItem.displayName.contains(searchQuery, ignoreCase = true) ||
                item.displayTitle.contains(searchQuery, ignoreCase = true) ||
                item.cleanedTitle.contains(searchQuery, ignoreCase = true) ||
                item.mediaItem.title.contains(searchQuery, ignoreCase = true) ||
                item.seriesName.contains(searchQuery, ignoreCase = true) ||
                item.mediaItem.folderName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = if (activeNavTab == VideoNavTab.MOVIES) {
                when (uiState.videoFilter) {
                    VideoFilterOption.ALL -> true
                    VideoFilterOption.NEW -> item.lastPositionMs <= 2000L && item.mediaItem.dateAddedSec >= weekAgo
                    VideoFilterOption.UNWATCHED -> item.lastPositionMs <= 2000L
                    VideoFilterOption.IN_PROGRESS -> item.lastPositionMs > 2000L &&
                        (item.mediaItem.durationMs <= 0L || item.lastPositionMs < item.mediaItem.durationMs - 4000L)
                    VideoFilterOption.HD_PLUS -> maxOf(item.mediaItem.width, item.mediaItem.height) >= 1280
                }
            } else {
                true
            }
            matchesQuery && matchesFilter
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isScanning,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Contextual utility bar (Home shortcuts OR filter/my-list pills + layout toggle)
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (activeNavTab) {
                        VideoNavTab.HOME -> {
                            LiquidGlassPill(
                                selected = false,
                                onClick = {
                                    onPushDetail(VideoCollectionDetail.AllVideos("All videos", onlyUnsure = false))
                                },
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("video_home_all_videos_pill")
                            ) {
                                Text(
                                    text = "All videos (${collections.allEnriched.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                            if (collections.continueWatching.isNotEmpty()) {
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = { onPushDetail(VideoCollectionDetail.ContinueWatching) },
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("video_home_continue_pill")
                                ) {
                                    Text(
                                        text = "Continue watching (${collections.continueWatching.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                            if (collections.unsureItems.isNotEmpty()) {
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = {
                                        onPushDetail(VideoCollectionDetail.AllVideos("Needs review", onlyUnsure = true))
                                    },
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("video_home_unsure_pill")
                                ) {
                                    Text(
                                        text = "Needs review (${collections.unsureItems.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }

                        VideoNavTab.MOVIES -> {
                            VideoFilterOption.entries.forEach { option ->
                                val selected = uiState.videoFilter == option
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onSelectVideoFilter(option) },
                                    modifier = Modifier
                                        .height(32.dp)
                                        .testTag("video_filter_${option.name.lowercase()}")
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }

                        VideoNavTab.SERIES, VideoNavTab.FOLDERS -> {
                            VideoViewMode.entries.forEach { mode ->
                                val selected = mode == currentViewMode
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onChangeViewMode(activeChip, mode) },
                                    modifier = Modifier
                                        .height(32.dp)
                                        .testTag("video_quick_mode_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }

                        VideoNavTab.MY_LIST -> {
                            MyListFilter.entries.forEach { filter ->
                                val selected = myListFilter == filter
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = { onSelectMyListFilter(filter) },
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("my_list_filter_${filter.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        if (filter == MyListFilter.FAVORITES) {
                                            Icon(
                                                imageVector = Icons.Rounded.Favorite,
                                                contentDescription = null,
                                                tint = if (selected) glass.onSelectedContainer else PixashMagenta,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        } else if (filter == MyListFilter.WATCH_LATER) {
                                            Icon(
                                                imageVector = Icons.Rounded.Bookmark,
                                                contentDescription = null,
                                                tint = if (selected) glass.onSelectedContainer else glass.accentGlow,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeNavTab != VideoNavTab.HOME) {
                    Box {
                        LiquidGlassIconButton(
                            onClick = { showLayoutMenu = true },
                            size = 40.dp,
                            highlighted = showLayoutMenu,
                            modifier = Modifier.testTag("video_view_mode_toggle")
                        ) {
                            Icon(
                                imageVector = when (currentViewMode) {
                                    VideoViewMode.POSTER_GRID -> Icons.Rounded.GridView
                                    VideoViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
                                    VideoViewMode.LARGE_CARDS -> Icons.Rounded.ViewAgenda
                                },
                                contentDescription = "View options: ${currentViewMode.label}",
                                tint = if (showLayoutMenu) glass.onSelectedContainer else glass.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showLayoutMenu,
                            onDismissRequest = { showLayoutMenu = false },
                            containerColor = glass.cardColor,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text(
                                text = "Layout",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            VideoViewMode.entries.forEach { mode ->
                                val selected = mode == currentViewMode
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label,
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
                                        showLayoutMenu = false
                                        onChangeViewMode(activeChip, mode)
                                    },
                                    modifier = Modifier.testTag("video_menu_mode_${mode.name.lowercase()}")
                                )
                            }

                            HorizontalDivider(
                                color = glass.dividerColor,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )

                            Text(
                                text = "Card shape",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            VideoCardShape.entries.forEach { shape ->
                                val selected = shape == currentCardShape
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
                                        showLayoutMenu = false
                                        onChangeCardShape(activeChip, shape)
                                    },
                                    modifier = Modifier.testTag("video_menu_shape_${shape.name.lowercase()}")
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
                            val colOptions = listOf(
                                0 to "Auto (3 portrait / 4 landscape)",
                                2 to "2 per row",
                                3 to "3 per row",
                                4 to "4 per row",
                                5 to "5 per row"
                            )
                            colOptions.forEach { (cols, label) ->
                                val selected = currentCardsPerRow == cols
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
                                        showLayoutMenu = false
                                        onChangeCardsPerRow(activeChip, cols)
                                        if (currentViewMode != VideoViewMode.POSTER_GRID) {
                                            onChangeViewMode(activeChip, VideoViewMode.POSTER_GRID)
                                        }
                                    },
                                    modifier = Modifier.testTag("video_menu_cols_$cols")
                                )
                            }
                        }
                    }
                }
            }

            // Body switched by active VideoNavTab
            when (activeNavTab) {
                VideoNavTab.HOME -> VideosHomeContent(
                    uiState = uiState,
                    heroItem = collections.heroItem,
                    homeRows = collections.homeRows,
                    searchMatches = if (searchQuery.isNotBlank()) filteredAllEnriched else emptyList(),
                    isSearchActive = searchQuery.isNotBlank(),
                    videoDenied = videoDenied,
                    showPartialCard = showPartialCard,
                    homeListState = homeListState,
                    bottomPadding = bottomPadding,
                    isMultiSelectMode = isMultiSelectMode,
                    selectedUris = selectedUris,
                    onToggleSelect = onToggleSelect,
                    onRequestPermissions = onRequestPermissions,
                    onOpenSettings = onOpenSettings,
                    onOpenExternalFile = onOpenExternalFile,
                    onSelectNavTab = onSelectNavTab,
                    onPushDetail = onPushDetail,
                    onPlayVideoQueue = onPlayVideoQueue,
                    onToggleFavorite = onToggleFavorite,
                    onMoreClick = onMoreClick,
                    onRequestAutoThumb = onRequestAutoThumb
                )

                VideoNavTab.MOVIES -> {
                    val movieList = filteredAllEnriched.filter { it.classification == VideoClassification.MOVIE }
                    VideoItemsCollectionGrid(
                        items = movieList,
                        viewMode = currentViewMode,
                        cardShape = currentCardShape,
                        configuredCols = currentCardsPerRow,
                        isWide = isWide,
                        gridState = videoGridState,
                        uiState = uiState,
                        searchQuery = searchQuery,
                        videoDenied = videoDenied,
                        showPartialCard = showPartialCard,
                        bottomPadding = bottomPadding,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedUris = selectedUris,
                        onToggleSelect = onToggleSelect,
                        emptyIcon = Icons.Rounded.Movie,
                        emptyTitle = "No movies found",
                        emptySubtitle = "Videos 80–200 min or tagged as Movie appear here.",
                        onRequestPermissions = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onOpenExternalFile = onOpenExternalFile,
                        onClickItem = { item ->
                            onPushDetail(VideoCollectionDetail.Movie(item.mediaItem.uri))
                        },
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = onMoreClick,
                        onRequestAutoThumb = onRequestAutoThumb,
                        modifier = Modifier.testTag("videos_movies_grid")
                    )
                }

                VideoNavTab.SERIES -> {
                    val filteredSeries = remember(collections.series, searchQuery) {
                        collections.series.filter { s ->
                            searchQuery.isBlank() ||
                                s.title.contains(searchQuery, ignoreCase = true) ||
                                s.allEpisodesOrdered.any {
                                    it.rawFileNameNoExt.contains(searchQuery, ignoreCase = true) ||
                                        it.displayTitle.contains(searchQuery, ignoreCase = true) ||
                                        it.cleanedTitle.contains(searchQuery, ignoreCase = true)
                                }
                        }
                    }
                    SeriesCollectionGrid(
                        seriesList = filteredSeries,
                        viewMode = currentViewMode,
                        cardShape = currentCardShape,
                        configuredCols = currentCardsPerRow,
                        isWide = isWide,
                        gridState = videoGridState,
                        uiState = uiState,
                        videoDenied = videoDenied,
                        showPartialCard = showPartialCard,
                        bottomPadding = bottomPadding,
                        onRequestPermissions = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onOpenExternalFile = onOpenExternalFile,
                        onSeriesClick = { series ->
                            onPushDetail(VideoCollectionDetail.Series(series.key))
                        },
                        onRequestAutoThumb = onRequestAutoThumb
                    )
                }

                VideoNavTab.FOLDERS -> {
                    val filteredFolders = remember(collections.folders, searchQuery) {
                        if (searchQuery.isBlank()) collections.folders
                        else collections.folders.filter { it.name.contains(searchQuery, ignoreCase = true) }
                    }
                    VideoFoldersOttGrid(
                        folders = filteredFolders,
                        viewMode = currentViewMode,
                        configuredCols = currentCardsPerRow,
                        isWide = isWide,
                        gridState = folderGridState,
                        uiState = uiState,
                        videoDenied = videoDenied,
                        showPartialCard = showPartialCard,
                        bottomPadding = bottomPadding,
                        onRequestPermissions = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onOpenExternalFile = onOpenExternalFile,
                        onFolderClick = { folder ->
                            onPushDetail(VideoCollectionDetail.Folder(folder.path))
                        },
                        onFolderMoreClick = { folder ->
                            onFolderMoreClick(
                                FolderGroup(
                                    name = folder.name,
                                    path = folder.path,
                                    itemCount = folder.itemCount,
                                    totalDurationMs = folder.totalDurationMs,
                                    sampleArtUri = folder.collageArtUris.firstOrNull(),
                                    isVideoFolder = true,
                                    totalSizeBytes = folder.totalSizeBytes,
                                    rawFolderName = folder.name
                                )
                            )
                        },
                        onRequestAutoThumb = onRequestAutoThumb
                    )
                }

                VideoNavTab.MY_LIST -> {
                    val myListItems = remember(
                        collections.allEnriched,
                        myListFilter,
                        uiState.favoriteUris,
                        uiState.watchLaterUris,
                        searchQuery
                    ) {
                        collections.allEnriched.filter { item ->
                            val uri = item.mediaItem.uri
                            val inFav = uri in uiState.favoriteUris
                            val inWatchLater = uri in uiState.watchLaterUris
                            val matchesBucket = when (myListFilter) {
                                MyListFilter.ALL -> inFav || inWatchLater
                                MyListFilter.WATCH_LATER -> inWatchLater
                                MyListFilter.FAVORITES -> inFav
                            }
                            val matchesQ = searchQuery.isBlank() ||
                                item.rawFileNameNoExt.contains(searchQuery, ignoreCase = true) ||
                                item.displayTitle.contains(searchQuery, ignoreCase = true) ||
                                item.cleanedTitle.contains(searchQuery, ignoreCase = true) ||
                                item.seriesName.contains(searchQuery, ignoreCase = true) ||
                                item.mediaItem.folderName.contains(searchQuery, ignoreCase = true)
                            matchesBucket && matchesQ
                        }
                    }
                    VideoItemsCollectionGrid(
                        items = myListItems,
                        viewMode = currentViewMode,
                        cardShape = currentCardShape,
                        configuredCols = currentCardsPerRow,
                        isWide = isWide,
                        gridState = videoGridState,
                        uiState = uiState,
                        searchQuery = searchQuery,
                        videoDenied = videoDenied,
                        showPartialCard = showPartialCard,
                        bottomPadding = bottomPadding,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedUris = selectedUris,
                        onToggleSelect = onToggleSelect,
                        emptyIcon = Icons.Rounded.Bookmark,
                        emptyTitle = when (myListFilter) {
                            MyListFilter.ALL -> "Your My List is empty"
                            MyListFilter.WATCH_LATER -> "Nothing saved to Watch Later"
                            MyListFilter.FAVORITES -> stringResource(R.string.empty_favorites_title)
                        },
                        emptySubtitle = "Save videos to Watch Later or mark them as favorites to keep them here.",
                        onRequestPermissions = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onOpenExternalFile = onOpenExternalFile,
                        onClickItem = { item ->
                            onPlayVideoQueue(item.mediaItem, myListItems.map { it.mediaItem })
                        },
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = onMoreClick,
                        onRequestAutoThumb = onRequestAutoThumb,
                        modifier = Modifier.testTag("videos_my_list_grid")
                    )
                }
            }
        }
    }
}

@Composable
private fun VideosHomeContent(
    uiState: LibraryUiState,
    heroItem: VideoEnrichedItem?,
    homeRows: List<VideosHomeRow>,
    searchMatches: List<VideoEnrichedItem>,
    isSearchActive: Boolean,
    videoDenied: Boolean,
    showPartialCard: Boolean,
    homeListState: LazyListState,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onSelectNavTab: (VideoNavTab) -> Unit,
    onPushDetail: (VideoCollectionDetail) -> Unit,
    onPlayVideoQueue: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current

    CompositionLocalProvider(LocalIsListScrolling provides homeListState.isScrollInProgress) {
        LazyColumn(
            state = homeListState,
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("videos_home_list")
        ) {
            if (showPartialCard) {
                item(key = "home_partial_perm") {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        PermissionGlassCard(
                            isDenied = false,
                            isPartial = true,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                }
            } else if (videoDenied) {
                item(key = "home_denied_perm") {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        PermissionGlassCard(
                            isDenied = true,
                            isPartial = false,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                }
            }

            if (isSearchActive) {
                if (searchMatches.isEmpty()) {
                    item(key = "home_search_empty") {
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            EmptyLibraryGlassCard(
                                icon = Icons.Rounded.Movie,
                                title = "No matching videos",
                                subtitle = "Try a different search term or clear filters."
                            )
                        }
                    }
                } else {
                    items(searchMatches, key = { it.mediaItem.uri }) { item ->
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            VideoOttListRowCard(
                                item = item,
                                thumbOption = uiState.videoThumbnailPosition,
                                isFavorite = item.mediaItem.uri in uiState.favoriteUris,
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = item.mediaItem.uri in selectedUris,
                                onClick = {
                                    if (isMultiSelectMode) onToggleSelect(item.mediaItem.uri)
                                    else onPlayVideoQueue(item.mediaItem, searchMatches.map { it.mediaItem })
                                },
                                onLongClick = { onToggleSelect(item.mediaItem.uri) },
                                onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                                onMoreClick = { onMoreClick(item.mediaItem) },
                                onRequestAutoThumb = onRequestAutoThumb
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            val showEmpty = shouldShowEmptyLibraryState(
                isEmpty = homeRows.isEmpty() && heroItem == null,
                isPermissionDenied = videoDenied,
                isScanning = uiState.isScanning,
                hasLoadedCache = uiState.hasLoadedCache,
                hasCompletedInitialScan = uiState.hasCompletedInitialScan
            )

            if (showEmpty) {
                item(key = "home_empty") {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        EmptyLibraryGlassCard(
                            icon = Icons.Rounded.Movie,
                            title = stringResource(R.string.empty_videos_title),
                            subtitle = stringResource(R.string.empty_videos_subtitle),
                            actionLabel = stringResource(R.string.permission_open_file_fallback),
                            onAction = onOpenExternalFile
                        )
                    }
                }
            } else if (homeRows.isEmpty() && heroItem == null && !videoDenied) {
                items(4, key = { "home_skel_$it" }) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        LibraryLoadingSkeletonRow()
                    }
                }
            } else {
                if (heroItem != null) {
                    item(key = "home_hero_${heroItem.mediaItem.uri}") {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .blockParentModeSwipe()
                        ) {
                            VideoHeroBannerCard(
                                item = heroItem,
                                thumbOption = uiState.videoThumbnailPosition,
                                onPlayClick = {
                                    onPlayVideoQueue(heroItem.mediaItem, listOf(heroItem.mediaItem))
                                },
                                onDetailsClick = {
                                    if (heroItem.classification == VideoClassification.SERIES_EPISODE ||
                                        heroItem.classification == VideoClassification.COMBINED_SERIES
                                    ) {
                                        val matchingSeries = uiState.videosCollections.series.firstOrNull { s ->
                                            s.allEpisodesOrdered.any { it.mediaItem.uri == heroItem.mediaItem.uri }
                                        }
                                        if (matchingSeries != null) {
                                            onPushDetail(VideoCollectionDetail.Series(matchingSeries.key))
                                        } else {
                                            onPushDetail(VideoCollectionDetail.Movie(heroItem.mediaItem.uri))
                                        }
                                    } else {
                                        onPushDetail(VideoCollectionDetail.Movie(heroItem.mediaItem.uri))
                                    }
                                },
                                onRequestAutoThumb = onRequestAutoThumb
                            )
                        }
                    }
                }

                items(homeRows, key = { it.key }) { row ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (row.type) {
                                        VideosHomeRowType.CONTINUE_WATCHING ->
                                            onPushDetail(VideoCollectionDetail.ContinueWatching)
                                        VideosHomeRowType.RECENTLY_ADDED ->
                                            onPushDetail(VideoCollectionDetail.AllVideos(row.title, onlyUnsure = false))
                                        VideosHomeRowType.UNSURE ->
                                            onPushDetail(VideoCollectionDetail.AllVideos(row.title, onlyUnsure = true))
                                        VideosHomeRowType.MOVIES -> onSelectNavTab(VideoNavTab.MOVIES)
                                        VideosHomeRowType.SERIES -> onSelectNavTab(VideoNavTab.SERIES)
                                        VideosHomeRowType.FOLDER -> row.folderPath?.let { path ->
                                            onPushDetail(VideoCollectionDetail.Folder(path))
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "See all ${row.title}",
                                tint = glass.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        val homeShape = uiState.videoCardShapes[VideosChip.HOME] ?: VideoCardShape.LANDSCAPE_16_9
                        val cardWidth = if (homeShape == VideoCardShape.LANDSCAPE_16_9) 156.dp else 108.dp
                        if (row.type == VideosHomeRowType.SERIES) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.blockParentModeSwipe()
                            ) {
                                items(row.seriesItems, key = { it.key }) { series ->
                                    SeriesPosterCard(
                                        series = series,
                                        thumbOption = uiState.videoThumbnailPosition,
                                        onClick = { onPushDetail(VideoCollectionDetail.Series(series.key)) },
                                        onRequestAutoThumb = onRequestAutoThumb,
                                        cardShape = homeShape,
                                        modifier = Modifier.width(cardWidth)
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.blockParentModeSwipe()
                            ) {
                                items(row.items, key = { "${row.key}_${it.mediaItem.uri}" }) { item ->
                                    VideoPosterCard(
                                        item = item,
                                        thumbOption = uiState.videoThumbnailPosition,
                                        isFavorite = item.mediaItem.uri in uiState.favoriteUris,
                                        isMultiSelectMode = isMultiSelectMode,
                                        isSelected = item.mediaItem.uri in selectedUris,
                                        onClick = {
                                            if (isMultiSelectMode) {
                                                onToggleSelect(item.mediaItem.uri)
                                            } else if (row.type == VideosHomeRowType.CONTINUE_WATCHING) {
                                                onPlayVideoQueue(item.mediaItem, row.items.map { it.mediaItem })
                                            } else if (item.classification == VideoClassification.MOVIE) {
                                                onPushDetail(VideoCollectionDetail.Movie(item.mediaItem.uri))
                                            } else if (item.classification == VideoClassification.SERIES_EPISODE ||
                                                item.classification == VideoClassification.COMBINED_SERIES
                                            ) {
                                                val s = uiState.videosCollections.series.firstOrNull { col ->
                                                    col.allEpisodesOrdered.any { it.mediaItem.uri == item.mediaItem.uri }
                                                }
                                                if (s != null) {
                                                    onPushDetail(VideoCollectionDetail.Series(s.key))
                                                } else {
                                                    onPlayVideoQueue(item.mediaItem, row.items.map { it.mediaItem })
                                                }
                                            } else {
                                                onPlayVideoQueue(item.mediaItem, row.items.map { it.mediaItem })
                                            }
                                        },
                                        onLongClick = { onToggleSelect(item.mediaItem.uri) },
                                        onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                                        onMoreClick = { onMoreClick(item.mediaItem) },
                                        onRequestAutoThumb = onRequestAutoThumb,
                                        cardShape = homeShape,
                                        modifier = Modifier.width(cardWidth)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoItemsCollectionGrid(
    items: List<VideoEnrichedItem>,
    viewMode: VideoViewMode,
    cardShape: VideoCardShape,
    configuredCols: Int,
    isWide: Boolean,
    gridState: LazyGridState,
    uiState: LibraryUiState,
    searchQuery: String,
    videoDenied: Boolean,
    showPartialCard: Boolean,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onClickItem: (VideoEnrichedItem) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isLandscapeContainer = maxWidth > maxHeight
        val effectiveCols = resolveEffectiveVideoColumns(configuredCols, isLandscapeContainer)
        val cols = when (viewMode) {
            VideoViewMode.POSTER_GRID -> GridCells.Fixed(effectiveCols)
            VideoViewMode.LARGE_CARDS -> if (isWide || isLandscapeContainer) GridCells.Fixed(2) else GridCells.Fixed(1)
            VideoViewMode.LIST -> GridCells.Fixed(1)
        }

        CompositionLocalProvider(LocalIsListScrolling provides gridState.isScrollInProgress) {
            LazyVerticalGrid(
                state = gridState,
                columns = cols,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(if (viewMode == VideoViewMode.LIST) 6.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
            if (showPartialCard) {
                item(key = "grid_partial_perm", span = { GridItemSpan(maxLineSpan) }) {
                    PermissionGlassCard(
                        isDenied = false,
                        isPartial = true,
                        onGrant = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onPickFile = onOpenExternalFile
                    )
                }
            } else if (videoDenied) {
                item(key = "grid_denied_perm", span = { GridItemSpan(maxLineSpan) }) {
                    PermissionGlassCard(
                        isDenied = true,
                        isPartial = false,
                        onGrant = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onPickFile = onOpenExternalFile
                    )
                }
            }

            val showEmpty = shouldShowEmptyLibraryState(
                isEmpty = items.isEmpty(),
                isPermissionDenied = videoDenied,
                isScanning = uiState.isScanning,
                hasLoadedCache = uiState.hasLoadedCache,
                hasCompletedInitialScan = uiState.hasCompletedInitialScan || searchQuery.isNotBlank()
            )

            if (showEmpty) {
                item(key = "grid_empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyLibraryGlassCard(
                        icon = emptyIcon,
                        title = emptyTitle,
                        subtitle = emptySubtitle,
                        actionLabel = stringResource(R.string.permission_open_file_fallback),
                        onAction = onOpenExternalFile
                    )
                }
            } else if (items.isEmpty() && !videoDenied && !uiState.hasCompletedInitialScan) {
                items(count = 5, key = { "grid_skel_$it" }, span = { GridItemSpan(maxLineSpan) }) {
                    LibraryLoadingSkeletonRow()
                }
            } else {
                items(
                    items = items,
                    key = { it.mediaItem.uri },
                    contentType = { viewMode.name }
                ) { item ->
                    val click = {
                        if (isMultiSelectMode) onToggleSelect(item.mediaItem.uri)
                        else onClickItem(item)
                    }
                    when (viewMode) {
                        VideoViewMode.POSTER_GRID -> VideoPosterCard(
                            item = item,
                            thumbOption = uiState.videoThumbnailPosition,
                            isFavorite = item.mediaItem.uri in uiState.favoriteUris,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = item.mediaItem.uri in selectedUris,
                            onClick = click,
                            onLongClick = { onToggleSelect(item.mediaItem.uri) },
                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                            onMoreClick = { onMoreClick(item.mediaItem) },
                            onRequestAutoThumb = onRequestAutoThumb,
                            cardShape = cardShape
                        )
                        VideoViewMode.LARGE_CARDS -> VideoLargeCard(
                            item = item,
                            thumbOption = uiState.videoThumbnailPosition,
                            isFavorite = item.mediaItem.uri in uiState.favoriteUris,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = item.mediaItem.uri in selectedUris,
                            onClick = click,
                            onLongClick = { onToggleSelect(item.mediaItem.uri) },
                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                            onMoreClick = { onMoreClick(item.mediaItem) },
                            onRequestAutoThumb = onRequestAutoThumb
                        )
                        VideoViewMode.LIST -> VideoOttListRowCard(
                            item = item,
                            thumbOption = uiState.videoThumbnailPosition,
                            isFavorite = item.mediaItem.uri in uiState.favoriteUris,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = item.mediaItem.uri in selectedUris,
                            onClick = click,
                            onLongClick = { onToggleSelect(item.mediaItem.uri) },
                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                            onMoreClick = { onMoreClick(item.mediaItem) },
                            onRequestAutoThumb = onRequestAutoThumb
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SeriesCollectionGrid(
    seriesList: List<SeriesCollection>,
    viewMode: VideoViewMode,
    cardShape: VideoCardShape,
    configuredCols: Int,
    isWide: Boolean,
    gridState: LazyGridState,
    uiState: LibraryUiState,
    videoDenied: Boolean,
    showPartialCard: Boolean,
    bottomPadding: Dp,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onSeriesClick: (SeriesCollection) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscapeContainer = maxWidth > maxHeight
        val effectiveCols = resolveEffectiveVideoColumns(configuredCols, isLandscapeContainer)
        val cols = when (viewMode) {
            VideoViewMode.POSTER_GRID -> GridCells.Fixed(effectiveCols)
            VideoViewMode.LARGE_CARDS -> if (isWide || isLandscapeContainer) GridCells.Fixed(2) else GridCells.Fixed(1)
            VideoViewMode.LIST -> GridCells.Fixed(1)
        }

        CompositionLocalProvider(LocalIsListScrolling provides gridState.isScrollInProgress) {
            LazyVerticalGrid(
                state = gridState,
                columns = cols,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(if (viewMode == VideoViewMode.LIST) 6.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("videos_series_grid")
            ) {
                if (showPartialCard) {
                    item(key = "series_partial_perm", span = { GridItemSpan(maxLineSpan) }) {
                        PermissionGlassCard(
                            isDenied = false,
                            isPartial = true,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                } else if (videoDenied) {
                    item(key = "series_denied_perm", span = { GridItemSpan(maxLineSpan) }) {
                        PermissionGlassCard(
                            isDenied = true,
                            isPartial = false,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                }

                if (seriesList.isEmpty() && !videoDenied) {
                    item(key = "series_empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibraryGlassCard(
                            icon = Icons.Rounded.Movie,
                            title = "No series found",
                            subtitle = "TV episodes (S01E02, 5–80 min) or combined series files appear here.",
                            actionLabel = stringResource(R.string.permission_open_file_fallback),
                            onAction = onOpenExternalFile
                        )
                    }
                } else {
                    items(seriesList, key = { it.key }) { series ->
                        val rep = series.allEpisodesOrdered.firstOrNull()
                        when (viewMode) {
                            VideoViewMode.POSTER_GRID -> SeriesPosterCard(
                                series = series,
                                thumbOption = uiState.videoThumbnailPosition,
                                onClick = { onSeriesClick(series) },
                                onRequestAutoThumb = onRequestAutoThumb,
                                cardShape = cardShape
                            )
                            VideoViewMode.LARGE_CARDS -> {
                                if (rep != null) {
                                    VideoLargeCard(
                                        item = rep.copy(displayTitle = series.title),
                                        thumbOption = uiState.videoThumbnailPosition,
                                        isFavorite = false,
                                        isMultiSelectMode = false,
                                        isSelected = false,
                                        onClick = { onSeriesClick(series) },
                                        onLongClick = {},
                                        onToggleFavorite = {},
                                        onMoreClick = { onSeriesClick(series) },
                                        onRequestAutoThumb = onRequestAutoThumb
                                    )
                                }
                            }
                            VideoViewMode.LIST -> {
                                if (rep != null) {
                                    VideoOttListRowCard(
                                        item = rep.copy(displayTitle = series.title),
                                        thumbOption = uiState.videoThumbnailPosition,
                                        isFavorite = false,
                                        isMultiSelectMode = false,
                                        isSelected = false,
                                        badgeOverride = "${series.episodeCount} Ep",
                                        onClick = { onSeriesClick(series) },
                                        onLongClick = {},
                                        onToggleFavorite = {},
                                        onMoreClick = { onSeriesClick(series) },
                                        onRequestAutoThumb = onRequestAutoThumb
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoFoldersOttGrid(
    folders: List<VideoFolderCollection>,
    viewMode: VideoViewMode,
    configuredCols: Int,
    isWide: Boolean,
    gridState: LazyGridState,
    uiState: LibraryUiState,
    videoDenied: Boolean,
    showPartialCard: Boolean,
    bottomPadding: Dp,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onFolderClick: (VideoFolderCollection) -> Unit,
    onFolderMoreClick: (VideoFolderCollection) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscapeContainer = maxWidth > maxHeight
        val effectiveCols = resolveEffectiveVideoColumns(configuredCols, isLandscapeContainer)
        val cols = when {
            viewMode == VideoViewMode.LIST -> GridCells.Fixed(1)
            viewMode == VideoViewMode.POSTER_GRID -> GridCells.Fixed(effectiveCols)
            isWide || isLandscapeContainer -> GridCells.Fixed(2)
            else -> GridCells.Fixed(1)
        }

        CompositionLocalProvider(LocalIsListScrolling provides gridState.isScrollInProgress) {
            LazyVerticalGrid(
                state = gridState,
                columns = cols,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("videos_folders_ott_grid")
            ) {
                if (showPartialCard) {
                    item(key = "folders_partial_perm", span = { GridItemSpan(maxLineSpan) }) {
                        PermissionGlassCard(
                            isDenied = false,
                            isPartial = true,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                } else if (videoDenied) {
                    item(key = "folders_denied_perm", span = { GridItemSpan(maxLineSpan) }) {
                        PermissionGlassCard(
                            isDenied = true,
                            isPartial = false,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                }

                if (folders.isEmpty() && !videoDenied) {
                    item(key = "folders_empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibraryGlassCard(
                            icon = Icons.Rounded.Folder,
                            title = stringResource(R.string.empty_videos_title),
                            subtitle = stringResource(R.string.empty_videos_subtitle),
                            actionLabel = stringResource(R.string.permission_open_file_fallback),
                            onAction = onOpenExternalFile
                        )
                    }
                } else {
                    items(folders, key = { it.path }) { folder ->
                        VideoFolderOttCard(
                            folder = folder,
                            thumbOption = uiState.videoThumbnailPosition,
                            onClick = { onFolderClick(folder) },
                            onMoreClick = { onFolderMoreClick(folder) },
                            onRequestAutoThumb = onRequestAutoThumb
                        )
                    }
                }
            }
        }
    }
}
