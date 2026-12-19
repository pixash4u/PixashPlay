package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistSummary
import com.example.data.model.MediaItemModel
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.repository.MediaDetailsInfo
import com.example.playback.SleepTimerOption
import com.example.ui.theme.LocalPixashColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortBottomSheet(
    currentOption: SortOption,
    currentOrder: SortOrder,
    onSelect: (SortOption, SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.sort_by),
                style = MaterialTheme.typography.headlineSmall,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassPill(
                    selected = currentOrder == SortOrder.ASC,
                    onClick = { onSelect(currentOption, SortOrder.ASC) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = if (currentOrder == SortOrder.ASC) glass.onSelectedContainer else glass.textPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sort_ascending),
                            color = if (currentOrder == SortOrder.ASC) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
                LiquidGlassPill(
                    selected = currentOrder == SortOrder.DESC,
                    onClick = { onSelect(currentOption, SortOrder.DESC) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = if (currentOrder == SortOrder.DESC) glass.onSelectedContainer else glass.textPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sort_descending),
                            color = if (currentOrder == SortOrder.DESC) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val options = listOf(
                SortOption.NAME to stringResource(R.string.sort_name),
                SortOption.DATE to stringResource(R.string.sort_date),
                SortOption.YEAR to stringResource(R.string.sort_year),
                SortOption.DURATION to stringResource(R.string.sort_duration),
                SortOption.RECENTLY_PLAYED to stringResource(R.string.sort_recently_played),
                SortOption.SIZE to stringResource(R.string.sort_size)
            )
            options.forEach { (option, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(option, currentOrder)
                            onDismiss()
                        }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (option == currentOption) glass.accentGlow else glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (option == currentOption) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = glass.accentGlow
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaItemOptionsSheet(
    item: MediaItemModel,
    isFavorite: Boolean,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditInfo: () -> Unit,
    onRenameFile: () -> Unit,
    onChangeArtwork: () -> Unit,
    onTrimAudio: () -> Unit,
    onSetAsRingtone: () -> Unit,
    onShare: () -> Unit,
    onShowDetails: () -> Unit,
    onDelete: () -> Unit,
    isWatchLater: Boolean = false,
    onToggleWatchLater: () -> Unit = {},
    dontFetchTmdb: Boolean = false,
    displayTitleOverride: String? = null,
    onSetVideoClassification: () -> Unit = {},
    onEditVideoTitleOverride: () -> Unit = {},
    onFixTmdbMatch: () -> Unit = {},
    onToggleDontFetchTmdb: () -> Unit = {},
    onMakePrivate: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val headerTitle = displayTitleOverride?.takeIf { it.isNotBlank() } ?: item.title
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaArtworkThumb(
                    uri = item.albumArtUri,
                    mediaId = item.id,
                    isVideo = item.isVideo,
                    contentDescription = headerTitle,
                    modifier = Modifier.size(46.dp),
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.artist} • ${item.formatLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = glass.glassOpaqueBorder.copy(alpha = 0.4f))

            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = stringResource(R.string.menu_play_next),
                tint = glass.textPrimary,
                testTag = "sheet_play_next",
                onClick = {
                    onDismiss()
                    onPlayNext()
                }
            )
            SheetActionRow(
                icon = Icons.Rounded.QueueMusic,
                label = stringResource(R.string.menu_add_to_queue),
                tint = glass.textPrimary,
                testTag = "sheet_add_to_queue",
                onClick = {
                    onDismiss()
                    onAddToQueue()
                }
            )

            SheetActionRow(
                icon = Icons.Rounded.PlaylistAdd,
                label = stringResource(R.string.add_to_playlist),
                tint = glass.textPrimary,
                testTag = "sheet_add_to_playlist",
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                }
            )
            SheetActionRow(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                label = if (isFavorite) {
                    stringResource(R.string.menu_remove_favorite)
                } else {
                    stringResource(R.string.menu_add_favorite)
                },
                tint = if (isFavorite) glass.secondaryAccentGlow else glass.textPrimary,
                testTag = "sheet_toggle_favorite",
                onClick = {
                    onToggleFavorite()
                    onDismiss()
                }
            )

            if (item.isVideo) {
                SheetActionRow(
                    icon = if (isWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isWatchLater) {
                        stringResource(R.string.menu_remove_watch_later)
                    } else {
                        stringResource(R.string.menu_add_watch_later)
                    },
                    tint = if (isWatchLater) glass.accentGlow else glass.textPrimary,
                    testTag = "sheet_toggle_watch_later",
                    onClick = {
                        onToggleWatchLater()
                        onDismiss()
                    }
                )
            }

            if (!item.isVideo) {
                SheetActionRow(
                    icon = Icons.Rounded.Edit,
                    label = stringResource(R.string.menu_edit_info),
                    tint = glass.textPrimary,
                    testTag = "sheet_edit_info",
                    onClick = {
                        onDismiss()
                        onEditInfo()
                    }
                )
            }

            SheetActionRow(
                icon = Icons.Rounded.DriveFileRenameOutline,
                label = stringResource(R.string.menu_rename_file),
                tint = glass.textPrimary,
                testTag = "sheet_rename_file",
                onClick = {
                    onDismiss()
                    onRenameFile()
                }
            )

            SheetActionRow(
                icon = Icons.Rounded.Image,
                label = stringResource(R.string.menu_change_artwork),
                tint = glass.textPrimary,
                testTag = "sheet_change_artwork",
                onClick = {
                    onDismiss()
                    onChangeArtwork()
                }
            )

            if (onMakePrivate != null) {
                SheetActionRow(
                    icon = Icons.Rounded.Lock,
                    label = "Make private",
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = "sheet_make_private",
                    onClick = {
                        onDismiss()
                        onMakePrivate()
                    }
                )
            }

            if (item.isVideo) {
                SheetActionRow(
                    icon = Icons.Rounded.Title,
                    label = stringResource(R.string.menu_video_title_override),
                    tint = glass.textPrimary,
                    testTag = "sheet_video_title_override",
                    onClick = {
                        onDismiss()
                        onEditVideoTitleOverride()
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Category,
                    label = stringResource(R.string.menu_set_video_type),
                    tint = glass.textPrimary,
                    testTag = "sheet_set_video_type",
                    onClick = {
                        onDismiss()
                        onSetVideoClassification()
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.Search,
                    label = stringResource(R.string.menu_fix_tmdb_match),
                    tint = glass.textPrimary,
                    testTag = "sheet_fix_tmdb_match",
                    onClick = {
                        onDismiss()
                        onFixTmdbMatch()
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.CloudOff,
                    label = if (dontFetchTmdb) {
                        stringResource(R.string.menu_allow_tmdb_fetch)
                    } else {
                        stringResource(R.string.menu_dont_fetch_tmdb)
                    },
                    tint = glass.textPrimary,
                    testTag = "sheet_toggle_dont_fetch_tmdb",
                    onClick = {
                        onToggleDontFetchTmdb()
                        onDismiss()
                    }
                )
            }

            if (!item.isVideo) {
                SheetActionRow(
                    icon = Icons.Rounded.ContentCut,
                    label = stringResource(R.string.menu_trim_audio),
                    tint = glass.textPrimary,
                    testTag = "sheet_trim_audio",
                    onClick = {
                        onDismiss()
                        onTrimAudio()
                    }
                )
                SheetActionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    label = stringResource(R.string.menu_set_ringtone),
                    tint = glass.textPrimary,
                    testTag = "sheet_set_ringtone",
                    onClick = {
                        onDismiss()
                        onSetAsRingtone()
                    }
                )
            }

            SheetActionRow(
                icon = Icons.Rounded.Share,
                label = stringResource(R.string.menu_share),
                tint = glass.textPrimary,
                testTag = "sheet_share",
                onClick = {
                    onDismiss()
                    onShare()
                }
            )
            SheetActionRow(
                icon = Icons.Rounded.Info,
                label = stringResource(
                    if (item.isVideo) R.string.menu_video_details else R.string.menu_track_details
                ),
                tint = glass.textPrimary,
                testTag = "sheet_details",
                onClick = {
                    onDismiss()
                    onShowDetails()
                }
            )
            SheetActionRow(
                icon = Icons.Rounded.Delete,
                label = stringResource(R.string.menu_delete),
                tint = MaterialTheme.colorScheme.error,
                testTag = "sheet_delete",
                onClick = {
                    onDismiss()
                    onDelete()
                }
            )
            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    playlists: List<PlaylistSummary>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.add_to_playlist),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onCreateNewPlaylist) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.create_playlist))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (playlists.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_playlists_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn {
                    items(
                        items = playlists,
                        key = { it.id },
                        contentType = { "playlist_picker_row" }
                    ) { pl ->
                        SheetActionRow(
                            icon = Icons.Rounded.QueueMusic,
                            label = "${pl.name} (${pl.itemCount})",
                            tint = glass.textPrimary,
                            onClick = {
                                onSelectPlaylist(pl.id)
                                onDismiss()
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun PlaylistNameDialog(
    title: String,
    initialName: String = "",
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = glass.textPrimary
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.playlist_name_hint)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                val canSave = name.isNotBlank()
                LiquidGlassPill(
                    selected = canSave,
                    onClick = {
                        if (canSave) {
                            onConfirm(name.trim())
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("playlist_confirm_button")
                ) {
                    Text(
                        text = confirmLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (canSave) glass.onSelectedContainer else glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistOptionsSheet(
    playlist: PlaylistSummary,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(Modifier.height(10.dp))
            SheetActionRow(
                icon = Icons.Rounded.Edit,
                label = stringResource(R.string.rename_playlist),
                tint = glass.textPrimary,
                onClick = {
                    onDismiss()
                    onRename()
                }
            )
            SheetActionRow(
                icon = Icons.Rounded.Delete,
                label = stringResource(R.string.delete_playlist),
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    onDismiss()
                    onDelete()
                }
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun MediaDetailsDialog(
    item: MediaItemModel,
    details: MediaDetailsInfo?,
    decoderLabel: String = "",
    aspectRatioLabel: String = "",
    audioTracksSummary: String = "",
    subtitleTracksSummary: String = "",
    queuePositionLabel: String = "",
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val resolvedFormat = details?.format ?: item.formatLabel
    val resolvedSize = details?.sizeBytes ?: item.sizeBytes
    val resolvedDuration = details?.durationMs ?: item.durationMs
    val resolvedPath = details?.filePath?.ifBlank { item.uri } ?: item.filePath.ifBlank { item.uri }
    val bitrateText = details?.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: "Unknown"

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Container / Format", "$resolvedFormat (${details?.mimeType ?: item.mimeType})")
                if (item.isVideo) {
                    val vCodec = details?.videoCodec.orEmpty().ifBlank { "Hardware / Standard" }
                    DetailRow("Video Codec", vCodec)
                    val w = details?.width ?: item.width
                    val h = details?.height ?: item.height
                    if (w > 0 && h > 0) DetailRow("Resolution", "$w × $h")
                    if (aspectRatioLabel.isNotBlank()) {
                        DetailRow("Aspect Ratio", aspectRatioLabel)
                    }
                    val fps = details?.frameRate ?: 0f
                    if (fps > 0f) {
                        DetailRow("Frame Rate", String.format(java.util.Locale.US, "%.2f fps", fps))
                    }
                    DetailRow("Bitrate", bitrateText)
                    if (decoderLabel.isNotBlank()) {
                        DetailRow("Decoder", decoderLabel)
                    }
                    val audioParts = buildList {
                        details?.audioCodec?.takeIf { it.isNotBlank() }?.let { add(it) }
                        details?.audioChannels?.takeIf { it > 0 }?.let { ch ->
                            add(if (ch == 1) "Mono (1ch)" else if (ch == 2) "Stereo (2ch)" else "${ch}ch")
                        }
                        details?.sampleRateHz?.takeIf { it > 0 }?.let { add("$it Hz") }
                        details?.audioLanguage?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                    val resolvedAudioText = audioTracksSummary.ifBlank { audioParts.joinToString(" • ") }
                    if (resolvedAudioText.isNotBlank()) {
                        DetailRow("Audio Tracks", resolvedAudioText)
                    }
                    if (subtitleTracksSummary.isNotBlank()) {
                        DetailRow("Subtitles", subtitleTracksSummary)
                    }
                    if (queuePositionLabel.isNotBlank()) {
                        DetailRow("Queue", queuePositionLabel)
                    }
                } else {
                    if (!details?.audioCodec.isNullOrBlank()) {
                        DetailRow("Codec", details!!.audioCodec)
                    }
                    DetailRow("Bitrate", bitrateText)
                    if ((details?.sampleRateHz ?: 0) > 0) {
                        DetailRow("Sample Rate", "${details!!.sampleRateHz} Hz")
                    }
                    if ((details?.audioChannels ?: 0) > 0) {
                        DetailRow("Channels", "${details!!.audioChannels} ch")
                    }
                    DetailRow("Artist", details?.artist ?: item.artist)
                    DetailRow("Album", details?.album ?: item.album)
                    val genre = details?.genre?.ifBlank { item.genre } ?: item.genre
                    if (genre.isNotBlank()) DetailRow("Genre", genre)
                    val year = details?.year ?: item.year
                    if (year > 0) DetailRow("Year", year.toString())
                }
                DetailRow("Duration", formatDuration(resolvedDuration))
                if (resolvedSize > 0L) {
                    DetailRow("Size", formatFileSize(resolvedSize))
                }
                DetailRow("Path", resolvedPath)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LiquidGlassPill(
                    selected = true,
                    onClick = onDismiss,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(
                        text = "Close",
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
private fun DetailRow(label: String, value: String) {
    val glass = LocalPixashColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.accentGlow
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String = "",
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun SleepTimerDialog(
    current: SleepTimerOption,
    remainingSeconds: Int,
    currentTotalMinutes: Int,
    onSelectMinutes: (Int) -> Unit,
    onSelectOption: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val initialMinutes = when {
        currentTotalMinutes > 0 -> currentTotalMinutes
        current.minutes > 0 -> current.minutes
        else -> 15
    }
    var selectedMinutes by remember { mutableIntStateOf(initialMinutes) }
    var minutesInput by remember { mutableStateOf(initialMinutes.toString()) }
    var endOfTrackSelected by remember { mutableStateOf(current == SleepTimerOption.END_OF_TRACK) }

    val parsedInputMinutes = minutesInput.toIntOrNull()?.takeIf { it in 1..180 }
    val canStart = endOfTrackSelected || parsedInputMinutes != null

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("sleep_timer_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = glass.accentGlow
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.sleep_timer),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.sleep_timer_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            if (remainingSeconds > 0 || current == SleepTimerOption.END_OF_TRACK) {
                Spacer(modifier = Modifier.height(10.dp))
                val activeStatus = if (current == SleepTimerOption.END_OF_TRACK) {
                    "Active: Pausing & closing at end of track"
                } else {
                    "Active: Closing in ${remainingSeconds / 60}m ${remainingSeconds % 60}s"
                }
                Text(
                    text = activeStatus,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.accentGlow
                )
            }

                Spacer(modifier = Modifier.height(14.dp))

                // Quick duration presets (Row 1: 5m, 10m, 15m, 30m)
                val row1Presets = listOf(5, 10, 15, 30)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row1Presets.forEach { mins ->
                        val chipSelected = !endOfTrackSelected && parsedInputMinutes == mins
                        LiquidGlassPill(
                            selected = chipSelected,
                            onClick = {
                                endOfTrackSelected = false
                                selectedMinutes = mins
                                minutesInput = mins.toString()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("sleep_preset_$mins")
                        ) {
                            Text(
                                text = "${mins}m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (chipSelected) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Row 2: 45m, 60m, 90m, End of Track
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(45, 60, 90).forEach { mins ->
                        val chipSelected = !endOfTrackSelected && parsedInputMinutes == mins
                        LiquidGlassPill(
                            selected = chipSelected,
                            onClick = {
                                endOfTrackSelected = false
                                selectedMinutes = mins
                                minutesInput = mins.toString()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("sleep_preset_$mins")
                        ) {
                            Text(
                                text = "${mins}m",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (chipSelected) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }

                    LiquidGlassPill(
                        selected = endOfTrackSelected,
                        onClick = { endOfTrackSelected = true },
                        modifier = Modifier
                            .weight(1.3f)
                            .minimumInteractiveComponentSize()
                            .height(40.dp)
                            .testTag("sleep_end_of_track_button")
                    ) {
                        Text(
                            text = "Track End",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (endOfTrackSelected) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = { raw ->
                        val filtered = raw.filter(Char::isDigit).take(3)
                        minutesInput = filtered
                        endOfTrackSelected = false
                        filtered.toIntOrNull()?.let { valInt ->
                            if (valInt > 0) {
                                selectedMinutes = valInt.coerceIn(1, 180)
                            }
                        }
                    },
                    singleLine = true,
                    label = { Text(stringResource(R.string.sleep_timer_custom_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sleep_custom_minutes_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

            LiquidGlassSlider(
                value = selectedMinutes.coerceIn(1, 120).toFloat(),
                onValueChange = { value ->
                    val mins = value.toInt().coerceIn(1, 120)
                    selectedMinutes = mins
                    minutesInput = mins.toString()
                    endOfTrackSelected = false
                },
                valueRange = 1f..120f,
                accentColor = glass.secondaryAccentGlow
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (current != SleepTimerOption.OFF) {
                    TextButton(
                        onClick = {
                            onSelectOption(SleepTimerOption.OFF)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("sleep_turn_off_button")
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_timer_turn_off),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = glass.textSecondary
                        )
                    }

                    LiquidGlassPill(
                        selected = canStart,
                        onClick = {
                            if (endOfTrackSelected) {
                                onSelectOption(SleepTimerOption.END_OF_TRACK)
                                onDismiss()
                            } else if (parsedInputMinutes != null) {
                                onSelectMinutes(parsedInputMinutes)
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("sleep_start_button")
                    ) {
                        Text(
                            text = if (endOfTrackSelected) {
                                stringResource(R.string.sleep_timer_end_track)
                            } else {
                                val minsLabel = parsedInputMinutes ?: selectedMinutes
                                "${stringResource(R.string.sleep_timer_start)} (${minsLabel}m)"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canStart) glass.onSelectedContainer else glass.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
