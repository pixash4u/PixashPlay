package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.data.local.TelegramPlayedItemEntity
import com.example.data.model.TelegramPlayedSortOption
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.telegram.formatTelegramDate
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashCyan
import com.example.ui.theme.PixashMagenta
import java.io.File

@Composable
fun TelegramVirtualFolderCard(
    title: String,
    itemCount: Int,
    isVideo: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(24.dp),
        lightweight = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PixashCyan.copy(alpha = 0.16f))
                    .border(0.75.dp, PixashCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                    contentDescription = title,
                    tint = PixashCyan,
                    modifier = Modifier.size(24.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(glass.cardColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        tint = PixashCyan,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(PixashCyan.copy(alpha = 0.18f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "TELEGRAM",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PixashCyan,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (itemCount > 0) {
                        "$itemCount ${if (itemCount == 1) "item" else "items"} • Stream from Telegram"
                    } else {
                        "Auto-added when you play Telegram ${if (isVideo) "videos" else "songs"}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

@Composable
fun TelegramPlayedListView(
    title: String,
    isVideo: Boolean,
    items: List<TelegramPlayedItemEntity>,
    totalCount: Int,
    sortOption: TelegramPlayedSortOption,
    selectedChannelId: Long?,
    channels: List<Pair<Long, String>>,
    favoriteUris: Set<String>,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSelectSort: (TelegramPlayedSortOption) -> Unit,
    onSelectChannelFilter: (Long?) -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlayItem: (TelegramPlayedItemEntity, List<TelegramPlayedItemEntity>) -> Unit,
    onToggleFavorite: (TelegramPlayedItemEntity) -> Unit,
    onAddToPlaylist: (TelegramPlayedItemEntity) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    var showClearConfirm by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Back
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tg_played_list_back")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = glass.folderTintIcon
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${items.size} of $totalCount • Stream references only (0 MB stored)",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (totalCount > 0) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tg_played_clear_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear list",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Sort chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelegramPlayedSortOption.entries.forEach { option ->
                    val selected = sortOption == option
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onSelectSort(option) },
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("tg_played_sort_${option.name.lowercase()}")
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }

            // Channel filter chips
            if (channels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPill(
                        selected = selectedChannelId == null,
                        onClick = { onSelectChannelFilter(null) },
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("tg_played_channel_all")
                    ) {
                        Text(
                            text = "All channels",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedChannelId == null) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                    channels.forEach { (chatId, channelName) ->
                        val selected = selectedChannelId == chatId
                        LiquidGlassPill(
                            selected = selected,
                            onClick = { onSelectChannelFilter(if (selected) null else chatId) },
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("tg_played_channel_$chatId")
                        ) {
                            Text(
                                text = channelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }

            if (items.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPill(
                        selected = true,
                        onClick = { onPlayAll(false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("tg_played_play_all_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Play All",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.onSelectedContainer
                            )
                        }
                    }
                    LiquidGlassPill(
                        selected = false,
                        onClick = { onPlayAll(true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("tg_played_shuffle_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = glass.folderTintIcon,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Shuffle",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.textPrimary
                            )
                        }
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = bottomPadding),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassSurface(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = PixashCyan,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            text = if (isVideo) "No Telegram videos played yet" else "No Telegram songs played yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Play any ${if (isVideo) "video" else "audio"} from Telegram and a lightweight stream link is saved here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(
                    items = items,
                    key = { it.messageKey },
                    contentType = { "tg_played_row" }
                ) { item ->
                    val basePrefix = "tg://${item.chatId}/${item.messageId}"
                    val isFav = favoriteUris.any {
                        it == basePrefix || it.startsWith("$basePrefix?")
                    }
                    TelegramPlayedItemRowCard(
                        item = item,
                        isFavorite = isFav,
                        onClick = { onPlayItem(item, items) },
                        onToggleFavorite = { onToggleFavorite(item) },
                        onAddToPlaylist = { onAddToPlaylist(item) },
                        onRemove = { onRemoveItem(item.messageKey) }
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        LiquidGlassDialog(onDismissRequest = { showClearConfirm = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Clear $title?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = "This removes all saved Telegram stream links from this list. It will not affect Telegram messages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text("Cancel", color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            showClearConfirm = false
                            onClearAll()
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("tg_played_clear_confirm_button")
                    ) {
                        Text(
                            text = "Clear All",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramPlayedItemRowCard(
    item: TelegramPlayedItemEntity,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: () -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val durationMs = item.durationSec.toLong() * 1000L
    val resumeFraction = if (durationMs > 0L && item.lastPositionMs > 2000L) {
        (item.lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        lightweight = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tg_played_item_${item.messageKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.folderTintBg)
                    .border(0.75.dp, glass.dividerColor, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                val thumbPath = item.thumbnailPath
                val hasDiskThumb = remember(thumbPath) { !thumbPath.isNullOrBlank() && File(thumbPath).exists() }
                if (hasDiskThumb) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(thumbPath!!))
                            .size(160, 160)
                            .scale(Scale.FILL)
                            .crossfade(false)
                            .build(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val miniBmp = remember(item.miniThumbnailBase64) {
                        item.miniThumbnailBase64?.let { b64 ->
                            runCatching {
                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }.getOrNull()
                        }
                    }
                    if (miniBmp != null) {
                        Image(
                            bitmap = miniBmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                            contentDescription = item.title,
                            tint = PixashCyan,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                if (item.durationSec > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                if (resumeFraction > 0.01f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(resumeFraction)
                                .height(3.dp)
                                .background(PixashCyan)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title.ifBlank { item.fileName },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PixashCyan.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "TG",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PixashCyan,
                            maxLines = 1
                        )
                    }
                    val metaParts = buildList {
                        if (item.channelTitle.isNotBlank()) add(item.channelTitle)
                        if (item.sizeBytes > 0L) add(formatFileSize(item.sizeBytes))
                        if (item.lastPositionMs > 2000L) add("Resume ${formatDuration(item.lastPositionMs)}")
                        else if (item.dateSec > 0L) add(formatTelegramDate(item.dateSec))
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) PixashMagenta else glass.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tg_played_more_${item.messageKey}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = glass.textSecondary
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = glass.cardColor,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Play", color = glass.textPrimary) },
                        leadingIcon = {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = glass.folderTintIcon)
                        },
                        onClick = {
                            showMenu = false
                            onClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to playlist", color = glass.textPrimary) },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = glass.textPrimary)
                        },
                        onClick = {
                            showMenu = false
                            onAddToPlaylist()
                        }
                    )
                    HorizontalDivider(color = glass.dividerColor)
                    DropdownMenuItem(
                        text = { Text("Remove from list", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            showMenu = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}
