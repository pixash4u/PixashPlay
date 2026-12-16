package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SubtitleBackgroundOption
import com.example.data.model.SubtitleColorOption
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.TrackOption
import com.example.data.subtitle.OnlineSubtitleResult
import com.example.data.subtitle.SubtitleSearchRepository
import com.example.ui.theme.LocalPixashColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoSubtitlesSheet(
    embeddedTracks: List<TrackOption>,
    externalEnabled: Boolean,
    externalName: String?,
    subtitleDelayMs: Long,
    subtitleStyle: SubtitleStyleConfig,
    onSelectEmbedded: (TrackOption?) -> Unit,
    onLoadExternalFile: () -> Unit,
    onOpenOnlineSearch: () -> Unit,
    onAdjustDelay: (Long) -> Unit,
    onResetDelay: () -> Unit,
    onSelectSizePreset: (SubtitleSizeOption) -> Unit,
    onUpdateStyle: ((SubtitleStyleConfig) -> SubtitleStyleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current

    VideoPlayerOverlayPanel(
        title = stringResource(R.string.subtitles),
        headerIcon = Icons.Rounded.Subtitles,
        onDismiss = onDismiss,
        testTag = "video_subtitles_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Local file (.srt/.vtt/.ass/.ssa) & Online Subtitle Search actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassPill(
                    selected = externalEnabled,
                    onClick = onLoadExternalFile,
                    modifier = Modifier.weight(1f).height(46.dp).testTag("load_external_sub_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.FileOpen,
                            contentDescription = null,
                            tint = if (externalEnabled) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (externalEnabled && externalName != null) externalName else "Local Sub",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (externalEnabled) glass.onSelectedContainer else glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LiquidGlassPill(
                    selected = true,
                    onClick = {
                        onDismiss()
                        onOpenOnlineSearch()
                    },
                    modifier = Modifier.weight(1f).height(46.dp).testTag("online_sub_search_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Search Online",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            maxLines = 1
                        )
                    }
                }
            }

            // Track List (Off + Embedded tracks)
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectEmbedded(null) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.disable_subtitles),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        val allDisabled = !externalEnabled && embeddedTracks.none { it.isSelected }
                        if (allDisabled) Icon(Icons.Rounded.Check, contentDescription = "Off", tint = glass.accentGlow)
                    }

                    embeddedTracks.forEach { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectEmbedded(sub) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sub.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (!externalEnabled && sub.isSelected) glass.accentGlow else glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!externalEnabled && sub.isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = glass.accentGlow)
                            }
                        }
                    }
                }
            }

            // Subtitle Sync Delay (+/- ms)
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = glass.secondaryAccentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.subtitle_delay),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${if (subtitleDelayMs > 0) "+" else ""}${subtitleDelayMs} ms",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = glass.secondaryAccentGlow
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("-500ms" to -500L, "-100ms" to -100L).forEach { (lbl, delta) ->
                            LiquidGlassPill(
                                onClick = { onAdjustDelay(delta) },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                            }
                        }
                        LiquidGlassPill(
                            selected = subtitleDelayMs == 0L,
                            onClick = onResetDelay,
                            modifier = Modifier.weight(0.8f).height(34.dp)
                        ) {
                            Text(
                                "0ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (subtitleDelayMs == 0L) glass.onSelectedContainer else glass.textPrimary
                            )
                        }
                        listOf("+100ms" to 100L, "+500ms" to 500L).forEach { (lbl, delta) ->
                            LiquidGlassPill(
                                onClick = { onAdjustDelay(delta) },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = glass.textPrimary)
                            }
                        }
                    }
                }
            }

            // Subtitle Styling Controls + Live Preview
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TextFields, contentDescription = null, tint = glass.accentGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.subtitle_appearance),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                    }

                    // Live Style Preview Box (frosted dark stage without solid navy)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.56f),
                                        glass.accentGlow.copy(alpha = 0.14f),
                                        Color.Black.copy(alpha = 0.48f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(glass.glassBorderHighlight, glass.glassBorderEdge)),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        StyledSubtitleText(
                            text = "Pixash Play Subtitles",
                            style = subtitleStyle.copy(fontSizeSp = subtitleStyle.fontSizeSp.coerceIn(12f, 26f))
                        )
                    }

                    // Text Size slider + Quick presets
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Text Size", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary, modifier = Modifier.weight(1f))
                        Text("${subtitleStyle.fontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.labelLarge, color = glass.accentGlow)
                    }
                    LiquidGlassSlider(
                        value = subtitleStyle.fontSizeSp,
                        onValueChange = { sp -> onUpdateStyle { it.copy(fontSizeSp = sp) } },
                        valueRange = 12f..34f,
                        accentColor = glass.accentGlow,
                        modifier = Modifier.testTag("subtitle_size_slider")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SubtitleSizeOption.entries.forEach { opt ->
                            val selected = kotlin.math.abs(subtitleStyle.fontSizeSp - opt.fontSizeSp) < 1f
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onSelectSizePreset(opt) },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text(
                                    opt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }

                    // Text Color Swatches
                    Text("Text Color", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SubtitleColorOption.entries.forEach { colorOpt ->
                            val selected = subtitleStyle.textColor == colorOpt
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorOpt.argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) glass.accentGlow else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    )
                                    .clickable { onUpdateStyle { it.copy(textColor = colorOpt) } }
                                    .testTag("sub_color_${colorOpt.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = colorOpt.label, tint = Color.Black, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // Background Options
                    Text("Background", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SubtitleBackgroundOption.entries.forEach { bgOpt ->
                            val selected = subtitleStyle.background == bgOpt
                            LiquidGlassPill(
                                selected = selected,
                                onClick = { onUpdateStyle { it.copy(background = bgOpt) } },
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text(
                                    bgOpt.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) glass.onSelectedContainer else glass.textPrimary
                                )
                            }
                        }
                    }

                    // Position Control
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Vertical Position", style = MaterialTheme.typography.labelLarge, color = glass.textPrimary, modifier = Modifier.weight(1f))
                        val posPct = (subtitleStyle.bottomMarginFraction * 100).roundToInt()
                        Text("${posPct}% from bottom", style = MaterialTheme.typography.labelMedium, color = glass.secondaryAccentGlow)
                    }
                    LiquidGlassSlider(
                        value = subtitleStyle.bottomMarginFraction,
                        onValueChange = { frac -> onUpdateStyle { it.copy(bottomMarginFraction = frac.coerceIn(0.04f, 0.82f)) } },
                        valueRange = 0.04f..0.82f,
                        accentColor = glass.secondaryAccentGlow,
                        modifier = Modifier.testTag("subtitle_position_slider")
                    )

                    // Outline & Bold toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Outline", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = subtitleStyle.outlineEnabled,
                                onCheckedChange = { checked -> onUpdateStyle { it.copy(outlineEnabled = checked) } },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = glass.accentGlow.copy(alpha = 0.72f),
                                    checkedThumbColor = Color.White,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("subtitle_outline_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bold Font", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = subtitleStyle.isBold,
                                onCheckedChange = { checked -> onUpdateStyle { it.copy(isBold = checked) } },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = glass.secondaryAccentGlow.copy(alpha = 0.72f),
                                    checkedThumbColor = Color.White,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("subtitle_bold_switch")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun StyledSubtitleText(
    text: String,
    style: SubtitleStyleConfig,
    modifier: Modifier = Modifier
) {
    val bgAlpha = style.background.alpha
    val textColor = Color(style.textColor.argb)
    val shadow = if (style.outlineEnabled) {
        Shadow(
            color = Color.Black,
            offset = Offset(1.5f, 1.5f),
            blurRadius = 4f
        )
    } else null

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (bgAlpha > 0f) Color.Black.copy(alpha = bgAlpha) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        if (style.outlineEnabled) {
            // Subtle multi-directional dark shadow/stroke base
            Text(
                text = text,
                color = Color.Black.copy(alpha = 0.85f),
                fontSize = style.fontSizeSp.sp,
                fontWeight = if (style.isBold) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge.copy(
                    shadow = Shadow(color = Color.Black, offset = Offset(-1.5f, -1.5f), blurRadius = 3f)
                )
            )
        }
        Text(
            text = text,
            color = textColor,
            fontSize = style.fontSizeSp.sp,
            fontWeight = if (style.isBold) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge.copy(shadow = shadow)
        )
    }
}

