@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistSummary
import com.example.data.model.AlbumCollection
import com.example.data.model.ArtistCollection
import com.example.data.model.AudioLibraryChip
import com.example.data.model.AudioNavTab
import com.example.data.model.AutoMixCollection
import com.example.data.model.FolderGroup
import com.example.data.model.GenreOrDecadeTile
import com.example.data.model.MediaItemModel
import com.example.data.model.SongCollectionKind
import com.example.data.model.SongsCollectionDetail
import com.example.data.model.SongsFolderCollection
import com.example.data.model.SongsHomeCardItem
import com.example.data.model.SongsHomeRow
import com.example.data.model.SongsHomeRowType
import com.example.data.model.SortOption
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.playback.AudioPlaybackState
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalIsListScrolling
import com.example.ui.components.MediaArtworkThumb
import com.example.ui.components.MediaItemRowCard
import com.example.ui.components.MosaicCoverArtwork
import com.example.ui.components.PlaylistGlassCard
import com.example.ui.components.RoundArtistAvatar
import com.example.ui.components.SongsCollectionDetailContent
import com.example.ui.components.SongsFastScroller
import com.example.ui.components.blockParentModeSwipe
import com.example.ui.components.resolveGenreTileBrush
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashMagenta
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.PermissionState
import com.example.ui.viewmodel.shouldShowEmptyLibraryState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsTabHub(
    uiState: LibraryUiState,
    songs: List<MediaItemModel>,
    audioFavorites: List<MediaItemModel>,
    songsFavoritesOnly: Boolean,
    onToggleSongsFavoritesOnly: (Boolean) -> Unit,
    activeDetail: SongsCollectionDetail?,
    onPushDetail: (SongsCollectionDetail) -> Unit,
    onPopDetail: () -> Unit,
    onSelectNavTab: (AudioNavTab) -> Unit,
    onSelectLibraryChip: (AudioLibraryChip) -> Unit,
    audioState: AudioPlaybackState,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    songsListState: LazyListState,
    folderListState: LazyListState,
    homeListState: LazyListState,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onFolderMoreClick: (FolderGroup) -> Unit,
    onPlaySong: (List<MediaItemModel>, Int, String) -> Unit,
    onShufflePlay: (List<MediaItemModel>, String) -> Unit,
    onAddAllToQueue: (List<MediaItemModel>, String) -> Unit,
    onPlayNextSingle: (MediaItemModel) -> Unit,
    onAddAllToPlaylist: (List<MediaItemModel>) -> Unit,
    onShareAll: (List<MediaItemModel>) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlaylistMoreClick: (PlaylistSummary) -> Unit,
    onOpenPrivateVault: () -> Unit = {}
) {
    val glass = LocalPixashColors.current
    val audioDenied = !uiState.hasAudioAccess && uiState.permissionState != PermissionState.UNKNOWN
    val query = uiState.audioSearchQuery.trim()
    val playCountMap = uiState.songsCollections.playCountMap

    // Live-inject active audio session into "Continue listening" when visible so it updates immediately on Play
    val liveHomeRows = remember(
        uiState.songsCollections.homeRows,
        uiState.songsHomeRowOrder,
        uiState.hiddenSongsHomeRows,
        audioState.queue,
        audioState.currentIndex,
        audioState.currentItem,
        playCountMap,
        query
    ) {
        val baseRows = uiState.songsCollections.homeRows
        val injectedRows = if (SongsHomeRowType.CONTINUE_LISTENING !in uiState.hiddenSongsHomeRows &&
            audioState.queue.isNotEmpty()
        ) {
            val safeIdx = audioState.currentIndex.coerceIn(0, audioState.queue.lastIndex)
            val rotated = (audioState.queue.subList(safeIdx, audioState.queue.size) +
                audioState.queue.subList(0, safeIdx)).filter { !it.isVideo }.distinctBy { it.uri }
            if (rotated.isEmpty()) {
                baseRows
            } else {
                val liveRow = SongsHomeRow(
                    type = SongsHomeRowType.CONTINUE_LISTENING,
                    title = SongsHomeRowType.CONTINUE_LISTENING.title,
                    subtitle = "${rotated.size} in queue",
                    cards = rotated.take(15).mapIndexed { idx, song ->
                        SongsHomeCardItem(
                            id = "cont_live_${song.uri}",
                            title = song.title,
                            subtitle = song.artist,
                            coverArtUris = listOfNotNull(song.albumArtUri),
                            song = song,
                            playCount = playCountMap[song.uri] ?: 0,
                            badgeText = if (idx == 0) "Resume" else null
                        )
                    },
                    allSongs = rotated
                )
                val withoutOld = baseRows.filterNot { it.type == SongsHomeRowType.CONTINUE_LISTENING }
                val targetPosition = uiState.songsHomeRowOrder
                    .filterNot { it in uiState.hiddenSongsHomeRows }
                    .indexOf(SongsHomeRowType.CONTINUE_LISTENING)
                    .coerceIn(0, withoutOld.size)
                withoutOld.toMutableList().apply { add(targetPosition, liveRow) }
            }
        } else {
            baseRows
        }

        if (query.isBlank()) {
            injectedRows
        } else {
            injectedRows.mapNotNull { row ->
                val matchingCards = row.cards.filter { card ->
                    card.title.contains(query, ignoreCase = true) ||
                        card.subtitle.contains(query, ignoreCase = true)
                }
                val matchingSongs = row.allSongs.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true)
                }
                if (matchingCards.isEmpty() && matchingSongs.isEmpty()) null
                else row.copy(
                    cards = if (matchingCards.isNotEmpty()) matchingCards else row.cards,
                    allSongs = if (matchingSongs.isNotEmpty()) matchingSongs else row.allSongs
                )
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isScanning,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (activeDetail != null) {
                SongsCollectionDetailContent(
                    detail = activeDetail,
                    playCountMap = playCountMap,
                    favoriteUris = uiState.favoriteUris,
                    audioState = audioState,
                    isMultiSelectMode = isMultiSelectMode,
                    selectedUris = selectedUris,
                    bottomPadding = bottomPadding,
                    onBack = onPopDetail,
                    onPlaySong = onPlaySong,
                    onShufflePlay = onShufflePlay,
                    onAddAllToQueue = onAddAllToQueue,
                    onPlayNextSingle = onPlayNextSingle,
                    onAddAllToPlaylist = onAddAllToPlaylist,
                    onShareAll = onShareAll,
                    onToggleSelect = onToggleSelect,
                    onToggleFavorite = onToggleFavorite,
                    onMoreClick = onMoreClick,
                    onOpenAlbum = { album -> onPushDetail(album.toCollectionDetail()) },
                    handleBackPress = false
                )
                return@Column
            }

            if (audioDenied && uiState.totalSongsCount == 0) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    PermissionGlassCard(
                        isDenied = uiState.permissionState == PermissionState.DENIED || !uiState.hasAudioAccess,
                        isPartial = false,
                        onGrant = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        onPickFile = onOpenExternalFile
                    )
                }
                return@Column
            }

            when (uiState.audioNavTab) {
                AudioNavTab.HOME -> {
                    SongsHomeContent(
                        rows = liveHomeRows,
                        searchQuery = query,
                        searchMatchingSongs = if (query.isNotBlank()) songs else emptyList(),
                        uiState = uiState,
                        audioState = audioState,
                        playCountMap = playCountMap,
                        homeListState = homeListState,
                        bottomPadding = bottomPadding,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedUris = selectedUris,
                        onToggleSelect = onToggleSelect,
                        onOpenSeeAll = { row ->
                            onPushDetail(
                                SongsCollectionDetail(
                                    id = "home_${row.type.name}",
                                    kind = SongCollectionKind.HOME_ROW,
                                    title = row.title,
                                    subtitle = row.subtitle ?: "Automatic collection",
                                    coverArtUris = row.allSongs.mapNotNull { it.albumArtUri }.distinct().take(4),
                                    songs = row.allSongs,
                                    totalDurationMs = row.allSongs.sumOf { it.durationMs.coerceAtLeast(0L) }
                                )
                            )
                        },
                        onCardClick = { row, card, idx ->
                            val mix = card.mix
                            if (mix != null) {
                                onPushDetail(mix.toCollectionDetail())
                            } else if (card.song != null) {
                                if (isMultiSelectMode) {
                                    onToggleSelect(card.song.uri)
                                } else {
                                    val queue = row.allSongs.ifEmpty { listOf(card.song) }
                                    val targetIdx = queue.indexOfFirst { it.uri == card.song.uri }
                                        .takeIf { it >= 0 } ?: idx.coerceIn(0, queue.lastIndex)
                                    onPlaySong(queue, targetIdx, row.title)
                                }
                            }
                        },
                        onCardLongClick = { card ->
                            card.song?.let { onToggleSelect(it.uri) }
                        },
                        onPlaySong = onPlaySong,
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = onMoreClick,
                        onBrowseAllSongs = { onSelectNavTab(AudioNavTab.SONGS) },
                        onOpenExternalFile = onOpenExternalFile
                    )
                }

                AudioNavTab.SONGS -> {
                    SongsFlatListContent(
                        uiState = uiState,
                        songs = songs,
                        songsFavoritesOnly = songsFavoritesOnly,
                        onToggleSongsFavoritesOnly = onToggleSongsFavoritesOnly,
                        audioState = audioState,
                        playCountMap = playCountMap,
                        bottomPadding = bottomPadding,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedUris = selectedUris,
                        onToggleSelect = onToggleSelect,
                        songsListState = songsListState,
                        onOpenExternalFile = onOpenExternalFile,
                        onPlaySong = onPlaySong,
                        onShufflePlay = onShufflePlay,
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = onMoreClick
                    )
                }

                AudioNavTab.LIBRARY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .blockParentModeSwipe()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AudioLibraryChip.entries.forEach { chip ->
                            val selected = uiState.audioLibraryChip == chip
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectLibraryChip(chip) },
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("audio_library_chip_${chip.name.lowercase()}")
                            ) {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = (if (chip == AudioLibraryChip.FOLDERS) {
                                        Modifier.combinedClickable(
                                            onClick = { onSelectLibraryChip(chip) },
                                            onLongClick = onOpenPrivateVault
                                        )
                                    } else {
                                        Modifier
                                    }).padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    when (uiState.audioLibraryChip) {
                        AudioLibraryChip.ALBUMS -> {
                            val filteredAlbums = remember(uiState.songsCollections.albums, query) {
                                if (query.isBlank()) uiState.songsCollections.albums
                                else uiState.songsCollections.albums.filter {
                                    it.name.contains(query, ignoreCase = true) ||
                                        it.artist.contains(query, ignoreCase = true)
                                }
                            }
                            AlbumsGridContent(
                                albums = filteredAlbums,
                                bottomPadding = bottomPadding,
                                onAlbumClick = { album -> onPushDetail(album.toCollectionDetail()) },
                                onOpenExternalFile = onOpenExternalFile
                            )
                        }

                        AudioLibraryChip.ARTISTS -> {
                            val filteredArtists = remember(uiState.songsCollections.artists, query) {
                                if (query.isBlank()) uiState.songsCollections.artists
                                else uiState.songsCollections.artists.filter {
                                    it.name.contains(query, ignoreCase = true)
                                }
                            }
                            ArtistsGridContent(
                                artists = filteredArtists,
                                bottomPadding = bottomPadding,
                                onArtistClick = { artist -> onPushDetail(artist.toCollectionDetail()) },
                                onOpenExternalFile = onOpenExternalFile
                            )
                        }

                        AudioLibraryChip.GENRES -> {
                            val filteredGenres = remember(uiState.songsCollections.genres, query) {
                                if (query.isBlank()) uiState.songsCollections.genres
                                else uiState.songsCollections.genres.filter { it.title.contains(query, ignoreCase = true) }
                            }
                            val filteredDecades = remember(uiState.songsCollections.decades, query) {
                                if (query.isBlank()) uiState.songsCollections.decades
                                else uiState.songsCollections.decades.filter { it.title.contains(query, ignoreCase = true) }
                            }
                            GenresAndDecadesGridContent(
                                genres = filteredGenres,
                                decades = filteredDecades,
                                bottomPadding = bottomPadding,
                                onTileClick = { tile -> onPushDetail(tile.toCollectionDetail()) },
                                onOpenExternalFile = onOpenExternalFile
                            )
                        }

                        AudioLibraryChip.FOLDERS -> {
                            val filteredFolders = remember(uiState.songsCollections.folderCollections, query) {
                                if (query.isBlank()) uiState.songsCollections.folderCollections
                                else uiState.songsCollections.folderCollections.filter {
                                    it.name.contains(query, ignoreCase = true)
                                }
                            }
                            SongsFoldersContent(
                                folders = filteredFolders,
                                folderListState = folderListState,
                                bottomPadding = bottomPadding,
                                showPrivateFolder = !uiState.hidePrivateFolder,
                                onOpenPrivateVault = onOpenPrivateVault,
                                onFolderClick = { folder -> onPushDetail(folder.toCollectionDetail()) },
                                onFolderMoreClick = { folder -> onFolderMoreClick(folder.toFolderGroup()) },
                                onOpenExternalFile = onOpenExternalFile
                            )
                        }
                    }
                }

                AudioNavTab.PLAYLISTS -> {
                    val filteredMixes = remember(uiState.songsCollections.autoMixes, query) {
                        if (query.isBlank()) uiState.songsCollections.autoMixes
                        else uiState.songsCollections.autoMixes.filter {
                            it.title.contains(query, ignoreCase = true) ||
                                it.subtitle.contains(query, ignoreCase = true)
                        }
                    }
                    val filteredAudioFavs = remember(audioFavorites, query) {
                        if (query.isBlank()) audioFavorites
                        else audioFavorites.filter {
                            it.title.contains(query, ignoreCase = true) ||
                                it.artist.contains(query, ignoreCase = true)
                        }
                    }
                    val filteredPlaylists = remember(uiState.playlists, query) {
                        if (query.isBlank()) uiState.playlists
                        else uiState.playlists.filter { it.name.contains(query, ignoreCase = true) }
                    }
                    PlaylistsAndMixesContent(
                        autoMixes = filteredMixes,
                        audioFavorites = filteredAudioFavs,
                        playlists = filteredPlaylists,
                        bottomPadding = bottomPadding,
                        onMixClick = { mix -> onPushDetail(mix.toCollectionDetail()) },
                        onOpenFavorites = { onSelectNavTab(AudioNavTab.FAVORITES) },
                        onCreatePlaylist = onCreatePlaylist,
                        onOpenPlaylist = onOpenPlaylist,
                        onPlaylistMoreClick = onPlaylistMoreClick
                    )
                }

                AudioNavTab.FAVORITES -> {
                    AudioFavoritesContent(
                        favorites = audioFavorites,
                        audioState = audioState,
                        favoriteUris = uiState.favoriteUris,
                        playCountMap = playCountMap,
                        bottomPadding = bottomPadding,
                        isMultiSelectMode = isMultiSelectMode,
                        selectedUris = selectedUris,
                        onToggleSelect = onToggleSelect,
                        onPlaySong = onPlaySong,
                        onShufflePlay = onShufflePlay,
                        onToggleFavorite = onToggleFavorite,
                        onMoreClick = onMoreClick
                    )
                }
            }
        }
    }
}

