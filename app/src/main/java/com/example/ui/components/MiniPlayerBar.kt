package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PlayButtonStyle
import com.example.data.model.PlayerCustomizeConfig
import com.example.playback.AudioPlaybackState
import com.example.ui.screens.resolveCustomizedAccentColor
import com.example.ui.theme.LocalPixashColors
import kotlinx.coroutines.flow.StateFlow

@Composable
fun MiniPlayerBar(
    state: AudioPlaybackState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    customizeConfig: PlayerCustomizeConfig = PlayerCustomizeConfig(),
    positionMsFlow: StateFlow<Long>? = null
) {
    val item = state.currentItem ?: return
    val glass = LocalPixashColors.current

    val accentColor = resolveCustomizedAccentColor(customizeConfig, glass.accentGlow)
    val onAccent = if (accentColor.luminance() > 0.56f) Color(0xFF111113) else Color.White
    val cardCorner = customizeConfig.cornerRoundnessDp.coerceIn(14, 28).dp
    val artCorner = customizeConfig.cornerRoundnessDp.coerceIn(6, 16).dp
    val playBtnShape = when (customizeConfig.playButtonStyle) {
        PlayButtonStyle.CIRCLE -> CircleShape
        PlayButtonStyle.ROUNDED_SQUARE -> RoundedCornerShape(12.dp)
        PlayButtonStyle.PILL -> RoundedCornerShape(50)
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(cardCorner),
        elevated = true,
        opaque = true,
        onClick = onOpenNowPlaying
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaArtworkThumb(
                    uri = item.albumArtUri,
                    mediaId = item.id,
                    isVideo = false,
                    contentDescription = item.title,
                    modifier = Modifier.size(38.dp),
                    cornerRadius = artCorner
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .width(if (customizeConfig.playButtonStyle == PlayButtonStyle.PILL) 48.dp else 36.dp)
                        .height(36.dp)
                        .clip(playBtnShape)
                        .background(accentColor)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_player_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(glass.cardElevated)
                        .border(1.dp, glass.dividerColor, CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("mini_player_next"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = glass.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            MiniPlayerProgressBar(
                positionMsFlow = positionMsFlow,
                fallbackPositionMs = state.positionMs,
                durationMs = state.durationMs,
                accentColor = accentColor,
                trackColor = glass.dividerColor
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    positionMsFlow: StateFlow<Long>?,
    fallbackPositionMs: Long,
    durationMs: Long,
    accentColor: Color,
    trackColor: Color
) {
    val posMs = if (positionMsFlow != null) {
        val collected by positionMsFlow.collectAsStateWithLifecycle()
        collected
    } else {
        fallbackPositionMs
    }
    val progress = if (durationMs > 0L) {
        (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
    }
}
