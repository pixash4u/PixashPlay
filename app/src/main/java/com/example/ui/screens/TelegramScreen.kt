package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.R
import com.example.data.local.TelegramPlayedItemEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.TabScrollPosition
import com.example.data.model.TelegramPlayedSortOption
import com.example.data.model.formatFileSize
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramDownloadStatus
import com.example.ui.components.LiquidGlassDialog
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.TelegramPlayedListView
import com.example.ui.components.TelegramVirtualFolderCard
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashCyan
import com.example.ui.theme.PixashElectricBlue
import com.example.ui.viewmodel.TelegramChannelDisplayItem
import com.example.ui.viewmodel.TelegramMediaDetails
import com.example.ui.viewmodel.TelegramMediaDisplayItem
import com.example.ui.viewmodel.TelegramUiState
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.File

private sealed interface PendingTelegramDownloadConfirm {
    data class Single(val messageKey: String, val title: String, val sizeBytes: Long) : PendingTelegramDownloadConfirm
    data class Multi(val count: Int, val totalBytes: Long) : PendingTelegramDownloadConfirm
}

@Composable
fun TelegramScreen(
    uiState: TelegramUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryConnect: () -> Unit,
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onLogOut: () -> Unit,
    onSelectChannel: (Long?) -> Unit,
    onTogglePinChannel: (Long) -> Unit,
    onToggleFoldersView: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSort: (SortOption, SortOrder) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (List<MediaItemModel>, Int) -> Unit,
    onDismissError: () -> Unit,
    onToggleDownloadsView: () -> Unit = {},
    onToggleSelectItem: (String) -> Unit = {},
    onSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onDownloadItem: (String) -> Unit = {},
    onDownloadSelected: () -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onRemoveDownload: (String) -> Unit = {},
    onSaveToDevice: (String) -> Unit = {},
    onPlayNext: (TelegramMediaDisplayItem) -> Unit = {},
    onAddToQueue: (TelegramMediaDisplayItem) -> Unit = {},
    onAddToPlaylist: (TelegramMediaDisplayItem) -> Unit = {},
    onToggleFavorite: (TelegramMediaDisplayItem) -> Unit = {},
    onShareLink: (TelegramMediaDisplayItem) -> Unit = {},
    onShowDetails: (TelegramMediaDisplayItem) -> Unit = {},
    onDismissDetails: () -> Unit = {},
    onOpenInTelegram: (TelegramMediaDisplayItem) -> Unit = {},
    onPlayAll: () -> Unit = {},
    onShuffleAll: () -> Unit = {},
    embeddedInTab: Boolean = false,
    bottomContentPadding: Dp = 24.dp,
    channelsScrollPosition: TabScrollPosition = TabScrollPosition(),
    mediaScrollPosition: TabScrollPosition = TabScrollPosition(),
    onSaveChannelsScroll: (Int, Int) -> Unit = { _, _ -> },
    onSaveMediaScroll: (Int, Int) -> Unit = { _, _ -> },
    playedSongs: List<TelegramPlayedItemEntity> = emptyList(),
    playedVideos: List<TelegramPlayedItemEntity> = emptyList(),
    playedSongsTotalCount: Int = 0,
    playedVideosTotalCount: Int = 0,
    playedSongsSort: TelegramPlayedSortOption = TelegramPlayedSortOption.LAST_PLAYED,
    playedVideosSort: TelegramPlayedSortOption = TelegramPlayedSortOption.LAST_PLAYED,
    playedSongsChannelFilter: Long? = null,
    playedVideosChannelFilter: Long? = null,
    playedChannelsSongs: List<Pair<Long, String>> = emptyList(),
    playedChannelsVideos: List<Pair<Long, String>> = emptyList(),
    onOpenPlayedList: (Boolean?) -> Unit = {},
    onPlayPlayedItem: (TelegramPlayedItemEntity, List<TelegramPlayedItemEntity>) -> Unit = { _, _ -> },
    onPlayAllPlayedList: (Boolean, Boolean) -> Unit = { _, _ -> },
    onToggleFavoritePlayedItem: (TelegramPlayedItemEntity) -> Unit = {},
    onAddPlayedItemToPlaylist: (TelegramPlayedItemEntity) -> Unit = {},
    onRemovePlayedItem: (String) -> Unit = {},
    onClearPlayedList: (Boolean) -> Unit = {},
    onSelectPlayedSort: (Boolean, TelegramPlayedSortOption) -> Unit = { _, _ -> },
    onSelectPlayedChannel: (Boolean, Long?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current

    BackHandler(
        enabled = !embeddedInTab ||
            uiState.selectedMessageKeys.isNotEmpty() ||
            uiState.activePlayedListIsVideo != null ||
            uiState.isDownloadsView ||
            uiState.selectedChatId != null
    ) {
        when {
            uiState.selectedMessageKeys.isNotEmpty() -> onClearSelection()
            uiState.activePlayedListIsVideo != null -> onOpenPlayedList(null)
            uiState.isDownloadsView -> onToggleDownloadsView()
            uiState.selectedChatId != null -> onSelectChannel(null)
            !embeddedInTab -> onBack()
        }
    }

    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var pendingDownloadConfirm by remember { mutableStateOf<PendingTelegramDownloadConfirm?>(null) }

    val hasCachedLibrary = uiState.channels.isNotEmpty() || uiState.mediaItems.isNotEmpty()
    val showLibraryBody = when (uiState.authState) {
        is TelegramAuthState.Ready -> true
        is TelegramAuthState.Connecting,
        is TelegramAuthState.Idle -> hasCachedLibrary
        else -> false
    }
    val inSelectionMode = uiState.selectedMessageKeys.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (embeddedInTab) {
                    Modifier
                } else {
                    Modifier
                        .background(glass.backgroundTop)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                }
            )
    ) {
        // Header bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 900.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp, vertical = if (embeddedInTab) 4.dp else 10.dp)
        ) {
            if (inSelectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassIconButton(
                        onClick = onClearSelection,
                        size = 48.dp,
                        modifier = Modifier.testTag("telegram_clear_selection_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear selection",
                            tint = glass.textPrimary
                        )
                    }
                    Text(
                        text = "${uiState.selectedMessageKeys.size} selected",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassIconButton(
                        onClick = onSelectAll,
                        size = 48.dp,
                        modifier = Modifier.testTag("telegram_select_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = "Select all",
                            tint = glass.textPrimary
                        )
                    }
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            val selectedItems = uiState.mediaItems.filter { it.messageKey in uiState.selectedMessageKeys }
                            val totalBytes = selectedItems.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                            pendingDownloadConfirm = PendingTelegramDownloadConfirm.Multi(
                                count = uiState.selectedMessageKeys.size,
                                totalBytes = totalBytes
                            )
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("telegram_download_selected_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Download",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.onSelectedContainer
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!embeddedInTab || uiState.activePlayedListIsVideo != null || uiState.isDownloadsView || uiState.selectedChatId != null) {
                        LiquidGlassIconButton(
                            onClick = {
                                when {
                                    uiState.activePlayedListIsVideo != null -> onOpenPlayedList(null)
                                    uiState.isDownloadsView -> onToggleDownloadsView()
                                    uiState.selectedChatId != null -> onSelectChannel(null)
                                    else -> onBack()
                                }
                            },
                            size = if (embeddedInTab) 42.dp else 48.dp,
                            modifier = Modifier.testTag("telegram_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = glass.textPrimary
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val playedListFlag = uiState.activePlayedListIsVideo
                        val headerTitle = when {
                            playedListFlag == true -> "My list: Videos"
                            playedListFlag == false -> "My list: Songs"
                            uiState.isDownloadsView -> "Telegram Downloads"
                            uiState.selectedChatId != null -> uiState.selectedChannelTitle ?: "Channel"
                            else -> stringResource(R.string.telegram_title)
                        }
                        val headerSubtitle = when {
                            playedListFlag == true -> "$playedVideosTotalCount saved stream link(s)"
                            playedListFlag == false -> "$playedSongsTotalCount saved stream link(s)"
                            uiState.isDownloadsView -> "${uiState.downloadsItems.size} offline & active file(s)"
                            else -> when (val auth = uiState.authState) {
                                is TelegramAuthState.NeedsApiCredentials -> "API setup required"
                                is TelegramAuthState.WaitPhoneNumber -> "Sign in with phone"
                                is TelegramAuthState.WaitCode -> "Enter verification code"
                                is TelegramAuthState.WaitPassword -> "Two-step verification"
                                is TelegramAuthState.LoggingOut -> "Logging out…"
                                is TelegramAuthState.Ready -> {
                                    val namePart = auth.displayName.takeIf { it.isNotBlank() } ?: "Connected"
                                    if (uiState.selectedChatId != null) {
                                        "${uiState.mediaItems.size} media files"
                                    } else if (uiState.isFoldersView) {
                                        "$namePart • ${uiState.channels.size} folders"
                                    } else {
                                        "$namePart • ${uiState.mediaItems.size} files"
                                    }
                                }
                                else -> if (hasCachedLibrary) "Cached offline library" else "Connecting…"
                            }
                        }
                        if (!embeddedInTab || playedListFlag != null || uiState.isDownloadsView || uiState.selectedChatId != null) {
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (showLibraryBody || uiState.downloadsItems.isNotEmpty() || uiState.isDownloadsView) {
                        Box {
                            LiquidGlassIconButton(
                                onClick = onToggleDownloadsView,
                                size = if (embeddedInTab) 42.dp else 48.dp,
                                highlighted = uiState.isDownloadsView,
                                modifier = Modifier.testTag("telegram_downloads_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Telegram Downloads",
                                    tint = if (uiState.isDownloadsView) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                            if (uiState.activeDownloadCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(PixashElectricBlue)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = uiState.activeDownloadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (!embeddedInTab && (showLibraryBody || uiState.isDownloadsView)) {
                        LiquidGlassIconButton(
                            onClick = { onToggleSearch(!uiState.isSearchActive) },
                            size = 48.dp,
                            highlighted = uiState.isSearchActive,
                            modifier = Modifier.testTag("telegram_search_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search Telegram",
                                tint = if (uiState.isSearchActive) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                    }

                    if (showLibraryBody && !uiState.isDownloadsView) {
                        if (uiState.selectedChatId == null) {
                            LiquidGlassIconButton(
                                onClick = onToggleFoldersView,
                                size = 48.dp,
                                highlighted = !uiState.isFoldersView,
                                modifier = Modifier.testTag("telegram_view_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.isFoldersView) {
                                        Icons.AutoMirrored.Rounded.ViewList
                                    } else {
                                        Icons.Rounded.Folder
                                    },
                                    contentDescription = if (uiState.isFoldersView) {
                                        "Switch to flat media list"
                                    } else {
                                        "Switch to channel folders"
                                    },
                                    tint = if (!uiState.isFoldersView) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }

                        if (uiState.selectedChatId != null || !uiState.isFoldersView) {
                            Box {
                                LiquidGlassIconButton(
                                    onClick = { showSortMenu = true },
                                    size = 48.dp,
                                    modifier = Modifier.testTag("telegram_sort_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "Sort Telegram media",
                                        tint = glass.textPrimary
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    containerColor = glass.cardColor,
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    listOf(
                                        Triple("Newest first", SortOption.DATE, SortOrder.DESC),
                                        Triple("Oldest first", SortOption.DATE, SortOrder.ASC),
                                        Triple("Name (A–Z)", SortOption.NAME, SortOrder.ASC),
                                        Triple("Size (Largest)", SortOption.SIZE, SortOrder.DESC)
                                    ).forEach { (label, opt, ord) ->
                                        val selected = uiState.sortOption == opt && uiState.sortOrder == ord
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    color = if (selected) glass.folderTintIcon else glass.textPrimary,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                showSortMenu = false
                                                onSelectSort(opt, ord)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            LiquidGlassIconButton(
                                onClick = { showOverflowMenu = true },
                                size = 48.dp,
                                modifier = Modifier.testTag("telegram_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Telegram options",
                                    tint = glass.textPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = glass.cardColor,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Refresh", color = glass.textPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = glass.textPrimary)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onRefresh()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Downloads", color = glass.textPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = glass.textPrimary)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleDownloadsView()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Telegram Settings", color = glass.textPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = glass.textPrimary)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenSettings()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.telegram_logout), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onLogOut()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (!embeddedInTab) {
                AnimatedVisibility(visible = (showLibraryBody || uiState.isDownloadsView) && uiState.isSearchActive) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = if (uiState.isDownloadsView) {
                                    "Search downloads…"
                                } else if (uiState.selectedChatId == null && uiState.isFoldersView) {
                                    "Search channels & folders…"
                                } else {
                                    "Search videos, audio, captions…"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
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
                            .padding(top = 8.dp)
                            .testTag("telegram_search_input")
                    )
                }
            }
        }

        // Offline / error banner when showing cached or live UI
        val activeError = uiState.errorMessage
        if (!activeError.isNullOrBlank() && showLibraryBody) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 900.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = PixashCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryConnect) {
                        Text("Retry", color = glass.folderTintIcon)
                    }
                    IconButton(onClick = onDismissError, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = glass.textSecondary)
                    }
                }
            }
        }

        // Body content
        Box(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 900.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
        ) {
            when {
                uiState.activePlayedListIsVideo != null -> {
                    val isVideoList = uiState.activePlayedListIsVideo == true
                    TelegramPlayedListView(
                        title = if (isVideoList) "My list: Videos" else "My list: Songs",
                        isVideo = isVideoList,
                        items = if (isVideoList) playedVideos else playedSongs,
                        totalCount = if (isVideoList) playedVideosTotalCount else playedSongsTotalCount,
                        sortOption = if (isVideoList) playedVideosSort else playedSongsSort,
                        selectedChannelId = if (isVideoList) playedVideosChannelFilter else playedSongsChannelFilter,
                        channels = if (isVideoList) playedChannelsVideos else playedChannelsSongs,
                        favoriteUris = uiState.favoriteUris,
                        bottomPadding = bottomContentPadding,
                        onBack = { onOpenPlayedList(null) },
                        onSelectSort = { opt -> onSelectPlayedSort(isVideoList, opt) },
                        onSelectChannelFilter = { ch -> onSelectPlayedChannel(isVideoList, ch) },
                        onPlayAll = { shuffle -> onPlayAllPlayedList(isVideoList, shuffle) },
                        onPlayItem = onPlayPlayedItem,
                        onToggleFavorite = onToggleFavoritePlayedItem,
                        onAddToPlaylist = onAddPlayedItemToPlaylist,
                        onRemoveItem = onRemovePlayedItem,
                        onClearAll = { onClearPlayedList(isVideoList) }
                    )
                }

                uiState.isDownloadsView -> {
                    TelegramDownloadsList(
                        items = uiState.downloadsItems,
                        selectedKeys = uiState.selectedMessageKeys,
                        inSelectionMode = inSelectionMode,
                        bottomPadding = bottomContentPadding,
                        onToggleSelect = onToggleSelectItem,
                        onPlayVideo = onPlayVideo,
                        onPlayAudio = onPlayAudio,
                        onPauseDownload = onPauseDownload,
                        onResumeDownload = onResumeDownload,
                        onCancelDownload = onCancelDownload,
                        onRemoveDownload = onRemoveDownload,
                        onSaveToDevice = onSaveToDevice,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onAddToPlaylist = onAddToPlaylist,
                        onToggleFavorite = onToggleFavorite,
                        onShareLink = onShareLink,
                        onShowDetails = onShowDetails,
                        onOpenInTelegram = onOpenInTelegram
                    )
                }

                uiState.authState is TelegramAuthState.NeedsApiCredentials -> {
                    NeedsApiCredentialsCard(
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                }

                uiState.authState is TelegramAuthState.WaitPhoneNumber ||
                    uiState.authState is TelegramAuthState.WaitCode ||
                    uiState.authState is TelegramAuthState.WaitPassword -> {
                    TelegramLoginContent(
                        authState = uiState.authState,
                        isLoading = uiState.isSubmittingAuth,
                        errorMessage = uiState.errorMessage,
                        onSubmitPhone = onSubmitPhone,
                        onSubmitCode = onSubmitCode,
                        onSubmitPassword = onSubmitPassword,
                        onOpenSettings = onOpenSettings,
                        onLogOut = onLogOut
                    )
                }

                uiState.authState is TelegramAuthState.LoggingOut || (!showLibraryBody) -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = glass.folderTintIcon)
                        Text(
                            text = if (uiState.authState is TelegramAuthState.LoggingOut) {
                                "Logging out of Telegram…"
                            } else {
                                "Connecting to Telegram…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                        if (!activeError.isNullOrBlank()) {
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            LiquidGlassPill(
                                selected = true,
                                onClick = onRetryConnect,
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(
                                    text = "Retry Connection",
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                            }
                        }
                    }
                }

                uiState.selectedChatId == null && uiState.isFoldersView -> {
                    TelegramChannelsList(
                        channels = uiState.channels,
                        playedSongsCount = playedSongsTotalCount,
                        playedVideosCount = playedVideosTotalCount,
                        isRefreshing = uiState.isRefreshing,
                        bottomPadding = bottomContentPadding,
                        savedScrollPosition = channelsScrollPosition,
                        onSaveScrollPosition = onSaveChannelsScroll,
                        onOpenPlayedList = { isVideo -> onOpenPlayedList(isVideo) },
                        onSelectChannel = { onSelectChannel(it.chatId) },
                        onTogglePin = { onTogglePinChannel(it.chatId) },
                        onRefresh = onRefresh
                    )
                }

                else -> {
                    TelegramMediaList(
                        items = uiState.mediaItems,
                        playableQueue = uiState.playableQueue,
                        selectedKeys = uiState.selectedMessageKeys,
                        inSelectionMode = inSelectionMode,
                        isChannelSelected = uiState.selectedChatId != null,
                        isRefreshing = uiState.isRefreshing,
                        isLoadingMore = uiState.isLoadingMore,
                        hasMore = uiState.hasMore,
                        bottomPadding = bottomContentPadding,
                        savedScrollPosition = mediaScrollPosition,
                        onSaveScrollPosition = onSaveMediaScroll,
                        onLoadMore = onLoadMore,
                        onRefresh = onRefresh,
                        onPlayAll = onPlayAll,
                        onShuffleAll = onShuffleAll,
                        onToggleSelect = onToggleSelectItem,
                        onPlayVideo = onPlayVideo,
                        onPlayAudio = onPlayAudio,
                        onDownloadItem = { key ->
                            val target = uiState.mediaItems.firstOrNull { it.messageKey == key }
                            if (target != null) {
                                pendingDownloadConfirm = PendingTelegramDownloadConfirm.Single(
                                    messageKey = key,
                                    title = target.title.ifBlank { target.fileName },
                                    sizeBytes = target.sizeBytes
                                )
                            } else {
                                onDownloadItem(key)
                            }
                        },
                        onPauseDownload = onPauseDownload,
                        onResumeDownload = onResumeDownload,
                        onCancelDownload = onCancelDownload,
                        onRemoveDownload = onRemoveDownload,
                        onSaveToDevice = onSaveToDevice,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onAddToPlaylist = onAddToPlaylist,
                        onToggleFavorite = onToggleFavorite,
                        onShareLink = onShareLink,
                        onShowDetails = onShowDetails,
                        onOpenInTelegram = onOpenInTelegram
                    )
                }
            }
        }
    }

    pendingDownloadConfirm?.let { confirm ->
        LiquidGlassDialog(onDismissRequest = { pendingDownloadConfirm = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Download for offline?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                val bodyMsg = when (confirm) {
                    is PendingTelegramDownloadConfirm.Single -> {
                        val sizeText = if (confirm.sizeBytes > 0L) formatFileSize(confirm.sizeBytes) else "Unknown size"
                        "\"${confirm.title}\" ($sizeText) will be saved permanently in app storage for offline playback."
                    }
                    is PendingTelegramDownloadConfirm.Multi -> {
                        val sizeText = if (confirm.totalBytes > 0L) formatFileSize(confirm.totalBytes) else "Unknown size"
                        "${confirm.count} selected file(s) ($sizeText total) will be saved in app storage for offline playback."
                    }
                }
                Text(
                    text = bodyMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { pendingDownloadConfirm = null }) {
                        Text("Cancel", color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            pendingDownloadConfirm = null
                            when (confirm) {
                                is PendingTelegramDownloadConfirm.Single -> onDownloadItem(confirm.messageKey)
                                is PendingTelegramDownloadConfirm.Multi -> onDownloadSelected()
                            }
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("telegram_confirm_download_button")
                    ) {
                        Text(
                            text = "Download",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    uiState.detailsTarget?.let { details ->
        TelegramDetailsDialog(
            details = details,
            onDismiss = onDismissDetails
        )
    }
}

@Composable
private fun NeedsApiCredentialsCard(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("telegram_needs_credentials_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(glass.folderTintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = glass.folderTintIcon,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Connect Your Telegram Account",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Enter your personal api_id and api_hash in Settings > Telegram. Credentials stay encrypted on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.telegram_api_help),
                style = MaterialTheme.typography.labelLarge,
                color = PixashCyan,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            LiquidGlassPill(
                selected = true,
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("telegram_open_settings_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = glass.onSelectedContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Open Settings > Telegram",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.onSelectedContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun TelegramLoginContent(
    authState: TelegramAuthState,
    isLoading: Boolean,
    errorMessage: String?,
    onSubmitPhone: (String) -> Unit,
    onSubmitCode: (String) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onLogOut: () -> Unit
) {
    val glass = LocalPixashColors.current
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var codeInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val (icon, title, subtitle) = when (authState) {
                    is TelegramAuthState.WaitPhoneNumber -> Triple(
                        Icons.Rounded.Phone,
                        "Sign in with Phone Number",
                        "Include your country code (for example +1 555 123 4567)."
                    )
                    is TelegramAuthState.WaitCode -> Triple(
                        Icons.Rounded.Send,
                        "Verification Code",
                        authState.hint.ifBlank { "Enter the code Telegram sent to your device." }
                    )
                    is TelegramAuthState.WaitPassword -> Triple(
                        Icons.Rounded.Lock,
                        "Two-Step Verification",
                        if (authState.passwordHint.isNotBlank()) {
                            "Hint: ${authState.passwordHint}"
                        } else {
                            "Enter your Telegram cloud password."
                        }
                    )
                    else -> Triple(Icons.Rounded.Phone, "Telegram", "")
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(glass.folderTintBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                            .padding(10.dp)
                    )
                }

                when (authState) {
                    is TelegramAuthState.WaitPhoneNumber -> {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it },
                            label = { Text("Phone number") },
                            placeholder = { Text("+1234567890") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isLoading) onSubmitPhone(phoneInput) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_phone_input")
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = { if (!isLoading) onSubmitPhone(phoneInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("telegram_submit_phone_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Continue",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }

                    is TelegramAuthState.WaitCode -> {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text("Verification code") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isLoading) onSubmitCode(codeInput) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_code_input")
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = { if (!isLoading) onSubmitCode(codeInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("telegram_submit_code_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Verify Code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }

                    is TelegramAuthState.WaitPassword -> {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("2FA Password") },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (!isLoading) onSubmitPassword(passwordInput) }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("telegram_password_input")
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = { if (!isLoading) onSubmitPassword(passwordInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("telegram_submit_password_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = glass.onSelectedContainer,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Sign In",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.onSelectedContainer
                                )
                            }
                        }
                    }

                    else -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("API Settings", color = glass.textSecondary)
                    }
                    if (authState !is TelegramAuthState.WaitPhoneNumber) {
                        TextButton(
                            onClick = onLogOut,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Start over", color = glass.folderTintIcon)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun TelegramChannelsList(
    channels: List<TelegramChannelDisplayItem>,
    playedSongsCount: Int,
    playedVideosCount: Int,
    isRefreshing: Boolean,
    bottomPadding: Dp,
    savedScrollPosition: TabScrollPosition,
    onSaveScrollPosition: (Int, Int) -> Unit,
    onOpenPlayedList: (Boolean) -> Unit,
    onSelectChannel: (TelegramChannelDisplayItem) -> Unit,
    onTogglePin: (TelegramChannelDisplayItem) -> Unit,
    onRefresh: () -> Unit
) {
    val glass = LocalPixashColors.current
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = savedScrollPosition.index,
        initialFirstVisibleItemScrollOffset = savedScrollPosition.offset
    )

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) ->
                onSaveScrollPosition(idx, off)
            }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "tg_my_list_songs", contentType = "tg_played_folder") {
            TelegramVirtualFolderCard(
                title = "My list: Songs",
                itemCount = playedSongsCount,
                isVideo = false,
                onClick = { onOpenPlayedList(false) },
                testTag = "telegram_tab_my_list_songs"
            )
        }
        item(key = "tg_my_list_videos", contentType = "tg_played_folder") {
            TelegramVirtualFolderCard(
                title = "My list: Videos",
                itemCount = playedVideosCount,
                isVideo = true,
                onClick = { onOpenPlayedList(true) },
                testTag = "telegram_tab_my_list_videos"
            )
        }

        if (isRefreshing) {
            item(key = "tg_channels_loading", contentType = "loading_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = glass.folderTintIcon,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Refreshing channels…",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }

        if (channels.isEmpty() && !isRefreshing) {
            item(key = "tg_channels_empty", contentType = "empty_channels") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "No Telegram channels loaded",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "Your Telegram channels, groups, and Saved Messages will appear here as folders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        LiquidGlassPill(
                            selected = true,
                            onClick = onRefresh,
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text(
                                text = "Refresh Channels",
                                color = glass.onSelectedContainer,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = channels,
                key = { it.chatId },
                contentType = { "tg_channel" }
            ) { channel ->
                TelegramChannelFolderCard(
                    channel = channel,
                    onClick = { onSelectChannel(channel) },
                    onTogglePin = { onTogglePin(channel) }
                )
            }
        }
    }
}

@Composable
private fun TelegramChannelFolderCard(
    channel: TelegramChannelDisplayItem,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        lightweight = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("telegram_channel_${channel.chatId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Channel avatar
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(glass.folderTintBg)
                    .border(1.dp, glass.dividerColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val avatarPath = channel.avatarLocalPath
                val hasAvatar = remember(avatarPath) { !avatarPath.isNullOrBlank() && File(avatarPath).exists() }
                if (hasAvatar) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(avatarPath))
                            .size(144, 144)
                            .scale(Scale.FILL)
                            .crossfade(false)
                            .build(),
                        contentDescription = channel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    when (channel.chatType) {
                        "SAVED" -> Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = channel.title,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(24.dp)
                        )
                        "GROUP" -> Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = channel.title,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(24.dp)
                        )
                        else -> Text(
                            text = channel.title.take(1).uppercase().ifBlank { "T" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = glass.folderTintIcon
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = channel.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (channel.hasUnseen) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(PixashElectricBlue)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "New (${channel.newFilesCount})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                val subtitleParts = buildList {
                    add(channel.typeBadge)
                    if (channel.mediaCountCached > 0) {
                        add("${channel.mediaCountCached} files")
                    }
                    if (!channel.lastMediaTitle.isNullOrBlank()) {
                        add(channel.lastMediaTitle)
                    } else if (channel.formattedDate.isNotBlank()) {
                        add(channel.formattedDate)
                    }
                }
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("telegram_pin_${channel.chatId}")
            ) {
                Icon(
                    imageVector = if (channel.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (channel.isPinned) "Unpin channel" else "Pin channel",
                    tint = if (channel.isPinned) glass.folderTintIcon else glass.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun TelegramMediaList(
    items: List<TelegramMediaDisplayItem>,
    playableQueue: List<MediaItemModel>,
    selectedKeys: Set<String>,
    inSelectionMode: Boolean,
    isChannelSelected: Boolean,
    isRefreshing: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    bottomPadding: Dp,
    savedScrollPosition: TabScrollPosition,
    onSaveScrollPosition: (Int, Int) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (List<MediaItemModel>, Int) -> Unit,
    onDownloadItem: (String) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onSaveToDevice: (String) -> Unit,
    onPlayNext: (TelegramMediaDisplayItem) -> Unit,
    onAddToQueue: (TelegramMediaDisplayItem) -> Unit,
    onAddToPlaylist: (TelegramMediaDisplayItem) -> Unit,
    onToggleFavorite: (TelegramMediaDisplayItem) -> Unit,
    onShareLink: (TelegramMediaDisplayItem) -> Unit,
    onShowDetails: (TelegramMediaDisplayItem) -> Unit,
    onOpenInTelegram: (TelegramMediaDisplayItem) -> Unit
) {
    val glass = LocalPixashColors.current
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = savedScrollPosition.index,
        initialFirstVisibleItemScrollOffset = savedScrollPosition.offset
    )

    val videoQueue = remember(playableQueue) { playableQueue.filter { it.isVideo } }
    val audioQueue = remember(playableQueue) { playableQueue.filter { !it.isVideo } }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .debounce(300L)
            .collect { (idx, off) ->
                onSaveScrollPosition(idx, off)
            }
    }

    LaunchedEffect(listState, items.size, hasMore, isChannelSelected) {
        if (!isChannelSelected || !hasMore) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = layoutInfo.totalItemsCount
            total > 0 && lastVisible >= (total - 8).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    onLoadMore()
                }
            }
    }

    if (items.isEmpty() && !isRefreshing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = bottomPadding),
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
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = glass.folderTintIcon,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No audio or video files yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Open a channel folder or tap Refresh to fetch its audio, video, and media document messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    LiquidGlassPill(
                        selected = true,
                        onClick = onRefresh,
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(
                            text = "Refresh Media",
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (items.isNotEmpty() && !inSelectionMode) {
            item(key = "tg_channel_play_controls", contentType = "action_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPill(
                        selected = true,
                        onClick = onPlayAll,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("telegram_play_all_button")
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
                                text = "Play all",
                                style = MaterialTheme.typography.labelLarge,
                                color = glass.onSelectedContainer
                            )
                        }
                    }
                    LiquidGlassPill(
                        selected = false,
                        onClick = onShuffleAll,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("telegram_shuffle_all_button")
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

        if (isRefreshing) {
            item(key = "tg_media_refreshing", contentType = "loading_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = glass.folderTintIcon,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Loading media from Telegram…",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }

        items(
            items = items,
            key = { it.messageKey },
            contentType = { "tg_media" }
        ) { item ->
            val playThisItem: () -> Unit = {
                val model = item.mediaModel
                if (model.isVideo) {
                    val queue = videoQueue.ifEmpty { listOf(model) }
                    onPlayVideo(model, queue)
                } else {
                    val queue = audioQueue.ifEmpty { listOf(model) }
                    val idx = queue.indexOfFirst { it.uri == model.uri }.coerceAtLeast(0)
                    onPlayAudio(queue, idx)
                }
            }
            TelegramMediaRowCard(
                item = item,
                showChannelName = !isChannelSelected,
                isSelected = item.messageKey in selectedKeys,
                inSelectionMode = inSelectionMode,
                onClick = {
                    if (inSelectionMode) {
                        onToggleSelect(item.messageKey)
                    } else {
                        playThisItem()
                    }
                },
                onLongClick = { onToggleSelect(item.messageKey) },
                onPlay = playThisItem,
                onPlayNext = { onPlayNext(item) },
                onAddToQueue = { onAddToQueue(item) },
                onDownload = { onDownloadItem(item.messageKey) },
                onPauseDownload = { onPauseDownload(item.messageKey) },
                onResumeDownload = { onResumeDownload(item.messageKey) },
                onCancelDownload = { onCancelDownload(item.messageKey) },
                onRemoveDownload = { onRemoveDownload(item.messageKey) },
                onSaveToDevice = { onSaveToDevice(item.messageKey) },
                onAddToPlaylist = { onAddToPlaylist(item) },
                onToggleFavorite = { onToggleFavorite(item) },
                onShareLink = { onShareLink(item) },
                onShowDetails = { onShowDetails(item) },
                onOpenInTelegram = { onOpenInTelegram(item) }
            )
        }

        if (isLoadingMore) {
            item(key = "tg_media_loading_more", contentType = "loading_more") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = glass.folderTintIcon,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Loading older messages…",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TelegramDownloadsList(
    items: List<TelegramMediaDisplayItem>,
    selectedKeys: Set<String>,
    inSelectionMode: Boolean,
    bottomPadding: Dp,
    onToggleSelect: (String) -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (List<MediaItemModel>, Int) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onSaveToDevice: (String) -> Unit,
    onPlayNext: (TelegramMediaDisplayItem) -> Unit,
    onAddToQueue: (TelegramMediaDisplayItem) -> Unit,
    onAddToPlaylist: (TelegramMediaDisplayItem) -> Unit,
    onToggleFavorite: (TelegramMediaDisplayItem) -> Unit,
    onShareLink: (TelegramMediaDisplayItem) -> Unit,
    onShowDetails: (TelegramMediaDisplayItem) -> Unit,
    onOpenInTelegram: (TelegramMediaDisplayItem) -> Unit
) {
    val glass = LocalPixashColors.current
    val listState = rememberLazyListState()
    val videoQueue = remember(items) { items.filter { it.isVideo }.map { it.mediaModel } }
    val audioQueue = remember(items) { items.filter { !it.isVideo }.map { it.mediaModel } }

    if (items.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = bottomPadding),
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
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = glass.folderTintIcon,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No Telegram downloads yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Use the three-dot menu or long-press files in any channel to download for offline playback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(
            items = items,
            key = { it.messageKey },
            contentType = { "tg_download" }
        ) { item ->
            val playThisItem: () -> Unit = {
                val model = item.mediaModel
                if (model.isVideo) {
                    val queue = videoQueue.ifEmpty { listOf(model) }
                    onPlayVideo(model, queue)
                } else {
                    val queue = audioQueue.ifEmpty { listOf(model) }
                    val idx = queue.indexOfFirst { it.uri == model.uri }.coerceAtLeast(0)
                    onPlayAudio(queue, idx)
                }
            }
            TelegramMediaRowCard(
                item = item,
                showChannelName = true,
                isSelected = item.messageKey in selectedKeys,
                inSelectionMode = inSelectionMode,
                onClick = {
                    if (inSelectionMode) {
                        onToggleSelect(item.messageKey)
                    } else {
                        playThisItem()
                    }
                },
                onLongClick = { onToggleSelect(item.messageKey) },
                onPlay = playThisItem,
                onPlayNext = { onPlayNext(item) },
                onAddToQueue = { onAddToQueue(item) },
                onDownload = {},
                onPauseDownload = { onPauseDownload(item.messageKey) },
                onResumeDownload = { onResumeDownload(item.messageKey) },
                onCancelDownload = { onCancelDownload(item.messageKey) },
                onRemoveDownload = { onRemoveDownload(item.messageKey) },
                onSaveToDevice = { onSaveToDevice(item.messageKey) },
                onAddToPlaylist = { onAddToPlaylist(item) },
                onToggleFavorite = { onToggleFavorite(item) },
                onShareLink = { onShareLink(item) },
                onShowDetails = { onShowDetails(item) },
                onOpenInTelegram = { onOpenInTelegram(item) },
                showInlineDownloadControls = true
            )
        }
    }
}

@Composable
private fun TelegramMediaRowCard(
    item: TelegramMediaDisplayItem,
    showChannelName: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onResumeDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onSaveToDevice: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareLink: () -> Unit,
    onShowDetails: () -> Unit,
    onOpenInTelegram: () -> Unit,
    showInlineDownloadControls: Boolean = false
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val dlState = item.downloadState
    val dlStatus = dlState?.status
    val isActivelyDownloading = dlStatus == TelegramDownloadStatus.DOWNLOADING || dlStatus == TelegramDownloadStatus.QUEUED
    val isPaused = dlStatus == TelegramDownloadStatus.PAUSED
    val progress = dlState?.progress ?: if (item.sizeBytes > 0L) {
        (item.downloadedBytes.toFloat() / item.sizeBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        lightweight = true,
        elevated = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, glass.folderTintIcon, RoundedCornerShape(22.dp))
                } else {
                    Modifier
                }
            )
            .testTag("telegram_media_${item.messageKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (inSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Selected" else "Select",
                        tint = if (isSelected) glass.folderTintIcon else glass.textSecondary,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(22.dp)
                    )
                }

                // Thumbnail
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
                                tint = glass.folderTintIcon,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    if (item.formattedDuration.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = item.formattedDuration,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1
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

                    val secondaryLine = item.caption
                        .takeIf { it.isNotBlank() && it != item.title }
                        ?: item.fileName.takeIf { it.isNotBlank() && it != item.title }
                    if (!secondaryLine.isNullOrBlank()) {
                        Text(
                            text = secondaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = glass.folderTintIcon,
                            modifier = Modifier.size(14.dp)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(glass.cardElevated)
                                .border(0.75.dp, glass.dividerColor, RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = item.typeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textPrimary,
                                maxLines = 1
                            )
                        }
                        val metaText = buildList {
                            if (showChannelName && item.channelTitle.isNotBlank()) add(item.channelTitle)
                            add(item.formattedSize)
                            if (item.formattedDate.isNotBlank()) add(item.formattedDate)
                        }.joinToString(" • ")
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.isOfflinePinned && item.isDownloaded) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = "Downloaded offline",
                                tint = PixashCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        } else if (item.isDownloaded) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Cached locally",
                                tint = PixashCyan,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                if (showInlineDownloadControls && (isActivelyDownloading || isPaused)) {
                    IconButton(
                        onClick = { if (isActivelyDownloading) onPauseDownload() else onResumeDownload() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (isActivelyDownloading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isActivelyDownloading) "Pause download" else "Resume download",
                            tint = glass.folderTintIcon
                        )
                    }
                    IconButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = "Cancel download",
                            tint = glass.textSecondary
                        )
                    }
                }

                if (!inSelectionMode) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("telegram_item_menu_${item.messageKey}")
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
                                    onPlay()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Play next", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.QueuePlayNext, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onPlayNext()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to queue", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onAddToQueue()
                                }
                            )
                            HorizontalDivider(color = glass.dividerColor)
                            when {
                                isActivelyDownloading -> {
                                    DropdownMenuItem(
                                        text = { Text("Pause download", color = glass.textPrimary) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Pause, contentDescription = null, tint = glass.textPrimary)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onPauseDownload()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Cancel download", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onCancelDownload()
                                        }
                                    )
                                }
                                isPaused -> {
                                    DropdownMenuItem(
                                        text = { Text("Resume download", color = glass.textPrimary) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = glass.folderTintIcon)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onResumeDownload()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Cancel download", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Cancel, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = {
                                            showMenu = false
                                            onCancelDownload()
                                        }
                                    )
                                }
                                else -> {
                                    if (!item.isOfflinePinned) {
                                        DropdownMenuItem(
                                            text = { Text("Download for offline", color = glass.textPrimary) },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Download, contentDescription = null, tint = glass.folderTintIcon)
                                            },
                                            onClick = {
                                                showMenu = false
                                                onDownload()
                                            }
                                        )
                                    }
                                    if (item.isDownloaded) {
                                        DropdownMenuItem(
                                            text = { Text("Save to device", color = glass.textPrimary) },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = glass.textPrimary)
                                            },
                                            onClick = {
                                                showMenu = false
                                                onSaveToDevice()
                                            }
                                        )
                                    }
                                    if (item.isDownloaded || item.isOfflinePinned) {
                                        DropdownMenuItem(
                                            text = { Text("Remove download", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                            },
                                            onClick = {
                                                showMenu = false
                                                onRemoveDownload()
                                            }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = glass.dividerColor)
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
                            DropdownMenuItem(
                                text = { Text(if (item.isFavorite) "Remove favorite" else "Favorite", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (item.isFavorite) glass.folderTintIcon else glass.textPrimary
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onToggleFavorite()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share link", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onShareLink()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Details", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Info, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onShowDetails()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open in Telegram", color = glass.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = glass.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onOpenInTelegram()
                                }
                            )
                        }
                    }
                }
            }

            if (isActivelyDownloading || isPaused || dlStatus == TelegramDownloadStatus.FAILED) {
                Spacer(Modifier.height(8.dp))
                val pct = (progress * 100f).toInt().coerceIn(0, 100)
                val statusLabel = when (dlStatus) {
                    TelegramDownloadStatus.QUEUED -> "Queued for download…"
                    TelegramDownloadStatus.DOWNLOADING -> "Downloading $pct%"
                    TelegramDownloadStatus.PAUSED -> "Paused ($pct%)"
                    TelegramDownloadStatus.FAILED -> dlState?.errorMessage ?: "Download failed"
                    else -> ""
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dlStatus == TelegramDownloadStatus.FAILED) MaterialTheme.colorScheme.error else glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (dlStatus == TelegramDownloadStatus.FAILED) {
                        TextButton(onClick = onResumeDownload) {
                            Text("Retry", color = glass.folderTintIcon, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (dlStatus == TelegramDownloadStatus.FAILED) MaterialTheme.colorScheme.error else PixashCyan,
                    trackColor = glass.dividerColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }
    }
}

@Composable
private fun TelegramDetailsDialog(
    details: TelegramMediaDetails,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Media Details",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            HorizontalDivider(color = glass.dividerColor)
            val rows = listOf(
                "Title" to details.title,
                "File" to details.fileName.ifBlank { details.title },
                "Channel" to details.channelTitle,
                "Codec / Format" to "${details.codecOrFormat} (${details.mimeType})",
                "Size" to details.formattedSize,
                "Duration" to details.formattedDuration,
                "Message date" to details.formattedDate,
                "Storage" to when {
                    details.isOfflinePinned && !details.localFilePath.isNullOrBlank() -> "Downloaded offline"
                    !details.localFilePath.isNullOrBlank() -> "Cached locally"
                    else -> "Cloud stream"
                }
            )
            rows.forEach { (label, value) ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textPrimary
                    )
                }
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
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}
