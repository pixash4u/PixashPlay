package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.TelegramPlayedItemEntity
import com.example.data.model.DamagedVideoAction
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaTab
import com.example.data.model.ScrollTabKeys
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.TabScrollPosition
import com.example.data.model.TelegramPlayedSortOption
import com.example.data.model.ThemeMode
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoFilterOption
import com.example.data.model.VirtualFolders
import com.example.data.model.VolumeBoostOption
import com.example.playback.AudioPlaybackState
import com.example.ui.components.ContinueWatchingVideoChip
import com.example.ui.components.FolderGlassCard
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalIsListScrolling
import com.example.ui.components.MediaItemRowCard
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MultiSelectTopBar
import com.example.ui.components.PlaylistGlassCard
import com.example.ui.components.RecentHistoryChip
import com.example.ui.components.TelegramPlayedListView
import com.example.ui.components.TelegramVirtualFolderCard
import com.example.ui.components.VideoGridCard
import com.example.ui.components.VideoListCard
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.PermissionState
import com.example.ui.viewmodel.shouldShowEmptyLibraryState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    audioState: AudioPlaybackState,
    audioPositionMsFlow: StateFlow<Long>? = null,
    onSelectTab: (MediaTab) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSort: () -> Unit,
    onToggleFolderView: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPlaySong: (List<MediaItemModel>, Int) -> Unit,
    onPlayVideo: (MediaItemModel) -> Unit,
    onOpenRecent: (PlaybackHistoryEntity) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onItemMoreClick: (MediaItemModel) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlaylistMoreClick: (PlaylistSummary) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onNextAudio: () -> Unit,
    onSelectVideoFilter: (VideoFilterOption) -> Unit = {},
    onToggleVideoGridView: () -> Unit = {},
    onOpenNetworkStream: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenVideoQueue: () -> Unit = {},
    onOpenCast: () -> Unit = {},
    onFolderMoreClick: (FolderGroup) -> Unit = {},
    onBatchAddToPlaylist: (List<MediaItemModel>) -> Unit = {},
    onBatchShare: (List<MediaItemModel>) -> Unit = {},
    onBatchDelete: (List<MediaItemModel>) -> Unit = {},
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
    onOpenTelegram: () -> Unit = {},
    onSaveTelegramCredentials: (String, String) -> Unit = { _, _ -> },
    onClearTelegramCredentials: () -> Unit = {},
    onSelectTelegramSyncInterval: (Int) -> Unit = {},
    onSelectTelegramTempLimit: (Int) -> Unit = {},
    onClearTelegramCache: () -> Unit = {},
    onRefreshTelegramCacheUsage: () -> Unit = {},
    onSetAutoAddPlayedTelegram: (Boolean) -> Unit = {},
    onSetStreamTelegramWifiOnly: (Boolean) -> Unit = {},
    onResetTelegramMobileData: () -> Unit = {},
    onLogOutTelegram: () -> Unit = {},
    onPlayTelegramPlayedItem: (TelegramPlayedItemEntity, List<TelegramPlayedItemEntity>) -> Unit = { _, _ -> },
    onPlayAllTelegramPlayed: (Boolean, Boolean) -> Unit = { _, _ -> },
    onToggleFavoriteTelegramPlayedItem: (TelegramPlayedItemEntity) -> Unit = {},
    onAddTelegramPlayedToPlaylist: (TelegramPlayedItemEntity) -> Unit = {},
    onRemoveTelegramPlayedItem: (String) -> Unit = {},
    onClearTelegramPlayedList: (Boolean) -> Unit = {},
    onSelectTelegramPlayedSort: (Boolean, TelegramPlayedSortOption) -> Unit = { _, _ -> },
    onSelectTelegramPlayedChannel: (Boolean, Long?) -> Unit = { _, _ -> },
    onSaveScrollPosition: (String, Int, Int) -> Unit = { _, _, _ -> },
    isTelegramSearchActive: Boolean = false,
    telegramSearchQuery: String = "",
    onToggleTelegramSearch: (Boolean) -> Unit = {},
    onTelegramSearchQueryChange: (String) -> Unit = {},
    onRefreshTelegram: () -> Unit = {},
    telegramContent: @Composable (Dp) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    var selectedMediaUris by remember(uiState.currentTab, uiState.selectedFolderPath) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var songsFavoritesOnly by remember { mutableStateOf(false) }
    var videosFavoritesOnly by remember { mutableStateOf(false) }
    var showFavoritesInPlaylists by remember { mutableStateOf(false) }

    val initialSongsScroll = uiState.scrollPositions[ScrollTabKeys.SONGS] ?: TabScrollPosition()
    val initialSongFoldersScroll = uiState.scrollPositions[ScrollTabKeys.SONG_FOLDERS] ?: TabScrollPosition()
    val initialVideosScroll = uiState.scrollPositions[ScrollTabKeys.VIDEOS] ?: TabScrollPosition()
    val initialVideoFoldersScroll = uiState.scrollPositions[ScrollTabKeys.VIDEO_FOLDERS] ?: TabScrollPosition()
    val initialFavScroll = uiState.scrollPositions[ScrollTabKeys.FAVORITES] ?: TabScrollPosition()
    val initialPlaylistsScroll = uiState.scrollPositions[ScrollTabKeys.PLAYLISTS] ?: TabScrollPosition()

    val songsListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialSongsScroll.index,
        initialFirstVisibleItemScrollOffset = initialSongsScroll.offset
    )
    val songFoldersListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialSongFoldersScroll.index,
        initialFirstVisibleItemScrollOffset = initialSongFoldersScroll.offset
    )
    val videoGridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialVideosScroll.index,
        initialFirstVisibleItemScrollOffset = initialVideosScroll.offset
    )
    val videoFoldersListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialVideoFoldersScroll.index,
        initialFirstVisibleItemScrollOffset = initialVideoFoldersScroll.offset
    )
    val favListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialFavScroll.index,
        initialFirstVisibleItemScrollOffset = initialFavScroll.offset
    )
    val playlistsListState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialPlaylistsScroll.index,
        initialFirstVisibleItemScrollOffset = initialPlaylistsScroll.offset
    )

    @OptIn(FlowPreview::class)
    LaunchedEffect(songsListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { songsListState.firstVisibleItemIndex to songsListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.SONGS, idx, off) }
    }
    @OptIn(FlowPreview::class)
    LaunchedEffect(songFoldersListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { songFoldersListState.firstVisibleItemIndex to songFoldersListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.SONG_FOLDERS, idx, off) }
    }
    @OptIn(FlowPreview::class)
    LaunchedEffect(videoGridState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { videoGridState.firstVisibleItemIndex to videoGridState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.VIDEOS, idx, off) }
    }
    @OptIn(FlowPreview::class)
    LaunchedEffect(videoFoldersListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { videoFoldersListState.firstVisibleItemIndex to videoFoldersListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.VIDEO_FOLDERS, idx, off) }
    }
    @OptIn(FlowPreview::class)
    LaunchedEffect(playlistsListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { playlistsListState.firstVisibleItemIndex to playlistsListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.PLAYLISTS, idx, off) }
    }
    @OptIn(FlowPreview::class)
    LaunchedEffect(favListState, uiState.hasLoadedCache) {
        if (!uiState.hasLoadedCache) return@LaunchedEffect
        snapshotFlow { favListState.firstVisibleItemIndex to favListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) -> onSaveScrollPosition(ScrollTabKeys.FAVORITES, idx, off) }
    }

    val displayedSongs = remember(uiState.songs, songsFavoritesOnly, uiState.favoriteUris) {
        if (songsFavoritesOnly) uiState.songs.filter { it.uri in uiState.favoriteUris }
        else uiState.songs
    }
    val displayedVideos = remember(uiState.videos, videosFavoritesOnly, uiState.favoriteUris) {
        if (videosFavoritesOnly) uiState.videos.filter { it.uri in uiState.favoriteUris }
        else uiState.videos
    }
    val displayedPlaylists = remember(uiState.playlists, uiState.searchQuery, uiState.currentTab) {
        val q = uiState.searchQuery.trim()
        if (uiState.currentTab == MediaTab.PLAYLISTS && q.isNotEmpty()) {
            uiState.playlists.filter { it.name.contains(q, ignoreCase = true) }
        } else {
            uiState.playlists
        }
    }
    val displayedFavorites = remember(uiState.favorites, uiState.searchQuery, uiState.currentTab) {
        val q = uiState.searchQuery.trim()
        if (uiState.currentTab == MediaTab.PLAYLISTS && q.isNotEmpty()) {
            uiState.favorites.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        } else {
            uiState.favorites
        }
    }

    val currentSelectableItems: List<MediaItemModel> = when (uiState.currentTab) {
        MediaTab.SONGS -> if (uiState.folderViewEnabled && uiState.selectedFolderPath == null) emptyList() else displayedSongs
        MediaTab.VIDEOS -> if (uiState.folderViewEnabled && uiState.selectedFolderPath == null) emptyList() else displayedVideos
        MediaTab.PLAYLISTS -> if (showFavoritesInPlaylists) displayedFavorites else emptyList()
        MediaTab.TELEGRAM,
        MediaTab.SETTINGS -> emptyList()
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

    BackHandler(enabled = selectedMediaUris.isNotEmpty()) {
        selectedMediaUris = emptySet()
    }
    BackHandler(
        enabled = selectedMediaUris.isEmpty() &&
            uiState.currentTab == MediaTab.PLAYLISTS &&
            showFavoritesInPlaylists
    ) {
        showFavoritesInPlaylists = false
    }
    BackHandler(
        enabled = selectedMediaUris.isEmpty() &&
            uiState.selectedFolderPath != null &&
            (uiState.currentTab == MediaTab.SONGS || uiState.currentTab == MediaTab.VIDEOS) &&
            (uiState.folderViewEnabled ||
                uiState.selectedFolderPath == VirtualFolders.TELEGRAM_SONGS_PATH ||
                uiState.selectedFolderPath == VirtualFolders.TELEGRAM_VIDEOS_PATH)
    ) {
        onSelectFolder(null)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val isWideScreen = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                PixashNavigationRail(
                    currentTab = uiState.currentTab,
                    onSelectTab = { tab ->
                        selectedMediaUris = emptySet()
                        onSelectTab(tab)
                    },
                    modifier = Modifier
                        .fillMaxHeight()
                        .navigationBarsPadding()
                        .padding(start = 12.dp, top = 16.dp, bottom = 16.dp)
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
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
                            onClose = { selectedMediaUris = emptySet() }
                        )
                    } else if (uiState.currentTab != MediaTab.SETTINGS) {
                        val isTgTab = uiState.currentTab == MediaTab.TELEGRAM
                        LibraryTopBar(
                            uiState = uiState,
                            isSearchActiveForTab = if (isTgTab) isTelegramSearchActive else uiState.isSearchActive,
                            searchQueryForTab = if (isTgTab) telegramSearchQuery else uiState.searchQuery,
                            onToggleSearch = { next ->
                                if (isTgTab) onToggleTelegramSearch(next) else onToggleSearch(next)
                            },
                            onSearchQueryChange = { q ->
                                if (isTgTab) onTelegramSearchQueryChange(q) else onSearchQueryChange(q)
                            },
                            onOpenSort = onOpenSort,
                            onToggleFolderView = onToggleFolderView,
                            onCycleTheme = onCycleTheme,
                            onOpenSettings = onOpenSettings,
                            onRefresh = if (isTgTab) onRefreshTelegram else onRefresh,
                            onOpenExternalFile = onOpenExternalFile,
                            onOpenNetworkStream = onOpenNetworkStream,
                            onOpenHistory = onOpenHistory,
                            onOpenVideoQueue = onOpenVideoQueue,
                            onOpenCast = onOpenCast
                        )

                        LibraryStatusRow(
                            uiState = uiState,
                            onRefresh = onRefresh,
                            onPickFile = onOpenExternalFile
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.isScanning &&
                            uiState.currentTab != MediaTab.SETTINGS &&
                            uiState.currentTab != MediaTab.TELEGRAM
                    ) {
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
                        isWideScreen && audioState.currentItem != null -> 112.dp
                        isWideScreen -> 28.dp
                        audioState.currentItem != null -> 196.dp
                        else -> 114.dp
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (uiState.currentTab) {
                            MediaTab.SONGS -> SongsTabContent(
                                uiState = uiState,
                                songs = displayedSongs,
                                songsFavoritesOnly = songsFavoritesOnly,
                                onToggleSongsFavoritesOnly = { songsFavoritesOnly = it },
                                audioState = audioState,
                                bottomPadding = bottomOverlayPadding,
                                isMultiSelectMode = selectedMediaUris.isNotEmpty(),
                                selectedUris = selectedMediaUris,
                                onToggleSelect = ::toggleSelection,
                                songsListState = songsListState,
                                folderListState = songFoldersListState,
                                onRefresh = onRefresh,
                                onRequestPermissions = onRequestPermissions,
                                onOpenSettings = onOpenAppSettings,
                                onOpenExternalFile = onOpenExternalFile,
                                onSelectFolder = onSelectFolder,
                                onFolderMoreClick = onFolderMoreClick,
                                onPlaySong = onPlaySong,
                                onOpenRecent = onOpenRecent,
                                onToggleFavorite = onToggleFavorite,
                                onMoreClick = onItemMoreClick,
                                onPlayTelegramPlayedItem = onPlayTelegramPlayedItem,
                                onPlayAllTelegramSongs = { shuffle -> onPlayAllTelegramPlayed(false, shuffle) },
                                onToggleFavoriteTelegramPlayed = onToggleFavoriteTelegramPlayedItem,
                                onAddTelegramPlayedToPlaylist = onAddTelegramPlayedToPlaylist,
                                onRemoveTelegramPlayedItem = onRemoveTelegramPlayedItem,
                                onClearTelegramSongs = { onClearTelegramPlayedList(false) },
                                onSelectTelegramSongsSort = { opt -> onSelectTelegramPlayedSort(false, opt) },
                                onSelectTelegramSongsChannel = { chatId -> onSelectTelegramPlayedChannel(false, chatId) }
                            )

                            MediaTab.VIDEOS -> VideosTabContent(
                                uiState = uiState,
                                videos = displayedVideos,
                                videosFavoritesOnly = videosFavoritesOnly,
                                onToggleVideosFavoritesOnly = { videosFavoritesOnly = it },
                                isWide = isWideScreen,
                                bottomPadding = bottomOverlayPadding,
                                isMultiSelectMode = selectedMediaUris.isNotEmpty(),
                                selectedUris = selectedMediaUris,
                                onToggleSelect = ::toggleSelection,
                                videoGridState = videoGridState,
                                folderListState = videoFoldersListState,
                                onRefresh = onRefresh,
                                onRequestPermissions = onRequestPermissions,
                                onOpenSettings = onOpenAppSettings,
                                onOpenExternalFile = onOpenExternalFile,
                                onSelectFolder = onSelectFolder,
                                onFolderMoreClick = onFolderMoreClick,
                                onSelectVideoFilter = onSelectVideoFilter,
                                onToggleVideoGridView = onToggleVideoGridView,
                                onPlayVideo = onPlayVideo,
                                onOpenRecent = onOpenRecent,
                                onToggleFavorite = onToggleFavorite,
                                onMoreClick = onItemMoreClick,
                                onPlayTelegramPlayedItem = onPlayTelegramPlayedItem,
                                onPlayAllTelegramVideos = { shuffle -> onPlayAllTelegramPlayed(true, shuffle) },
                                onToggleFavoriteTelegramPlayed = onToggleFavoriteTelegramPlayedItem,
                                onAddTelegramPlayedToPlaylist = onAddTelegramPlayedToPlaylist,
                                onRemoveTelegramPlayedItem = onRemoveTelegramPlayedItem,
                                onClearTelegramVideos = { onClearTelegramPlayedList(true) },
                                onSelectTelegramVideosSort = { opt -> onSelectTelegramPlayedSort(true, opt) },
                                onSelectTelegramVideosChannel = { chatId -> onSelectTelegramPlayedChannel(true, chatId) }
                            )

                            MediaTab.PLAYLISTS -> PlaylistsTabContent(
                                playlists = displayedPlaylists,
                                favorites = displayedFavorites,
                                showFavoritesView = showFavoritesInPlaylists,
                                onOpenFavorites = { showFavoritesInPlaylists = true },
                                onCloseFavorites = { showFavoritesInPlaylists = false },
                                currentAudioUri = audioState.currentItem?.uri,
                                isAudioPlaying = audioState.isPlaying,
                                bottomPadding = bottomOverlayPadding,
                                isMultiSelectMode = selectedMediaUris.isNotEmpty(),
                                selectedUris = selectedMediaUris,
                                onToggleSelect = ::toggleSelection,
                                favListState = favListState,
                                playlistsState = playlistsListState,
                                onCreatePlaylist = onCreatePlaylistClick,
                                onOpenPlaylist = onOpenPlaylist,
                                onPlaylistMore = onPlaylistMoreClick,
                                onPlayAudio = { items, idx -> onPlaySong(items, idx) },
                                onPlayVideo = onPlayVideo,
                                onToggleFavorite = onToggleFavorite,
                                onMoreClick = onItemMoreClick
                            )

                            MediaTab.TELEGRAM -> telegramContent(bottomOverlayPadding)

                            MediaTab.SETTINGS -> SettingsContent(
                                uiState = uiState,
                                hiddenFolders = uiState.hiddenFolders,
                                onOpenCustomize = onOpenCustomize,
                                onSelectDecoderMode = onSelectDecoderMode,
                                onSelectDamagedVideoAction = onSelectDamagedVideoAction,
                                onSetAutoPlayNext = onSetAutoPlayNext,
                                onSelectSeekStepSeconds = onSelectSeekStepSeconds,
                                onSetAutoPip = onSetAutoPip,
                                onSelectDefaultAudioLanguage = onSelectDefaultAudioLanguage,
                                onSelectDefaultSubtitleLanguage = onSelectDefaultSubtitleLanguage,
                                onSetGestureSeek = onSetGestureSeek,
                                onSetGestureBrightness = onSetGestureBrightness,
                                onSetGestureVolume = onSetGestureVolume,
                                onSetGestureDoubleTap = onSetGestureDoubleTap,
                                onSetGesturePinchZoom = onSetGesturePinchZoom,
                                onSelectThemeMode = onSelectThemeMode,
                                onSelectSubtitleSize = onSelectSubtitleSize,
                                onSelectVolumeBoost = onSelectVolumeBoost,
                                onSetFolderViewSongs = onSetFolderViewSongs,
                                onSetFolderViewVideos = onSetFolderViewVideos,
                                onSetRestoreLastSession = onSetRestoreLastSession,
                                onUnhideFolder = onUnhideFolder,
                                onDismissBatteryHint = onDismissBatteryHint,
                                onSaveTelegramCredentials = onSaveTelegramCredentials,
                                onClearTelegramCredentials = onClearTelegramCredentials,
                                onSelectTelegramSyncInterval = onSelectTelegramSyncInterval,
                                onSelectTelegramTempLimit = onSelectTelegramTempLimit,
                                onClearTelegramCache = onClearTelegramCache,
                                onRefreshTelegramCacheUsage = onRefreshTelegramCacheUsage,
                                onSetAutoAddPlayedTelegram = onSetAutoAddPlayedTelegram,
                                onSetStreamTelegramWifiOnly = onSetStreamTelegramWifiOnly,
                                onResetTelegramMobileData = onResetTelegramMobileData,
                                onOpenTelegram = onOpenTelegram,
                                onLogOutTelegram = onLogOutTelegram,
                                bottomPadding = bottomOverlayPadding,
                                headerContent = {
                                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
                                        Text(
                                            text = stringResource(R.string.tab_settings),
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                fontSize = 33.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = glass.textPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = glass.textSecondary
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp)
                                    .align(Alignment.TopCenter)
                            )
                        }

                        if (uiState.currentTab == MediaTab.PLAYLISTS && !showFavoritesInPlaylists) {
                            LiquidGlassIconButton(
                                onClick = onCreatePlaylistClick,
                                size = 56.dp,
                                highlighted = true,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(
                                        end = 20.dp,
                                        bottom = if (audioState.currentItem != null) {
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
                }

                // Bottom Overlay: Mini Player + Floating Pill Bottom Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(visible = audioState.currentItem != null) {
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
                            currentTab = uiState.currentTab,
                            onSelectTab = { tab ->
                                selectedMediaUris = emptySet()
                                onSelectTab(tab)
                            },
                            modifier = Modifier.widthIn(max = 520.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTopBar(
    uiState: LibraryUiState,
    isSearchActiveForTab: Boolean,
    searchQueryForTab: String,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSort: () -> Unit,
    onToggleFolderView: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenVideoQueue: () -> Unit,
    onOpenCast: () -> Unit
) {
    val glass = LocalPixashColors.current
    var showMoreMenu by remember { mutableStateOf(false) }

    val screenTitle = when (uiState.currentTab) {
        MediaTab.SONGS -> stringResource(R.string.tab_songs)
        MediaTab.VIDEOS -> stringResource(R.string.tab_videos)
        MediaTab.PLAYLISTS -> stringResource(R.string.tab_playlists)
        MediaTab.TELEGRAM -> stringResource(R.string.tab_telegram)
        MediaTab.SETTINGS -> stringResource(R.string.tab_settings)
    }

    val searchPlaceholder = when (uiState.currentTab) {
        MediaTab.SONGS -> "Search songs, artists, albums…"
        MediaTab.VIDEOS -> "Search videos & folders…"
        MediaTab.PLAYLISTS -> "Search playlists & favorites…"
        MediaTab.TELEGRAM -> "Search Telegram channels & files…"
        MediaTab.SETTINGS -> stringResource(R.string.search_hint)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = screenTitle,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 33.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = glass.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (uiState.currentTab == MediaTab.TELEGRAM) {
                        if (uiState.telegramUnseenCount > 0) {
                            "${uiState.telegramUnseenCount} new media in channels"
                        } else {
                            "Channels, groups & offline downloads"
                        }
                    } else {
                        "${uiState.totalSongsCount} songs • ${uiState.totalVideosCount} videos"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LiquidGlassIconButton(
                onClick = { onToggleSearch(!isSearchActiveForTab) },
                size = 40.dp,
                highlighted = isSearchActiveForTab,
                modifier = Modifier.testTag("search_toggle_button")
            ) {
                Icon(
                    imageVector = if (isSearchActiveForTab) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = if (isSearchActiveForTab) glass.onSelectedContainer else glass.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (uiState.currentTab == MediaTab.SONGS || uiState.currentTab == MediaTab.VIDEOS) {
                LiquidGlassIconButton(
                    onClick = onToggleFolderView,
                    size = 40.dp,
                    highlighted = uiState.folderViewEnabled,
                    modifier = Modifier.testTag("folder_toggle_button")
                ) {
                    Icon(
                        imageVector = if (uiState.folderViewEnabled) Icons.Rounded.Folder else Icons.Outlined.Folder,
                        contentDescription = stringResource(R.string.action_folder_view),
                        tint = if (uiState.folderViewEnabled) glass.onSelectedContainer else glass.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (uiState.currentTab != MediaTab.TELEGRAM) {
                LiquidGlassIconButton(
                    onClick = onOpenSort,
                    size = 40.dp,
                    modifier = Modifier.testTag("sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = stringResource(R.string.action_sort),
                        tint = glass.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box {
                LiquidGlassIconButton(
                    onClick = { showMoreMenu = true },
                    size = 40.dp,
                    highlighted = showMoreMenu,
                    modifier = Modifier.testTag("library_more_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions",
                        tint = if (showMoreMenu) glass.onSelectedContainer else glass.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                    containerColor = glass.cardColor,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Playback history", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenHistory()
                        },
                        modifier = Modifier.testTag("more_menu_history")
                    )
                    DropdownMenuItem(
                        text = {
                            val suffix = if (uiState.videoQueue.isNotEmpty()) " (${uiState.videoQueue.size})" else ""
                            Text("Video queue$suffix", color = glass.textPrimary)
                        },
                        leadingIcon = { Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenVideoQueue()
                        },
                        modifier = Modifier.testTag("more_menu_video_queue")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.permission_open_file_fallback), color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = glass.folderTintIcon) },
                        onClick = {
                            showMoreMenu = false
                            onOpenExternalFile()
                        },
                        modifier = Modifier.testTag("open_file_button")
                    )
                    DropdownMenuItem(
                        text = { Text("Open network stream", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Lan, contentDescription = null, tint = glass.folderTintIcon) },
                        onClick = {
                            showMoreMenu = false
                            onOpenNetworkStream()
                        },
                        modifier = Modifier.testTag("network_stream_button")
                    )
                    DropdownMenuItem(
                        text = {
                            val label = if (!uiState.activeCastDeviceName.isNullOrBlank()) {
                                "Cast (${uiState.activeCastDeviceName})"
                            } else {
                                stringResource(R.string.cast_to_tv)
                            }
                            Text(label, color = glass.textPrimary)
                        },
                        leadingIcon = { Icon(Icons.Rounded.Cast, contentDescription = null, tint = glass.folderTintIcon) },
                        onClick = {
                            showMoreMenu = false
                            onOpenCast()
                        },
                        modifier = Modifier.testTag("library_cast_button")
                    )
                    DropdownMenuItem(
                        text = {
                            val modeLabel = when (uiState.themeMode) {
                                ThemeMode.DARK -> "Theme: Dark"
                                ThemeMode.LIGHT -> "Theme: Light"
                                ThemeMode.SYSTEM -> "Theme: System"
                            }
                            Text(modeLabel, color = glass.textPrimary)
                        },
                        leadingIcon = {
                            val icon = when (uiState.themeMode) {
                                ThemeMode.DARK -> Icons.Outlined.DarkMode
                                ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                ThemeMode.SYSTEM -> Icons.Rounded.AutoAwesome
                            }
                            Icon(icon, contentDescription = null, tint = glass.textPrimary)
                        },
                        onClick = {
                            showMoreMenu = false
                            onCycleTheme()
                        },
                        modifier = Modifier.testTag("theme_toggle_button")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_settings), color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenSettings()
                        },
                        modifier = Modifier.testTag("library_settings_button")
                    )
                }
            }
        }

        AnimatedVisibility(visible = isSearchActiveForTab) {
            OutlinedTextField(
                value = searchQueryForTab,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = searchPlaceholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    Row {
                        if (searchQueryForTab.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                            }
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_refresh))
                        }
                    }
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = glass.folderTintIcon,
                    unfocusedBorderColor = glass.dividerColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("search_input")
            )
        }
    }
}

@Composable
private fun LibraryStatusRow(
    uiState: LibraryUiState,
    onRefresh: () -> Unit,
    onPickFile: () -> Unit
) {
    if (uiState.currentTab != MediaTab.SONGS && uiState.currentTab != MediaTab.VIDEOS) return
    val glass = LocalPixashColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val countText = if (uiState.currentTab == MediaTab.SONGS) {
            "${uiState.songs.size} ${if (uiState.songs.size == 1) "song" else "songs"} found"
        } else {
            "${uiState.videos.size} ${if (uiState.videos.size == 1) "video" else "videos"} found"
        }
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = countText,
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        LiquidGlassPill(
            onClick = onPickFile,
            modifier = Modifier
                .height(34.dp)
                .testTag("picker_chip_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileOpen,
                    contentDescription = null,
                    tint = glass.folderTintIcon,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.permission_open_file_fallback),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LiquidGlassPill(
            selected = true,
            onClick = onRefresh,
            modifier = Modifier
                .height(34.dp)
                .testTag("rescan_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.rescan_library),
                    tint = glass.onSelectedContainer,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.rescan_library),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.onSelectedContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongsTabContent(
    uiState: LibraryUiState,
    songs: List<MediaItemModel>,
    songsFavoritesOnly: Boolean,
    onToggleSongsFavoritesOnly: (Boolean) -> Unit,
    audioState: AudioPlaybackState,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    songsListState: LazyListState,
    folderListState: LazyListState,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onFolderMoreClick: (FolderGroup) -> Unit,
    onPlaySong: (List<MediaItemModel>, Int) -> Unit,
    onOpenRecent: (PlaybackHistoryEntity) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onPlayTelegramPlayedItem: (TelegramPlayedItemEntity, List<TelegramPlayedItemEntity>) -> Unit,
    onPlayAllTelegramSongs: (Boolean) -> Unit,
    onToggleFavoriteTelegramPlayed: (TelegramPlayedItemEntity) -> Unit,
    onAddTelegramPlayedToPlaylist: (TelegramPlayedItemEntity) -> Unit,
    onRemoveTelegramPlayedItem: (String) -> Unit,
    onClearTelegramSongs: () -> Unit,
    onSelectTelegramSongsSort: (TelegramPlayedSortOption) -> Unit,
    onSelectTelegramSongsChannel: (Long?) -> Unit
) {
    val glass = LocalPixashColors.current
    val audioDenied = !uiState.hasAudioAccess && uiState.permissionState != PermissionState.UNKNOWN

    if (uiState.selectedFolderPath == VirtualFolders.TELEGRAM_SONGS_PATH) {
        TelegramPlayedListView(
            title = "Telegram Songs",
            isVideo = false,
            items = uiState.telegramPlayedSongs,
            totalCount = uiState.telegramPlayedSongsTotalCount,
            sortOption = uiState.telegramPlayedSongsSort,
            selectedChannelId = uiState.telegramPlayedSongsChannelFilter,
            channels = uiState.telegramPlayedChannelsSongs,
            favoriteUris = uiState.favoriteUris,
            bottomPadding = bottomPadding,
            onBack = { onSelectFolder(null) },
            onSelectSort = onSelectTelegramSongsSort,
            onSelectChannelFilter = onSelectTelegramSongsChannel,
            onPlayAll = onPlayAllTelegramSongs,
            onPlayItem = onPlayTelegramPlayedItem,
            onToggleFavorite = onToggleFavoriteTelegramPlayed,
            onAddToPlaylist = onAddTelegramPlayedToPlaylist,
            onRemoveItem = onRemoveTelegramPlayedItem,
            onClearAll = onClearTelegramSongs
        )
        return
    }

    if (uiState.folderViewEnabled && uiState.selectedFolderPath == null) {
        PullToRefreshBox(
            isRefreshing = uiState.isScanning,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            FolderListContent(
                folders = uiState.songFolders,
                folderListState = folderListState,
                bottomPadding = bottomPadding,
                isPermissionDenied = audioDenied,
                isLoadingLibrary = !uiState.hasLoadedCache || uiState.isScanning || !uiState.hasCompletedInitialScan,
                showEmptyState = shouldShowEmptyLibraryState(
                    isEmpty = uiState.songFolders.isEmpty(),
                    isPermissionDenied = audioDenied,
                    isScanning = uiState.isScanning,
                    hasLoadedCache = uiState.hasLoadedCache,
                    hasCompletedInitialScan = uiState.hasCompletedInitialScan || uiState.searchQuery.isNotBlank()
                ),
                onSelectFolder = onSelectFolder,
                onFolderMoreClick = onFolderMoreClick,
                emptyTitle = stringResource(R.string.empty_songs_title),
                emptySubtitle = stringResource(R.string.empty_songs_subtitle),
                onOpenExternalFile = onOpenExternalFile,
                headerContent = if (uiState.telegramPlayedSongsTotalCount > 0 || uiState.autoAddPlayedTelegramToList) {
                    {
                        TelegramVirtualFolderCard(
                            title = "Telegram Songs",
                            itemCount = uiState.telegramPlayedSongsTotalCount,
                            isVideo = false,
                            onClick = { onSelectFolder(VirtualFolders.TELEGRAM_SONGS_PATH) },
                            testTag = "songs_telegram_virtual_folder"
                        )
                    }
                } else null
            )
        }
        return
    }

    val audioRecents = uiState.recentHistory.filter { !it.isVideo }
    val audioFavCount = uiState.songs.count { it.uri in uiState.favoriteUris }

    PullToRefreshBox(
        isRefreshing = uiState.isScanning,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // All / Favorites chip row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPill(
                    selected = !songsFavoritesOnly,
                    onClick = { onToggleSongsFavoritesOnly(false) },
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("songs_filter_all")
                ) {
                    Text(
                        text = "All",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (!songsFavoritesOnly) glass.onSelectedContainer else glass.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
                LiquidGlassPill(
                    selected = songsFavoritesOnly,
                    onClick = { onToggleSongsFavoritesOnly(!songsFavoritesOnly) },
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("songs_filter_favorites")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (songsFavoritesOnly) glass.onSelectedContainer else PixashMagenta,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (audioFavCount > 0) "Favorites ($audioFavCount)" else "Favorites",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (songsFavoritesOnly) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
            }

            CompositionLocalProvider(LocalIsListScrolling provides songsListState.isScrollInProgress) {
                LazyColumn(
                    state = songsListState,
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 6.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (audioDenied) {
                        item(key = "audio_permission_card", contentType = "permission_card") {
                            PermissionGlassCard(
                                isDenied = uiState.permissionState == PermissionState.DENIED || !uiState.hasAudioAccess,
                                isPartial = false,
                                onGrant = onRequestPermissions,
                                onOpenSettings = onOpenSettings,
                                onPickFile = onOpenExternalFile
                            )
                        }
                    }

                    if (uiState.folderViewEnabled && uiState.selectedFolderPath != null) {
                        item(key = "song_folder_header", contentType = "folder_header") {
                            FolderBackHeader(
                                folderName = uiState.songFolders.firstOrNull { it.path == uiState.selectedFolderPath }?.name
                                    ?: "Folder",
                                onBack = { onSelectFolder(null) }
                            )
                        }
                    }

                    if (audioRecents.isNotEmpty() && !songsFavoritesOnly && !uiState.folderViewEnabled && uiState.searchQuery.isBlank()) {
                        item(key = "audio_recent_strip", contentType = "recent_strip") {
                            RecentlyPlayedStrip(
                                items = audioRecents,
                                onClick = onOpenRecent
                            )
                        }
                    }

                    if (!songsFavoritesOnly && !uiState.folderViewEnabled && uiState.selectedFolderPath == null &&
                        uiState.searchQuery.isBlank() && (uiState.telegramPlayedSongsTotalCount > 0 || uiState.autoAddPlayedTelegramToList)
                    ) {
                        item(key = "songs_telegram_virtual_folder_row", contentType = "telegram_virtual_folder") {
                            TelegramVirtualFolderCard(
                                title = "Telegram Songs",
                                itemCount = uiState.telegramPlayedSongsTotalCount,
                                isVideo = false,
                                onClick = { onSelectFolder(VirtualFolders.TELEGRAM_SONGS_PATH) },
                                testTag = "songs_telegram_virtual_folder"
                            )
                        }
                    }

                    val showSongsEmpty = shouldShowEmptyLibraryState(
                        isEmpty = songs.isEmpty(),
                        isPermissionDenied = audioDenied,
                        isScanning = uiState.isScanning,
                        hasLoadedCache = uiState.hasLoadedCache,
                        hasCompletedInitialScan = uiState.hasCompletedInitialScan || songsFavoritesOnly || uiState.searchQuery.isNotBlank()
                    )
                    if (showSongsEmpty) {
                        item(key = "empty_songs_card", contentType = "empty_card") {
                            EmptyLibraryGlassCard(
                                icon = if (songsFavoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.MusicNote,
                                title = if (songsFavoritesOnly) stringResource(R.string.empty_favorites_title) else stringResource(R.string.empty_songs_title),
                                subtitle = if (songsFavoritesOnly) stringResource(R.string.empty_favorites_subtitle) else stringResource(R.string.empty_songs_subtitle),
                                actionLabel = if (!songsFavoritesOnly) stringResource(R.string.permission_open_file_fallback) else null,
                                onAction = if (!songsFavoritesOnly) onOpenExternalFile else null
                            )
                        }
                    } else if (songs.isEmpty() && !audioDenied) {
                        items(6, key = { "song_skel_$it" }, contentType = { "skeleton_row" }) {
                            LibraryLoadingSkeletonRow()
                        }
                    } else {
                        itemsIndexed(
                            items = songs,
                            key = { _, item -> item.uri },
                            contentType = { _, _ -> "audio_row" }
                        ) { index, song ->
                            MediaItemRowCard(
                                item = song,
                                isCurrentlyPlaying = audioState.currentItem?.uri == song.uri,
                                isPlayingNow = audioState.isPlaying && audioState.currentItem?.uri == song.uri,
                                isFavorite = song.uri in uiState.favoriteUris,
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = song.uri in selectedUris,
                                onClick = {
                                    if (isMultiSelectMode) onToggleSelect(song.uri)
                                    else onPlaySong(songs, index)
                                },
                                onLongClick = { onToggleSelect(song.uri) },
                                onToggleFavorite = { onToggleFavorite(song) },
                                onMoreClick = { onMoreClick(song) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideosTabContent(
    uiState: LibraryUiState,
    videos: List<MediaItemModel>,
    videosFavoritesOnly: Boolean,
    onToggleVideosFavoritesOnly: (Boolean) -> Unit,
    isWide: Boolean,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    videoGridState: LazyGridState,
    folderListState: LazyListState,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onFolderMoreClick: (FolderGroup) -> Unit,
    onSelectVideoFilter: (VideoFilterOption) -> Unit,
    onToggleVideoGridView: () -> Unit,
    onPlayVideo: (MediaItemModel) -> Unit,
    onOpenRecent: (PlaybackHistoryEntity) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onPlayTelegramPlayedItem: (TelegramPlayedItemEntity, List<TelegramPlayedItemEntity>) -> Unit,
    onPlayAllTelegramVideos: (Boolean) -> Unit,
    onToggleFavoriteTelegramPlayed: (TelegramPlayedItemEntity) -> Unit,
    onAddTelegramPlayedToPlaylist: (TelegramPlayedItemEntity) -> Unit,
    onRemoveTelegramPlayedItem: (String) -> Unit,
    onClearTelegramVideos: () -> Unit,
    onSelectTelegramVideosSort: (TelegramPlayedSortOption) -> Unit,
    onSelectTelegramVideosChannel: (Long?) -> Unit
) {
    val glass = LocalPixashColors.current
    val videoDenied = !uiState.hasVideoAccess && !uiState.isPartialVideoAccess &&
        uiState.permissionState != PermissionState.UNKNOWN
    val showPartialCard = uiState.isPartialVideoAccess && !uiState.hasVideoAccess

    val showContinueWatching = uiState.continueWatchingVideos.isNotEmpty() && uiState.searchQuery.isBlank()
    val showTelegramVideosFolder = uiState.telegramPlayedVideosTotalCount > 0 || uiState.autoAddPlayedTelegramToList

    if (uiState.selectedFolderPath == VirtualFolders.TELEGRAM_VIDEOS_PATH) {
        TelegramPlayedListView(
            title = "Telegram Videos",
            isVideo = true,
            items = uiState.telegramPlayedVideos,
            totalCount = uiState.telegramPlayedVideosTotalCount,
            sortOption = uiState.telegramPlayedVideosSort,
            selectedChannelId = uiState.telegramPlayedVideosChannelFilter,
            channels = uiState.telegramPlayedChannelsVideos,
            favoriteUris = uiState.favoriteUris,
            bottomPadding = bottomPadding,
            onBack = { onSelectFolder(null) },
            onSelectSort = onSelectTelegramVideosSort,
            onSelectChannelFilter = onSelectTelegramVideosChannel,
            onPlayAll = onPlayAllTelegramVideos,
            onPlayItem = onPlayTelegramPlayedItem,
            onToggleFavorite = onToggleFavoriteTelegramPlayed,
            onAddToPlaylist = onAddTelegramPlayedToPlaylist,
            onRemoveItem = onRemoveTelegramPlayedItem,
            onClearAll = onClearTelegramVideos
        )
        return
    }

    if (uiState.folderViewEnabled && uiState.selectedFolderPath == null) {
        PullToRefreshBox(
            isRefreshing = uiState.isScanning,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            FolderListContent(
                folders = uiState.videoFolders,
                folderListState = folderListState,
                bottomPadding = bottomPadding,
                isPermissionDenied = videoDenied,
                isLoadingLibrary = !uiState.hasLoadedCache || uiState.isScanning || !uiState.hasCompletedInitialScan,
                showEmptyState = shouldShowEmptyLibraryState(
                    isEmpty = uiState.videoFolders.isEmpty(),
                    isPermissionDenied = videoDenied,
                    isScanning = uiState.isScanning,
                    hasLoadedCache = uiState.hasLoadedCache,
                    hasCompletedInitialScan = uiState.hasCompletedInitialScan || uiState.searchQuery.isNotBlank()
                ),
                onSelectFolder = onSelectFolder,
                onFolderMoreClick = onFolderMoreClick,
                emptyTitle = stringResource(R.string.empty_videos_title),
                emptySubtitle = stringResource(R.string.empty_videos_subtitle),
                onOpenExternalFile = onOpenExternalFile,
                headerContent = if (showContinueWatching || showTelegramVideosFolder) {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (showContinueWatching) {
                                ContinueWatchingStrip(
                                    items = uiState.continueWatchingVideos,
                                    onClick = onOpenRecent
                                )
                            }
                            if (showTelegramVideosFolder) {
                                TelegramVirtualFolderCard(
                                    title = "Telegram Videos",
                                    itemCount = uiState.telegramPlayedVideosTotalCount,
                                    isVideo = true,
                                    onClick = { onSelectFolder(VirtualFolders.TELEGRAM_VIDEOS_PATH) },
                                    testTag = "videos_telegram_virtual_folder"
                                )
                            }
                        }
                    }
                } else null
            )
        }
        return
    }

    val videoRecents = uiState.recentHistory.filter { it.isVideo }

    PullToRefreshBox(
        isRefreshing = uiState.isScanning,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Filter chips + Favorites chip + Grid/List toggle strip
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
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPill(
                        selected = videosFavoritesOnly,
                        onClick = { onToggleVideosFavoritesOnly(!videosFavoritesOnly) },
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("video_filter_favorites")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = if (videosFavoritesOnly) glass.onSelectedContainer else PixashMagenta,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Favorites",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (videosFavoritesOnly) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    VideoFilterOption.entries.forEach { option ->
                        val selected = !videosFavoritesOnly && uiState.videoFilter == option
                        LiquidGlassPill(
                            selected = selected,
                            onClick = {
                                onToggleVideosFavoritesOnly(false)
                                onSelectVideoFilter(option)
                            },
                            modifier = Modifier
                                .height(32.dp)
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
                }

                LiquidGlassIconButton(
                    onClick = onToggleVideoGridView,
                    size = 38.dp,
                    modifier = Modifier.testTag("video_view_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (uiState.videoGridViewEnabled) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = if (uiState.videoGridViewEnabled) "Switch to list view" else "Switch to grid view",
                        tint = glass.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (uiState.folderViewEnabled && uiState.selectedFolderPath != null) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    FolderBackHeader(
                        folderName = uiState.videoFolders.firstOrNull { it.path == uiState.selectedFolderPath }?.name
                            ?: "Folder",
                        onBack = { onSelectFolder(null) }
                    )
                }
            }

            val gridColumns = if (uiState.videoGridViewEnabled && isWide) {
                GridCells.Fixed(2)
            } else {
                GridCells.Fixed(1)
            }

            val nowSec = remember(videos.size, videos.firstOrNull()?.uri) {
                System.currentTimeMillis() / 1000L
            }
            CompositionLocalProvider(LocalIsListScrolling provides videoGridState.isScrollInProgress) {
                LazyVerticalGrid(
                    state = videoGridState,
                    columns = gridColumns,
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 6.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showPartialCard) {
                        item(
                            key = "partial_video_card",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "permission_card"
                        ) {
                            PermissionGlassCard(
                                isDenied = false,
                                isPartial = true,
                                onGrant = onRequestPermissions,
                                onOpenSettings = onOpenSettings,
                                onPickFile = onOpenExternalFile
                            )
                        }
                    } else if (videoDenied) {
                        item(
                            key = "denied_video_card",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "permission_card"
                        ) {
                            PermissionGlassCard(
                                isDenied = true,
                                isPartial = false,
                                onGrant = onRequestPermissions,
                                onOpenSettings = onOpenSettings,
                                onPickFile = onOpenExternalFile
                            )
                        }
                    }

                    if (showContinueWatching && !videosFavoritesOnly && uiState.selectedFolderPath == null && uiState.videoFilter == VideoFilterOption.ALL) {
                        item(
                            key = "video_continue_watching_strip",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "continue_watching_strip"
                        ) {
                            ContinueWatchingStrip(items = uiState.continueWatchingVideos, onClick = onOpenRecent)
                        }
                    }

                    if (videoRecents.isNotEmpty() && !videosFavoritesOnly && !showContinueWatching && !uiState.folderViewEnabled && uiState.searchQuery.isBlank() && uiState.videoFilter == VideoFilterOption.ALL) {
                        item(
                            key = "video_recent_strip",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "recent_strip"
                        ) {
                            RecentlyPlayedStrip(items = videoRecents, onClick = onOpenRecent)
                        }
                    }

                    if (!videosFavoritesOnly && !uiState.folderViewEnabled && uiState.selectedFolderPath == null &&
                        uiState.searchQuery.isBlank() && uiState.videoFilter == VideoFilterOption.ALL && showTelegramVideosFolder
                    ) {
                        item(
                            key = "videos_telegram_virtual_folder_row",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "telegram_virtual_folder"
                        ) {
                            TelegramVirtualFolderCard(
                                title = "Telegram Videos",
                                itemCount = uiState.telegramPlayedVideosTotalCount,
                                isVideo = true,
                                onClick = { onSelectFolder(VirtualFolders.TELEGRAM_VIDEOS_PATH) },
                                testTag = "videos_telegram_virtual_folder"
                            )
                        }
                    }

                    val showVideosEmpty = shouldShowEmptyLibraryState(
                        isEmpty = videos.isEmpty(),
                        isPermissionDenied = videoDenied,
                        isScanning = uiState.isScanning,
                        hasLoadedCache = uiState.hasLoadedCache,
                        hasCompletedInitialScan = uiState.hasCompletedInitialScan ||
                            videosFavoritesOnly ||
                            uiState.videoFilter != VideoFilterOption.ALL ||
                            uiState.searchQuery.isNotBlank()
                    )
                    if (showVideosEmpty) {
                        item(
                            key = "empty_videos_card",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "empty_card"
                        ) {
                            EmptyLibraryGlassCard(
                                icon = if (videosFavoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.Movie,
                                title = when {
                                    videosFavoritesOnly -> stringResource(R.string.empty_favorites_title)
                                    uiState.videoFilter == VideoFilterOption.ALL -> stringResource(R.string.empty_videos_title)
                                    else -> "No matching videos"
                                },
                                subtitle = when {
                                    videosFavoritesOnly -> stringResource(R.string.empty_favorites_subtitle)
                                    uiState.videoFilter == VideoFilterOption.ALL -> stringResource(R.string.empty_videos_subtitle)
                                    else -> "Try selecting 'All' filter or scanning again."
                                },
                                actionLabel = if (!videosFavoritesOnly && uiState.videoFilter == VideoFilterOption.ALL) {
                                    stringResource(R.string.permission_open_file_fallback)
                                } else null,
                                onAction = if (!videosFavoritesOnly && uiState.videoFilter == VideoFilterOption.ALL) onOpenExternalFile else null
                            )
                        }
                    } else if (videos.isEmpty() && !videoDenied) {
                        items(
                            count = 5,
                            key = { "video_skel_$it" },
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = { "skeleton_row" }
                        ) {
                            LibraryLoadingSkeletonRow()
                        }
                    } else {
                        items(
                            items = videos,
                            key = { it.uri },
                            contentType = { if (uiState.videoGridViewEnabled) "video_grid_card" else "video_list_card" }
                        ) { video ->
                            val lastPos = uiState.historyMap[video.uri]?.lastPositionMs ?: 0L
                            val clickHandler = {
                                if (isMultiSelectMode) onToggleSelect(video.uri)
                                else onPlayVideo(video)
                            }
                            if (uiState.videoGridViewEnabled) {
                                VideoGridCard(
                                    item = video,
                                    lastPositionMs = lastPos,
                                    isFavorite = video.uri in uiState.favoriteUris,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = video.uri in selectedUris,
                                    onClick = clickHandler,
                                    onLongClick = { onToggleSelect(video.uri) },
                                    onToggleFavorite = { onToggleFavorite(video) },
                                    onMoreClick = { onMoreClick(video) },
                                    nowSec = nowSec
                                )
                            } else {
                                VideoListCard(
                                    item = video,
                                    lastPositionMs = lastPos,
                                    isFavorite = video.uri in uiState.favoriteUris,
                                    isMultiSelectMode = isMultiSelectMode,
                                    isSelected = video.uri in selectedUris,
                                    onClick = clickHandler,
                                    onLongClick = { onToggleSelect(video.uri) },
                                    onToggleFavorite = { onToggleFavorite(video) },
                                    onMoreClick = { onMoreClick(video) },
                                    nowSec = nowSec
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTabContent(
    playlists: List<PlaylistSummary>,
    favorites: List<MediaItemModel>,
    showFavoritesView: Boolean,
    onOpenFavorites: () -> Unit,
    onCloseFavorites: () -> Unit,
    currentAudioUri: String?,
    isAudioPlaying: Boolean,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    favListState: LazyListState,
    playlistsState: LazyListState,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlaylistMore: (PlaylistSummary) -> Unit,
    onPlayAudio: (List<MediaItemModel>, Int) -> Unit,
    onPlayVideo: (MediaItemModel) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current

    if (showFavoritesView) {
        val audioFavorites = favorites.filter { !it.isVideo }
        CompositionLocalProvider(LocalIsListScrolling provides favListState.isScrollInProgress) {
            LazyColumn(
                state = favListState,
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 8.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "favorites_back_header", contentType = "folder_header") {
                    FolderBackHeader(
                        folderName = "Favorites (${favorites.size})",
                        onBack = onCloseFavorites
                    )
                }
                if (favorites.isEmpty()) {
                    item(key = "favorites_empty_card", contentType = "empty_card") {
                        EmptyLibraryGlassCard(
                            icon = Icons.Rounded.Favorite,
                            title = stringResource(R.string.empty_favorites_title),
                            subtitle = stringResource(R.string.empty_favorites_subtitle)
                        )
                    }
                } else {
                    items(
                        items = favorites,
                        key = { it.uri },
                        contentType = { if (it.isVideo) "favorite_video_row" else "favorite_audio_row" }
                    ) { item ->
                        MediaItemRowCard(
                            item = item,
                            isCurrentlyPlaying = !item.isVideo && item.uri == currentAudioUri,
                            isPlayingNow = isAudioPlaying && item.uri == currentAudioUri,
                            isFavorite = true,
                            isMultiSelectMode = isMultiSelectMode,
                            isSelected = item.uri in selectedUris,
                            onClick = {
                                if (isMultiSelectMode) {
                                    onToggleSelect(item.uri)
                                } else if (item.isVideo) {
                                    onPlayVideo(item)
                                } else {
                                    val idx = audioFavorites.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                                    onPlayAudio(audioFavorites, idx)
                                }
                            },
                            onLongClick = { onToggleSelect(item.uri) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onMoreClick = { onMoreClick(item) }
                        )
                    }
                }
            }
        }
        return
    }

    CompositionLocalProvider(LocalIsListScrolling provides playlistsState.isScrollInProgress) {
        LazyColumn(
            state = playlistsState,
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 8.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Smart Favorites Card
            item(key = "smart_favorites_card", contentType = "smart_favorites_card") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    onClick = onOpenFavorites,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_favorites_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(PixashMagenta.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = stringResource(R.string.tab_favorites),
                                tint = PixashMagenta,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tab_favorites),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${favorites.size} ${if (favorites.size == 1) "favorite item" else "favorite items"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = glass.textSecondary
                        )
                    }
                }
            }

            if (playlists.isEmpty()) {
                item(key = "empty_playlists_card", contentType = "empty_card") {
                    EmptyLibraryGlassCard(
                        icon = Icons.Rounded.QueueMusic,
                        title = stringResource(R.string.empty_playlists_title),
                        subtitle = stringResource(R.string.empty_playlists_subtitle),
                        actionLabel = stringResource(R.string.create_playlist),
                        onAction = onCreatePlaylist
                    )
                }
            } else {
                items(
                    items = playlists,
                    key = { it.id },
                    contentType = { "playlist_card" }
                ) { pl ->
                    PlaylistGlassCard(
                        playlist = pl,
                        onClick = { onOpenPlaylist(pl.id) },
                        onMoreClick = { onPlaylistMore(pl) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderListContent(
    folders: List<FolderGroup>,
    folderListState: LazyListState,
    bottomPadding: Dp,
    isPermissionDenied: Boolean,
    isLoadingLibrary: Boolean,
    showEmptyState: Boolean,
    onSelectFolder: (String?) -> Unit,
    onFolderMoreClick: (FolderGroup) -> Unit,
    emptyTitle: String,
    emptySubtitle: String,
    onOpenExternalFile: () -> Unit,
    headerContent: (@Composable () -> Unit)? = null
) {
    CompositionLocalProvider(LocalIsListScrolling provides folderListState.isScrollInProgress) {
        LazyColumn(
            state = folderListState,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (headerContent != null) {
                item(key = "folder_header_strip", contentType = "folder_header_strip") {
                    headerContent()
                }
            }
            if (showEmptyState) {
                item(key = "folder_empty_card", contentType = "empty_card") {
                    EmptyLibraryGlassCard(
                        icon = Icons.Rounded.Folder,
                        title = emptyTitle,
                        subtitle = emptySubtitle,
                        actionLabel = stringResource(R.string.permission_open_file_fallback),
                        onAction = onOpenExternalFile
                    )
                }
            } else if (folders.isEmpty() && !isPermissionDenied && isLoadingLibrary) {
                items(5, key = { "folder_skel_$it" }, contentType = { "skeleton_row" }) {
                    LibraryLoadingSkeletonRow()
                }
            } else {
                items(
                    items = folders,
                    key = { it.path },
                    contentType = { "folder_card" }
                ) { folder ->
                    FolderGlassCard(
                        folder = folder,
                        onClick = { onSelectFolder(folder.path) },
                        onMoreClick = { onFolderMoreClick(folder) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryLoadingSkeletonRow() {
    val glass = LocalPixashColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        lightweight = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.dividerColor.copy(alpha = 0.55f))
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(glass.dividerColor.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.38f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(glass.dividerColor.copy(alpha = 0.35f))
                )
            }
        }
    }
}

@Composable
private fun FolderBackHeader(
    folderName: String,
    onBack: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        onClick = onBack,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_all_folders),
                tint = glass.folderTintIcon
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = folderName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ContinueWatchingStrip(
    items: List<PlaybackHistoryEntity>,
    onClick: (PlaybackHistoryEntity) -> Unit
) {
    val glass = LocalPixashColors.current
    val rowState = rememberLazyListState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .testTag("continue_watching_strip")
    ) {
        Text(
            text = stringResource(R.string.continue_watching),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        CompositionLocalProvider(LocalIsListScrolling provides rowState.isScrollInProgress) {
            LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(
                    items = items,
                    key = { it.mediaUri },
                    contentType = { "continue_watching_chip" }
                ) { history ->
                    ContinueWatchingVideoChip(history = history, onClick = { onClick(history) })
                }
            }
        }
    }
}

@Composable
private fun RecentlyPlayedStrip(
    items: List<PlaybackHistoryEntity>,
    onClick: (PlaybackHistoryEntity) -> Unit
) {
    val glass = LocalPixashColors.current
    val rowState = rememberLazyListState()
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Text(
            text = stringResource(R.string.recently_played),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        CompositionLocalProvider(LocalIsListScrolling provides rowState.isScrollInProgress) {
            LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(
                    items = items,
                    key = { it.mediaUri },
                    contentType = { "recent_history_chip" }
                ) { history ->
                    RecentHistoryChip(history = history, onClick = { onClick(history) })
                }
            }
        }
    }
}

@Composable
private fun PermissionGlassCard(
    isDenied: Boolean,
    isPartial: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickFile: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag(if (isPartial) "partial_access_card" else "permission_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(glass.folderTintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPartial) Icons.Rounded.PhotoLibrary else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = glass.folderTintIcon,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    isPartial -> stringResource(R.string.permission_partial_title)
                    isDenied -> stringResource(R.string.permission_denied_title)
                    else -> stringResource(R.string.permission_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    isPartial -> stringResource(R.string.permission_partial_notice)
                    isDenied -> stringResource(R.string.permission_denied_description)
                    else -> stringResource(R.string.permission_description)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (isPartial) {
                LiquidGlassPill(
                    selected = true,
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_app_settings_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.permission_open_settings), color = glass.onSelectedContainer)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassPill(onClick = onGrant, modifier = Modifier.height(40.dp)) {
                        Text("Select More", color = glass.textPrimary, modifier = Modifier.padding(horizontal = 14.dp))
                    }
                    LiquidGlassPill(onClick = onPickFile, modifier = Modifier.height(40.dp)) {
                        Text(stringResource(R.string.permission_open_file_fallback), color = glass.textPrimary, modifier = Modifier.padding(horizontal = 14.dp))
                    }
                }
            } else {
                LiquidGlassPill(
                    selected = true,
                    onClick = onGrant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_media_permission_button")
                ) {
                    Text(stringResource(R.string.permission_grant), color = glass.onSelectedContainer)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassPill(onClick = onPickFile, modifier = Modifier.height(40.dp)) {
                        Text(stringResource(R.string.permission_open_file_fallback), color = glass.textPrimary, modifier = Modifier.padding(horizontal = 14.dp))
                    }
                    LiquidGlassPill(
                        onClick = onOpenSettings,
                        modifier = Modifier.height(40.dp).testTag("open_app_settings_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, tint = glass.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.permission_open_settings), color = glass.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryGlassCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = LocalPixashColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(glass.folderTintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = glass.folderTintIcon, modifier = Modifier.size(32.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                LiquidGlassPill(
                    selected = true,
                    onClick = onAction,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.onSelectedContainer,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PixashFloatingBottomBar(
    currentTab: MediaTab,
    onSelectTab: (MediaTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val items = listOf(
        Triple(MediaTab.SONGS, stringResource(R.string.tab_songs), Icons.Rounded.MusicNote to Icons.Outlined.MusicNote),
        Triple(MediaTab.VIDEOS, stringResource(R.string.tab_videos), Icons.Rounded.Movie to Icons.Outlined.Movie),
        Triple(MediaTab.PLAYLISTS, stringResource(R.string.tab_playlists), Icons.Rounded.QueueMusic to Icons.Outlined.QueueMusic),
        Triple(MediaTab.TELEGRAM, stringResource(R.string.tab_telegram), Icons.Rounded.Send to Icons.Outlined.Send),
        Triple(MediaTab.SETTINGS, stringResource(R.string.tab_settings), Icons.Rounded.Settings to Icons.Outlined.Settings)
    )

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        elevated = true,
        opaque = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, label, icons) ->
                val selected = tab == currentTab
                Box(
                    modifier = Modifier
                        .then(if (selected) Modifier.weight(1.75f) else Modifier.weight(1f))
                        .animateContentSize()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (selected) glass.selectedContainer else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = if (selected) 10.dp else 4.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) icons.first else icons.second,
                            contentDescription = label,
                            tint = if (selected) glass.onSelectedContainer else glass.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                        if (selected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = glass.onSelectedContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PixashNavigationRail(
    currentTab: MediaTab,
    onSelectTab: (MediaTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val items = listOf(
        Triple(MediaTab.SONGS, stringResource(R.string.tab_songs), Icons.Rounded.MusicNote to Icons.Outlined.MusicNote),
        Triple(MediaTab.VIDEOS, stringResource(R.string.tab_videos), Icons.Rounded.Movie to Icons.Outlined.Movie),
        Triple(MediaTab.PLAYLISTS, stringResource(R.string.tab_playlists), Icons.Rounded.QueueMusic to Icons.Outlined.QueueMusic),
        Triple(MediaTab.TELEGRAM, stringResource(R.string.tab_telegram), Icons.Rounded.Send to Icons.Outlined.Send),
        Triple(MediaTab.SETTINGS, stringResource(R.string.tab_settings), Icons.Rounded.Settings to Icons.Outlined.Settings)
    )

    LiquidGlassSurface(
        modifier = modifier.width(88.dp),
        shape = RoundedCornerShape(30.dp),
        elevated = true,
        opaque = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items.forEach { (tab, label, icons) ->
                val selected = tab == currentTab
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .then(
                            if (selected) {
                                Modifier
                                    .shadow(
                                        elevation = 4.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        ambientColor = glass.glassShadow,
                                        spotColor = glass.glassShadow
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(glass.selectedContainer)
                            } else {
                                Modifier.clip(RoundedCornerShape(20.dp))
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .testTag("rail_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) icons.first else icons.second,
                            contentDescription = label,
                            tint = if (selected) glass.onSelectedContainer else glass.textSecondary
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) glass.onSelectedContainer else glass.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