@Composable
fun OnlineSubtitleSearchDialog(
    videoTitle: String,
    isSearching: Boolean,
    isDownloading: Boolean,
    results: List<OnlineSubtitleResult>,
    errorMessage: String?,
    onSearch: (query: String, lang: String) -> Unit,
    onSelectResult: (OnlineSubtitleResult) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var query by remember(videoTitle) {
        mutableStateOf(SubtitleSearchRepository.buildCleanQueryFromTitle(videoTitle))
    }
    var selectedLang by remember { mutableStateOf("en") }
    val langs = listOf("en" to "English", "bn" to "Bengali", "hi" to "Hindi", "es" to "Spanish", "ar" to "Arabic", "all" to "Any")

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.subtitle_search_online),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Movie / Video title") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("online_sub_query_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                langs.forEach { (code, label) ->
                    val active = selectedLang == code
                    LiquidGlassPill(
                        selected = active,
                        onClick = { selectedLang = code },
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }

            val canSearch = query.isNotBlank() && !isSearching && !isDownloading
            LiquidGlassPill(
                selected = canSearch,
                onClick = { if (canSearch) onSearch(query, selectedLang) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("online_sub_search_submit")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSearching || isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = glass.onSelectedContainer
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isDownloading) "Downloading…" else "Searching…",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (canSearch) glass.onSelectedContainer else glass.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Search Subtitles",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canSearch) glass.onSelectedContainer else glass.textSecondary
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.secondaryAccentGlow
                )
            }

            if (results.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = results,
                        key = { "${it.downloadUrl}_${it.title}" },
                        contentType = { "online_subtitle_row" }
                    ) { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.glassBorderHighlight.copy(alpha = 0.10f))
                                .clickable(enabled = !isDownloading) {
                                    onSelectResult(res)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = res.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${res.language.uppercase(Locale.US)} • ${res.format.uppercase(Locale.US)} • ${res.source}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.accentGlow
                                )
                            }
                            Icon(Icons.Rounded.CloudDownload, contentDescription = "Download", tint = glass.accentGlow, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
fun VideoTracksSheet(
    audioTracks: List<TrackOption>,
    embeddedSubtitleTracks: List<TrackOption>,
    externalSubtitlesEnabled: Boolean,
    externalSubtitleName: String?,
    subtitleDelayMs: Long,
    audioDelayMs: Long,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSelectEmbeddedSubtitle: (TrackOption?) -> Unit,
    onOpenAudioEqSync: () -> Unit,
    onOpenSubtitleDelayStyle: () -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onOpenOnlineSubtitleSearch: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current

    VideoPlayerOverlayPanel(
        title = "Audio & Subtitles",
        headerIcon = Icons.Rounded.Subtitles,
        onDismiss = onDismiss,
        testTag = "video_tracks_sheet"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Audio Tracks Section
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Audiotrack,
                            contentDescription = null,
                            tint = glass.accentGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.audio_tracks),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenAudioEqSync()
                            },
                            modifier = Modifier.testTag("tracks_open_audio_eq_button")
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (audioDelayMs != 0L) "EQ & Sync (${audioDelayMs}ms)" else "EQ & Sync",
                                color = glass.accentGlow
                            )
                        }
                    }

                    if (audioTracks.isEmpty()) {
                        Text(
                            text = "No selectable audio tracks detected",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        audioTracks.forEachIndexed { idx, track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectAudioTrack(track) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                                    .testTag("tracks_audio_item_$idx"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = track.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (track.isSelected) glass.accentGlow else glass.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (track.isSelected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = glass.accentGlow)
                                }
                            }
                        }
                    }
                }
            }

            // Subtitles Section
            LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Subtitles,
                            contentDescription = null,
                            tint = glass.secondaryAccentGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.subtitles),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenSubtitleDelayStyle()
                            },
                            modifier = Modifier.testTag("tracks_open_sub_style_button")
                        ) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (subtitleDelayMs != 0L) "Delay (${subtitleDelayMs}ms) & Style" else "Delay & Style",
                                color = glass.accentGlow
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassPill(
                            selected = externalSubtitlesEnabled,
                            onClick = onLoadExternalSubtitle,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("tracks_load_external_sub_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.FileOpen,
                                    contentDescription = null,
                                    tint = if (externalSubtitlesEnabled) glass.onSelectedContainer else glass.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (externalSubtitlesEnabled && externalSubtitleName != null) externalSubtitleName else "Load File",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (externalSubtitlesEnabled) glass.onSelectedContainer else glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        LiquidGlassPill(
                            selected = true,
                            onClick = {
                                onDismiss()
                                onOpenOnlineSubtitleSearch()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("tracks_online_sub_search_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = glass.onSelectedContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Search Online",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.onSelectedContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectEmbeddedSubtitle(null) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("tracks_sub_off"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.disable_subtitles),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        val allDisabled = !externalSubtitlesEnabled && embeddedSubtitleTracks.none { it.isSelected }
                        if (allDisabled) Icon(Icons.Rounded.Check, contentDescription = "Off", tint = glass.accentGlow)
                    }

                    embeddedSubtitleTracks.forEachIndexed { idx, sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectEmbeddedSubtitle(sub) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("tracks_sub_item_$idx"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sub.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (!externalSubtitlesEnabled && sub.isSelected) glass.accentGlow else glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!externalSubtitlesEnabled && sub.isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = glass.accentGlow)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

