package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.playback.PlaybackContentionGuard
import com.example.ui.theme.LocalPixashColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") animateAurora: Boolean = false,
    @Suppress("UNUSED_PARAMETER") suppressBackgroundCanvas: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.backgroundTop),
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    opaque: Boolean = false,
    glowAccent: Boolean = false,
    accentTinted: Boolean = false,
    lightweight: Boolean = false,
    @Suppress("UNUSED_PARAMETER") blurRadius: Dp? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current

    val containerColor = when {
        accentTinted -> glass.folderTintBg
        opaque -> glass.cardColor
        elevated -> glass.cardElevated
        else -> glass.cardColor
    }

    val borderColor = when {
        glowAccent -> glass.selectedContainer.copy(alpha = if (glass.isDark) 0.55f else 0.75f)
        accentTinted -> glass.folderTintIcon.copy(alpha = 0.25f)
        else -> glass.dividerColor.copy(alpha = if (glass.isDark) 0.9f else 0.65f)
    }

    val interactionSource: MutableInteractionSource?
    val styledModifier: Modifier
    if (lightweight) {
        interactionSource = null
        styledModifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(width = if (glowAccent) 1.25.dp else 1.dp, color = borderColor, shape = shape)
    } else {
        val localInteractionSource = remember { MutableInteractionSource() }
        interactionSource = localInteractionSource
        val isPressed by localInteractionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (onClick != null && isPressed) 0.985f else 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "surface_press_scale"
        )
        val elevationDp = when {
            opaque -> if (glass.isDark) 6.dp else 10.dp
            elevated -> if (glass.isDark) 3.dp else 6.dp
            else -> if (glass.isDark) 1.dp else 3.dp
        }
        styledModifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = elevationDp,
                shape = shape,
                ambientColor = glass.glassShadow,
                spotColor = glass.glassShadow
            )
            .clip(shape)
            .background(containerColor)
            .border(width = if (glowAccent) 1.25.dp else 1.dp, color = borderColor, shape = shape)
    }

    val interactiveModifier = when {
        onClick != null && onLongClick != null -> {
            if (interactionSource != null) {
                styledModifier.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            } else {
                styledModifier.combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            }
        }
        onClick != null -> {
            if (interactionSource != null) {
                styledModifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
            } else {
                styledModifier.clickable(
                    role = Role.Button,
                    onClick = onClick
                )
            }
        }
        else -> styledModifier
    }

    Box(modifier = interactiveModifier, content = content)
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current
    val shape = RoundedCornerShape(50)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "pill_press_scale"
    )

    val containerColor = if (selected) glass.selectedContainer else glass.cardColor
    val borderColor = if (selected) glass.selectedContainer else glass.dividerColor
    val contentColor = if (selected) glass.onSelectedContainer else glass.textPrimary

    val mod = modifier
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .shadow(
            elevation = if (selected) 3.dp else if (glass.isDark) 0.dp else 2.dp,
            shape = shape,
            ambientColor = glass.glassShadow,
            spotColor = glass.glassShadow
        )
        .clip(shape)
        .background(containerColor)
        .border(1.dp, borderColor, shape)
        .let {
            if (onClick != null) {
                it.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
            } else it
        }

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = mod,
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "icon_btn_press_scale"
    )

    val containerColor = if (highlighted) glass.selectedContainer else glass.cardColor
    val borderColor = if (highlighted) glass.selectedContainer else glass.dividerColor.copy(alpha = 0.7f)
    val contentColor = if (highlighted) glass.onSelectedContainer else glass.textPrimary

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .size(size)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .shadow(
                    elevation = if (glass.isDark) 2.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow
                )
                .clip(CircleShape)
                .background(containerColor)
                .border(1.dp, borderColor, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    accentColor: Color = LocalPixashColors.current.selectedContainer,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val glass = LocalPixashColors.current
    val density = LocalDensity.current
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.2f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "slider_thumb_scale"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbSize = 18.dp
        val thumbPx = with(density) { thumbSize.toPx() }
        val totalPx = constraints.maxWidth.toFloat().coerceAtLeast(thumbPx + 1f)
        val usablePx = (totalPx - thumbPx).coerceAtLeast(1f)

        val currentOnValueChange by rememberUpdatedState(onValueChange)
        val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
        val currentValueRange by rememberUpdatedState(valueRange)

        val gestureMod = if (enabled) {
            Modifier
                .pointerInput(enabled) {
                    detectTapGestures { offset ->
                        val activeRange = currentValueRange
                        val activeSpan = (activeRange.endInclusive - activeRange.start).takeIf { it > 0f } ?: 1f
                        val liveUsablePx = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                        val frac = ((offset.x - thumbPx / 2f) / liveUsablePx).coerceIn(0f, 1f)
                        currentOnValueChange(activeRange.start + frac * activeSpan)
                        currentOnValueChangeFinished?.invoke()
                    }
                }
                .pointerInput(enabled) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val activeRange = currentValueRange
                            val activeSpan = (activeRange.endInclusive - activeRange.start).takeIf { it > 0f } ?: 1f
                            val liveUsablePx = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                            val frac = ((offset.x - thumbPx / 2f) / liveUsablePx).coerceIn(0f, 1f)
                            currentOnValueChange(activeRange.start + frac * activeSpan)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val activeRange = currentValueRange
                            val activeSpan = (activeRange.endInclusive - activeRange.start).takeIf { it > 0f } ?: 1f
                            val liveUsablePx = (size.width.toFloat() - thumbPx).coerceAtLeast(1f)
                            val frac = ((change.position.x - thumbPx / 2f) / liveUsablePx).coerceIn(0f, 1f)
                            currentOnValueChange(activeRange.start + frac * activeSpan)
                        },
                        onDragEnd = {
                            isDragging = false
                            currentOnValueChangeFinished?.invoke()
                        },
                        onDragCancel = {
                            isDragging = false
                            currentOnValueChangeFinished?.invoke()
                        }
                    )
                }
        } else Modifier

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureMod),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(glass.dividerColor.copy(alpha = if (glass.isDark) 0.9f else 0.95f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(normalized)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor.copy(alpha = if (enabled) 1f else 0.45f))
                )
            }

            val offsetX = (normalized * usablePx).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, 0) }
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(
                        elevation = if (enabled) 4.dp else 1.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.25f),
                        spotColor = Color.Black.copy(alpha = 0.25f)
                    )
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (enabled) 1f else 0.5f))
                    .border(2.dp, glass.cardColor, CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiquidGlassBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalPixashColors.current
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = glass.cardColor,
        contentColor = glass.textPrimary,
        scrimColor = Color.Black.copy(alpha = if (glass.isDark) 0.56f else 0.34f),
        shape = sheetShape,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(glass.cardColor)
                .border(width = 1.dp, color = glass.dividerColor, shape = sheetShape)
                .padding(bottom = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(glass.dividerColor)
            )
            content()
        }
    }
}

