package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPixashColors
import kotlin.math.abs

@Composable
fun MosaicCoverArtwork(
    artUris: List<String>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp
) {
    val glass = LocalPixashColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val distinct = artUris.filter { it.isNotBlank() }.distinct()

    if (distinct.size <= 1) {
        MediaArtworkThumb(
            uri = distinct.firstOrNull(),
            mediaId = abs(contentDescription.hashCode()).toLong().coerceAtLeast(1L),
            isVideo = false,
            contentDescription = contentDescription,
            modifier = modifier,
            cornerRadius = cornerRadius
        )
        return
    }

    val quadUris = List(4) { idx -> distinct[idx % distinct.size] }
    Column(
        modifier = modifier
            .clip(shape)
            .background(glass.folderTintBg),
        verticalArrangement = Arrangement.spacedBy(1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            MediaArtworkThumb(
                uri = quadUris[0],
                mediaId = 1L,
                isVideo = false,
                contentDescription = contentDescription,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                cornerRadius = 0.dp
            )
            MediaArtworkThumb(
                uri = quadUris[1],
                mediaId = 2L,
                isVideo = false,
                contentDescription = contentDescription,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                cornerRadius = 0.dp
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            MediaArtworkThumb(
                uri = quadUris[2],
                mediaId = 3L,
                isVideo = false,
                contentDescription = contentDescription,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                cornerRadius = 0.dp
            )
            MediaArtworkThumb(
                uri = quadUris[3],
                mediaId = 4L,
                isVideo = false,
                contentDescription = contentDescription,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                cornerRadius = 0.dp
            )
        }
    }
}

@Composable
fun RoundArtistAvatar(
    artUri: String?,
    artistName: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val initial = artistName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(glass.folderTintBg)
            .border(1.dp, glass.dividerColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!artUri.isNullOrBlank()) {
            MediaArtworkThumb(
                uri = artUri,
                mediaId = abs(artistName.hashCode()).toLong().coerceAtLeast(1L),
                isVideo = false,
                contentDescription = artistName,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 200.dp
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.folderTintIcon
            )
        }
    }
}

fun resolveGenreTileBrush(paletteIndex: Int, isDarkTheme: Boolean): Brush {
    val darkPalettes = listOf(
        Color(0xFF312E81) to Color(0xFF6D28D9),
        Color(0xFF0F766E) to Color(0xFF0369A1),
        Color(0xFF9D174D) to Color(0xFF7C2D12),
        Color(0xFF1D4ED8) to Color(0xFF0E7490),
        Color(0xFF065F46) to Color(0xFF3F6212),
        Color(0xFF7E22CE) to Color(0xFFBE185D),
        Color(0xFFB45309) to Color(0xFF991B1B),
        Color(0xFF3730A3) to Color(0xFF1E3A8A)
    )
    val lightPalettes = listOf(
        Color(0xFF4F46E5) to Color(0xFF9333EA),
        Color(0xFF0D9488) to Color(0xFF0284C7),
        Color(0xFFDB2777) to Color(0xFFEA580C),
        Color(0xFF2563EB) to Color(0xFF06B6D4),
        Color(0xFF059669) to Color(0xFF65A30D),
        Color(0xFF9333EA) to Color(0xFFE11D48),
        Color(0xFFD97706) to Color(0xFFDC2626),
        Color(0xFF4338CA) to Color(0xFF1D4ED8)
    )
    val list = if (isDarkTheme) darkPalettes else lightPalettes
    val pair = list[abs(paletteIndex) % list.size]
    return Brush.linearGradient(colors = listOf(pair.first, pair.second))
}
