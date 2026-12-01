package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.formatDuration
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.LyricsUiState

@Composable
fun LiveLyricTickerPill(
    lyricsState: LyricsUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val parsed = lyricsState.parsedLrc ?: return
    val glass = LocalPixashColors.current
    val activeLine = parsed.lines.getOrNull(lyricsState.activeLineIndex)?.text?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.lyrics_instrumental)

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .minimumInteractiveComponentSize()
            .testTag("live_lyric_preview_pill"),
        shape = RoundedCornerShape(18.dp),
        glowAccent = true,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = stringResource(R.string.lyrics_title),
                tint = glass.accentGlow,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            AnimatedContent(
                targetState = activeLine,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "live_lyric_ticker",
                modifier = Modifier.weight(1f)
            ) { lineText ->
                Text(
                    text = lineText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.lyrics_view_all),
                tint = glass.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SynchronizedLyricsPanel(
    lyricsState: LyricsUiState,
    onSeekToLine: (Long) -> Unit,
    onPickLrcFile: () -> Unit,
    onLinkFolder: () -> Unit,
    onRescan: () -> Unit,
    onAdjustSync: (Long) -> Unit,
    onResetSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val listState = rememberLazyListState()
    val parsed = lyricsState.parsedLrc

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .testTag("synchronized_lyrics_panel"),
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        glowAccent = parsed != null
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Toolbar header inside lyrics card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = glass.accentGlow,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = parsed?.sourceName ?: stringResource(R.string.lyrics_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (parsed != null && (!parsed.artist.isNullOrBlank() || !parsed.title.isNullOrBlank())) {
                        Text(
                            text = listOfNotNull(parsed.title, parsed.artist).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (parsed != null) {
                    // Sync delay adjuster (-250ms / +250ms)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(glass.glassFillBottom.copy(alpha = 0.6f))
                            .border(1.dp, glass.glassBorderEdge, RoundedCornerShape(50))
                    ) {
                        IconButton(
                            onClick = { onAdjustSync(-250L) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("lyrics_sync_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Advance lyrics 0.25s",
                                tint = glass.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        val syncSeconds = lyricsState.syncDelayMs / 1000.0
                        val syncText = if (lyricsState.syncDelayMs == 0L) {
                            stringResource(R.string.lyrics_sync_delay)
                        } else {
                            String.format("%+.2fs", syncSeconds)
                        }
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (lyricsState.syncDelayMs == 0L) glass.textSecondary else glass.accentGlow,
                            modifier = Modifier
                                .clickable(onClick = onResetSync)
                                .padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { onAdjustSync(250L) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("lyrics_sync_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Delay lyrics 0.25s",
                                tint = glass.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onPickLrcFile,
                    modifier = Modifier.testTag("lyrics_toolbar_pick_file")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = stringResource(R.string.lyrics_pick_file),
                        tint = glass.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onLinkFolder,
                    modifier = Modifier.testTag("lyrics_toolbar_link_folder")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = stringResource(R.string.lyrics_link_folder),
                        tint = glass.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(glass.glassBorderEdge.copy(alpha = 0.4f))
            )

            when {
                lyricsState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = glass.accentGlow,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.lyrics_searching),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                parsed == null || parsed.lines.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = glass.accentGlow.copy(alpha = 0.85f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.lyrics_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.lyrics_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassPill(
                                selected = true,
                                onClick = onPickLrcFile,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .testTag("lyrics_pick_file_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.lyrics_pick_file),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }

                            LiquidGlassPill(
                                selected = false,
                                onClick = onLinkFolder,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .testTag("lyrics_link_folder_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.lyrics_link_folder),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }

                            LiquidGlassIconButton(
                                onClick = onRescan,
                                size = 40.dp,
                                modifier = Modifier.testTag("lyrics_rescan_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.lyrics_rescan),
                                    tint = glass.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val density = LocalDensity.current
                        val centerOffsetPx = with(density) { (maxHeight * 0.34f).roundToPx() }

                        LaunchedEffect(lyricsState.activeLineIndex, parsed.lines.size) {
                            val idx = lyricsState.activeLineIndex
                            if (idx in parsed.lines.indices && !listState.isScrollInProgress) {
                                listState.animateScrollToItem(
                                    index = idx,
                                    scrollOffset = -centerOffsetPx
                                )
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = parsed.lines,
                                key = { index, line -> "${index}_${line.timestampMs}" },
                                contentType = { _, _ -> "lyric_line" }
                            ) { index, line ->
                                val isActive = index == lyricsState.activeLineIndex
                                val isPast = lyricsState.activeLineIndex >= 0 && index < lyricsState.activeLineIndex
                                val displayText = line.text.ifBlank { stringResource(R.string.lyrics_instrumental) }

                                val textColor by animateColorAsState(
                                    targetValue = when {
                                        isActive -> Color.White
                                        isPast -> glass.textSecondary.copy(alpha = 0.45f)
                                        else -> glass.textPrimary.copy(alpha = 0.68f)
                                    },
                                    animationSpec = tween(220),
                                    label = "lyric_color"
                                )

                                val rowModifier = if (isActive) {
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    glass.accentGlow.copy(alpha = if (glass.isDark) 0.36f else 0.58f),
                                                    glass.secondaryAccentGlow.copy(alpha = if (glass.isDark) 0.24f else 0.42f),
                                                    Color.White.copy(alpha = if (glass.isDark) 0.12f else 0.36f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.horizontalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.72f),
                                                    glass.accentGlow.copy(alpha = 0.45f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                }

                                Row(
                                    modifier = rowModifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(role = Role.Button) { onSeekToLine(line.timestampMs) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("lyric_line_$index"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = displayText,
                                        style = if (isActive) {
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 18.sp,
                                                lineHeight = 24.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            MaterialTheme.typography.bodyLarge.copy(
                                                fontSize = 15.sp,
                                                lineHeight = 21.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        color = textColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isActive) {
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = formatDuration(line.timestampMs),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White.copy(alpha = 0.92f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
