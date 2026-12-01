package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.data.model.MediaItemModel
import com.example.ui.components.LiquidGlassBottomSheet
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MediaArtworkThumb
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.theme.LocalPixashColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistEntity?,
    items: List<MediaItemModel>,
    allLibraryMedia: List<MediaItemModel>,
    onBack: () -> Unit,
    onPlayAudioList: (List<MediaItemModel>, Int) -> Unit,
    onPlayVideo: (MediaItemModel) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onAddItem: (MediaItemModel) -> Unit,
    onRemoveItem: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalPixashColors.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAddItemsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassIconButton(
                onClick = onBack,
                size = 40.dp,
                modifier = Modifier.testTag("playlist_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = glass.textPrimary
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist?.name ?: "Playlist",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${items.size} ${if (items.size == 1) "item" else "items"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LiquidGlassIconButton(onClick = { showAddItemsSheet = true }, size = 40.dp) {
                Icon(Icons.Rounded.Add, contentDescription = "Add media", tint = glass.textPrimary)
            }
            Spacer(modifier = Modifier.width(6.dp))
            LiquidGlassIconButton(onClick = { showRenameDialog = true }, size = 40.dp) {
                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.rename_playlist), tint = glass.textPrimary)
            }
            Spacer(modifier = Modifier.width(6.dp))
            LiquidGlassIconButton(
                onClick = {
                    onDeletePlaylist()
                    onBack()
                },
                size = 40.dp
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete_playlist), tint = glass.secondaryAccentGlow)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val audioItems = items.filter { !it.isVideo }
        if (audioItems.isNotEmpty()) {
            LiquidGlassPill(
                selected = true,
                onClick = { onPlayAudioList(audioItems, 0) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("playlist_play_all_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = glass.onSelectedContainer)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.play_all), color = glass.onSelectedContainer)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    onClick = { showAddItemsSheet = true }
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Playlist is empty",
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap + to add songs or videos from your library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, it -> it.uri },
                    contentType = { _, it -> if (it.isVideo) "playlist_video_item" else "playlist_audio_item" }
                ) { _, item ->
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        onClick = {
                            if (item.isVideo) {
                                onPlayVideo(item)
                            } else {
                                val idx = audioItems.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                                onPlayAudioList(audioItems, idx)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MediaArtworkThumb(
                                uri = item.albumArtUri,
                                mediaId = item.id,
                                isVideo = item.isVideo,
                                contentDescription = item.title,
                                modifier = Modifier.width(50.dp).height(50.dp),
                                cornerRadius = 12.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onRemoveItem(item.uri) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.remove_from_playlist),
                                    tint = glass.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog && playlist != null) {
        PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            initialName = playlist.name,
            confirmLabel = stringResource(R.string.save),
            onConfirm = onRenamePlaylist,
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showAddItemsSheet) {
        val existingUris = items.map { it.uri }.toSet()
        val candidates = allLibraryMedia.filter { it.uri !in existingUris }
        LiquidGlassBottomSheet(
            onDismissRequest = { showAddItemsSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Add Media to Playlist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (candidates.isEmpty()) {
                    Text(
                        text = "All scanned media items are already in this playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(360.dp)) {
                        items(
                            items = candidates,
                            key = { it.uri },
                            contentType = { "playlist_candidate_row" }
                        ) { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddItem(candidate)
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${if (candidate.isVideo) "Video" else "Audio"} • ${candidate.artist}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.Add, contentDescription = "Add", tint = glass.accentGlow)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
