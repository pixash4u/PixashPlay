package com.example.ui.online

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.formatFileSize
import com.example.online.LinkCheckResult
import com.example.online.LinkNormalizationResult
import com.example.online.ONLINE_MAX_TITLE_LENGTH
import com.example.online.OnlineLinkUtils
import com.example.online.OnlineMediaType
import com.example.online.OnlinePostDraft
import com.example.online.OnlineReportReason
import com.example.online.OnlineVisibility
import kotlinx.coroutines.launch

@Composable
fun OnlineShareDialog(
    initialDraft: OnlinePostDraft,
    requireApproval: Boolean,
    isSaving: Boolean,
    isCheckingLink: Boolean,
    linkCheckResult: LinkCheckResult?,
    onTestLink: (String) -> Unit,
    onPreviewUrl: (String, OnlineMediaType, String) -> Unit,
    onCompressThumb: suspend (Uri) -> Result<String>,
    onDismiss: () -> Unit,
    onSubmit: (OnlinePostDraft) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceUrl by remember(initialDraft) { mutableStateOf(initialDraft.sourceUrl) }
    var title by remember(initialDraft) { mutableStateOf(initialDraft.title) }
    var description by remember(initialDraft) { mutableStateOf(initialDraft.description) }
    var type by remember(initialDraft) { mutableStateOf(initialDraft.type) }
    var visibility by remember(initialDraft) { mutableStateOf(initialDraft.visibility) }
    var showName by remember(initialDraft) { mutableStateOf(initialDraft.showName) }
    var tagsText by remember(initialDraft) { mutableStateOf(initialDraft.tagsText) }
    var language by remember(initialDraft) { mutableStateOf(initialDraft.language) }
    var thumbB64 by remember(initialDraft) { mutableStateOf(initialDraft.thumbnailB64) }
    var thumbError by remember { mutableStateOf<String?>(null) }
    var rightsConfirmed by remember(initialDraft) { mutableStateOf(initialDraft.rightsConfirmed) }

    val normalization = remember(sourceUrl) {
        if (sourceUrl.isBlank()) null else OnlineLinkUtils.normalizeLink(sourceUrl)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                thumbError = null
                onCompressThumb(uri)
                    .onSuccess { thumbB64 = it }
                    .onFailure { thumbError = it.message ?: "Could not process image." }
            }
        }
    }

    val canSubmit = !isSaving &&
        normalization is LinkNormalizationResult.Normalized &&
        title.trim().length in 1..ONLINE_MAX_TITLE_LENGTH &&
        rightsConfirmed

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                text = if (initialDraft.existingPostId == null) "Share online link" else "Edit online link",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Only links and small metadata are shared. No media files are uploaded to Firebase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = sourceUrl,
                    onValueChange = {
                        sourceUrl = it
                        val norm = OnlineLinkUtils.normalizeLink(it)
                        if (norm is LinkNormalizationResult.Normalized && norm.suggestedType != null) {
                            type = norm.suggestedType
                        }
                    },
                    label = { Text("Cloud or direct media link") },
                    placeholder = { Text("Google Drive, Dropbox, OneDrive, or https://...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("online_share_url_input")
                )

                when (val norm = normalization) {
                    is LinkNormalizationResult.Rejected -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(norm.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                    is LinkNormalizationResult.Normalized -> {
                        Text(
                            text = "Provider: ${norm.provider.label} • Ready to test",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onTestLink(sourceUrl) },
                                enabled = !isCheckingLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("online_test_link_button")
                            ) {
                                if (isCheckingLink) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Test link")
                            }
                            OutlinedButton(
                                onClick = {
                                    onPreviewUrl(norm.playUrl, type, title.ifBlank { "Online preview" })
                                },
                                modifier = Modifier.testTag("online_preview_link_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Preview")
                            }
                        }
                    }
                    null -> Unit
                }

                if (linkCheckResult != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (linkCheckResult.reachable) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("online_link_check_card")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (linkCheckResult.reachable) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (linkCheckResult.reachable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(linkCheckResult.message, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                            val meta = buildList {
                                if (linkCheckResult.contentType.isNotBlank()) add(linkCheckResult.contentType.substringBefore(';'))
                                if (linkCheckResult.contentLengthBytes > 0L) add(formatFileSize(linkCheckResult.contentLengthBytes))
                                if (linkCheckResult.reachable) {
                                    add(if (linkCheckResult.supportsRangeRequests) "Seeking OK" else "No byte-range")
                                }
                            }.joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.bodySmall)
                            }
                            linkCheckResult.errorDetail?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= ONLINE_MAX_TITLE_LENGTH) title = it },
                    label = { Text("Title (${title.length}/$ONLINE_MAX_TITLE_LENGTH)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("online_share_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 1000) description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == OnlineMediaType.VIDEO,
                        onClick = { type = OnlineMediaType.VIDEO },
                        leadingIcon = { Icon(Icons.Rounded.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Video") },
                        modifier = Modifier.testTag("online_share_type_video")
                    )
                    FilterChip(
                        selected = type == OnlineMediaType.AUDIO,
                        onClick = { type = OnlineMediaType.AUDIO },
                        leadingIcon = { Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Audio") },
                        modifier = Modifier.testTag("online_share_type_audio")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visibility == OnlineVisibility.PUBLIC,
                        onClick = { visibility = OnlineVisibility.PUBLIC },
                        label = { Text("Public") },
                        modifier = Modifier.testTag("online_share_vis_public")
                    )
                    FilterChip(
                        selected = visibility == OnlineVisibility.PRIVATE,
                        onClick = { visibility = OnlineVisibility.PRIVATE },
                        label = { Text("Only me") },
                        modifier = Modifier.testTag("online_share_vis_private")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show my name", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (showName) "Displays \"Posted by <your name>\"" else "Shown as Anonymous (name kept for moderation)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = showName, onCheckedChange = { showName = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = language,
                        onValueChange = { if (it.length <= 32) language = it },
                        label = { Text("Language") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it },
                        label = { Text("Tags (comma)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("online_pick_thumb_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (thumbB64 == null) "Add thumbnail" else "Change thumbnail")
                    }
                    if (thumbB64 != null) {
                        TextButton(onClick = { thumbB64 = null }) { Text("Remove") }
                    }
                }
                if (thumbError != null) {
                    Text(thumbError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                } else if (thumbB64 != null) {
                    Text("Thumbnail attached (compressed <= 30 KB JPEG).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = rightsConfirmed,
                        onCheckedChange = { rightsConfirmed = it },
                        modifier = Modifier.testTag("online_rights_checkbox")
                    )
                    Text(
                        text = "I confirm I have the rights to share this link and it follows community guidelines.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (visibility == OnlineVisibility.PUBLIC && requireApproval) {
                    Text(
                        text = "Public posts are reviewed by an admin before appearing in the feed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val norm = normalization as? LinkNormalizationResult.Normalized ?: return@Button
                    onSubmit(
                        initialDraft.copy(
                            sourceUrl = norm.sourceUrl,
                            playUrl = norm.playUrl,
                            provider = norm.provider,
                            type = type,
                            title = title.trim(),
                            description = description.trim(),
                            visibility = visibility,
                            showName = showName,
                            tagsText = tagsText,
                            language = language.trim(),
                            thumbnailB64 = thumbB64,
                            mimeType = linkCheckResult?.contentType?.takeIf { it.isNotBlank() } ?: norm.suggestedMimeType.orEmpty(),
                            rightsConfirmed = rightsConfirmed
                        )
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("online_share_submit_button")
            ) {
                Text(if (isSaving) "Saving…" else if (visibility == OnlineVisibility.PUBLIC && requireApproval) "Submit" else "Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OnlineReportDialog(
    postTitle: String,
    onDismiss: () -> Unit,
    onSubmit: (OnlineReportReason, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(OnlineReportReason.BROKEN_LINK) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Report post", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("\"$postTitle\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OnlineReportReason.entries.forEach { reason ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Text(reason.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 500) note = it },
                    label = { Text("Optional note") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, note.trim()) },
                modifier = Modifier.testTag("online_report_submit_button")
            ) {
                Text("Send report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
