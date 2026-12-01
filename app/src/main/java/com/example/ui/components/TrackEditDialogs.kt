package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.formatDuration
import com.example.data.repository.MediaDetailsInfo
import com.example.data.repository.MediaEditHelper
import com.example.ui.theme.LocalPixashColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun EditTrackInfoDialog(
    item: MediaItemModel,
    details: MediaDetailsInfo?,
    onSave: (title: String, artist: String, album: String, genre: String, year: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var title by remember(item.uri) { mutableStateOf(item.title) }
    var artist by remember(item.uri) { mutableStateOf(item.artist) }
    var album by remember(item.uri) { mutableStateOf(item.album) }
    var genre by remember(item.uri, details) { mutableStateOf(details?.genre?.ifBlank { item.genre } ?: item.genre) }
    var yearText by remember(item.uri, details) {
        val y = details?.year?.takeIf { it > 0 } ?: item.year
        mutableStateOf(if (y > 0) y.toString() else "")
    }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("edit_track_info_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.edit_info_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.field_title)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_title_input")
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(stringResource(R.string.field_artist)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_artist_input")
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(R.string.field_album)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_album_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text(stringResource(R.string.field_genre)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f).testTag("edit_genre_input")
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { raw -> yearText = raw.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.field_year)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.9f).testTag("edit_year_input")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = glass.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val canSave = title.isNotBlank()
                    LiquidGlassPill(
                        selected = canSave,
                        onClick = {
                            if (canSave) {
                                onSave(
                                    title.trim(),
                                    artist.trim(),
                                    album.trim(),
                                    genre.trim(),
                                    yearText.toIntOrNull() ?: 0
                                )
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("edit_info_save_button")
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canSave) glass.onSelectedContainer else glass.textSecondary,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
        }
    }
}

@Composable
fun RenameFileDialog(
    item: MediaItemModel,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val ext = remember(item.uri, item.displayName, item.filePath, item.isVideo) {
        MediaEditHelper.resolveOriginalExtension(item.displayName, item.filePath, item.isVideo)
    }
    val initialBaseName = remember(item.uri, ext) {
        val raw = item.displayName.ifBlank { item.title }
        val suffix = ".$ext"
        if (raw.endsWith(suffix, ignoreCase = true)) {
            raw.dropLast(suffix.length).ifBlank { item.title }
        } else {
            raw.substringBeforeLast('.').ifBlank { item.title }
        }
    }
    var fileName by remember(item.uri) { mutableStateOf(initialBaseName) }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("rename_file_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = glass.folderTintIcon)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.rename_file_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                singleLine = true,
                label = { Text(stringResource(R.string.rename_file_hint)) },
                trailingIcon = {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(glass.folderTintBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = ".$ext",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.folderTintIcon
                        )
                    }
                },
                supportingText = {
                    Text(
                        text = "Original format (.$ext) is locked and preserved automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("rename_file_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                val cleanedBase = fileName.trim().let { raw ->
                    val suffix = ".$ext"
                    if (raw.endsWith(suffix, ignoreCase = true)) {
                        raw.dropLast(suffix.length).trim()
                    } else {
                        raw
                    }
                }
                val canSave = cleanedBase.isNotBlank()
                LiquidGlassPill(
                    selected = canSave,
                    onClick = {
                        if (canSave) {
                            onConfirm(cleanedBase)
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("rename_file_save_button")
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (canSave) glass.onSelectedContainer else glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CropImageDialog(
    imageUri: Uri,
    aspectRatio: Float = 1f,
    onApply: (zoom: Float, offsetXFraction: Float, offsetYFraction: Float) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalPixashColors.current
    val density = LocalDensity.current

    val previewBitmap by produceState<Bitmap?>(initialValue = null, imageUri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, imageUri)
                    ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                        val maxSide = max(info.size.width, info.size.height)
                        if (maxSide > 720) {
                            val ratio = 720f / maxSide.toFloat()
                            dec.setTargetSize(
                                (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                                (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()
        }
    }

    var zoom by remember(imageUri) { mutableFloatStateOf(1.0f) }
    var offsetXFraction by remember(imageUri) { mutableFloatStateOf(0f) }
    var offsetYFraction by remember(imageUri) { mutableFloatStateOf(0f) }
    val safeAspect = aspectRatio.coerceIn(0.5f, 2.5f)
    val boxWidthDp = 260.dp
    val boxHeightDp = (260f / safeAspect).dp
    val boxWidthPx = with(density) { boxWidthDp.toPx() }
    val boxHeightPx = with(density) { boxHeightDp.toPx() }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("crop_image_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, tint = glass.folderTintIcon)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.crop_art_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (safeAspect > 1.2f) {
                    "Drag and zoom to frame the 16:9 thumbnail."
                } else {
                    stringResource(R.string.crop_art_subtitle)
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))

            val bmp = previewBitmap
            val imgW = (bmp?.width?.toFloat() ?: 1f).coerceAtLeast(1f)
            val imgH = (bmp?.height?.toFloat() ?: 1f).coerceAtLeast(1f)
            val baseScale = max(boxWidthPx / imgW, boxHeightPx / imgH)
            val dispW = imgW * baseScale * zoom
            val dispH = imgH * baseScale * zoom
            val maxShiftX = max(1f, (dispW - boxWidthPx) / 2f)
            val maxShiftY = max(1f, (dispH - boxHeightPx) / 2f)

            Box(
                modifier = Modifier
                    .width(boxWidthDp)
                    .height(boxHeightDp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.5.dp, glass.dividerColor, RoundedCornerShape(18.dp))
                    .pointerInput(zoom, imgW, imgH, safeAspect) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            if (dispW > boxWidthPx + 1f) {
                                offsetXFraction = (offsetXFraction + (dragAmount.x / maxShiftX))
                                    .coerceIn(-1f, 1f)
                            }
                            if (dispH > boxHeightPx + 1f) {
                                offsetYFraction = (offsetYFraction + (dragAmount.y / maxShiftY))
                                    .coerceIn(-1f, 1f)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Crop preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = offsetXFraction * maxShiftX
                                translationY = offsetYFraction * maxShiftY
                            }
                    )
                } else {
                    CircularProgressIndicator(color = glass.folderTintIcon)
                }

                // Rule-of-thirds overlay grid
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gridColor = Color.White.copy(alpha = 0.35f)
                    drawLine(
                        color = gridColor,
                        start = Offset(size.width / 3f, 0f),
                        end = Offset(size.width / 3f, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(size.width * 2f / 3f, 0f),
                        end = Offset(size.width * 2f / 3f, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height / 3f),
                        end = Offset(size.width, size.height / 3f),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, size.height * 2f / 3f),
                        end = Offset(size.width, size.height * 2f / 3f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stringResource(R.string.crop_zoom_label)} ${String.format("%.1fx", zoom)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    modifier = Modifier.width(80.dp)
                )
                LiquidGlassSlider(
                    value = zoom,
                    onValueChange = { zoom = it },
                    valueRange = 1f..4f,
                    accentColor = glass.accentGlow,
                    modifier = Modifier.weight(1f)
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
                val ready = bmp != null
                LiquidGlassPill(
                    selected = ready,
                    onClick = { if (ready) onApply(zoom, offsetXFraction, offsetYFraction) },
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("save_cropped_art_button")
                ) {
                    Text(
                        text = stringResource(R.string.apply_artwork),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (ready) glass.onSelectedContainer else glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TrimAudioDialog(
    item: MediaItemModel,
    isProcessing: Boolean,
    onTrim: (startMs: Long, endMs: Long, outputName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val totalMs = item.durationMs.coerceAtLeast(1000L)
    var range by remember(item.uri) { mutableStateOf(0f..totalMs.toFloat()) }
    var outputName by remember(item.uri) { mutableStateOf("${item.title}_trim") }

    val startMs = range.start.roundToLong().coerceIn(0L, totalMs)
    val endMs = range.endInclusive.roundToLong().coerceIn(startMs, totalMs)
    val clipDurationMs = (endMs - startMs).coerceAtLeast(0L)

    LiquidGlassDialog(onDismissRequest = { if (!isProcessing) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("trim_audio_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = glass.accentGlow)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.trim_audio_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Start: ${formatDuration(startMs)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.accentGlow
                )
                Text(
                    text = "Clip: ${formatDuration(clipDurationMs)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = "End: ${formatDuration(endMs)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.secondaryAccentGlow
                )
            }

            RangeSlider(
                value = range,
                onValueChange = { updated ->
                    if (updated.endInclusive - updated.start >= 500f) {
                        range = updated
                    }
                },
                valueRange = 0f..totalMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = glass.selectedContainer,
                    activeTrackColor = glass.folderTintIcon,
                    inactiveTrackColor = glass.dividerColor
                )
            )

            // Quick 1-second nudge buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LiquidGlassPill(
                        onClick = {
                            val nextStart = (range.start - 1000f).coerceAtLeast(0f)
                            range = nextStart..range.endInclusive
                        },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("-1s", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    LiquidGlassPill(
                        onClick = {
                            val nextStart = (range.start + 1000f).coerceAtMost(range.endInclusive - 500f)
                            range = nextStart..range.endInclusive
                        },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("+1s", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LiquidGlassPill(
                        onClick = {
                            val nextEnd = (range.endInclusive - 1000f).coerceAtLeast(range.start + 500f)
                            range = range.start..nextEnd
                        },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("-1s", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    LiquidGlassPill(
                        onClick = {
                            val nextEnd = (range.endInclusive + 1000f).coerceAtMost(totalMs.toFloat())
                            range = range.start..nextEnd
                        },
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("+1s", style = MaterialTheme.typography.labelMedium, color = glass.textPrimary, modifier = Modifier.padding(horizontal = 12.dp))
                    }
                }
            }

            OutlinedTextField(
                value = outputName,
                onValueChange = { outputName = it },
                singleLine = true,
                label = { Text(stringResource(R.string.trim_output_name_hint)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("trim_output_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = glass.accentGlow)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.trim_processing),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.accentGlow
                    )
                } else {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    val canSave = outputName.isNotBlank() && clipDurationMs >= 500L
                    LiquidGlassPill(
                        selected = canSave,
                        onClick = { if (canSave) onTrim(startMs, endMs, outputName.trim()) },
                        modifier = Modifier
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("trim_save_button")
                    ) {
                        Text(
                            text = stringResource(R.string.trim_save_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canSave) glass.onSelectedContainer else glass.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteConfirmationDialog(
    item: MediaItemModel,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.delete_confirm_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            Text(
                text = stringResource(R.string.delete_confirm_message, item.title),
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.72f),
                                    Color(0xFFB91C1C).copy(alpha = 0.56f)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.48f), RoundedCornerShape(50))
                        .testTag("confirm_delete_button")
                ) {
                    TextButton(
                        onClick = {
                            onConfirm()
                            onDismiss()
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
