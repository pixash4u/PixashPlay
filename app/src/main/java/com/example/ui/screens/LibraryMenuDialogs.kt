package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppMode
import com.example.data.model.AudioLibraryChip
import com.example.data.model.AudioNavTab
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoFilterOption
import com.example.data.model.VideoNavTab
import com.example.data.model.VideoViewMode
import com.example.data.model.VideosChip
import com.example.data.model.defaultVideoCardShapesMap
import com.example.data.model.defaultVideoViewModeForChip
import com.example.data.model.videosChipForNavTab
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.blockParentModeSwipe
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.LibraryUiState
import com.example.util.CrashLogManager

@Composable
internal fun ActiveFilterChipsRow(
    activeMode: AppMode,
    uiState: LibraryUiState,
    songsFavoritesOnly: Boolean,
    isNonDefaultSort: Boolean,
    onClearVideoFilter: () -> Unit,
    onClearQualityFilter: () -> Unit,
    onClearLanguageFilter: () -> Unit,
    onClearSongsFavoritesOnly: () -> Unit,
    onResetSort: () -> Unit,
    onClearAll: () -> Unit
) {
    val glass = LocalPixashColors.current
    val hasVideoFilter = activeMode == AppMode.VIDEO && (
        uiState.videoFilter != VideoFilterOption.ALL ||
            !uiState.videoQualityFilter.isNullOrBlank() ||
            !uiState.videoLanguageFilter.isNullOrBlank()
        )
    val hasAudioFilter = activeMode == AppMode.AUDIO && songsFavoritesOnly
    if (!hasVideoFilter && !hasAudioFilter && !isNonDefaultSort) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .blockParentModeSwipe()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .testTag("active_filter_chips_row"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeMode == AppMode.VIDEO && uiState.videoFilter != VideoFilterOption.ALL) {
            RemovableFilterChip(
                label = uiState.videoFilter.label,
                testTag = "active_filter_chip_video_filter",
                onRemove = onClearVideoFilter
            )
        }
        val quality = uiState.videoQualityFilter
        if (activeMode == AppMode.VIDEO && !quality.isNullOrBlank()) {
            RemovableFilterChip(
                label = quality,
                testTag = "active_filter_chip_quality",
                onRemove = onClearQualityFilter
            )
        }
        val lang = uiState.videoLanguageFilter
        if (activeMode == AppMode.VIDEO && !lang.isNullOrBlank()) {
            val langLabel = uiState.videosCollections.availableLanguageFilters
                .firstOrNull { it.code.equals(lang, ignoreCase = true) }?.label ?: lang.uppercase()
            RemovableFilterChip(
                label = langLabel,
                testTag = "active_filter_chip_language",
                onRemove = onClearLanguageFilter
            )
        }
        if (activeMode == AppMode.AUDIO && songsFavoritesOnly) {
            RemovableFilterChip(
                label = "Favorites",
                testTag = "active_filter_chip_favorites",
                onRemove = onClearSongsFavoritesOnly
            )
        }
        if (isNonDefaultSort) {
            val orderSymbol = if (uiState.sortOrder == SortOrder.ASC) "↑" else "↓"
            RemovableFilterChip(
                label = "Sort: ${uiState.sortOption.label} $orderSymbol",
                testTag = "active_filter_chip_sort",
                onRemove = onResetSort
            )
        }
        LiquidGlassPill(
            selected = false,
            onClick = onClearAll,
            modifier = Modifier
                .height(30.dp)
                .testTag("active_filter_chip_clear_all")
        ) {
            Text(
                text = "Clear all",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.accentGlow,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
    }
}

@Composable
private fun RemovableFilterChip(
    label: String,
    testTag: String,
    onRemove: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassPill(
        selected = true,
        onClick = onRemove,
        modifier = Modifier
            .height(30.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.onSelectedContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove $label filter",
                tint = glass.onSelectedContainer,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryViewOptionsDialog(
    activeMode: AppMode,
    uiState: LibraryUiState,
    onChangeVideoViewMode: (VideosChip, VideoViewMode) -> Unit,
    onChangeVideoCardShape: (VideosChip, VideoCardShape) -> Unit,
    onChangeVideoCardsPerRow: (VideosChip, Int) -> Unit,
    onSelectAudioLibraryChip: (AudioLibraryChip) -> Unit,
    onSelectAudioNavTab: (AudioNavTab) -> Unit,
    onToggleFolderView: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val activeChip = videosChipForNavTab(uiState.videoNavTab)
    val defaultShapes = remember { defaultVideoCardShapesMap() }
    val currentViewMode = uiState.videoViewModes[activeChip] ?: defaultVideoViewModeForChip(activeChip)
    val currentCardShape = uiState.videoCardShapes[activeChip]
        ?: defaultShapes[activeChip]
        ?: VideoCardShape.POSTER_2_3
    val currentCardsPerRow = uiState.videoCardsPerRow[activeChip] ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.cardColor,
        titleContentColor = glass.textPrimary,
        textContentColor = glass.textPrimary,
        modifier = Modifier.testTag("view_options_dialog"),
        title = {
            Text(
                text = "View options",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeMode == AppMode.VIDEO) {
                    Text(
                        text = "Applies to ${activeChip.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )

                    Text(
                        text = "Layout",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoViewMode.entries.forEach { mode ->
                            val selected = mode == currentViewMode
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onChangeVideoViewMode(activeChip, mode) },
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("view_opt_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Card shape",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoCardShape.entries.forEach { shape ->
                            val selected = shape == currentCardShape
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onChangeVideoCardShape(activeChip, shape) },
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("view_opt_shape_${shape.name.lowercase()}")
                            ) {
                                Text(
                                    text = shape.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Cards per row",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Auto", 2 to "2", 3 to "3", 4 to "4", 5 to "5").forEach { (cols, label) ->
                            val selected = currentCardsPerRow == cols
                            LiquidGlassPill(
                                selected = selected,
                                onClick = {
                                    onChangeVideoCardsPerRow(activeChip, cols)
                                    if (currentViewMode != VideoViewMode.POSTER_GRID) {
                                        onChangeVideoViewMode(activeChip, VideoViewMode.POSTER_GRID)
                                    }
                                },
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("view_opt_cols_$cols")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                } else {
                    val isFolders = uiState.audioNavTab == AudioNavTab.LIBRARY &&
                        uiState.audioLibraryChip == AudioLibraryChip.FOLDERS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleFolderView() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Browse by folders",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary
                            )
                            Text(
                                text = "Switch audio library directly to folders view",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        Switch(
                            checked = isFolders,
                            onCheckedChange = { onToggleFolderView() },
                            modifier = Modifier.testTag("view_opt_audio_folders_switch")
                        )
                    }

                    HorizontalDivider(color = glass.dividerColor)

                    Text(
                        text = "Library category",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioLibraryChip.entries.forEach { chip ->
                            val selected = uiState.audioNavTab == AudioNavTab.LIBRARY && uiState.audioLibraryChip == chip
                            LiquidGlassPill(
                                selected = selected,
                                onClick = {
                                    onSelectAudioNavTab(AudioNavTab.LIBRARY)
                                    onSelectAudioLibraryChip(chip)
                                },
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("view_opt_audio_chip_${chip.name.lowercase()}")
                            ) {
                                Text(
                                    text = chip.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("view_options_done_button")
            ) {
                Text("Done", color = glass.accentGlow)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFiltersDialog(
    activeMode: AppMode,
    uiState: LibraryUiState,
    songsFavoritesOnly: Boolean,
    onSelectVideoFilter: (VideoFilterOption) -> Unit,
    onSelectVideoQualityFilter: (String?) -> Unit,
    onSelectVideoLanguageFilter: (String?) -> Unit,
    onToggleSongsFavoritesOnly: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.cardColor,
        titleContentColor = glass.textPrimary,
        textContentColor = glass.textPrimary,
        modifier = Modifier.testTag("filters_dialog"),
        title = {
            Text(
                text = "Filters",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeMode == AppMode.VIDEO) {
                    Text(
                        text = "Watch status & quality",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VideoFilterOption.entries.forEach { option ->
                            val selected = uiState.videoFilter == option
                            LiquidGlassPill(
                                selected = selected,
                                onClick = {
                                    onSelectVideoFilter(
                                        if (selected && option != VideoFilterOption.ALL) VideoFilterOption.ALL else option
                                    )
                                },
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("filter_opt_${option.name.lowercase()}")
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }
                    }

                    val qualities = uiState.videosCollections.availableQualities
                    if (qualities.isNotEmpty()) {
                        HorizontalDivider(color = glass.dividerColor)
                        Text(
                            text = "Resolution",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            qualities.forEach { quality ->
                                val selected = uiState.videoQualityFilter.equals(quality, ignoreCase = true)
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = {
                                        onSelectVideoQualityFilter(if (selected) null else quality)
                                    },
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("filter_quality_${quality.lowercase()}")
                                ) {
                                    Text(
                                        text = quality,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }
                    }

                    val languages = uiState.videosCollections.availableLanguageFilters
                    if (languages.isNotEmpty()) {
                        HorizontalDivider(color = glass.dividerColor)
                        Text(
                            text = "Track language",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            languages.forEach { lang ->
                                val selected = uiState.videoLanguageFilter.equals(lang.code, ignoreCase = true)
                                LiquidGlassPill(
                                    selected = selected,
                                    onClick = {
                                        onSelectVideoLanguageFilter(if (selected) null else lang.code)
                                    },
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("filter_lang_${lang.code.lowercase()}")
                                ) {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleSongsFavoritesOnly(!songsFavoritesOnly) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Favorites only",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary
                            )
                            Text(
                                text = "Show only starred tracks in Songs tab",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        Switch(
                            checked = songsFavoritesOnly,
                            onCheckedChange = onToggleSongsFavoritesOnly,
                            modifier = Modifier.testTag("filter_audio_favorites_only")
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearAll()
                    onDismiss()
                },
                modifier = Modifier.testTag("filters_clear_button")
            ) {
                Text("Clear", color = glass.textSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("filters_apply_button")
            ) {
                Text("Apply", color = glass.accentGlow)
            }
        }
    )
}

@Composable
internal fun LibraryStatisticsDialog(
    uiState: LibraryUiState,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val moviesCount = uiState.videosCollections.movies.size
    val seriesCount = uiState.videosCollections.series.size
    val albumsCount = uiState.songsCollections.albums.size
    val artistsCount = uiState.songsCollections.artists.size

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.cardColor,
        titleContentColor = glass.textPrimary,
        textContentColor = glass.textPrimary,
        modifier = Modifier.testTag("library_stats_dialog"),
        title = {
            Text(
                text = "Library statistics",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatLine("Songs", "${uiState.totalSongsCount} tracks")
                StatLine("Albums / Artists", "$albumsCount albums • $artistsCount artists")
                StatLine("Playlists", "${uiState.playlists.size}")
                StatLine("Audio folders", "${uiState.songFolders.size}")
                HorizontalDivider(color = glass.dividerColor, modifier = Modifier.padding(vertical = 4.dp))
                StatLine("Videos", "${uiState.totalVideosCount} videos")
                StatLine("Movies / Series", "$moviesCount movies • $seriesCount series")
                StatLine("Video folders", "${uiState.videoFolders.size}")
                StatLine("Watch later / Favorites", "${uiState.watchLaterUris.size} watch later • ${uiState.favoriteUris.size} favorites")
                StatLine("History entries", "${uiState.allHistory.size}")
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("library_stats_close_button")
            ) {
                Text("Close", color = glass.accentGlow)
            }
        }
    )
}

@Composable
private fun StatLine(label: String, value: String) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
    }
}

@Composable
internal fun LibraryDiagnosticsDialog(
    uiState: LibraryUiState,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    val lastCrash = remember { CrashLogManager.getLastCrashReport(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.cardColor,
        titleContentColor = glass.textPrimary,
        textContentColor = glass.textPrimary,
        modifier = Modifier.testTag("library_diagnostics_dialog"),
        title = {
            Text(
                text = "Diagnostics",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatLine("Startup ready", if (uiState.startupTimeMs > 0L) "${uiState.startupTimeMs} ms" else "Measuring…")
                StatLine("Last scan duration", if (uiState.lastLibraryLoadMs > 0L) "${uiState.lastLibraryLoadMs} ms" else "—")
                StatLine("Scan cycles", "${uiState.libraryRefreshCount}")
                StatLine("Cache loaded", if (uiState.hasLoadedCache) "Yes" else "Pending")
                StatLine("Initial scan", if (uiState.hasCompletedInitialScan) "Complete" else "In progress")
                StatLine("TMDB metadata sync", if (uiState.isSyncingTmdb) "Running" else "Idle")
                if (!lastCrash.isNullOrBlank()) {
                    HorizontalDivider(color = glass.dividerColor, modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Last captured crash",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        lightweight = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = lastCrash.take(800),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    CrashLogManager.createShareDiagnosticLogIntent(context)?.let { intent ->
                        context.startActivity(intent)
                    }
                },
                modifier = Modifier.testTag("diagnostics_share_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share log", color = glass.accentGlow)
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("diagnostics_close_button")
            ) {
                Text("Close", color = glass.accentGlow)
            }
        }
    )
}