@Composable
fun LiquidGlassDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalPixashColors.current
    val shape = RoundedCornerShape(26.dp)

    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.28f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(shape)
                .background(glass.cardColor)
                .border(width = 1.dp, color = glass.dividerColor, shape = shape),
            content = content
        )
    }
}

@Composable
fun AudioWaveformIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barColor: Color? = null
) {
    val glass = LocalPixashColors.current
    val resolvedBarColor = barColor ?: glass.selectedContainer

    var isForeground by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { isForeground = true }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { isForeground = false }

    val isScrolling = LocalIsListScrolling.current
    val heights = if (isPlaying && isForeground && !isScrolling) {
        val transition = rememberInfiniteTransition(label = "wave")
        val phase1 by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(460), RepeatMode.Reverse),
            label = "b1"
        )
        val phase2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(560), RepeatMode.Reverse),
            label = "b2"
        )
        val phase3 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(400), RepeatMode.Reverse),
            label = "b3"
        )
        listOf(phase1, phase2, phase3)
    } else {
        listOf(0.35f, 0.55f, 0.35f)
    }
    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * frac).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(resolvedBarColor)
            )
        }
    }
}

val LocalIsListScrolling = compositionLocalOf { false }

private val VideoThumbDecodeSemaphore = Semaphore(2)

object VideoThumbCache {
    private val maxBytes: Int = (Runtime.getRuntime().maxMemory() / 16L)
        .toInt()
        .coerceIn(4 * 1024 * 1024, 16 * 1024 * 1024)

