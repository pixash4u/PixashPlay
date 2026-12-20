package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistSummary
import com.example.data.model.AppMode
import com.example.data.model.AudioLibraryChip
import com.example.data.model.AudioNavTab
import com.example.data.model.DamagedVideoAction
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaTab
import com.example.data.model.MyListFilter
import com.example.data.model.ScrollTabKeys
import com.example.data.model.SongsChip
import com.example.data.model.SongsCollectionDetail
import com.example.data.model.SongsHomeRowType
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.TabScrollPosition
import com.example.data.model.ThemeMode
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoClassificationThresholds
import com.example.data.model.VideoCollectionDetail
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoFilterOption
import com.example.data.model.VideoNavTab
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.VideoTitleDisplayMode
import com.example.data.model.VideoViewMode
import com.example.data.model.VideosChip
import com.example.data.model.VolumeBoostOption
import com.example.data.model.isWithinHorizontalEdgeExclusion
import com.example.playback.AudioPlaybackState
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LocalHorizontalChildSwipeGuard
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MultiSelectTopBar
import com.example.ui.components.rememberHorizontalChildSwipeGuard
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.LibraryUiState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    audioState: AudioPlaybackState,
    audioPositionMsFlow: StateFlow<Long>? = null,
    isVideoMiniPlayerActive: Boolean = false,
    hasDockedVideoMiniPlayer: Boolean = false,
    hasActiveVideoSession: Boolean = false,
    hasExternalModalOpen: Boolean = false,
    onSelectAppMode: (AppMode) -> Unit = {},
    onSelectAudioNavTab: (AudioNavTab) -> Unit = {},
    onSelectAudioLibraryChip: (AudioLibraryChip) -> Unit = {},
    onSelectVideoNavTab: (VideoNavTab) -> Unit = {},
    onSelectTab: (MediaTab) -> Unit = {},
    onToggleSearchForMode: (AppMode, Boolean) -> Unit = { _, _ -> },
    onSearchQueryChangeForMode: (AppMode, String) -> Unit = { _, _ -> },
    onSubmitSearch: (AppMode, String) -> Unit = { _, _ -> },
    onSelectSearchHistory: (AppMode, String) -> Unit = { _, _ -> },
    onRemoveSearchHistory: (AppMode, String) -> Unit = { _, _ -> },
    onClearSearchHistory: (AppMode) -> Unit = {},
    onToggleSearch: (Boolean) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onOpenSort: () -> Unit,
    onToggleFolderView: () -> Unit = {},
    onSelectFolder: (String?) -> Unit = {},
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPlaySong: (List<MediaItemModel>, Int) -> Unit,
    onPlayVideo: (MediaItemModel) -> Unit,
    onOpenRecent: (PlaybackHistoryEntity) -> Unit = {},
    onToggleFavorite: (MediaItemModel) -> Unit,
    onToggleWatchLater: (MediaItemModel) -> Unit = {},
    onItemMoreClick: (MediaItemModel) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlaylistMoreClick: (PlaylistSummary) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onNextAudio: () -> Unit,
    onSelectVideoFilter: (VideoFilterOption) -> Unit = {},
    onSelectVideoQualityFilter: (String?) -> Unit = {},
    onSelectVideoLanguageFilter: (String?) -> Unit = {},
    onClearAllVideoFilters: () -> Unit = {},
    onToggleVideoGridView: () -> Unit = {},
    onOpenOnline: () -> Unit = {},
    onOpenNetworkStream: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenVideoQueue: () -> Unit = {},
    onOpenCast: () -> Unit = {},
    onFolderMoreClick: (FolderGroup) -> Unit = {},
    onBatchAddToPlaylist: (List<MediaItemModel>) -> Unit = {},
    onBatchShare: (List<MediaItemModel>) -> Unit = {},
    onBatchDelete: (List<MediaItemModel>) -> Unit = {},
    onBatchMakePrivate: ((List<MediaItemModel>) -> Unit)? = null,
    onOpenPrivateVault: () -> Unit = {},
    onOpenCustomize: () -> Unit = {},
    onSelectDecoderMode: (VideoDecoderMode) -> Unit = {},
    onSelectDamagedVideoAction: (DamagedVideoAction) -> Unit = {},
    onSetAutoPlayNext: (Boolean) -> Unit = {},
    onSelectSeekStepSeconds: (Int) -> Unit = {},
    onSetAutoPip: (Boolean) -> Unit = {},
    onSelectDefaultAudioLanguage: (String) -> Unit = {},
    onSelectDefaultSubtitleLanguage: (String) -> Unit = {},
    onSetGestureSeek: (Boolean) -> Unit = {},
    onSetGestureBrightness: (Boolean) -> Unit = {},
    onSetGestureVolume: (Boolean) -> Unit = {},
    onSetGestureDoubleTap: (Boolean) -> Unit = {},
    onSetGesturePinchZoom: (Boolean) -> Unit = {},
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onSelectSubtitleSize: (SubtitleSizeOption) -> Unit = {},
    onSelectVolumeBoost: (VolumeBoostOption) -> Unit = {},
    onSetFolderViewSongs: (Boolean) -> Unit = {},
    onSetFolderViewVideos: (Boolean) -> Unit = {},
    onSetRestoreLastSession: (Boolean) -> Unit = {},
    onUnhideFolder: (String) -> Unit = {},
    onDismissBatteryHint: () -> Unit = {},
    onSelectSongsChip: (SongsChip) -> Unit = {},
    onPlaySongCollection: (List<MediaItemModel>, Int, String) -> Unit = { list, idx, _ -> onPlaySong(list, idx) },
    onShufflePlayAudio: (List<MediaItemModel>, String) -> Unit = { _, _ -> },
    onAddAllToAudioQueue: (List<MediaItemModel>, String) -> Unit = { _, _ -> },
    onPlayNextAudio: (MediaItemModel) -> Unit = {},
    onSetListeningHistoryEnabled: (Boolean) -> Unit = {},
    onClearListeningHistory: () -> Unit = {},
    onSelectTopTracksMinPlays: (Int) -> Unit = {},
    onToggleSongsHomeRowVisibility: (SongsHomeRowType) -> Unit = {},
    onMoveSongsHomeRow: (SongsHomeRowType, Int) -> Unit = { _, _ -> },
    onRebuildCollections: () -> Unit = {},
    onSelectVideosChip: (VideosChip) -> Unit = {},
    onChangeVideoViewMode: (VideosChip, VideoViewMode) -> Unit = { _, _ -> },
    onChangeVideoCardShape: (VideosChip, VideoCardShape) -> Unit = { _, _ -> },
    onChangeVideoCardsPerRow: (VideosChip, Int) -> Unit = { _, _ -> },
    onSelectVideoCardShapeAll: (VideoCardShape) -> Unit = {},
    onSelectVideoCardsPerRowAll: (Int) -> Unit = {},
    onSelectVideoTitleDisplayMode: (VideoTitleDisplayMode) -> Unit = {},
    onSelectSortOption: (SortOption, SortOrder) -> Unit = { _, _ -> },
    onRemoveContinueWatching: (String) -> Unit = {},
    onClearContinueWatching: () -> Unit = {},
    onShareMedia: (MediaItemModel) -> Unit = {},
    onRequestVisibleVideoTracks: (MediaItemModel) -> Unit = {},
    onPlayVideoQueue: (MediaItemModel, List<MediaItemModel>) -> Unit = { item, _ -> onPlayVideo(item) },
    onToggleUseVideoFrameOverride: (MediaItemModel) -> Unit = {},
    onRequestVisibleVideoThumb: (MediaItemModel) -> Unit = {},
    onSelectVideoThumbnailPosition: (VideoThumbnailPositionOption) -> Unit = {},
    onRegenerateVideoThumbnails: () -> Unit = {},
    onUpdateVideoClassificationThresholds: (VideoClassificationThresholds) -> Unit = {},
    onSetFetchTmdbPosters: (Boolean) -> Unit = {},
    onSetTmdbWifiOnly: (Boolean) -> Unit = {},
    onSaveTmdbApiKey: (String) -> Unit = {},
    onSaveScrollPosition: (String, Int, Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val coroutineScope = rememberCoroutineScope()
    val swipeGuard = rememberHorizontalChildSwipeGuard()

    val pagerState = rememberPagerState(
        initialPage = uiState.appMode.pageIndex,
        pageCount = { 2 }
    )
    var hasSyncedInitialModePage by rememberSaveable { mutableStateOf(false) }

    // Cross-mode and intra-mode Back navigation state (survives rotation & process death)
    var cameFromModeName by rememberSaveable { mutableStateOf<String?>(null) }
    var audioTabHistoryCsv by rememberSaveable { mutableStateOf("") }
    var videoTabHistoryCsv by rememberSaveable { mutableStateOf("") }
    var myListFilterName by rememberSaveable { mutableStateOf(MyListFilter.ALL.name) }
    var songsFavoritesOnly by rememberSaveable { mutableStateOf(false) }

    val cameFromMode = remember(cameFromModeName) {
        cameFromModeName?.let { runCatching { AppMode.valueOf(it) }.getOrNull() }
    }
    val myListFilter = remember(myListFilterName) {
        runCatching { MyListFilter.valueOf(myListFilterName) }.getOrDefault(MyListFilter.ALL)
    }

    var songsCollectionStack by remember { mutableStateOf<List<SongsCollectionDetail>>(emptyList()) }
    var videoCollectionStack by remember { mutableStateOf<List<VideoCollectionDetail>>(emptyList()) }
    val activeSongsDetail = songsCollectionStack.lastOrNull()
    val activeVideosDetail = videoCollectionStack.lastOrNull()

    var selectedMediaUris by remember(
        uiState.appMode,
        uiState.audioNavTab,
        uiState.audioLibraryChip,
        activeSongsDetail?.id,
        uiState.videoNavTab,
        activeVideosDetail
    ) {
        mutableStateOf<Set<String>>(emptySet())
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showVideoLayoutMenu by remember { mutableStateOf(false) }
    var showViewOptionsDialog by remember { mutableStateOf(false) }
    var showFiltersDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var isEdgeGestureActive by remember { mutableStateOf(false) }

    fun handleModeChange(targetMode: AppMode, fromSwipe: Boolean) {
        val oldMode = uiState.appMode
        if (targetMode != oldMode) {
            selectedMediaUris = emptySet()
            cameFromModeName = when {
                cameFromMode == targetMode -> null
                cameFromMode == null -> oldMode.name
                else -> cameFromMode.name
            }
            onSelectAppMode(targetMode)
            if (!fromSwipe) {
                coroutineScope.launch {
                    if (pagerState.currentPage != targetMode.pageIndex) {
                        pagerState.animateScrollToPage(targetMode.pageIndex)
                    }
                }
            }
        } else if (!fromSwipe && pagerState.currentPage != targetMode.pageIndex) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(targetMode.pageIndex)
            }
        }
    }

    fun handleSelectAudioNavTab(targetTab: AudioNavTab) {
        selectedMediaUris = emptySet()
        songsCollectionStack = emptyList()
        val current = uiState.audioNavTab
        if (targetTab != current) {
            audioTabHistoryCsv = if (targetTab == AudioNavTab.HOME) {
                ""
            } else {
                val prevList = audioTabHistoryCsv.split(',').filter { it.isNotBlank() && it != targetTab.name }
                (prevList + current.name).takeLast(5).joinToString(",")
            }
            onSelectAudioNavTab(targetTab)
        }
    }

    fun handleSelectVideoNavTab(targetTab: VideoNavTab) {
        selectedMediaUris = emptySet()
        videoCollectionStack = emptyList()
        val current = uiState.videoNavTab
        if (targetTab != current) {
            videoTabHistoryCsv = if (targetTab == VideoNavTab.HOME) {
                ""
            } else {
                val prevList = videoTabHistoryCsv.split(',').filter { it.isNotBlank() && it != targetTab.name }
                (prevList + current.name).takeLast(5).joinToString(",")
            }
            onSelectVideoNavTab(targetTab)
        }
    }

    // Restore initial persisted page immediately after preferences load without animation flicker
    LaunchedEffect(uiState.hasLoadedCache) {
        if (uiState.hasLoadedCache && !hasSyncedInitialModePage) {
            hasSyncedInitialModePage = true
            val targetPage = uiState.appMode.pageIndex
            if (pagerState.currentPage != targetPage) {
                pagerState.scrollToPage(targetPage)
            }
        }
    }

    // Sync settled user swipe from pager -> ViewModel
    LaunchedEffect(pagerState, uiState.hasLoadedCache) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (hasSyncedInitialModePage || uiState.hasLoadedCache) {
                    val swipedMode = AppMode.fromPageIndex(settled)
                    if (swipedMode != uiState.appMode) {
                        handleModeChange(swipedMode, fromSwipe = true)
                    }
                }
            }
    }

    // Sync external programmatic uiState.appMode changes -> pager
    LaunchedEffect(uiState.appMode, hasSyncedInitialModePage) {
        if (hasSyncedInitialModePage &&
            pagerState.currentPage != uiState.appMode.pageIndex &&
            !pagerState.isScrollInProgress
        ) {
            pagerState.animateScrollToPage(uiState.appMode.pageIndex)
        }
    }

    // Per-mode independent LazyList/Grid states with scroll position persistence
    val initialSongsScroll = uiState.scrollPositions[ScrollTabKeys.SONGS] ?: TabScrollPosition()
    val initialSongsHomeScroll = uiState.scrollPositions[ScrollTabKeys.AUDIO_HOME] ?: TabScrollPosition()
    val initialSongFoldersScroll = uiState.scrollPositions[ScrollTabKeys.SONG_FOLDERS] ?: TabScrollPosition()
    val initialVideosScroll = uiState.scrollPositions[ScrollTabKeys.VIDEOS] ?: TabScrollPosition()
    val initialVideosHomeScroll = uiState.scrollPositions[ScrollTabKeys.VIDEO_HOME] ?: TabScrollPosition()
    val initialVideoFoldersScroll = uiState.scrollPositions[ScrollTabKeys.VIDEO_FOLDERS] ?: TabScrollPosition()

    val songsListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialSongsScroll.index,
        initialFirstVisibleItemScrollOffset = initialSongsScroll.offset
    )
    val songsHomeListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialSongsHomeScroll.index,
        initialFirstVisibleItemScrollOffset = initialSongsHomeScroll.offset
    )
    val songFoldersListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialSongFoldersScroll.index,
        initialFirstVisibleItemScrollOffset = initialSongFoldersScroll.offset
    )
    val videoGridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialVideosScroll.index,
        initialFirstVisibleItemScrollOffset = initialVideosScroll.offset
    )
    val videosHomeGridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialVideosHomeScroll.index,
        initialFirstVisibleItemScrollOffset = initialVideosHomeScroll.offset
    )
    val videoFoldersGridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialVideoFoldersScroll.index,
        initialFirstVisibleItemScrollOffset = initialVideoFoldersScroll.offset
    )

    LaunchedEffect(songsListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { songsListState.firstVisibleItemIndex to songsListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.SONGS, idx, off) }
    }
    LaunchedEffect(songsHomeListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { songsHomeListState.firstVisibleItemIndex to songsHomeListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.AUDIO_HOME, idx, off) }
    }
    LaunchedEffect(songFoldersListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { songFoldersListState.firstVisibleItemIndex to songFoldersListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.SONG_FOLDERS, idx, off) }
    }
    LaunchedEffect(videoGridState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { videoGridState.firstVisibleItemIndex to videoGridState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.VIDEOS, idx, off) }
    }
    LaunchedEffect(videosHomeGridState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { videosHomeGridState.firstVisibleItemIndex to videosHomeGridState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.VIDEO_HOME, idx, off) }
    }
    LaunchedEffect(videoFoldersGridState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { videoFoldersGridState.firstVisibleItemIndex to videoFoldersGridState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.VIDEO_FOLDERS, idx, off) }
    }

    // Scoped Audio & Favorites lists
    val audioQuery = uiState.audioSearchQuery.trim()
    val displayedAudioSongs = remember(uiState.songs, songsFavoritesOnly, uiState.favoriteUris, audioQuery) {
        uiState.songs.filter { song ->
            val favMatch = !songsFavoritesOnly || song.uri in uiState.favoriteUris
            val qMatch = audioQuery.isBlank() ||
                song.title.contains(audioQuery, ignoreCase = true) ||
                song.artist.contains(audioQuery, ignoreCase = true) ||
                song.album.contains(audioQuery, ignoreCase = true) ||
                song.folderName.contains(audioQuery, ignoreCase = true) ||
                song.displayName.contains(audioQuery, ignoreCase = true)
            favMatch && qMatch
        }
    }
    val displayedAudioFavorites = remember(uiState.audioFavorites, audioQuery) {
        if (audioQuery.isBlank()) uiState.audioFavorites
        else uiState.audioFavorites.filter { song ->
            song.title.contains(audioQuery, ignoreCase = true) ||
                song.artist.contains(audioQuery, ignoreCase = true) ||
                song.album.contains(audioQuery, ignoreCase = true)
        }
    }

    val songsHomeSelectable = remember(uiState.songsCollections.homeRows, audioState.queue, displayedAudioSongs) {
        buildList {
            addAll(audioState.queue.filter { !it.isVideo })
            uiState.songsCollections.homeRows.forEach { row ->
                addAll(row.allSongs)
            }
            addAll(displayedAudioSongs)
        }.distinctBy { it.uri }
    }

    val currentSelectableItems: List<MediaItemModel> = when (uiState.appMode) {
        AppMode.AUDIO -> when {
            activeSongsDetail != null -> activeSongsDetail.songs
            uiState.audioNavTab == AudioNavTab.SONGS -> displayedAudioSongs
            uiState.audioNavTab == AudioNavTab.HOME -> songsHomeSelectable
            uiState.audioNavTab == AudioNavTab.FAVORITES -> displayedAudioFavorites
            else -> emptyList()
        }
        AppMode.VIDEO -> when (val detail = activeVideosDetail) {
            is VideoCollectionDetail.Folder -> uiState.videosCollections.folders
                .firstOrNull { it.path == detail.folderPath }?.videos?.map { it.mediaItem }.orEmpty()
            is VideoCollectionDetail.Series -> uiState.videosCollections.series
                .firstOrNull { it.key == detail.seriesKey }?.allEpisodesOrdered?.map { it.mediaItem }.orEmpty()
            is VideoCollectionDetail.Movie -> listOfNotNull(
                uiState.videosCollections.enrichedByUri[detail.mediaUri]?.mediaItem
            )
            is VideoCollectionDetail.AllVideos -> {
                val base = if (detail.onlyUnsure) uiState.videosCollections.unsureItems else uiState.videosCollections.allEnriched
                base.map { it.mediaItem }
            }
            VideoCollectionDetail.ContinueWatching -> uiState.videosCollections.continueWatching.map { it.mediaItem }
            null -> when (uiState.videoNavTab) {
                VideoNavTab.MOVIES -> uiState.videosCollections.movies.map { it.mediaItem }
                VideoNavTab.MY_LIST -> uiState.videosCollections.allEnriched.filter { item ->
                    val uri = item.mediaItem.uri
                    when (myListFilter) {
                        MyListFilter.ALL -> uri in uiState.favoriteUris || uri in uiState.watchLaterUris
                        MyListFilter.WATCH_LATER -> uri in uiState.watchLaterUris
                        MyListFilter.FAVORITES -> uri in uiState.favoriteUris
                    }
                }.map { it.mediaItem }
                else -> uiState.videos
            }
        }
    }

    val selectedItemsList = remember(selectedMediaUris, currentSelectableItems) {
        if (selectedMediaUris.isEmpty()) emptyList()
        else currentSelectableItems.filter { it.uri in selectedMediaUris }
    }

    fun toggleSelection(uri: String) {
        selectedMediaUris = if (uri in selectedMediaUris) {
            selectedMediaUris - uri
        } else {
            selectedMediaUris + uri
        }
    }

    val activeSearchOpen = if (uiState.appMode == AppMode.AUDIO) {
        uiState.isAudioSearchActive
    } else {
        uiState.isVideoSearchActive
    }
    val activeDetailOpen = if (uiState.appMode == AppMode.AUDIO) {
        songsCollectionStack.isNotEmpty()
    } else {
        videoCollectionStack.isNotEmpty()
    }
    val activeTabNotHome = if (uiState.appMode == AppMode.AUDIO) {
        uiState.audioNavTab != AudioNavTab.HOME
    } else {
        uiState.videoNavTab != VideoNavTab.HOME
    }
    val canReturnToOriginMode = cameFromMode != null && cameFromMode != uiState.appMode
    val shouldHandleBack = selectedMediaUris.isNotEmpty() ||
        activeSearchOpen ||
        activeDetailOpen ||
        activeTabNotHome ||
        canReturnToOriginMode

    // Unified priority BackHandler so off-screen pager pages never intercept Back
    BackHandler(enabled = !hasExternalModalOpen && shouldHandleBack) {
        when {
            selectedMediaUris.isNotEmpty() -> {
                selectedMediaUris = emptySet()
            }
            activeSearchOpen -> {
                onToggleSearchForMode(uiState.appMode, false)
            }
            activeDetailOpen -> {
                if (uiState.appMode == AppMode.AUDIO) {
                    songsCollectionStack = songsCollectionStack.dropLast(1)
                } else {
                    videoCollectionStack = videoCollectionStack.dropLast(1)
                }
            }
            activeTabNotHome -> {
                if (uiState.appMode == AppMode.AUDIO) {
                    val stack = audioTabHistoryCsv.split(',').filter { it.isNotBlank() }
                    val prevName = stack.lastOrNull()
                    val prevTab = prevName?.let { runCatching { AudioNavTab.valueOf(it) }.getOrNull() }
                    audioTabHistoryCsv = if (stack.isNotEmpty()) stack.dropLast(1).joinToString(",") else ""
                    val target = if (prevTab != null && prevTab != uiState.audioNavTab) prevTab else AudioNavTab.HOME
                    onSelectAudioNavTab(target)
                } else {
                    val stack = videoTabHistoryCsv.split(',').filter { it.isNotBlank() }
                    val prevName = stack.lastOrNull()
                    val prevTab = prevName?.let { runCatching { VideoNavTab.valueOf(it) }.getOrNull() }
                    videoTabHistoryCsv = if (stack.isNotEmpty()) stack.dropLast(1).joinToString(",") else ""
                    val target = if (prevTab != null && prevTab != uiState.videoNavTab) prevTab else VideoNavTab.HOME
                    onSelectVideoNavTab(target)
                }
            }
            canReturnToOriginMode -> {
                val originMode = cameFromMode ?: return@BackHandler
                cameFromModeName = null
                if (originMode == AppMode.AUDIO) {
                    audioTabHistoryCsv = ""
                    onSelectAudioNavTab(AudioNavTab.HOME)
                } else {
                    videoTabHistoryCsv = ""
                    onSelectVideoNavTab(VideoNavTab.HOME)
                }
                onSelectAppMode(originMode)
                coroutineScope.launch {
                    pagerState.animateScrollToPage(originMode.pageIndex)
                }
            }
        }
    }

    val pagerPositionFraction by remember {
        derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
        }
    }
    val visibleMode = AppMode.fromPageIndex(pagerState.currentPage)
    val pagerScrollEnabled = !hasExternalModalOpen &&
        !showMoreMenu &&
        !showVideoLayoutMenu &&
        selectedMediaUris.isEmpty() &&
        !isEdgeGestureActive &&
        !swipeGuard.isChildTouchActive

    val density = LocalDensity.current
    val edgeExclusionPx = remember(density) { with(density) { 24.dp.toPx() } }

    CompositionLocalProvider(LocalHorizontalChildSwipeGuard provides swipeGuard) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            val isWideScreen = maxWidth >= 700.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    PixashNavigationRail(
                        appMode = visibleMode,
                        audioNavTab = uiState.audioNavTab,
                        videoNavTab = uiState.videoNavTab,
                        onSelectAudioTab = ::handleSelectAudioNavTab,
                        onSelectVideoTab = ::handleSelectVideoNavTab,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                            .padding(start = 12.dp, top = 16.dp, bottom = 16.dp)
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val hasAudioMiniBar = audioState.currentItem != null &&
                        !isVideoMiniPlayerActive &&
                        !hasActiveVideoSession
                    val hasAnyMiniBar = hasAudioMiniBar || hasDockedVideoMiniPlayer
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        if (selectedMediaUris.isNotEmpty()) {
                            MultiSelectTopBar(
                                selectedCount = selectedItemsList.size,
                                totalCount = currentSelectableItems.size,
                                onSelectAllToggle = {
                                    selectedMediaUris = if (selectedItemsList.size >= currentSelectableItems.size && currentSelectableItems.isNotEmpty()) {
                                        emptySet()
                                    } else {
                                        currentSelectableItems.map { it.uri }.toSet()
                                    }
                                },
                                onAddToPlaylist = {
                                    val batch = selectedItemsList
                                    selectedMediaUris = emptySet()
                                    if (batch.isNotEmpty()) onBatchAddToPlaylist(batch)
                                },
                                onShare = {
                                    val batch = selectedItemsList
                                    selectedMediaUris = emptySet()
                                    if (batch.isNotEmpty()) onBatchShare(batch)
                                },
                                onDelete = {
                                    val batch = selectedItemsList
                                    selectedMediaUris = emptySet()
                                    if (batch.isNotEmpty()) onBatchDelete(batch)
                                },
                                onMakePrivate = onBatchMakePrivate?.let { cb ->
                                    {
                                        val batch = selectedItemsList
                                        selectedMediaUris = emptySet()
                                        if (batch.isNotEmpty()) cb(batch)
                                    }
                                },
                                onClose = { selectedMediaUris = emptySet() }
                            )
                        } else {
                            val isSearchActive = if (visibleMode == AppMode.AUDIO) {
                                uiState.isAudioSearchActive
                            } else {
                                uiState.isVideoSearchActive
                            }
                            val searchQuery = if (visibleMode == AppMode.AUDIO) {
                                uiState.audioSearchQuery
                            } else {
                                uiState.videoSearchQuery
                            }
                            val searchHistory = if (visibleMode == AppMode.AUDIO) {
                                uiState.audioSearchHistory
                            } else {
                                uiState.videoSearchHistory
                            }

                            val isDefaultSort = uiState.sortOption == SortOption.DATE &&
                                uiState.sortOrder == SortOrder.DESC
                            val hasActiveVideoFilter = visibleMode == AppMode.VIDEO && (
                                uiState.videoFilter != VideoFilterOption.ALL ||
                                    !uiState.videoQualityFilter.isNullOrBlank() ||
                                    !uiState.videoLanguageFilter.isNullOrBlank()
                                )
                            val hasActiveAudioFilter = visibleMode == AppMode.AUDIO && songsFavoritesOnly
                            val hasActiveFilterOrSort = hasActiveVideoFilter || hasActiveAudioFilter || !isDefaultSort

                            LibraryTopBar(
                                uiState = uiState,
                                activeMode = visibleMode,
                                pagerPositionFraction = pagerPositionFraction,
                                isSearchActive = isSearchActive,
                                searchQuery = searchQuery,
                                searchHistory = searchHistory,
                                hasActiveFilterOrSort = hasActiveFilterOrSort,
                                onSelectMode = { targetMode -> handleModeChange(targetMode, fromSwipe = false) },
                                onToggleSearch = { active -> onToggleSearchForMode(visibleMode, active) },
                                onSearchQueryChange = { q -> onSearchQueryChangeForMode(visibleMode, q) },
                                onSubmitSearch = { q -> onSubmitSearch(visibleMode, q) },
                                onSelectSearchHistory = { q -> onSelectSearchHistory(visibleMode, q) },
                                onRemoveSearchHistory = { q -> onRemoveSearchHistory(visibleMode, q) },
                                onClearSearchHistory = { onClearSearchHistory(visibleMode) },
                                onOpenSort = onOpenSort,
                                onOpenViewOptions = { showViewOptionsDialog = true },
                                onOpenFilters = { showFiltersDialog = true },
                                onOpenStatistics = { showStatsDialog = true },
                                onOpenDiagnostics = { showDiagnosticsDialog = true },
                                onOpenCustomize = onOpenCustomize,
                                onCycleTheme = onCycleTheme,
                                onOpenSettings = onOpenSettings,
                                onRefresh = onRefresh,
                                onOpenExternalFile = onOpenExternalFile,
                                onOpenOnline = onOpenOnline,
                                onOpenNetworkStream = onOpenNetworkStream,
                                onOpenHistory = onOpenHistory,
                                onOpenVideoQueue = onOpenVideoQueue,
                                onOpenCast = onOpenCast,
                                onMoreMenuExpandedChange = { showMoreMenu = it }
                            )

                            ActiveFilterChipsRow(
                                activeMode = visibleMode,
                                uiState = uiState,
                                songsFavoritesOnly = songsFavoritesOnly,
                                isNonDefaultSort = !isDefaultSort,
                                onClearVideoFilter = { onSelectVideoFilter(VideoFilterOption.ALL) },
                                onClearQualityFilter = { onSelectVideoQualityFilter(null) },
                                onClearLanguageFilter = { onSelectVideoLanguageFilter(null) },
                                onClearSongsFavoritesOnly = { songsFavoritesOnly = false },
                                onResetSort = { onSelectSortOption(SortOption.DATE, SortOrder.DESC) },
                                onClearAll = {
                                    if (visibleMode == AppMode.VIDEO) {
                                        onClearAllVideoFilters()
                                    } else {
                                        songsFavoritesOnly = false
                                    }
                                    onSelectSortOption(SortOption.DATE, SortOrder.DESC)
                                }
                            )
                        }

                        AnimatedVisibility(visible = uiState.isScanning) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                LinearProgressIndicator(
                                    color = glass.folderTintIcon,
                                    trackColor = glass.dividerColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.scanning_media),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.folderTintIcon
                                )
                            }
                        }

                        val bottomOverlayPadding = when {
                            isWideScreen && hasAnyMiniBar -> 102.dp
                            isWideScreen -> 28.dp
                            hasAnyMiniBar -> 182.dp
                            else -> 114.dp
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .pointerInput(edgeExclusionPx) {
                                    awaitPointerEventScope {
                                        var activeEdge = false
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            val anyPressed = event.changes.any { it.pressed }
                                            if (!anyPressed) {
                                                activeEdge = false
                                                if (isEdgeGestureActive) isEdgeGestureActive = false
                                            } else {
                                                val down = event.changes.firstOrNull { it.changedToDownIgnoreConsumed() }
                                                if (down != null && !activeEdge &&
                                                    isWithinHorizontalEdgeExclusion(
                                                        xPx = down.position.x,
                                                        widthPx = size.width,
                                                        edgeWidthPx = edgeExclusionPx
                                                    )
                                                ) {
                                                    activeEdge = true
                                                    isEdgeGestureActive = true
                                                }
                                            }
                                        }
                                    }
                                }
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                userScrollEnabled = pagerScrollEnabled,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("mode_horizontal_pager")
                            ) { page ->
                                when (AppMode.fromPageIndex(page)) {
                                    AppMode.AUDIO -> Box(modifier = Modifier.fillMaxSize()) {
                                        SongsTabHub(
                                            uiState = uiState,
                                            songs = displayedAudioSongs,
                                            audioFavorites = displayedAudioFavorites,
                                            songsFavoritesOnly = songsFavoritesOnly,
                                            onToggleSongsFavoritesOnly = { songsFavoritesOnly = it },
                                            activeDetail = activeSongsDetail,
                                            onPushDetail = { detail ->
                                                songsCollectionStack = songsCollectionStack + detail
                                            },
                                            onPopDetail = {
                                                if (songsCollectionStack.isNotEmpty()) {
                                                    songsCollectionStack = songsCollectionStack.dropLast(1)
                                                }
                                            },
                                            onSelectNavTab = ::handleSelectAudioNavTab,
                                            onSelectLibraryChip = { chip ->
                                                songsCollectionStack = emptyList()
                                                onSelectAudioLibraryChip(chip)
                                            },
                                            audioState = audioState,
                                            bottomPadding = bottomOverlayPadding,
                                            isMultiSelectMode = selectedMediaUris.isNotEmpty(),
                                            selectedUris = selectedMediaUris,
                                            onToggleSelect = ::toggleSelection,
                                            songsListState = songsListState,
                                            folderListState = songFoldersListState,
                                            homeListState = songsHomeListState,
                                            onRefresh = onRefresh,
                                            onRequestPermissions = onRequestPermissions,
                                            onOpenSettings = onOpenAppSettings,
                                            onOpenExternalFile = onOpenExternalFile,
                                            onFolderMoreClick = onFolderMoreClick,
                                            onPlaySong = onPlaySongCollection,
                                            onShufflePlay = onShufflePlayAudio,
                                            onAddAllToQueue = onAddAllToAudioQueue,
                                            onPlayNextSingle = onPlayNextAudio,
                                            onAddAllToPlaylist = onBatchAddToPlaylist,
                                            onShareAll = onBatchShare,
                                            onToggleFavorite = onToggleFavorite,
                                            onMoreClick = onItemMoreClick,
                                            onCreatePlaylist = onCreatePlaylistClick,
                                            onOpenPlaylist = onOpenPlaylist,
                                            onPlaylistMoreClick = onPlaylistMoreClick,
                                            onOpenPrivateVault = onOpenPrivateVault
                                        )

                                        if (uiState.audioNavTab == AudioNavTab.PLAYLISTS && songsCollectionStack.isEmpty()) {
                                            LiquidGlassIconButton(
                                                onClick = onCreatePlaylistClick,
                                                size = 56.dp,
                                                highlighted = true,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .navigationBarsPadding()
                                                    .padding(
                                                        end = 20.dp,
                                                        bottom = if (hasAnyMiniBar) {
                                                            if (isWideScreen) 104.dp else 184.dp
                                                        } else {
                                                            if (isWideScreen) 28.dp else 102.dp
                                                        }
                                                    )
                                                    .testTag("create_playlist_fab")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Add,
                                                    contentDescription = stringResource(R.string.create_playlist),
                                                    tint = glass.onSelectedContainer,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        }
                                    }

                                    AppMode.VIDEO -> VideosTabHub(
                                        uiState = uiState,
                                        myListFilter = myListFilter,
                                        onSelectMyListFilter = { filter -> myListFilterName = filter.name },
                                        activeDetail = activeVideosDetail,
                                        onPushDetail = { detail ->
                                            videoCollectionStack = videoCollectionStack + detail
                                        },
                                        onPopDetail = {
                                            if (videoCollectionStack.isNotEmpty()) {
                                                videoCollectionStack = videoCollectionStack.dropLast(1)
                                            }
                                        },
                                        onSelectNavTab = ::handleSelectVideoNavTab,
                                        onChangeViewMode = onChangeVideoViewMode,
                                        onChangeCardShape = onChangeVideoCardShape,
                                        onChangeCardsPerRow = onChangeVideoCardsPerRow,
                                        onLayoutMenuExpandedChange = { showVideoLayoutMenu = it },
                                        isWide = isWideScreen,
                                        bottomPadding = bottomOverlayPadding,
                                        isMultiSelectMode = selectedMediaUris.isNotEmpty(),
                                        selectedUris = selectedMediaUris,
                                        onToggleSelect = ::toggleSelection,
                                        videoGridState = videoGridState,
                                        homeGridState = videosHomeGridState,
                                        folderGridState = videoFoldersGridState,
                                        onRefresh = onRefresh,
                                        onRequestPermissions = onRequestPermissions,
                                        onOpenSettings = onOpenAppSettings,
                                        onOpenExternalFile = onOpenExternalFile,
                                        onFolderMoreClick = onFolderMoreClick,
                                        onSelectVideoFilter = onSelectVideoFilter,
                                        onSearchQueryChange = { q -> onSearchQueryChangeForMode(AppMode.VIDEO, q) },
                                        onClearAllVideoFilters = onClearAllVideoFilters,
                                        onSelectSortOption = onSelectSortOption,
                                        onRemoveContinueWatching = onRemoveContinueWatching,
                                        onClearContinueWatching = onClearContinueWatching,
                                        onPlayVideoQueue = onPlayVideoQueue,
                                        onToggleFavorite = onToggleFavorite,
                                        onToggleWatchLater = onToggleWatchLater,
                                        onShareVideo = onShareMedia,
                                        onMoreClick = onItemMoreClick,
                                        onToggleUseFrameOverride = onToggleUseVideoFrameOverride,
                                        onRequestAutoThumb = onRequestVisibleVideoThumb,
                                        onRequestAutoTracks = onRequestVisibleVideoTracks,
                                        onOpenPrivateVault = onOpenPrivateVault
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Overlay: Mini Player + Dynamic 5-Button Floating Pill Bottom Bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(visible = hasAudioMiniBar) {
                            MiniPlayerBar(
                                state = audioState,
                                onOpenNowPlaying = onOpenNowPlaying,
                                onTogglePlayPause = onToggleAudioPlayPause,
                                onNext = onNextAudio,
                                customizeConfig = uiState.playerCustomize,
                                positionMsFlow = audioPositionMsFlow,
                                modifier = Modifier.widthIn(max = 640.dp)
                            )
                        }

                        if (!isWideScreen) {
                            PixashFloatingBottomBar(
                                appMode = visibleMode,
                                audioNavTab = uiState.audioNavTab,
                                videoNavTab = uiState.videoNavTab,
                                onSelectAudioTab = ::handleSelectAudioNavTab,
                                onSelectVideoTab = ::handleSelectVideoNavTab,
                                modifier = Modifier.widthIn(max = 560.dp)
                            )
                        }
                    }

                    if (showViewOptionsDialog) {
                        LibraryViewOptionsDialog(
                            activeMode = visibleMode,
                            uiState = uiState,
                            onChangeVideoViewMode = onChangeVideoViewMode,
                            onChangeVideoCardShape = onChangeVideoCardShape,
                            onChangeVideoCardsPerRow = onChangeVideoCardsPerRow,
                            onSelectAudioLibraryChip = { chip ->
                                songsCollectionStack = emptyList()
                                onSelectAudioLibraryChip(chip)
                            },
                            onSelectAudioNavTab = ::handleSelectAudioNavTab,
                            onToggleFolderView = onToggleFolderView,
                            onDismiss = { showViewOptionsDialog = false }
                        )
                    }

                    if (showFiltersDialog) {
                        LibraryFiltersDialog(
                            activeMode = visibleMode,
                            uiState = uiState,
                            songsFavoritesOnly = songsFavoritesOnly,
                            onSelectVideoFilter = onSelectVideoFilter,
                            onSelectVideoQualityFilter = onSelectVideoQualityFilter,
                            onSelectVideoLanguageFilter = onSelectVideoLanguageFilter,
                            onToggleSongsFavoritesOnly = { songsFavoritesOnly = it },
                            onClearAll = {
                                if (visibleMode == AppMode.VIDEO) {
                                    onClearAllVideoFilters()
                                } else {
                                    songsFavoritesOnly = false
                                }
                            },
                            onDismiss = { showFiltersDialog = false }
                        )
                    }

                    if (showStatsDialog) {
                        LibraryStatisticsDialog(
                            uiState = uiState,
                            onDismiss = { showStatsDialog = false }
                        )
                    }

                    if (showDiagnosticsDialog) {
                        LibraryDiagnosticsDialog(
                            uiState = uiState,
                            onDismiss = { showDiagnosticsDialog = false }
                        )
                    }
                }
            }
        }
    }
}
