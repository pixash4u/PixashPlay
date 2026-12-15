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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MyListFilter
import com.example.data.model.SeriesCollection
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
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
import com.example.data.model.defaultVideoCardShapesMap
import com.example.data.model.defaultVideoViewModeForChip
import com.example.data.model.resolveEffectiveVideoColumns
import com.example.data.model.videosChipForNavTab
import com.example.data.video.VideoCollectionsBuilder
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LocalIsListScrolling
import com.example.ui.components.SeriesPosterCard
import com.example.ui.components.VideoContinueWatchingCard
import com.example.ui.components.VideoFolderOttCard
import com.example.ui.components.VideoLargeCard
import com.example.ui.components.VideoOttListRowCard
import com.example.ui.components.VideoPosterCard
import com.example.ui.components.blockParentModeSwipe
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.PermissionState
import com.example.ui.viewmodel.shouldShowEmptyLibraryState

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
    homeGridState: LazyGridState,
    folderGridState: LazyGridState,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onFolderMoreClick: (FolderGroup) -> Unit,
    onSelectVideoFilter: (VideoFilterOption) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSelectSortOption: (SortOption, SortOrder) -> Unit = { _, _ -> },
    onRemoveContinueWatching: (String) -> Unit = {},
    onClearContinueWatching: () -> Unit = {},
    onPlayVideoQueue: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onToggleWatchLater: (MediaItemModel) -> Unit = {},
    onShareVideo: (MediaItemModel) -> Unit = {},
    onMoreClick: (MediaItemModel) -> Unit,
    onToggleUseFrameOverride: (MediaItemModel) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit = {}
) {
    val glass = LocalPixashColors.current
    val collections = uiState.videosCollections
    val activeNavTab = uiState.videoNavTab
    val activeChip = videosChipForNavTab(activeNavTab)
    val defaultShapes = remember { defaultVideoCardShapesMap() }
    val currentViewMode = uiState.videoViewModes[activeChip] ?: defaultVideoViewModeForChip(activeChip)
    val currentCardShape = uiState.videoCardShapes[activeChip]
        ?: defaultShapes[activeChip]
        ?: VideoCardShape.POSTER_2_3
    val currentCardsPerRow = uiState.videoCardsPerRow[activeChip] ?: 0
    var showLayoutMenu by remember { mutableStateOf(false) }

    var showLatestOnly by rememberSaveable { mutableStateOf(false) }
    var selectedQualityFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedLanguageFilter by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(activeNavTab) {
        if (activeNavTab != VideoNavTab.HOME) {
            showLatestOnly = false
        }
    }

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
            onShareVideo = onShareVideo,
            onMoreClick = onMoreClick,
            onToggleUseFrameOverride = onToggleUseFrameOverride,
            onChangeFolderViewMode = { mode -> onChangeViewMode(VideosChip.FOLDERS, mode) },
            onChangeFolderCardShape = { shape -> onChangeCardShape(VideosChip.FOLDERS, shape) },
            onChangeFolderCardsPerRow = { cols -> onChangeCardsPerRow(VideosChip.FOLDERS, cols) },
            onRequestAutoThumb = onRequestAutoThumb,
            onRequestAutoTracks = onRequestAutoTracks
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
        selectedQualityFilter,
        selectedLanguageFilter
    ) {
        val nowSec = System.currentTimeMillis() / 1000L
        val weekAgo = nowSec - (7L * 24L * 3600L)
        collections.allEnriched.filter { item ->
            val matchesQuery = VideoCollectionsBuilder.matchesVideoSearchQuery(item, searchQuery)
            val matchesFilter = when (uiState.videoFilter) {
                VideoFilterOption.ALL -> true
                VideoFilterOption.NEW -> item.lastPositionMs <= 2000L && item.mediaItem.dateAddedSec >= weekAgo
                VideoFilterOption.UNWATCHED -> item.lastPositionMs <= 2000L
                VideoFilterOption.IN_PROGRESS -> item.lastPositionMs > 2000L &&
                    (item.mediaItem.durationMs <= 0L || item.lastPositionMs < item.mediaItem.durationMs - 4000L)
                VideoFilterOption.HD_PLUS -> maxOf(item.mediaItem.width, item.mediaItem.height) >= 1280
            }
            val matchesQuality = selectedQualityFilter == null ||
                item.qualityBadge.equals(selectedQualityFilter, ignoreCase = true)
            val matchesLang = selectedLanguageFilter == null ||
                item.audioLanguages.any { it.equals(selectedLanguageFilter, ignoreCase = true) } ||
                item.subtitleLanguages.any { it.equals(selectedLanguageFilter, ignoreCase = true) }
            matchesQuery && matchesFilter && matchesQuality && matchesLang
        }
    }

    val latestItems = remember(filteredAllEnriched) {
        filteredAllEnriched.sortedByDescending { it.mediaItem.dateAddedSec }
    }

    val hasAnyFilterActive = searchQuery.isNotBlank() ||
        uiState.videoFilter != VideoFilterOption.ALL ||
        selectedQualityFilter != null ||
        selectedLanguageFilter != null

    PullToRefreshBox(
        isRefreshing = uiState.isScanning,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Persistent rounded instant search field
            OutlinedTextField(
                value = uiState.videoSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_video_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = glass.accentGlow,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (uiState.videoSearchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("video_instant_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close_search),
                                tint = glass.textSecondary
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = glass.cardColor,
                    unfocusedContainerColor = glass.cardColor,
                    focusedBorderColor = glass.accentGlow,
                    unfocusedBorderColor = glass.dividerColor,
                    focusedTextColor = glass.textPrimary,
                    unfocusedTextColor = glass.textPrimary,
                    cursorColor = glass.accentGlow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .testTag("video_instant_search_input")
            )

            // Horizontal OTT chip row: Home, Latest, Movies, Series, Folders, Dynamic Qualities/Languages, New, Unwatched, In Progress + Layout menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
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
                    LiquidGlassPill(
                        selected = activeNavTab == VideoNavTab.HOME && !showLatestOnly,
                        onClick = {
                            showLatestOnly = false
                            onSelectNavTab(VideoNavTab.HOME)
                        },
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("video_chip_home")
                    ) {
                        Text(
                            text = stringResource(R.string.tab_home),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeNavTab == VideoNavTab.HOME && !showLatestOnly) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }

                    LiquidGlassPill(
                        selected = activeNavTab == VideoNavTab.HOME && showLatestOnly,
                        onClick = {
                            showLatestOnly = true
                            onSelectNavTab(VideoNavTab.HOME)
                        },
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("video_chip_latest")
                    ) {
                        Text(
                            text = "Latest",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeNavTab == VideoNavTab.HOME && showLatestOnly) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }

                    listOf(
                        VideoNavTab.MOVIES to "video_chip_movies",
                        VideoNavTab.SERIES to "video_chip_series",
                        VideoNavTab.FOLDERS to "video_chip_folders"
                    ).forEach { (tab, tag) ->
                        val selected = activeNavTab == tab
                        LiquidGlassPill(
                            selected = selected,
                            onClick = {
                                showLatestOnly = false
                                onSelectNavTab(tab)
                            },
                            modifier = Modifier
                                .height(34.dp)
                                .testTag(tag)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    listOf(
                        VideoFilterOption.NEW,
                        VideoFilterOption.UNWATCHED,
                        VideoFilterOption.IN_PROGRESS
                    ).forEach { option ->
                        val selected = uiState.videoFilter == option
                        LiquidGlassPill(
                            selected = selected,
                            onClick = {
                                onSelectVideoFilter(
                                    if (selected) VideoFilterOption.ALL else option
                                )
                            },
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("video_filter_${option.name.lowercase()}")
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    collections.availableQualities.forEach { quality ->
                        val selected = selectedQualityFilter.equals(quality, ignoreCase = true)
                        LiquidGlassPill(
                            selected = selected,
                            onClick = {
                                selectedQualityFilter = if (selected) null else quality
                            },
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("video_quality_chip_${quality.lowercase()}")
                        ) {
                            Text(
                                text = quality,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    collections.availableLanguageFilters.forEach { lang ->
                        val selected = selectedLanguageFilter.equals(lang.code, ignoreCase = true)
                        LiquidGlassPill(
                            selected = selected,
                            onClick = {
                                selectedLanguageFilter = if (selected) null else lang.code
                            },
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("video_lang_chip_${lang.code.lowercase()}")
                        ) {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }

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

            // Secondary contextual pills for Movies (quick sort) or My List (All / Watch Later / Favorites)
            if (activeNavTab == VideoNavTab.MOVIES) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .blockParentModeSwipe()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sortChips = listOf(
                        Triple(SortOption.DATE, SortOrder.DESC, "Recently added"),
                        Triple(SortOption.NAME, SortOrder.ASC, "Name"),
                        Triple(SortOption.YEAR, SortOrder.DESC, "Year"),
                        Triple(SortOption.DURATION, SortOrder.DESC, "Length")
                    )
                    sortChips.forEach { (option, order, label) ->
                        val selected = uiState.sortOption == option
                        LiquidGlassPill(
                            selected = selected,
                            onClick = { onSelectSortOption(option, order) },
                            modifier = Modifier
                                .height(30.dp)
                                .testTag("movies_sort_${option.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }
            } else if (activeNavTab == VideoNavTab.MY_LIST) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .blockParentModeSwipe()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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

            // Body switched by active VideoNavTab
            when (activeNavTab) {
                VideoNavTab.HOME -> VideosHomeContent(
                    uiState = uiState,
                    homeRows = collections.homeRows,
                    continueWatching = collections.continueWatching,
                    latestItems = latestItems,
                    showLatestOnly = showLatestOnly,
                    hasAnyFilterActive = hasAnyFilterActive,
                    cardShape = currentCardShape,
                    viewMode = currentViewMode,
                    configuredCols = currentCardsPerRow,
                    isWide = isWide,
                    videoDenied = videoDenied,
                    showPartialCard = showPartialCard,
                    homeGridState = homeGridState,
                    bottomPadding = bottomPadding,
                    isMultiSelectMode = isMultiSelectMode,
                    selectedUris = selectedUris,
                    onToggleSelect = onToggleSelect,
                    onClearAllFilters = {
                        showLatestOnly = false
                        selectedQualityFilter = null
                        selectedLanguageFilter = null
                        onSelectVideoFilter(VideoFilterOption.ALL)
                        onSearchQueryChange("")
                    },
                    onRemoveContinueWatching = onRemoveContinueWatching,
                    onClearContinueWatching = onClearContinueWatching,
                    onRequestPermissions = onRequestPermissions,
                    onOpenSettings = onOpenSettings,
                    onOpenExternalFile = onOpenExternalFile,
                    onSelectNavTab = { tab ->
                        showLatestOnly = false
                        onSelectNavTab(tab)
                    },
                    onPushDetail = onPushDetail,
                    onPlayVideoQueue = onPlayVideoQueue,
                    onToggleFavorite = onToggleFavorite,
                    onMoreClick = onMoreClick,
                    onRequestAutoThumb = onRequestAutoThumb,
                    onRequestAutoTracks = onRequestAutoTracks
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
                        onRequestAutoTracks = onRequestAutoTracks,
                        modifier = Modifier.testTag("videos_movies_grid")
                    )
                }

                VideoNavTab.SERIES -> {
                    val filteredSeries = remember(
                        collections.series,
                        searchQuery,
                        selectedQualityFilter,
                        selectedLanguageFilter
                    ) {
                        collections.series.filter { s ->
                            val matchesQ = searchQuery.isBlank() ||
                                s.title.contains(searchQuery, ignoreCase = true) ||
                                s.genres.contains(searchQuery, ignoreCase = true) ||
                                (s.year > 0 && s.year.toString().contains(searchQuery)) ||
                                s.allEpisodesOrdered.any { ep ->
                                    VideoCollectionsBuilder.matchesVideoSearchQuery(ep, searchQuery)
                                }
                            val matchesQual = selectedQualityFilter == null ||
                                s.allEpisodesOrdered.any {
                                    it.qualityBadge.equals(selectedQualityFilter, ignoreCase = true)
                                }
                            val matchesLang = selectedLanguageFilter == null ||
                                s.audioLanguages.any { it.equals(selectedLanguageFilter, ignoreCase = true) } ||
                                s.allEpisodesOrdered.any { ep ->
                                    ep.audioLanguages.any { it.equals(selectedLanguageFilter, ignoreCase = true) } ||
                                        ep.subtitleLanguages.any { it.equals(selectedLanguageFilter, ignoreCase = true) }
                                }
                            matchesQ && matchesQual && matchesLang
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
                        onRequestAutoThumb = onRequestAutoThumb,
                        onRequestAutoTracks = onRequestAutoTracks
                    )
                }

                VideoNavTab.FOLDERS -> {
                    val filteredFolders = remember(collections.folders, searchQuery) {
                        if (searchQuery.isBlank()) collections.folders
                        else collections.folders.filter { folder ->
                            folder.name.contains(searchQuery, ignoreCase = true) ||
                                folder.videos.any { VideoCollectionsBuilder.matchesVideoSearchQuery(it, searchQuery) }
                        }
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
                        filteredAllEnriched,
                        myListFilter,
                        uiState.favoriteUris,
                        uiState.watchLaterUris
                    ) {
                        filteredAllEnriched.filter { item ->
                            val uri = item.mediaItem.uri
                            val inFav = uri in uiState.favoriteUris
                            val inWatchLater = uri in uiState.watchLaterUris
                            when (myListFilter) {
                                MyListFilter.ALL -> inFav || inWatchLater
                                MyListFilter.WATCH_LATER -> inWatchLater
                                MyListFilter.FAVORITES -> inFav
                            }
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
                        onRequestAutoTracks = onRequestAutoTracks,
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
    homeRows: List<VideosHomeRow>,
    continueWatching: List<VideoEnrichedItem>,
    latestItems: List<VideoEnrichedItem>,
    showLatestOnly: Boolean,
    hasAnyFilterActive: Boolean,
    cardShape: VideoCardShape,
    viewMode: VideoViewMode,
    configuredCols: Int,
    isWide: Boolean,
    videoDenied: Boolean,
    showPartialCard: Boolean,
    homeGridState: LazyGridState,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    onClearAllFilters: () -> Unit,
    onRemoveContinueWatching: (String) -> Unit,
    onClearContinueWatching: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onSelectNavTab: (VideoNavTab) -> Unit,
    onPushDetail: (VideoCollectionDetail) -> Unit,
    onPlayVideoQueue: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current

    fun handleItemClick(item: VideoEnrichedItem, queueSource: List<VideoEnrichedItem>) {
        if (isMultiSelectMode) {
            onToggleSelect(item.mediaItem.uri)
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
                onPlayVideoQueue(item.mediaItem, queueSource.map { it.mediaItem })
            }
        } else {
            onPlayVideoQueue(item.mediaItem, queueSource.map { it.mediaItem })
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscapeContainer = maxWidth > maxHeight
        val effectiveCols = resolveEffectiveVideoColumns(configuredCols, isLandscapeContainer)
        val cols = when (viewMode) {
            VideoViewMode.POSTER_GRID -> GridCells.Fixed(effectiveCols)
            VideoViewMode.LARGE_CARDS -> if (isWide || isLandscapeContainer) GridCells.Fixed(2) else GridCells.Fixed(1)
            VideoViewMode.LIST -> GridCells.Fixed(1)
        }

        CompositionLocalProvider(LocalIsListScrolling provides homeGridState.isScrollInProgress) {
            LazyVerticalGrid(
                state = homeGridState,
                columns = cols,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(if (viewMode == VideoViewMode.LIST) 6.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("videos_home_list")
            ) {
                if (showPartialCard) {
                    item(key = "home_partial_perm", span = { GridItemSpan(maxLineSpan) }) {
                        PermissionGlassCard(
                            isDenied = false,
                            isPartial = true,
                            onGrant = onRequestPermissions,
                            onOpenSettings = onOpenSettings,
                            onPickFile = onOpenExternalFile
                        )
                    }
                } else if (videoDenied) {
                    item(key = "home_denied_perm", span = { GridItemSpan(maxLineSpan) }) {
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
                    isEmpty = latestItems.isEmpty() && homeRows.isEmpty() && continueWatching.isEmpty(),
                    isPermissionDenied = videoDenied,
                    isScanning = uiState.isScanning,
                    hasLoadedCache = uiState.hasLoadedCache,
                    hasCompletedInitialScan = uiState.hasCompletedInitialScan || hasAnyFilterActive
                )

                if (showEmpty) {
                    item(key = "home_empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyLibraryGlassCard(
                            icon = Icons.Rounded.Movie,
                            title = if (hasAnyFilterActive) "No matching videos" else stringResource(R.string.empty_videos_title),
                            subtitle = if (hasAnyFilterActive) {
                                "Try a different search term or clear active filters."
                            } else {
                                stringResource(R.string.empty_videos_subtitle)
                            },
                            actionLabel = if (hasAnyFilterActive) "Clear filters" else stringResource(R.string.permission_open_file_fallback),
                            onAction = if (hasAnyFilterActive) onClearAllFilters else onOpenExternalFile
                        )
                    }
                    return@LazyVerticalGrid
                }

                if (latestItems.isEmpty() && homeRows.isEmpty() && !videoDenied && !uiState.hasCompletedInitialScan) {
                    items(count = 4, key = { "home_skel_$it" }, span = { GridItemSpan(maxLineSpan) }) {
                        LibraryLoadingSkeletonRow()
                    }
                    return@LazyVerticalGrid
                }

                // 1. Continue Watching row (shown only if non-empty and not in Latest-only / filtered search view)
                if (!showLatestOnly && !hasAnyFilterActive && continueWatching.isNotEmpty()) {
                    item(key = "home_continue_watching", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.continue_watching),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onPushDetail(VideoCollectionDetail.ContinueWatching) }
                                )
                                TextButton(
                                    onClick = onClearContinueWatching,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("continue_watching_clear_all")
                                ) {
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = glass.accentGlow
                                    )
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .blockParentModeSwipe()
                            ) {
                                items(continueWatching, key = { "cw_${it.mediaItem.uri}" }) { item ->
                                    VideoContinueWatchingCard(
                                        item = item,
                                        thumbOption = uiState.videoThumbnailPosition,
                                        onClick = { onPlayVideoQueue(item.mediaItem, continueWatching.map { it.mediaItem }) },
                                        onRemoveClick = { onRemoveContinueWatching(item.mediaItem.uri) },
                                        onMoreClick = { onMoreClick(item.mediaItem) },
                                        onRequestAutoThumb = onRequestAutoThumb,
                                        onRequestAutoTracks = onRequestAutoTracks,
                                        modifier = Modifier.width(224.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Latest / Filtered grid heading + count (e.g., "63 videos")
                if (latestItems.isNotEmpty()) {
                    item(key = "home_latest_header", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hasAnyFilterActive) "Results" else "Latest",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = glass.textPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("videos_latest_heading")
                            )
                            Text(
                                text = "${latestItems.size} video${if (latestItems.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textSecondary,
                                modifier = Modifier.testTag("videos_latest_count")
                            )
                            if (hasAnyFilterActive) {
                                Spacer(Modifier.width(8.dp))
                                TextButton(
                                    onClick = onClearAllFilters,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.accentGlow
                                    )
                                }
                            }
                        }
                    }

                    // Lazy Latest poster grid (all items without paging)
                    items(
                        items = latestItems,
                        key = { "latest_${it.mediaItem.uri}" },
                        contentType = { "latest_${viewMode.name}" }
                    ) { item ->
                        val click = { handleItemClick(item, latestItems) }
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
                                onRequestAutoTracks = onRequestAutoTracks,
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
                                onRequestAutoThumb = onRequestAutoThumb,
                                onRequestAutoTracks = onRequestAutoTracks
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
                                onRequestAutoThumb = onRequestAutoThumb,
                                onRequestAutoTracks = onRequestAutoTracks
                            )
                        }
                    }
                }

                // 3. Additional horizontal rows on Home (Movies, Series, Recently played, Unsorted, Folder rows)
                if (!showLatestOnly && !hasAnyFilterActive) {
                    val extraRows = homeRows.filter {
                        it.type != VideosHomeRowType.CONTINUE_WATCHING &&
                            it.type != VideosHomeRowType.RECENTLY_ADDED
                    }
                    items(
                        items = extraRows,
                        key = { "row_${it.key}" },
                        span = { GridItemSpan(maxLineSpan) }
                    ) { row ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when (row.type) {
                                            VideosHomeRowType.CONTINUE_WATCHING ->
                                                onPushDetail(VideoCollectionDetail.ContinueWatching)
                                            VideosHomeRowType.RECENTLY_PLAYED,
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
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "See all",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.accentGlow
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "See all ${row.title}",
                                    tint = glass.accentGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            val rowCardShape = cardShape
                            val cardWidth = if (rowCardShape == VideoCardShape.LANDSCAPE_16_9) 164.dp else 114.dp
                            if (row.type == VideosHomeRowType.SERIES) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.blockParentModeSwipe()
                                ) {
                                    items(row.seriesItems, key = { it.key }) { series ->
                                        SeriesPosterCard(
                                            series = series,
                                            thumbOption = uiState.videoThumbnailPosition,
                                            onClick = { onPushDetail(VideoCollectionDetail.Series(series.key)) },
                                            onRequestAutoThumb = onRequestAutoThumb,
                                            onRequestAutoTracks = onRequestAutoTracks,
                                            cardShape = rowCardShape,
                                            modifier = Modifier.width(cardWidth)
                                        )
                                    }
                                }
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.blockParentModeSwipe()
                                ) {
                                    items(row.items, key = { "${row.key}_${it.mediaItem.uri}" }) { item ->
                                        VideoPosterCard(
                                            item = item,
                                            thumbOption = uiState.videoThumbnailPosition,
                                            isFavorite = item.mediaItem.uri in uiState.favoriteUris,
                                            isMultiSelectMode = isMultiSelectMode,
                                            isSelected = item.mediaItem.uri in selectedUris,
                                            onClick = { handleItemClick(item, row.items) },
                                            onLongClick = { onToggleSelect(item.mediaItem.uri) },
                                            onToggleFavorite = { onToggleFavorite(item.mediaItem) },
                                            onMoreClick = { onMoreClick(item.mediaItem) },
                                            onRequestAutoThumb = onRequestAutoThumb,
                                            onRequestAutoTracks = onRequestAutoTracks,
                                            cardShape = rowCardShape,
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
    onRequestAutoTracks: (MediaItemModel) -> Unit,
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
                verticalArrangement = Arrangement.spacedBy(if (viewMode == VideoViewMode.LIST) 6.dp else 10.dp),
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
                                onRequestAutoTracks = onRequestAutoTracks,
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
                                onRequestAutoThumb = onRequestAutoThumb,
                                onRequestAutoTracks = onRequestAutoTracks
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
                                onRequestAutoThumb = onRequestAutoThumb,
                                onRequestAutoTracks = onRequestAutoTracks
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
    onRequestAutoThumb: (MediaItemModel) -> Unit,
    onRequestAutoTracks: (MediaItemModel) -> Unit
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
                verticalArrangement = Arrangement.spacedBy(if (viewMode == VideoViewMode.LIST) 6.dp else 10.dp),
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
                                onRequestAutoTracks = onRequestAutoTracks,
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
                                        onRequestAutoThumb = onRequestAutoThumb,
                                        onRequestAutoTracks = onRequestAutoTracks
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
                                        badgeOverride = series.seasonRangeLabel.ifBlank { "${series.episodeCount} Ep" },
                                        onClick = { onSeriesClick(series) },
                                        onLongClick = {},
                                        onToggleFavorite = {},
                                        onMoreClick = { onSeriesClick(series) },
                                        onRequestAutoThumb = onRequestAutoThumb,
                                        onRequestAutoTracks = onRequestAutoTracks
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