    val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return if (value.isRecycled) 1 else value.allocationByteCount.coerceAtLeast(1)
        }
    }

    fun getValid(key: String): Bitmap? {
        val bmp = cache.get(key) ?: return null
        return if (bmp.isRecycled) {
            cache.remove(key)
            null
        } else bmp
    }

    fun invalidateUri(uri: String) {
        val keys = cache.snapshot().keys.toList()
        keys.forEach { key ->
            if (key == uri || key.startsWith("$uri@")) {
                cache.remove(key)
            }
        }
    }
}

@Composable
fun MediaArtworkThumb(
    uri: String?,
    mediaId: Long,
    isVideo: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val glass = LocalPixashColors.current
    val shape = RoundedCornerShape(cornerRadius)

    BoxWithConstraints(modifier = modifier) {
        val targetWidthPx = remember(maxWidth, density) {
            val raw = with(density) { maxWidth.toPx() }
            if (raw.isFinite() && raw > 0f) raw.roundToInt().coerceIn(96, 640) else 256
        }
        val targetHeightPx = remember(maxHeight, density) {
            val raw = with(density) { maxHeight.toPx() }
            if (raw.isFinite() && raw > 0f) raw.roundToInt().coerceIn(96, 640) else 256
        }

        val isCustomArtFile = uri != null && (uri.startsWith("file:") || uri.contains("/artwork/"))

        if (isVideo && !isCustomArtFile) {
            val isScrolling = LocalIsListScrolling.current
            val isVideoPlaying by PlaybackContentionGuard.videoPlaybackActiveFlow.collectAsStateWithLifecycle()
            val cacheKey = remember(uri, targetWidthPx, targetHeightPx) {
                uri?.let { "$it@${targetWidthPx}x$targetHeightPx" }
            }
            val bitmap by produceState<Bitmap?>(
                initialValue = cacheKey?.let { VideoThumbCache.getValid(it) },
                uri,
                mediaId,
                cacheKey,
                isScrolling,
                isVideoPlaying
            ) {
                if (uri == null || cacheKey == null) return@produceState
                VideoThumbCache.getValid(cacheKey)?.let {
                    value = it
                    return@produceState
                }
                if (isScrolling || isVideoPlaying) return@produceState
                value = VideoThumbDecodeSemaphore.withPermit {
                    loadVideoThumbnail(
                        context = context,
                        uriString = uri,
                        mediaId = mediaId,
                        reqWidthPx = targetWidthPx.coerceAtMost(360),
                        reqHeightPx = targetHeightPx.coerceAtMost(240)
                    )
                }?.also { bmp ->
                    if (!bmp.isRecycled) {
                        VideoThumbCache.cache.put(cacheKey, bmp)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(glass.folderTintBg),
                contentAlignment = Alignment.Center
            ) {
                val safeBmp = bitmap?.takeIf { !it.isRecycled }
                if (safeBmp != null) {
                    Image(
                        bitmap = safeBmp.asImageBitmap(),
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = contentDescription,
                        tint = glass.folderTintIcon,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        } else {
            val request = remember(context, uri, targetWidthPx, targetHeightPx) {
                ImageRequest.Builder(context)
                    .data(uri)
                    .size(targetWidthPx, targetHeightPx)
                    .precision(Precision.INEXACT)
                    .allowRgb565(true)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                placeholder = painterResource(R.drawable.img_default_album_art),
                error = painterResource(R.drawable.img_default_album_art),
                fallback = painterResource(R.drawable.img_default_album_art),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(glass.folderTintBg)
            )
        }
    }
}

private suspend fun loadVideoThumbnail(
    context: Context,
    uriString: String,
    mediaId: Long,
    reqWidthPx: Int = 240,
    reqHeightPx: Int = 160
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val uri = Uri.parse(uriString)
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(uri, Size(reqWidthPx, reqHeightPx), null)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Video.Thumbnails.getThumbnail(
                context.contentResolver,
                mediaId,
                MediaStore.Video.Thumbnails.MINI_KIND,
                null
            )
        } ?: return@runCatching null

        if (raw.width > reqWidthPx * 2 || raw.height > reqHeightPx * 2) {
            val scale = minOf(reqWidthPx.toFloat() / raw.width, reqHeightPx.toFloat() / raw.height)
            val nw = (raw.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (raw.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(raw, nw, nh, true)
            if (scaled !== raw) raw.recycle()
            scaled
        } else {
            raw
        }
    }.getOrNull()
}
