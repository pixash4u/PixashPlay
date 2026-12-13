package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPixashColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SongsFastScroller(
    listState: LazyListState,
    totalSongsCount: Int,
    headerItemCount: Int,
    labelForSongIndex: (Int) -> String,
    modifier: Modifier = Modifier
) {
    if (totalSongsCount < 15) return
    val glass = LocalPixashColors.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var trackHeightPx by remember { mutableIntStateOf(0) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var activeSongIndex by remember { mutableIntStateOf(0) }

    val listFraction by remember(totalSongsCount, headerItemCount) {
        derivedStateOf {
            if (totalSongsCount <= 1) 0f
            else {
                val visible = (listState.firstVisibleItemIndex - headerItemCount).coerceIn(0, totalSongsCount - 1)
                (visible.toFloat() / (totalSongsCount - 1).toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    val currentFraction = if (isDragging) dragFraction else listFraction
    val thumbHeightDp = 48.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
    val usableHeightPx = (trackHeightPx.toFloat() - thumbHeightPx).coerceAtLeast(1f)
    val thumbOffsetY = (currentFraction * usableHeightPx).roundToInt()

    val latestTotal by rememberUpdatedState(totalSongsCount)
    val latestHeaderCount by rememberUpdatedState(headerItemCount)
    val latestLabelForSongIndex by rememberUpdatedState(labelForSongIndex)

    fun scrollToY(yPx: Float) {
        val maxUsable = (trackHeightPx.toFloat() - thumbHeightPx).coerceAtLeast(1f)
        val frac = ((yPx - thumbHeightPx / 2f) / maxUsable).coerceIn(0f, 1f)
        dragFraction = frac
        val songIdx = (frac * (latestTotal - 1).coerceAtLeast(0)).roundToInt()
            .coerceIn(0, (latestTotal - 1).coerceAtLeast(0))
        activeSongIndex = songIdx
        scope.launch {
            listState.scrollToItem(latestHeaderCount + songIdx)
        }
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val bubbleLabel = latestLabelForSongIndex(activeSongIndex)
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            0,
                            (thumbOffsetY - 4).coerceAtLeast(0)
                        )
                    }
                    .padding(end = 6.dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.selectedContainer)
                    .border(1.dp, glass.dividerColor, RoundedCornerShape(16.dp))
                    .widthIn(min = 44.dp, max = 140.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bubbleLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.onSelectedContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(48.dp)
                .onSizeChanged { trackHeightPx = it.height }
                .pointerInput(totalSongsCount) {
                    detectTapGestures { offset ->
                        isDragging = true
                        scrollToY(offset.y)
                        isDragging = false
                    }
                }
                .pointerInput(totalSongsCount) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            scrollToY(offset.y)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            scrollToY(change.position.y)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false }
                    )
                }
                .testTag("songs_fast_scroller"),
            contentAlignment = Alignment.TopEnd
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .offset { IntOffset(0, thumbOffsetY) }
                    .width(if (isDragging) 10.dp else 7.dp)
                    .height(thumbHeightDp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isDragging) glass.selectedContainer
                        else glass.folderTintIcon.copy(alpha = 0.72f)
                    )
                    .border(
                        width = 0.75.dp,
                        color = glass.dividerColor,
                        shape = RoundedCornerShape(50)
                    )
            )
        }
    }
}
