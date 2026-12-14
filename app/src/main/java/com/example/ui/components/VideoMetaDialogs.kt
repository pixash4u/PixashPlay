package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.TmdbSearchResult
import com.example.data.model.VideoClassification
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoItemTitleOverride
import com.example.data.model.VideoTitleDisplayMode
import com.example.ui.theme.LocalPixashColors
import kotlinx.coroutines.launch

@Composable
fun SetVideoClassificationDialog(
    item: MediaItemModel,
    enriched: VideoEnrichedItem?,
    onSave: (VideoClassification?, seriesName: String, season: Int?, episode: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var selectedType by remember(item.uri) { mutableStateOf(enriched?.manualClassification) }
    var seriesName by remember(item.uri) { mutableStateOf(enriched?.seriesName.orEmpty()) }
    var seasonText by remember(item.uri) { mutableStateOf(enriched?.seasonNumber?.toString().orEmpty()) }
    var episodeText by remember(item.uri) { mutableStateOf(enriched?.episodeNumber?.toString().orEmpty()) }

    val typeOptions: List<Pair<VideoClassification?, String>> = listOf(
        null to "Auto (${enriched?.classification?.label ?: "Detect"})",
        VideoClassification.MOVIE to VideoClassification.MOVIE.label,
        VideoClassification.SERIES_EPISODE to VideoClassification.SERIES_EPISODE.label,
        VideoClassification.COMBINED_SERIES to VideoClassification.COMBINED_SERIES.label,
        VideoClassification.OTHER to VideoClassification.OTHER.label
    )

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("set_video_classification_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Set Type & Series Info",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                typeOptions.forEach { (classification, label) ->
                    val isSelected = selectedType == classification
                    LiquidGlassPill(
                        selected = isSelected,
                        onClick = { selectedType = classification },
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("classify_option_${classification?.name?.lowercase() ?: "auto"}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = glass.dividerColor)

            Text(
                text = "Series & Episode Info (optional)",
                style = MaterialTheme.typography.labelLarge,
                color = glass.textSecondary
            )

            OutlinedTextField(
                value = seriesName,
                onValueChange = { seriesName = it },
                singleLine = true,
                label = { Text("Series name") },
                placeholder = { Text("e.g. Planet Earth") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("series_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = seasonText,
                    onValueChange = { raw -> seasonText = raw.filter(Char::isDigit).take(3) },
                    singleLine = true,
                    label = { Text("Season") },
                    placeholder = { Text("1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("series_season_input")
                )
                OutlinedTextField(
                    value = episodeText,
                    onValueChange = { raw -> episodeText = raw.filter(Char::isDigit).take(4) },
                    singleLine = true,
                    label = { Text("Episode") },
                    placeholder = { Text("1") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("series_episode_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                LiquidGlassPill(
                    selected = true,
                    onClick = {
                        onSave(
                            selectedType,
                            seriesName.trim(),
                            seasonText.toIntOrNull(),
                            episodeText.toIntOrNull()
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("classify_save_button")
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.onSelectedContainer,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TmdbFixMatchDialog(
    item: MediaItemModel,
    enriched: VideoEnrichedItem?,
    hasApiKey: Boolean,
    isApplying: Boolean,
    onSearch: suspend (query: String, mediaType: String) -> List<TmdbSearchResult>,
    onApplyMatch: (result: TmdbSearchResult, applyToWholeSeries: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val defaultMediaType = remember(item.uri, enriched?.classification) {
        if (enriched?.classification == VideoClassification.SERIES_EPISODE ||
            enriched?.classification == VideoClassification.COMBINED_SERIES ||
            !enriched?.seriesName.isNullOrBlank()
        ) {
            "tv"
        } else {
            "movie"
        }
    }
    val initialQuery = remember(item.uri, enriched) {
        enriched?.seriesName?.takeIf { it.isNotBlank() }
            ?: enriched?.cleanedTitle?.takeIf { it.isNotBlank() }
            ?: item.title
    }

    var query by remember(item.uri) { mutableStateOf(initialQuery) }
    var mediaType by remember(item.uri) { mutableStateOf(defaultMediaType) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<TmdbSearchResult>>(emptyList()) }
    var selectedResult by remember { mutableStateOf<TmdbSearchResult?>(null) }

    fun triggerSearch() {
        val q = query.trim()
        if (!hasApiKey || q.isBlank()) return
        scope.launch {
            isSearching = true
            hasSearched = true
            selectedResult = null
            results = runCatching { onSearch(q, mediaType) }.getOrDefault(emptyList())
            isSearching = false
        }
    }

    LaunchedEffect(item.uri, hasApiKey) {
        if (hasApiKey && query.isNotBlank() && !hasSearched) {
            triggerSearch()
        }
    }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("tmdb_fix_match_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Fix Poster Match (TMDB)",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!hasApiKey) {
                Text(
                    text = "Add a TMDB API key in Settings > Videos to search and fetch online posters & metadata.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.close), color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text(
                            text = "Open Settings",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                return@Column
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("movie" to "Movie", "tv" to "TV Series").forEach { (type, label) ->
                    val selected = mediaType == type
                    LiquidGlassPill(
                        selected = selected,
                        onClick = {
                            mediaType = type
                            triggerSearch()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .testTag("tmdb_type_$type")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Search TMDB") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tmdb_search_input")
                )
                LiquidGlassIconButton(
                    onClick = ::triggerSearch,
                    size = 48.dp,
                    highlighted = true,
                    modifier = Modifier.testTag("tmdb_search_submit")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search TMDB",
                        tint = glass.onSelectedContainer
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 260.dp)
            ) {
                when {
                    isSearching || isApplying -> {
                        CircularProgressIndicator(
                            color = glass.accentGlow,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    hasSearched && results.isEmpty() -> {
                        Text(
                            text = "No matches found. Try a shorter title without year or tags.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(results, key = { "${it.mediaType}_${it.tmdbId}" }) { res ->
                                val isPicked = selectedResult?.tmdbId == res.tmdbId &&
                                    selectedResult?.mediaType == res.mediaType
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isPicked) glass.selectedContainer else glass.cardElevated)
                                        .border(
                                            1.dp,
                                            if (isPicked) glass.accentGlow else glass.dividerColor,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedResult = res }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(46.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(glass.folderTintBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!res.posterRemotePath.isNullOrBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data("https://image.tmdb.org/t/p/w185${res.posterRemotePath}")
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = res.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.matchParentSize()
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Movie,
                                                contentDescription = null,
                                                tint = glass.folderTintIcon,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = buildString {
                                                append(res.title)
                                                if (res.year > 0) append(" (${res.year})")
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isPicked) glass.onSelectedContainer else glass.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (res.voteAverage > 0f) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = if (isPicked) glass.onSelectedContainer else glass.accentGlow,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = String.format(java.util.Locale.US, "%.1f", res.voteAverage),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isPicked) glass.onSelectedContainer else glass.textSecondary
                                                )
                                            }
                                        }
                                        if (res.overview.isNotBlank()) {
                                            Text(
                                                text = res.overview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isPicked) {
                                                    glass.onSelectedContainer.copy(alpha = 0.85f)
                                                } else {
                                                    glass.textSecondary
                                                },
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (isPicked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = glass.onSelectedContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val picked = selectedResult
            val canApplyToSeries = picked != null && (
                !enriched?.seriesName.isNullOrBlank() ||
                    picked.mediaType == "tv" ||
                    enriched?.classification == VideoClassification.SERIES_EPISODE
                )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                if (picked != null) {
                    Spacer(Modifier.width(6.dp))
                    if (canApplyToSeries) {
                        LiquidGlassPill(
                            selected = false,
                            onClick = {
                                onApplyMatch(picked, false)
                                onDismiss()
                            },
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("tmdb_apply_single")
                        ) {
                            Text(
                                text = "This video",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                onApplyMatch(picked, true)
                                onDismiss()
                            },
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("tmdb_apply_series")
                        ) {
                            Text(
                                text = "Whole series",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.onSelectedContainer,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    } else {
                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                onApplyMatch(picked, false)
                                onDismiss()
                            },
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("tmdb_apply_single")
                        ) {
                            Text(
                                text = "Apply match",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = glass.onSelectedContainer,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoTitleOverrideDialog(
    item: MediaItemModel,
    enriched: VideoEnrichedItem?,
    globalMode: VideoTitleDisplayMode,
    onSave: (VideoItemTitleOverride, String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var selectedOverride by remember(item.uri) {
        mutableStateOf(enriched?.titleOverrideMode ?: VideoItemTitleOverride.GLOBAL)
    }
    var customTitleDraft by remember(item.uri) {
        mutableStateOf(
            enriched?.customTitle?.takeIf { it.isNotBlank() }
                ?: enriched?.displayTitle
                ?: item.title
        )
    }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("video_title_override_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Display title",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Text(
                text = "File: ${enriched?.rawFileNameNoExt ?: item.title} (does not rename file on storage)",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VideoItemTitleOverride.entries.forEach { option ->
                    val selected = selectedOverride == option
                    val subtitle = when (option) {
                        VideoItemTitleOverride.GLOBAL -> "Follows Settings (${globalMode.label})"
                        VideoItemTitleOverride.FILE_NAME -> enriched?.rawFileNameNoExt ?: item.title
                        VideoItemTitleOverride.CLEANED_NAME -> {
                            val base = enriched?.cleanedTitle?.takeIf { it.isNotBlank() }
                                ?: enriched?.rawFileNameNoExt
                                ?: item.title
                            val s = enriched?.seasonNumber
                            val e = enriched?.episodeNumber
                            when {
                                enriched?.seriesName?.isNotBlank() == true && s != null && e != null ->
                                    "${enriched.seriesName} • S%02dE%02d".format(s, e)
                                enriched?.effectiveYear != null && enriched.effectiveYear > 0 ->
                                    "$base (${enriched.effectiveYear})"
                                else -> base
                            }
                        }
                        VideoItemTitleOverride.CUSTOM -> "Enter any title to display in library"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) glass.selectedContainer else glass.cardElevated)
                            .border(
                                1.dp,
                                if (selected) glass.selectedContainer else glass.dividerColor,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedOverride = option }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("video_title_option_${option.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) glass.onSelectedContainer else glass.textPrimary
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) glass.onSelectedContainer.copy(alpha = 0.82f) else glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (selectedOverride == VideoItemTitleOverride.CUSTOM) {
                OutlinedTextField(
                    value = customTitleDraft,
                    onValueChange = { customTitleDraft = it },
                    singleLine = true,
                    label = { Text("Custom title") },
                    placeholder = { Text("Enter display title") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_custom_title_input")
                )
            }

            val canSave = selectedOverride != VideoItemTitleOverride.CUSTOM || customTitleDraft.isNotBlank()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("video_title_override_cancel")
                ) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                LiquidGlassPill(
                    selected = canSave,
                    onClick = {
                        if (canSave) {
                            onSave(selectedOverride, customTitleDraft.trim())
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("video_title_override_save")
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (canSave) glass.onSelectedContainer else glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}
