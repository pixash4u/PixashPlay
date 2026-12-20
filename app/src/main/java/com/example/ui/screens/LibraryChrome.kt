package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppMode
import com.example.data.model.AudioNavTab
import com.example.data.model.ThemeMode
import com.example.data.model.VideoNavTab
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.blockParentModeSwipe
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.LibraryUiState
import kotlin.math.roundToInt

@Composable
internal fun AudioVideoModeSwitch(
    pagerPositionFraction: Float,
    currentMode: AppMode,
    onSelectMode: (AppMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val clampedFraction = pagerPositionFraction.coerceIn(0f, 1f)
    val accentFill = glass.accentGlow
    val onAccent = if (accentFill.luminance() > 0.56f) Color(0xFF111113) else Color.White

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        elevated = true,
        modifier = modifier
            .width(80.dp)
            .height(38.dp)
            .blockParentModeSwipe()
            .testTag("audio_video_mode_switch")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .padding(3.dp)
                .fillMaxSize()
        ) {
            val segmentWidth = maxWidth / 2f
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (segmentWidth.toPx() * clampedFraction).roundToInt(),
                            y = 0
                        )
                    }
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(17.dp))
                    .background(accentFill)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isAudioActive = clampedFraction < 0.5f || (clampedFraction == 0.5f && currentMode == AppMode.AUDIO)
                val isVideoActive = !isAudioActive

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(17.dp))
                        .clickable { onSelectMode(AppMode.AUDIO) }
                        .testTag("mode_switch_audio"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = stringResource(R.string.mode_audio),
                        tint = if (isAudioActive) onAccent else glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(17.dp))
                        .clickable { onSelectMode(AppMode.VIDEO) }
                        .testTag("mode_switch_video"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = stringResource(R.string.mode_video),
                        tint = if (isVideoActive) onAccent else glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LibraryTopBar(
    uiState: LibraryUiState,
    activeMode: AppMode,
    pagerPositionFraction: Float,
    isSearchActive: Boolean,
    searchQuery: String,
    searchHistory: List<String>,
    hasActiveFilterOrSort: Boolean,
    onSelectMode: (AppMode) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectSearchHistory: (String) -> Unit,
    onRemoveSearchHistory: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenSort: () -> Unit,
    onOpenViewOptions: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenCustomize: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenExternalFile: () -> Unit,
    onOpenOnline: () -> Unit = {},
    onOpenNetworkStream: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenVideoQueue: () -> Unit,
    onOpenCast: () -> Unit,
    onMoreMenuExpandedChange: (Boolean) -> Unit
) {
    val glass = LocalPixashColors.current
    var showMoreMenu by remember { mutableStateOf(false) }

    LaunchedEffect(showMoreMenu) {
        onMoreMenuExpandedChange(showMoreMenu)
    }
    DisposableEffect(Unit) {
        onDispose { onMoreMenuExpandedChange(false) }
    }

    val searchPlaceholder = if (activeMode == AppMode.AUDIO) {
        stringResource(R.string.search_audio_hint)
    } else {
        stringResource(R.string.search_video_hint)
    }

    val libraryCountSummary = if (activeMode == AppMode.AUDIO) {
        "${uiState.totalSongsCount} ${if (uiState.totalSongsCount == 1) "song" else "songs"}"
    } else {
        "${uiState.totalVideosCount} ${if (uiState.totalVideosCount == 1) "video" else "videos"}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AudioVideoModeSwitch(
                pagerPositionFraction = pagerPositionFraction,
                currentMode = activeMode,
                onSelectMode = onSelectMode
            )

            Spacer(modifier = Modifier.weight(1f))

            LiquidGlassIconButton(
                onClick = { onToggleSearch(!isSearchActive) },
                size = 38.dp,
                highlighted = isSearchActive,
                modifier = Modifier.testTag("search_toggle_button")
            ) {
                Icon(
                    imageVector = if (isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.action_search),
                    tint = if (isSearchActive) glass.onSelectedContainer else glass.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Box {
                LiquidGlassIconButton(
                    onClick = { showMoreMenu = true },
                    size = 38.dp,
                    highlighted = showMoreMenu,
                    modifier = Modifier.testTag("library_more_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions",
                        tint = if (showMoreMenu) glass.onSelectedContainer else glass.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                if (hasActiveFilterOrSort) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 3.dp, end = 3.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(glass.accentGlow)
                            .testTag("more_menu_active_dot")
                    )
                }

                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                    containerColor = glass.cardColor,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("Sort (${uiState.sortOption.label})", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenSort()
                        },
                        modifier = Modifier.testTag("more_menu_sort")
                    )
                    DropdownMenuItem(
                        text = { Text("View options", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.GridView, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenViewOptions()
                        },
                        modifier = Modifier.testTag("more_menu_view_options")
                    )
                    DropdownMenuItem(
                        text = { Text("Filters", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenFilters()
                        },
                        modifier = Modifier.testTag("more_menu_filters")
                    )

                    HorizontalDivider(color = glass.dividerColor, modifier = Modifier.padding(vertical = 4.dp))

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
                        text = { Text(stringResource(R.string.rescan_library), color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = glass.folderTintIcon) },
                        onClick = {
                            showMoreMenu = false
                            onRefresh()
                        },
                        modifier = Modifier.testTag("rescan_button")
                    )
                    DropdownMenuItem(
                        text = { Text("Library statistics ($libraryCountSummary)", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.BarChart, contentDescription = null, tint = glass.folderTintIcon) },
                        onClick = {
                            showMoreMenu = false
                            onOpenStatistics()
                        },
                        modifier = Modifier.testTag("more_menu_stats")
                    )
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
                        text = { Text("Online community", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, tint = glass.folderTintIcon) },
                        onClick = {
                            showMoreMenu = false
                            onOpenOnline()
                        },
                        modifier = Modifier.testTag("more_menu_online")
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

                    HorizontalDivider(color = glass.dividerColor, modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = { Text("Customize", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenCustomize()
                        },
                        modifier = Modifier.testTag("more_menu_customize")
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
                        modifier = Modifier.testTag("more_menu_settings")
                    )
                    DropdownMenuItem(
                        text = { Text("Diagnostics", color = glass.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.BugReport, contentDescription = null, tint = glass.textPrimary) },
                        onClick = {
                            showMoreMenu = false
                            onOpenDiagnostics()
                        },
                        modifier = Modifier.testTag("more_menu_diagnostics")
                    )
                }
            }
        }

        AnimatedVisibility(visible = isSearchActive) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = searchPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { onSubmitSearch(searchQuery) }
                    ),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        Row {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("search_clear_input_button")
                                ) {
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
                        .padding(top = 8.dp)
                        .testTag("search_input")
                )

                if (searchHistory.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .blockParentModeSwipe()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        searchHistory.forEachIndexed { idx, historyTerm ->
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                lightweight = true,
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("search_history_chip_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clickable { onSelectSearchHistory(historyTerm) }
                                        .padding(start = 10.dp, end = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = glass.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = historyTerm,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveSearchHistory(historyTerm) }
                                            .testTag("search_history_remove_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $historyTerm",
                                            tint = glass.textSecondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                        LiquidGlassPill(
                            selected = false,
                            onClick = onClearSearchHistory,
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("search_history_clear")
                        ) {
                            Text(
                                text = stringResource(R.string.search_history_clear),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.folderTintIcon,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


private data class ModeBarDestination<T>(
    val key: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun audioDestinations(): List<ModeBarDestination<AudioNavTab>> = listOf(
    ModeBarDestination(
        AudioNavTab.HOME,
        stringResource(R.string.tab_home),
        Icons.Rounded.Home,
        Icons.Outlined.Home,
        "nav_tab_audio_home"
    ),
    ModeBarDestination(
        AudioNavTab.SONGS,
        stringResource(R.string.tab_songs),
        Icons.Rounded.MusicNote,
        Icons.Outlined.MusicNote,
        "nav_tab_audio_songs"
    ),
    ModeBarDestination(
        AudioNavTab.LIBRARY,
        stringResource(R.string.tab_library),
        Icons.Rounded.LibraryMusic,
        Icons.Outlined.LibraryMusic,
        "nav_tab_audio_library"
    ),
    ModeBarDestination(
        AudioNavTab.PLAYLISTS,
        stringResource(R.string.tab_playlists),
        Icons.Rounded.QueueMusic,
        Icons.Outlined.QueueMusic,
        "nav_tab_audio_playlists"
    ),
    ModeBarDestination(
        AudioNavTab.FAVORITES,
        stringResource(R.string.tab_favorites),
        Icons.Rounded.Favorite,
        Icons.Outlined.FavoriteBorder,
        "nav_tab_audio_favorites"
    )
)

@Composable
private fun videoDestinations(): List<ModeBarDestination<VideoNavTab>> = listOf(
    ModeBarDestination(
        VideoNavTab.HOME,
        stringResource(R.string.tab_home),
        Icons.Rounded.Home,
        Icons.Outlined.Home,
        "nav_tab_video_home"
    ),
    ModeBarDestination(
        VideoNavTab.MOVIES,
        stringResource(R.string.tab_movies),
        Icons.Rounded.Movie,
        Icons.Outlined.Movie,
        "nav_tab_video_movies"
    ),
    ModeBarDestination(
        VideoNavTab.SERIES,
        stringResource(R.string.tab_series),
        Icons.Rounded.Tv,
        Icons.Outlined.Tv,
        "nav_tab_video_series"
    ),
    ModeBarDestination(
        VideoNavTab.FOLDERS,
        stringResource(R.string.tab_folders),
        Icons.Rounded.Folder,
        Icons.Outlined.Folder,
        "nav_tab_video_folders"
    ),
    ModeBarDestination(
        VideoNavTab.MY_LIST,
        stringResource(R.string.tab_my_list),
        Icons.Rounded.Bookmark,
        Icons.Outlined.BookmarkBorder,
        "nav_tab_video_my_list"
    )
)

@Composable
internal fun PixashFloatingBottomBar(
    appMode: AppMode,
    audioNavTab: AudioNavTab,
    videoNavTab: VideoNavTab,
    onSelectAudioTab: (AudioNavTab) -> Unit,
    onSelectVideoTab: (VideoNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val audioItems = audioDestinations()
    val videoItems = videoDestinations()

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        elevated = true,
        opaque = true
    ) {
        AnimatedContent(
            targetState = appMode,
            transitionSpec = {
                val forward = targetState == AppMode.VIDEO
                (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { width ->
                    if (forward) width / 5 else -width / 5
                }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { width ->
                    if (forward) -width / 5 else width / 5
                })
            },
            label = "bottom_bar_mode_transition"
        ) { targetMode ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (targetMode == AppMode.AUDIO) {
                    audioItems.forEach { dest ->
                        val selected = dest.key == audioNavTab
                        FloatingPillNavButton(
                            label = dest.label,
                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            selected = selected,
                            testTag = dest.testTag,
                            selectedBg = glass.selectedContainer,
                            selectedTint = glass.onSelectedContainer,
                            unselectedTint = glass.textSecondary,
                            onClick = { onSelectAudioTab(dest.key) },
                            modifier = Modifier
                                .then(if (selected) Modifier.weight(1.75f) else Modifier.weight(1f))
                                .animateContentSize()
                        )
                    }
                } else {
                    videoItems.forEach { dest ->
                        val selected = dest.key == videoNavTab
                        FloatingPillNavButton(
                            label = dest.label,
                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            selected = selected,
                            testTag = dest.testTag,
                            selectedBg = glass.selectedContainer,
                            selectedTint = glass.onSelectedContainer,
                            unselectedTint = glass.textSecondary,
                            onClick = { onSelectVideoTab(dest.key) },
                            modifier = Modifier
                                .then(if (selected) Modifier.weight(1.75f) else Modifier.weight(1f))
                                .animateContentSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingPillNavButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    selectedBg: Color,
    selectedTint: Color,
    unselectedTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (selected) 8.dp else 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) selectedTint else unselectedTint,
                modifier = Modifier.size(20.dp)
            )
            if (selected) {
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = selectedTint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun PixashNavigationRail(
    appMode: AppMode,
    audioNavTab: AudioNavTab,
    videoNavTab: VideoNavTab,
    onSelectAudioTab: (AudioNavTab) -> Unit,
    onSelectVideoTab: (VideoNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val audioItems = audioDestinations()
    val videoItems = videoDestinations()

    LiquidGlassSurface(
        modifier = modifier.width(92.dp),
        shape = RoundedCornerShape(30.dp),
        elevated = true,
        opaque = true
    ) {
        AnimatedContent(
            targetState = appMode,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
            label = "rail_mode_transition"
        ) { targetMode ->
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (targetMode == AppMode.AUDIO) {
                    audioItems.forEach { dest ->
                        val selected = dest.key == audioNavTab
                        RailNavButton(
                            label = dest.label,
                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            selected = selected,
                            testTag = "rail_${dest.testTag}",
                            onClick = { onSelectAudioTab(dest.key) }
                        )
                    }
                } else {
                    videoItems.forEach { dest ->
                        val selected = dest.key == videoNavTab
                        RailNavButton(
                            label = dest.label,
                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            selected = selected,
                            testTag = "rail_${dest.testTag}",
                            onClick = { onSelectVideoTab(dest.key) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RailNavButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalPixashColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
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
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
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

@Composable
internal fun LibraryLoadingSkeletonRow() {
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
internal fun PermissionGlassCard(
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
internal fun EmptyLibraryGlassCard(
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
