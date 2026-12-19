package com.example.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.formatFileSize
import com.example.vault.PrivateMoveProgress
import com.example.vault.PrivateStorageMode
import com.example.vault.PrivateVaultCrypto
import com.example.vault.VaultPasswordStrength
import com.example.vault.VaultSecretType

@Composable
fun MakePrivateDialog(
    targetLabel: String,
    isFolder: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (PrivateStorageMode) -> Unit
) {
    var selectedMode by remember { mutableStateOf(PrivateStorageMode.HIDE_IN_APP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isFolder) "Make folder private" else "Make private",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isFolder) {
                        "Hide \"$targetLabel\" and all media inside it (including files added later)."
                    } else {
                        "Choose how to protect \"$targetLabel\":"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StorageOptionCard(
                    selected = selectedMode == PrivateStorageMode.HIDE_IN_APP,
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Hide in Pixash Play",
                    badge = "Default",
                    description = "The file stays on your phone and disappears everywhere outside your unlocked Private vault. Your gallery and other apps can still see it.",
                    testTag = "make_private_mode_hide",
                    onClick = { selectedMode = PrivateStorageMode.HIDE_IN_APP }
                )

                StorageOptionCard(
                    selected = selectedMode == PrivateStorageMode.MOVE_TO_VAULT,
                    icon = Icons.Rounded.Security,
                    title = "Move to protected storage",
                    badge = "Stronger",
                    description = "Moves the file into Pixash Play's private folder and removes it from your gallery. Warning: uninstalling the app or clearing app data permanently deletes protected files. You can export/restore them anytime inside Private.",
                    testTag = "make_private_mode_move",
                    onClick = { selectedMode = PrivateStorageMode.MOVE_TO_VAULT }
                )

                Text(
                    text = "If these items are in normal playlists, favorites, or history, they will be removed from those lists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                modifier = Modifier.testTag("make_private_confirm_button")
            ) {
                Text(if (selectedMode == PrivateStorageMode.MOVE_TO_VAULT) "Move to Private" else "Hide in Private")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("make_private_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun StorageOptionCard(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    badge: String,
    description: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = if (selected) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PrivateMoveProgressDialog(progress: PrivateMoveProgress) {
    if (!progress.active) return
    val fraction = if (progress.currentFileBytes > 0L) {
        (progress.currentBytesCopied.toFloat() / progress.currentFileBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    AlertDialog(
        onDismissRequest = {},
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = progress.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "File ${progress.currentIndex} of ${progress.totalCount}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (progress.currentFileBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${formatFileSize(progress.currentBytesCopied)} / ${formatFileSize(progress.currentFileBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Text(
                    text = "Keep Pixash Play open until the copy finishes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {}
    )
}

@Composable
fun DeleteVaultDialog(
    onDismiss: () -> Unit,
    onDelete: (restoreItems: Boolean) -> Unit
) {
    var restoreItems by remember { mutableStateOf(true) }
    var confirmedPermanent by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (restoreItems) Icons.Rounded.Restore else Icons.Rounded.DeleteForever,
                contentDescription = null,
                tint = if (restoreItems) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Delete Private vault?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose what should happen to items currently inside your Private vault:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { restoreItems = true }
                        .padding(vertical = 4.dp)
                        .testTag("delete_vault_restore_option"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = restoreItems, onClick = { restoreItems = true })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore items to library", style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { restoreItems = false }
                        .padding(vertical = 4.dp)
                        .testTag("delete_vault_purge_option"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = !restoreItems, onClick = { restoreItems = false })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Permanently delete protected files",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (!restoreItems) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { confirmedPermanent = !confirmedPermanent }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = confirmedPermanent,
                                onCheckedChange = { confirmedPermanent = it },
                                modifier = Modifier.testTag("delete_vault_confirm_checkbox")
                            )
                            Text(
                                text = "I understand protected files cannot be recovered.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDelete(restoreItems) },
                enabled = restoreItems || confirmedPermanent,
                colors = if (restoreItems) {
                    ButtonDefaults.buttonColors()
                } else {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                },
                modifier = Modifier.testTag("delete_vault_confirm_button")
            ) {
                Text(if (restoreItems) "Restore & Delete Vault" else "Delete Permanently")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ChangeVaultPasswordDialog(
    currentType: VaultSecretType,
    onDismiss: () -> Unit,
    onSubmit: (oldSecret: String, newSecret: String, newType: VaultSecretType, onResult: (String?) -> Unit) -> Unit
) {
    var oldSecret by remember { mutableStateOf("") }
    var newSecret by remember { mutableStateOf("") }
    var confirmSecret by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(currentType) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val (strength, hint) = remember(newSecret, newType) {
        PrivateVaultCrypto.evaluateStrength(newSecret, newType)
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Change Private lock") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = oldSecret,
                    onValueChange = { oldSecret = it; errorMsg = null },
                    label = { Text("Current ${currentType.label.lowercase()}") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currentType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("change_pw_old_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = newType == VaultSecretType.PASSWORD,
                        onClick = { newType = VaultSecretType.PASSWORD; newSecret = ""; confirmSecret = "" },
                        label = { Text("Password") }
                    )
                    FilterChip(
                        selected = newType == VaultSecretType.PIN,
                        onClick = { newType = VaultSecretType.PIN; newSecret = ""; confirmSecret = "" },
                        label = { Text("PIN (4–8)") }
                    )
                }
                OutlinedTextField(
                    value = newSecret,
                    onValueChange = {
                        newSecret = if (newType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                        errorMsg = null
                    },
                    label = { Text("New ${newType.label.lowercase()}") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (newType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    supportingText = {
                        Text(
                            text = "${strength.label}: $hint",
                            color = when (strength) {
                                VaultPasswordStrength.STRONG -> MaterialTheme.colorScheme.primary
                                VaultPasswordStrength.FAIR -> MaterialTheme.colorScheme.secondary
                                VaultPasswordStrength.INVALID -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("change_pw_new_input")
                )
                OutlinedTextField(
                    value = confirmSecret,
                    onValueChange = {
                        confirmSecret = if (newType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                        errorMsg = null
                    },
                    label = { Text("Confirm new ${newType.label.lowercase()}") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (newType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("change_pw_confirm_input")
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && oldSecret.isNotEmpty() && newSecret.isNotEmpty() && confirmSecret.isNotEmpty(),
                onClick = {
                    if (newSecret != confirmSecret) {
                        errorMsg = "New values do not match."
                        return@Button
                    }
                    PrivateVaultCrypto.validationError(newSecret, newType)?.let {
                        errorMsg = it
                        return@Button
                    }
                    busy = true
                    onSubmit(oldSecret, newSecret, newType) { err ->
                        busy = false
                        if (err != null) errorMsg = err else onDismiss()
                    }
                }
            ) {
                Text(if (busy) "Saving…" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}

@Composable
fun ForgotPasswordDialog(
    canUseDeviceCredentialReset: Boolean,
    hasProtectedFiles: Boolean,
    onDismiss: () -> Unit,
    onResetWithRecoveryCode: (code: String, newSecret: String, newType: VaultSecretType, onResult: (String?) -> Unit) -> Unit,
    onTriggerDeviceCredentialReset: (newSecret: String, newType: VaultSecretType, onResult: (String?) -> Unit) -> Unit
) {
    var recoveryCode by remember { mutableStateOf("") }
    var newSecret by remember { mutableStateOf("") }
    var confirmSecret by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(VaultSecretType.PASSWORD) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text("Reset Private lock") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Enter your 24-character recovery code and choose a new password or PIN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = recoveryCode,
                    onValueChange = { recoveryCode = it.uppercase(); errorMsg = null },
                    label = { Text("Recovery code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forgot_pw_recovery_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = newType == VaultSecretType.PASSWORD,
                        onClick = { newType = VaultSecretType.PASSWORD; newSecret = ""; confirmSecret = "" },
                        label = { Text("Password") }
                    )
                    FilterChip(
                        selected = newType == VaultSecretType.PIN,
                        onClick = { newType = VaultSecretType.PIN; newSecret = ""; confirmSecret = "" },
                        label = { Text("PIN (4–8)") }
                    )
                }
                OutlinedTextField(
                    value = newSecret,
                    onValueChange = {
                        newSecret = if (newType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                        errorMsg = null
                    },
                    label = { Text("New ${newType.label.lowercase()}") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (newType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmSecret,
                    onValueChange = {
                        confirmSecret = if (newType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                        errorMsg = null
                    },
                    label = { Text("Confirm new ${newType.label.lowercase()}") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (newType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (canUseDeviceCredentialReset && !hasProtectedFiles) {
                    OutlinedButton(
                        onClick = {
                            if (newSecret != confirmSecret) {
                                errorMsg = "Enter and confirm your new lock above first."
                                return@OutlinedButton
                            }
                            PrivateVaultCrypto.validationError(newSecret, newType)?.let {
                                errorMsg = it
                                return@OutlinedButton
                            }
                            onTriggerDeviceCredentialReset(newSecret, newType) { err ->
                                if (err != null) errorMsg = err else onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("forgot_pw_device_cred_button")
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset with phone screen lock")
                    }
                } else if (hasProtectedFiles) {
                    Text(
                        text = "Protected-storage files can only be reset with your recovery code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && recoveryCode.isNotBlank() && newSecret.isNotEmpty() && confirmSecret.isNotEmpty(),
                onClick = {
                    if (newSecret != confirmSecret) {
                        errorMsg = "New values do not match."
                        return@Button
                    }
                    PrivateVaultCrypto.validationError(newSecret, newType)?.let {
                        errorMsg = it
                        return@Button
                    }
                    busy = true
                    onResetWithRecoveryCode(recoveryCode, newSecret, newType) { err ->
                        busy = false
                        if (err != null) errorMsg = err else onDismiss()
                    }
                },
                modifier = Modifier.testTag("forgot_pw_confirm_button")
            ) {
                Text(if (busy) "Resetting…" else "Reset Lock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}
