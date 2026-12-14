package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumCollection
import com.example.data.model.MediaItemModel
import com.example.data.model.SongCollectionKind
import com.example.data.model.SongsCollectionDetail
import com.example.data.model.formatDuration
import com.example.playback.AudioPlaybackState
import com.example.ui.theme.LocalPixashColors

@Composable
fun SongsCollectionDetailContent(
    detail: SongsCollectionDetail,
    playCountMap: Map<String, Int>,
    favoriteUris: Set<String>,
    audioState: AudioPlaybackState,
    isMultiSelectMode: Boolean,
    selectedUris: Set<String>,
    bottomPadding: Dp,
    listState: LazyListState = rememberLazyListState(),
    onBack: () -> Unit,
    onPlaySong: (List<MediaItemModel>, Int, String) -> Unit,
    onShufflePlay: (List<MediaItemModel>, String) -> Unit,
    onAddAllToQueue: (List<MediaItemModel>, String) -> Unit,
    onPlayNextSingle: (MediaItemModel) -> Unit,
    onAddAllToPlaylist: (List<MediaItemModel>) -> Unit,
    onShareAll: (List<MediaItemModel>) -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onMoreClick: (MediaItemModel) -> Unit,
    onOpenAlbum: (AlbumCollection) -> Unit,
    handleBackPress: Boolean = true,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = handleBackPress && !isMultiSelectMode, onBack = onBack)

    val glass = LocalPixashColors.current
    var showCollectionMenu by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalIsListScrolling provides listState.isScrollInProgress) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 6.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier
                .fillMaxSize()
                .testTag("songs_collection_detail")
        ) {
            item(key = "collection_header", contentType = "collection_header") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LiquidGlassIconButton(
                                onClick = onBack,
                                size = 48.dp,
                                modifier = Modifier.testTag("collection_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = glass.textPrimary
                                )
                            }

                            Box {
                                LiquidGlassIconButton(
                                    onClick = { showCollectionMenu = true },
                                    size = 48.dp,
                                    highlighted = showCollectionMenu,
                                    modifier = Modifier.testTag("collection_more_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Collection options",
                                        tint = if (showCollectionMenu) glass.onSelectedContainer else glass.textPrimary
                                    )
                                }

                                DropdownMenu(
                                    expanded = showCollectionMenu,
                                    onDismissRequest = { showCollectionMenu = false },
                                    containerColor = glass.cardColor,
                                    shape = RoundedCornerShape(18.dp)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Play", color = glass.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = glass.folderTintIcon) },
                                        onClick = {
                                            showCollectionMenu = false
                                            if (detail.songs.isNotEmpty()) {
                                                onPlaySong(detail.songs, 0, detail.title)
                                            }
                                        },
                                        modifier = Modifier.testTag("collection_menu_play")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Shuffle", color = glass.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = glass.folderTintIcon) },
                                        onClick = {
                                            showCollectionMenu = false
                                            if (detail.songs.isNotEmpty()) {
                                                onShufflePlay(detail.songs, detail.title)
                                            }
                                        },
                                        modifier = Modifier.testTag("collection_menu_shuffle")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add to queue", color = glass.textPrimary) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = glass.textPrimary) },
                                        onClick = {
                                            showCollectionMenu = false
                                            if (detail.songs.isNotEmpty()) {
                                                onAddAllToQueue(detail.songs, detail.title)
                                            }
                                        },
                                        modifier = Modifier.testTag("collection_menu_add_queue")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Play next (first song)", color = glass.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = glass.textPrimary) },
                                        onClick = {
                                            showCollectionMenu = false
                                            detail.songs.firstOrNull()?.let(onPlayNextSingle)
                                        },
                                        modifier = Modifier.testTag("collection_menu_play_next")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add all to playlist", color = glass.textPrimary) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = glass.textPrimary) },
                                        onClick = {
                                            showCollectionMenu = false
                                            if (detail.songs.isNotEmpty()) {
                                                onAddAllToPlaylist(detail.songs)
                                            }
                                        },
                                        modifier = Modifier.testTag("collection_menu_add_playlist")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share", color = glass.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = glass.textPrimary) },
                                        onClick = {
                                            showCollectionMenu = false
                                            if (detail.songs.isNotEmpty()) {
                                                onShareAll(detail.songs)
                                            }
                                        },
                                        modifier = Modifier.testTag("collection_menu_share")
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (detail.kind == SongCollectionKind.ARTIST) {
                            RoundArtistAvatar(
                                artUri = detail.coverArtUris.firstOrNull(),
                                artistName = detail.title,
                                modifier = Modifier
                                    .size(136.dp)
                                    .shadow(10.dp, RoundedCornerShape(999.dp))
                            )
                        } else {
                            MosaicCoverArtwork(
                                artUris = detail.coverArtUris,
                                contentDescription = detail.title,
                                cornerRadius = 22.dp,
                                modifier = Modifier
                                    .size(164.dp)
                                    .shadow(12.dp, RoundedCornerShape(22.dp))
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))

                        val metaParts = buildList {
                            if (detail.subtitle.isNotBlank()) add(detail.subtitle)
                            if (detail.kind == SongCollectionKind.ALBUM && detail.year > 0) add(detail.year.toString())
                            add("${detail.songs.size} ${if (detail.songs.size == 1) "song" else "songs"}")
                            if (detail.totalDurationMs > 0L) add(formatDuration(detail.totalDurationMs))
                        }
                        Text(
                            text = metaParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(Modifier.height(14.dp))

                        // Play / Shuffle / Add to queue action bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassPill(
                                selected = true,
                                onClick = {
                                    if (detail.songs.isNotEmpty()) {
                                        onPlaySong(detail.songs, 0, detail.title)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("collection_play_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = glass.onSelectedContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Play",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = glass.onSelectedContainer,
                                        maxLines = 1
                                    )
                                }
                            }

                            LiquidGlassPill(
                                selected = false,
                                onClick = {
                                    if (detail.songs.isNotEmpty()) {
                                        onShufflePlay(detail.songs, detail.title)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("collection_shuffle_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = glass.folderTintIcon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Shuffle",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = glass.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }

                            LiquidGlassIconButton(
                                onClick = {
                                    if (detail.songs.isNotEmpty()) {
                                        onAddAllToQueue(detail.songs, detail.title)
                                    }
                                },
                                size = 48.dp,
                                modifier = Modifier.testTag("collection_add_queue_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Add to queue",
                                    tint = glass.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }

            val artistCollection = detail.artistCollection
            if (detail.kind == SongCollectionKind.ARTIST && artistCollection != null) {
                if (artistCollection.topSongs.isNotEmpty()) {
                    item(key = "artist_top_songs_hdr", contentType = "section_header") {
                        Text(
                            text = "Top songs",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    itemsIndexed(
                        items = artistCollection.topSongs,
                        key = { _, song -> "artist_top_${song.uri}" },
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
                            leadingTrackNumber = index + 1,
                            extraBadge = if (plays > 0) "${plays}x" else null,
                            onClick = {
                                if (isMultiSelectMode) onToggleSelect(song.uri)
                                else onPlaySong(artistCollection.topSongs, index, detail.title)
                            },
                            onLongClick = { onToggleSelect(song.uri) },
                            onToggleFavorite = { onToggleFavorite(song) },
                            onMoreClick = { onMoreClick(song) }
                        )
                    }
                }

                if (artistCollection.albums.isNotEmpty()) {
                    item(key = "artist_albums_hdr", contentType = "section_header") {
                        Text(
                            text = "Albums",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    item(key = "artist_albums_row", contentType = "artist_albums_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.blockParentModeSwipe()
                        ) {
                            items(
                                items = artistCollection.albums,
                                key = { it.key },
                                contentType = { "artist_album_card" }
                            ) { album ->
                                LiquidGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    lightweight = true,
                                    onClick = { onOpenAlbum(album) },
                                    modifier = Modifier
                                        .width(136.dp)
                                        .testTag("artist_album_card_${album.name}")
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        MediaArtworkThumb(
                                            uri = album.coverArtUri,
                                            mediaId = album.songs.firstOrNull()?.id ?: 1L,
                                            isVideo = false,
                                            contentDescription = album.name,
                                            cornerRadius = 12.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = album.name,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = glass.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (album.year > 0) "${album.year} • ${album.songs.size} songs" else "${album.songs.size} songs",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "artist_all_songs_hdr", contentType = "section_header") {
                    Text(
                        text = "All songs (${detail.songs.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }
            }

            itemsIndexed(
                items = detail.songs,
                key = { idx, song -> "${detail.id}_${idx}_${song.uri}" },
                contentType = { _, _ -> "audio_row" }
            ) { index, song ->
                val plays = playCountMap[song.uri] ?: 0
                val trackNum = if (detail.kind == SongCollectionKind.ALBUM) {
                    if (song.trackNumber > 0) song.trackNumber else index + 1
                } else null

                MediaItemRowCard(
                    item = song,
                    isCurrentlyPlaying = audioState.currentItem?.uri == song.uri,
                    isPlayingNow = audioState.isPlaying && audioState.currentItem?.uri == song.uri,
                    isFavorite = song.uri in favoriteUris,
                    isMultiSelectMode = isMultiSelectMode,
                    isSelected = song.uri in selectedUris,
                    leadingTrackNumber = trackNum,
                    extraBadge = if (plays > 0) "${plays}x" else null,
                    onClick = {
                        if (isMultiSelectMode) onToggleSelect(song.uri)
                        else onPlaySong(detail.songs, index, detail.title)
                    },
                    onLongClick = { onToggleSelect(song.uri) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onMoreClick = { onMoreClick(song) }
                )
            }
        }
    }
}