@Composable
private fun SongsHomeContent(
    rows: List<SongsHomeRow>,
    searchQuery: String,
    searchMatchingSongs: List<MediaItemModel>,
    uiState: LibraryUiState,
    audioState: AudioPlaybackState,
    playCountMap: Map<String, Int>,
    homeListState: LazyListState,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    onOpenSeeAll: (SongsHomeRow) -> Unit,
    onCardClick: (SongsHomeRow, SongsHomeCardItem, Int) -> Unit,
    onCardLongClick: (SongsHomeCardItem) -> Unit,
    onPlaySong: (List<MediaItemModel>, Int, String) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onBrowseAllSongs: () -> Unit,
    onOpenExternalFile: () -> Unit
) {
    val glass = LocalPixashColors.current

    CompositionLocalProvider(LocalIsListScrolling provides homeListState.isScrollInProgress) {
        LazyColumn(
            state = homeListState,
            contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("songs_home_list")
        ) {
            if (searchQuery.isNotBlank() && searchMatchingSongs.isEmpty() && rows.isEmpty()) {
                item(key = "home_search_empty", contentType = "empty_card") {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        EmptyLibraryGlassCard(
                            icon = Icons.Rounded.MusicNote,
                            title = "No matching audio",
                            subtitle = "Try another song, artist, or album search.",
                            actionLabel = "Browse all songs",
                            onAction = onBrowseAllSongs
                        )
                    }
                }
            } else if (rows.isEmpty() && searchQuery.isBlank()) {
                item(key = "home_empty_card", contentType = "empty_card") {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        if (uiState.totalSongsCount == 0 && uiState.hasCompletedInitialScan) {
                            EmptyLibraryGlassCard(
                                icon = Icons.Rounded.MusicNote,
                                title = stringResource(R.string.empty_songs_title),
                                subtitle = stringResource(R.string.empty_songs_subtitle),
                                actionLabel = stringResource(R.string.permission_open_file_fallback),
                                onAction = onOpenExternalFile
                            )
                        } else {
                            EmptyLibraryGlassCard(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Your Home feed is warming up",
                                subtitle = "Play a few songs for at least 30 seconds or mark favorites to build Your top tracks, Heavy rotation, and automatic mixes.",
                                actionLabel = "Browse all songs",
                                onAction = onBrowseAllSongs
                            )
                        }
                    }
                }
            } else {
                items(
                    items = rows,
                    key = { it.type.name },
                    contentType = { "songs_home_row" }
                ) { row ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!row.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = row.subtitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            TextButton(
                                onClick = { onOpenSeeAll(row) },
                                modifier = Modifier.testTag("home_see_all_${row.type.name.lowercase()}")
                            ) {
                                Text(
                                    text = "See all",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.folderTintIcon
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.blockParentModeSwipe()
                        ) {
                            itemsIndexed(
                                items = row.cards,
                                key = { _, card -> card.id },
                                contentType = { _, _ -> "songs_home_card" }
                            ) { idx, card ->
                                val isSelected = card.song?.uri in selectedUris
                                SongsHomeSquareCard(
                                    card = card,
                                    isSelected = isSelected,
                                    onClick = { onCardClick(row, card, idx) },
                                    onLongClick = {
                                        if (card.song != null) onCardLongClick(card)
                                        else if (isMultiSelectMode) Unit
                                    }
                                )
                            }
                        }
                    }
                }

                if (searchQuery.isNotBlank() && searchMatchingSongs.isNotEmpty()) {
                    item(key = "home_search_tracks_hdr", contentType = "section_header") {
                        Text(
                            text = "Matching songs (${searchMatchingSongs.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    itemsIndexed(
                        items = searchMatchingSongs.take(40),
                        key = { _, song -> "home_search_${song.uri}" },
                        contentType = { _, _ -> "audio_row" }
                    ) { index, song ->
                        val plays = playCountMap[song.uri] ?: 0
                        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                            MediaItemRowCard(
                                item = song,
                                isCurrentlyPlaying = audioState.currentItem?.uri == song.uri,
                                isPlayingNow = audioState.isPlaying && audioState.currentItem?.uri == song.uri,
                                isFavorite = song.uri in uiState.favoriteUris,
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = song.uri in selectedUris,
                                extraBadge = if (plays > 0) "${plays}x" else null,
                                onClick = {
                                    if (isMultiSelectMode) onToggleSelect(song.uri)
                                    else onPlaySong(searchMatchingSongs, index, "Search")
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongsHomeSquareCard(
    card: SongsHomeCardItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val glass = LocalPixashColors.current
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .width(146.dp)
            .clip(shape)
            .then(
                if (isSelected) Modifier.border(2.dp, glass.selectedContainer, shape)
                else Modifier
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(4.dp)
            .testTag("home_card_${card.id}")
    ) {
        Box(
            modifier = Modifier
                .size(138.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(glass.cardElevated)
                .border(0.75.dp, glass.dividerColor, RoundedCornerShape(18.dp))
        ) {
            MosaicCoverArtwork(
                artUris = card.coverArtUris,
                contentDescription = card.title,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxSize()
            )
            if (!card.badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = card.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = card.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = card.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SongsFlatListContent(
    uiState: LibraryUiState,
    songs: List<MediaItemModel>,
    songsFavoritesOnly: Boolean,
    onToggleSongsFavoritesOnly: (Boolean) -> Unit,
    audioState: AudioPlaybackState,
    playCountMap: Map<String, Int>,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    songsListState: LazyListState,
    onOpenExternalFile: () -> Unit,
    onPlaySong: (List<MediaItemModel>, Int, String) -> Unit,
    onShufflePlay: (List<MediaItemModel>, String) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current
    val audioFavCount = uiState.songs.count { it.uri in uiState.favoriteUris }
    val dateFormatter = remember { SimpleDateFormat("MMM yyyy", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .blockParentModeSwipe()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassPill(
                selected = !songsFavoritesOnly,
                onClick = { onToggleSongsFavoritesOnly(false) },
                modifier = Modifier
                    .height(34.dp)
                    .testTag("songs_filter_all")
            ) {
                Text(
                    text = "All (${uiState.songs.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (!songsFavoritesOnly) glass.onSelectedContainer else glass.textPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
            LiquidGlassPill(
                selected = songsFavoritesOnly,
                onClick = { onToggleSongsFavoritesOnly(!songsFavoritesOnly) },
                modifier = Modifier
                    .height(34.dp)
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

            if (songs.isNotEmpty()) {
                LiquidGlassPill(
                    selected = false,
                    onClick = { onPlaySong(songs, 0, "Songs") },
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("songs_play_all_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play all",
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary
                        )
                    }
                }
                LiquidGlassPill(
                    selected = false,
                    onClick = { onShufflePlay(songs, "Songs") },
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("songs_shuffle_all_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle all",
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Shuffle",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textPrimary
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalIsListScrolling provides songsListState.isScrollInProgress) {
                LazyColumn(
                    state = songsListState,
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = if (songs.size >= 15) 26.dp else 14.dp,
                        top = 6.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    val showSongsEmpty = shouldShowEmptyLibraryState(
                        isEmpty = songs.isEmpty(),
                        isPermissionDenied = !uiState.hasAudioAccess && uiState.permissionState != PermissionState.UNKNOWN,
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
                    } else if (songs.isEmpty()) {
                        items(6, key = { "song_skel_$it" }, contentType = { "skeleton_row" }) {
                            LibraryLoadingSkeletonRow()
                        }
                    } else {
                        itemsIndexed(
                            items = songs,
                            key = { _, item -> item.uri },
                            contentType = { _, _ -> "audio_row" }
                        ) { index, song ->
                            val plays = playCountMap[song.uri] ?: 0
                            MediaItemRowCard(
                                item = song,
                                isCurrentlyPlaying = audioState.currentItem?.uri == song.uri,
                                isPlayingNow = audioState.isPlaying && audioState.currentItem?.uri == song.uri,
                                isFavorite = song.uri in uiState.favoriteUris,
                                isMultiSelectMode = isMultiSelectMode,
                                isSelected = song.uri in selectedUris,
                                extraBadge = if (plays > 0) "${plays}x" else null,
                                onClick = {
                                    if (isMultiSelectMode) onToggleSelect(song.uri)
                                    else onPlaySong(songs, index, "Songs")
                                },
                                onLongClick = { onToggleSelect(song.uri) },
                                onToggleFavorite = { onToggleFavorite(song) },
                                onMoreClick = { onMoreClick(song) }
                            )
                        }
                    }
                }
            }

            SongsFastScroller(
                listState = songsListState,
                totalSongsCount = songs.size,
                headerItemCount = 0,
                labelForSongIndex = { idx ->
                    val song = songs.getOrNull(idx)
                    if (song == null) "#"
                    else when (uiState.sortOption) {
                        SortOption.NAME -> {
                            val ch = song.title.trim().firstOrNull()?.uppercaseChar()
                            if (ch != null && ch.isLetter()) ch.toString() else "#"
                        }
                        SortOption.DATE -> {
                            if (song.dateAddedSec > 0L) dateFormatter.format(Date(song.dateAddedSec * 1000L))
                            else "Date"
                        }
                        SortOption.DURATION -> formatDuration(song.durationMs)
                        SortOption.SIZE -> formatFileSize(song.sizeBytes)
                        SortOption.YEAR -> if (song.year > 0) song.year.toString() else "Year"
                        SortOption.RECENTLY_PLAYED -> "Recent"
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = bottomPadding)
            )
        }
    }
}

@Composable
private fun AlbumsGridContent(
    albums: List<AlbumCollection>,
    bottomPadding: Dp,
    onAlbumClick: (AlbumCollection) -> Unit,
    onOpenExternalFile: () -> Unit
) {
    val glass = LocalPixashColors.current
    if (albums.isEmpty()) {
        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
            EmptyLibraryGlassCard(
                icon = Icons.Rounded.MusicNote,
                title = "No albums yet",
                subtitle = "Albums appear automatically from your local music library metadata.",
                actionLabel = stringResource(R.string.permission_open_file_fallback),
                onAction = onOpenExternalFile
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("songs_albums_grid")
    ) {
        items(
            items = albums,
            key = { it.key },
            contentType = { "album_grid_card" }
        ) { album ->
            LiquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                lightweight = true,
                onClick = { onAlbumClick(album) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("album_card_${album.name}")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    MediaArtworkThumb(
                        uri = album.coverArtUri,
                        mediaId = album.songs.firstOrNull()?.id ?: 1L,
                        isVideo = false,
                        contentDescription = album.name,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = album.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (album.year > 0) append("${album.year} • ")
                            append("${album.songs.size} ${if (album.songs.size == 1) "song" else "songs"}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.folderTintIcon,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsGridContent(
    artists: List<ArtistCollection>,
    bottomPadding: Dp,
    onArtistClick: (ArtistCollection) -> Unit,
    onOpenExternalFile: () -> Unit
) {
    val glass = LocalPixashColors.current
    if (artists.isEmpty()) {
        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
            EmptyLibraryGlassCard(
                icon = Icons.Rounded.MusicNote,
                title = "No artists yet",
                subtitle = "Artists appear automatically from your local song metadata.",
                actionLabel = stringResource(R.string.permission_open_file_fallback),
                onAction = onOpenExternalFile
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 144.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("songs_artists_grid")
    ) {
        items(
            items = artists,
            key = { it.key },
            contentType = { "artist_grid_card" }
        ) { artist ->
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                lightweight = true,
                onClick = { onArtistClick(artist) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("artist_card_${artist.name}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RoundArtistAvatar(
                        artUri = artist.avatarArtUri,
                        artistName = artist.name,
                        modifier = Modifier.size(104.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artist.songCount} ${if (artist.songCount == 1) "song" else "songs"} • ${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GenresAndDecadesGridContent(
    genres: List<GenreOrDecadeTile>,
    decades: List<GenreOrDecadeTile>,
    bottomPadding: Dp,
    onTileClick: (GenreOrDecadeTile) -> Unit,
    onOpenExternalFile: () -> Unit
) {
    val glass = LocalPixashColors.current
    if (genres.isEmpty() && decades.isEmpty()) {
        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
            EmptyLibraryGlassCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "No genres or decades yet",
                subtitle = "Genres and decades appear automatically when audio tags include genre or year.",
                actionLabel = stringResource(R.string.permission_open_file_fallback),
                onAction = onOpenExternalFile
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("songs_genres_grid")
    ) {
        if (genres.isNotEmpty()) {
            item(
                key = "genres_section_header",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "section_header"
            ) {
                Text(
                    text = "Genres",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            items(
                items = genres,
                key = { it.key },
                contentType = { "genre_tile" }
            ) { tile ->
                ColorfulCollectionTileCard(tile = tile, isDarkTheme = glass.isDark, onClick = { onTileClick(tile) })
            }
        }

        if (decades.isNotEmpty()) {
            item(
                key = "decades_section_header",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "section_header"
            ) {
                Text(
                    text = "Decades",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(
                items = decades,
                key = { it.key },
                contentType = { "decade_tile" }
            ) { tile ->
                ColorfulCollectionTileCard(tile = tile, isDarkTheme = glass.isDark, onClick = { onTileClick(tile) })
            }
        }
    }
}

@Composable
private fun ColorfulCollectionTileCard(
    tile: GenreOrDecadeTile,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val brush = remember(tile.paletteIndex, isDarkTheme) {
        resolveGenreTileBrush(tile.paletteIndex, isDarkTheme)
    }
    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        lightweight = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(98.dp)
            .testTag("genre_tile_${tile.key}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(end = 56.dp)
            ) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (tile.coverArtUris.isNotEmpty()) {
                MosaicCoverArtwork(
                    artUris = tile.coverArtUris,
                    contentDescription = tile.title,
                    cornerRadius = 10.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                )
            }
        }
    }
}

@Composable
private fun SongsFoldersContent(
    folders: List<SongsFolderCollection>,
    folderListState: LazyListState,
    bottomPadding: Dp,
    showPrivateFolder: Boolean,
    onOpenPrivateVault: () -> Unit,
    onFolderClick: (SongsFolderCollection) -> Unit,
    onFolderMoreClick: (SongsFolderCollection) -> Unit,
    onOpenExternalFile: () -> Unit
) {
    val glass = LocalPixashColors.current

    CompositionLocalProvider(LocalIsListScrolling provides folderListState.isScrollInProgress) {
        LazyColumn(
            state = folderListState,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("songs_folders_list")
        ) {
            if (showPrivateFolder) {
                item(key = "private_vault_folder_audio", contentType = "private_vault_card") {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        lightweight = true,
                        onClick = onOpenPrivateVault,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_private_folder_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Private vault",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Private",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Locked vault • Audio, video & folders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            if (folders.isEmpty()) {
                item(key = "songs_folders_empty") {
                    EmptyLibraryGlassCard(
                        icon = Icons.Rounded.Folder,
                        title = stringResource(R.string.empty_songs_title),
                        subtitle = stringResource(R.string.empty_songs_subtitle),
                        actionLabel = stringResource(R.string.permission_open_file_fallback),
                        onAction = onOpenExternalFile
                    )
                }
            }
            items(
                items = folders,
                key = { it.path },
                contentType = { "songs_folder_mosaic_card" }
            ) { folder ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    lightweight = true,
                    onClick = { onFolderClick(folder) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_card_${folder.name}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MosaicCoverArtwork(
                            artUris = folder.mosaicArtUris,
                            contentDescription = folder.name,
                            cornerRadius = 14.dp,
                            modifier = Modifier.size(60.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            val sizeLabel = if (folder.totalSizeBytes > 0L) " • ${formatFileSize(folder.totalSizeBytes)}" else ""
                            Text(
                                text = "${folder.songs.size} ${if (folder.songs.size == 1) "song" else "songs"} • ${formatDuration(folder.totalDurationMs)}$sizeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onFolderMoreClick(folder) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("folder_more_btn_${folder.name}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Folder options",
                                tint = glass.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsAndMixesContent(
    autoMixes: List<AutoMixCollection>,
    audioFavorites: List<MediaItemModel>,
    playlists: List<PlaylistSummary>,
    bottomPadding: Dp,
    onMixClick: (AutoMixCollection) -> Unit,
    onOpenFavorites: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlaylistMoreClick: (PlaylistSummary) -> Unit
) {
    val glass = LocalPixashColors.current

    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("songs_playlists_mixes_list")
    ) {
        if (autoMixes.isNotEmpty()) {
            item(key = "mixes_header", contentType = "section_header") {
                Text(
                    text = "Automatic mixes",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            items(
                items = autoMixes,
                key = { it.id },
                contentType = { "auto_mix_row" }
            ) { mix ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    lightweight = true,
                    onClick = { onMixClick(mix) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_mix_card_${mix.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MosaicCoverArtwork(
                            artUris = mix.coverArtUris,
                            contentDescription = mix.title,
                            cornerRadius = 14.dp,
                            modifier = Modifier.size(58.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mix.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mix.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(glass.folderTintBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = mix.categoryLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.folderTintIcon
                            )
                        }
                    }
                }
            }
        }

        item(key = "your_playlists_header", contentType = "section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Playlists & Favorites",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                LiquidGlassPill(
                    selected = true,
                    onClick = onCreatePlaylist,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("songs_new_playlist_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.create_playlist),
                            tint = glass.onSelectedContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.onSelectedContainer
                        )
                    }
                }
            }
        }

        item(key = "songs_favorites_collection_card", contentType = "smart_favorites_card") {
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                lightweight = true,
                onClick = onOpenFavorites,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("songs_mix_favorites_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PixashMagenta.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Favorite Songs",
                            tint = PixashMagenta,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Favorite Songs",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "${audioFavorites.size} ${if (audioFavorites.size == 1) "song" else "songs"}",
                            style = MaterialTheme.typography.bodySmall,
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
            item(key = "songs_no_playlists_card", contentType = "empty_card") {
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
                key = { "pl_${it.id}" },
                contentType = { "playlist_card" }
            ) { playlist ->
                PlaylistGlassCard(
                    playlist = playlist,
                    onClick = { onOpenPlaylist(playlist.id) },
                    onMoreClick = { onPlaylistMoreClick(playlist) }
                )
            }
        }
    }
}

@Composable
private fun AudioFavoritesContent(
    favorites: List<MediaItemModel>,
    audioState: AudioPlaybackState,
    favoriteUris: Set<String>,
    playCountMap: Map<String, Int>,
    bottomPadding: Dp,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    onToggleSelect: (String) -> Unit,
    onPlaySong: (List<MediaItemModel>, Int, String) -> Unit,
    onShufflePlay: (List<MediaItemModel>, String) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit
) {
    val glass = LocalPixashColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        if (favorites.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .blockParentModeSwipe()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPill(
                    selected = true,
                    onClick = { onPlaySong(favorites, 0, "Favorites") },
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("audio_favorites_play_all")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play all",
                            tint = glass.onSelectedContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Play (${favorites.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.onSelectedContainer
                        )
                    }
                }
                LiquidGlassPill(
                    selected = false,
                    onClick = { onShufflePlay(favorites, "Favorites") },
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("audio_favorites_shuffle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Shuffle",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("audio_favorites_list")
        ) {
            if (favorites.isEmpty()) {
                item(key = "audio_favorites_empty", contentType = "empty_card") {
                    EmptyLibraryGlassCard(
                        icon = Icons.Rounded.Favorite,
                        title = stringResource(R.string.empty_favorites_title),
                        subtitle = stringResource(R.string.empty_favorites_subtitle)
                    )
                }
            } else {
                itemsIndexed(
                    items = favorites,
                    key = { _, item -> "audio_fav_${item.uri}" },
                    contentType = { _, _ -> "audio_row" }
                ) { index, song ->
                    val plays = playCountMap[song.uri] ?: 0
                    MediaItemRowCard(
                        item = song,
                        isCurrentlyPlaying = audioState.currentItem?.uri == song.uri,
                        isPlayingNow = audioState.isPlaying && audioState.currentItem?.uri == song.uri,
                        isFavorite = song.uri in favoriteUris,
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = song.uri in selectedUris,
                        extraBadge = if (plays > 0) "${plays}x" else null,
                        onClick = {
                            if (isMultiSelectMode) onToggleSelect(song.uri)
                            else onPlaySong(favorites, index, "Favorites")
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

private fun AlbumCollection.toCollectionDetail() = SongsCollectionDetail(
    id = key,
    kind = SongCollectionKind.ALBUM,
    title = name,
    subtitle = artist,
    coverArtUris = listOfNotNull(coverArtUri),
    songs = songs,
    totalDurationMs = totalDurationMs,
    year = year
)

private fun ArtistCollection.toCollectionDetail() = SongsCollectionDetail(
    id = "artist_$key",
    kind = SongCollectionKind.ARTIST,
    title = name,
    subtitle = "${albumCount} ${if (albumCount == 1) "album" else "albums"}",
    coverArtUris = listOfNotNull(avatarArtUri),
    songs = allSongs,
    totalDurationMs = allSongs.sumOf { it.durationMs.coerceAtLeast(0L) },
    artistCollection = this
)

private fun GenreOrDecadeTile.toCollectionDetail() = SongsCollectionDetail(
    id = key,
    kind = if (isDecade) SongCollectionKind.DECADE else SongCollectionKind.GENRE,
    title = title,
    subtitle = if (isDecade) "Decade collection" else "Genre collection",
    coverArtUris = coverArtUris,
    songs = songs,
    totalDurationMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) }
)

private fun SongsFolderCollection.toCollectionDetail() = SongsCollectionDetail(
    id = "folder_$path",
    kind = SongCollectionKind.FOLDER,
    title = name,
    subtitle = "Local folder",
    coverArtUris = mosaicArtUris,
    songs = songs,
    totalDurationMs = totalDurationMs
)

private fun AutoMixCollection.toCollectionDetail() = SongsCollectionDetail(
    id = id,
    kind = SongCollectionKind.AUTO_MIX,
    title = title,
    subtitle = subtitle,
    coverArtUris = coverArtUris,
    songs = songs,
    totalDurationMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) }
)
