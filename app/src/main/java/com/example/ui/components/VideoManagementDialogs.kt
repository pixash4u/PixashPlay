package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.IndeterminateCheckBox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.LocalPixashColors
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

@Composable
fun ThumbnailSourceDialog(
    onPickFromVideo: () -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("thumbnail_source_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Change video thumbnail",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Text(
                text = "Capture a frame directly from this video or choose a custom image from your gallery.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                elevated = true,
                onClick = {
                    onDismiss()
                    onPickFromVideo()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thumbnail_source_video_frame")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.folderTintBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = glass.folderTintIcon
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pick a frame from video",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "Scrub to any timestamp and set as cover",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
            }

            LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                elevated = true,
                onClick = {
                    onDismiss()
                    onPickFromGallery()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thumbnail_source_gallery")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.folderTintBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = glass.folderTintIcon
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pick image from gallery",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary
                        )
                        Text(
                            text = "Crop a 16:9 thumbnail from photos",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
fun VideoFramePickerDialog(
    item: MediaItemModel,
    isProcessing: Boolean = false,
    onExtractFrame: suspend (Long) -> Bitmap?,
    onApplyFrame: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val totalMs = item.durationMs.coerceAtLeast(1000L)
    var selectedPositionMs by remember(item.uri) {
        mutableLongStateOf((totalMs / 5L).coerceIn(0L, totalMs))
    }
    var previewBitmap by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    var isExtracting by remember(item.uri) { mutableStateOf(true) }

    LaunchedEffect(item.uri, selectedPositionMs) {
        isExtracting = true
        delay(120L)
        val bmp = onExtractFrame(selectedPositionMs)
        previewBitmap = bmp
        isExtracting = false
    }

    LiquidGlassDialog(onDismissRequest = { if (!isProcessing) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("video_frame_picker_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pick video frame",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .border(1.dp, glass.dividerColor, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected video frame",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isExtracting) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${formatDuration(selectedPositionMs)} / ${formatDuration(totalMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            LiquidGlassSlider(
                value = selectedPositionMs.toFloat(),
                onValueChange = { pos ->
                    selectedPositionMs = pos.roundToLong().coerceIn(0L, totalMs)
                },
                valueRange = 0f..totalMs.toFloat(),
                accentColor = glass.folderTintIcon,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_frame_picker_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isProcessing
                ) {
                    Text("Cancel", color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                val canApply = previewBitmap != null && !isProcessing
                LiquidGlassPill(
                    selected = canApply,
                    onClick = { if (canApply) onApplyFrame(selectedPositionMs) },
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("video_frame_apply_button")
                ) {
                    Text(
                        text = "Apply",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (canApply) glass.onSelectedContainer else glass.textSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MultiSelectTopBar(
    selectedCount: Int,
    totalCount: Int,
    onSelectAllToggle: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onMakePrivate: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val allSelected = totalCount > 0 && selectedCount >= totalCount

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("multi_select_top_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("multi_select_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit selection",
                    tint = glass.textPrimary
                )
            }

            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = onSelectAllToggle,
                modifier = Modifier.testTag("multi_select_all_button")
            ) {
                Icon(
                    imageVector = if (allSelected) {
                        Icons.Rounded.IndeterminateCheckBox
                    } else {
                        Icons.Rounded.CheckBox
                    },
                    contentDescription = if (allSelected) "Deselect all" else "Select all",
                    tint = glass.textPrimary
                )
            }

            IconButton(
                onClick = onAddToPlaylist,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("multi_select_playlist_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = "Add to playlist",
                    tint = if (selectedCount > 0) glass.textPrimary else glass.textSecondary
                )
            }

            if (onMakePrivate != null) {
                IconButton(
                    onClick = onMakePrivate,
                    enabled = selectedCount > 0,
                    modifier = Modifier.testTag("multi_select_make_private_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Make private",
                        tint = if (selectedCount > 0) MaterialTheme.colorScheme.primary else glass.textSecondary
                    )
                }
            }

            IconButton(
                onClick = onShare,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("multi_select_share_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share selected",
                    tint = if (selectedCount > 0) glass.textPrimary else glass.textSecondary
                )
            }

            IconButton(
                onClick = onDelete,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("multi_select_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = "Delete selected",
                    tint = if (selectedCount > 0) MaterialTheme.colorScheme.error else glass.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderOptionsSheet(
    folder: FolderGroup,
    onRenameFolder: () -> Unit,
    onHideFolder: () -> Unit,
    onDeleteFolderWithMedia: () -> Unit,
    onMakeFolderPrivate: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val mediaNounPlural = if (folder.isVideoFolder) "videos" else "songs"

    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("folder_options_sheet")
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append("${folder.itemCount} $mediaNounPlural")
                    if (folder.totalSizeBytes > 0L) {
                        append(" • ${formatFileSize(folder.totalSizeBytes)}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = glass.dividerColor)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onRenameFolder()
                    }
                    .padding(vertical = 14.dp)
                    .testTag("folder_action_rename"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = glass.textPrimary)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Rename folder display name",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
            }

            if (onMakeFolderPrivate != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onMakeFolderPrivate()
                        }
                        .padding(vertical = 14.dp)
                        .testTag("folder_action_make_private"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Make folder private",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onHideFolder()
                    }
                    .padding(vertical = 14.dp)
                    .testTag("folder_action_hide"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = glass.textPrimary)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Hide folder from library",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onDeleteFolderWithMedia()
                    }
                    .padding(vertical = 14.dp)
                    .testTag("folder_action_delete"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Delete folder with all $mediaNounPlural",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun RenameFolderDialog(
    folder: FolderGroup,
    onConfirm: (String) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var displayName by remember(folder.path) { mutableStateOf(folder.name) }

    LiquidGlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .testTag("rename_folder_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = glass.folderTintIcon)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Rename folder display name",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }
            Text(
                text = "Changes the folder label inside Pixash Play only. Files on device storage keep their real path.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                singleLine = true,
                label = { Text("Display name") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_folder_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!folder.name.equals(folder.rawFolderName, ignoreCase = false)) {
                    TextButton(
                        onClick = {
                            onResetDefault()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("rename_folder_reset_button")
                    ) {
                        Text("Reset", color = glass.textSecondary)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    val canSave = displayName.isNotBlank()
                    LiquidGlassPill(
                        selected = canSave,
                        onClick = {
                            if (canSave) {
                                onConfirm(displayName.trim())
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("rename_folder_save_button")
                    ) {
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canSave) glass.onSelectedContainer else glass.textSecondary,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteFolderWarningDialog(
    folder: FolderGroup,
    isProcessing: Boolean = false,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val mediaNoun = if (folder.isVideoFolder) "videos" else "songs"
    var confirmInput by remember(folder.path) { mutableStateOf("") }

    val trimmed = confirmInput.trim()
    val matchesConfirmation = trimmed.equals("DELETE", ignoreCase = true) ||
        trimmed.equals(folder.name.trim(), ignoreCase = false) ||
        trimmed.equals(folder.rawFolderName.trim(), ignoreCase = false)

    LiquidGlassDialog(onDismissRequest = { if (!isProcessing) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("delete_folder_warning_dialog"),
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
                    text = "Delete folder with all $mediaNoun?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                    Text(
                        text = buildString {
                            append("${folder.itemCount} $mediaNoun")
                            if (folder.totalSizeBytes > 0L) {
                                append(" • ${formatFileSize(folder.totalSizeBytes)}")
                            }
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ErrorRose
                    )
                    Text(
                        text = "This permanently deletes all ${folder.itemCount} $mediaNoun inside this folder from device storage. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }

            OutlinedTextField(
                value = confirmInput,
                onValueChange = { confirmInput = it },
                singleLine = true,
                label = { Text("Type \"${folder.name}\" or DELETE to confirm") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_folder_confirm_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isProcessing
                ) {
                    Text("Cancel", color = glass.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (matchesConfirmation && !isProcessing) {
                                MaterialTheme.colorScheme.error
                            } else {
                                glass.dividerColor
                            }
                        )
                        .clickable(enabled = matchesConfirmation && !isProcessing) {
                            onConfirmDelete()
                        }
                        .testTag("delete_folder_confirm_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Delete All",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (matchesConfirmation) Color.White else glass.textSecondary,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
    }
}
