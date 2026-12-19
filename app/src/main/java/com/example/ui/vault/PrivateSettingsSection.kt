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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vault.PrivateVaultManager
import com.example.vault.VaultAutoLockOption
import kotlinx.coroutines.launch

@Composable
fun PrivateSettingsSection(
    vaultManager: PrivateVaultManager,
    hidePrivateFolder: Boolean,
    allowScreenshotsInPrivate: Boolean,
    vaultAutoLock: VaultAutoLockOption,
    canUseBiometrics: Boolean,
    onOpenVault: () -> Unit,
    onHidePrivateFolderChange: (Boolean) -> Unit,
    onAllowScreenshotsChange: (Boolean) -> Unit,
    onAutoLockChange: (VaultAutoLockOption) -> Unit,
    onMessage: (String) -> Unit
) {
    val isConfigured by vaultManager.isConfigured.collectAsState()
    val secretType by vaultManager.secretType.collectAsState()
    val biometricEnabled by vaultManager.biometricEnabled.collectAsState()
    val allowDevCredReset by vaultManager.allowDeviceCredentialResetHideOnly.collectAsState()
    val scope = rememberCoroutineScope()

    var autoLockMenuOpen by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    var showDeleteVault by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("settings_private_section")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Private",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Open / Set up Private vault
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenVault)
                    .padding(vertical = 10.dp)
                    .testTag("settings_open_private_vault"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isConfigured) "Open Private vault" else "Set up Private vault",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isConfigured) "Unlock to view hidden & protected media" else "Create a password or PIN to hide private media",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Hide Private folder itself
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hide the Private folder itself", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Open from Settings > Private or long-press the Folders title", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = hidePrivateFolder,
                    onCheckedChange = onHidePrivateFolderChange,
                    modifier = Modifier.testTag("settings_hide_private_folder_switch")
                )
            }

            // Allow screenshots
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Allow screenshots in Private", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Off by default to keep private screens and playback blocked", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = allowScreenshotsInPrivate,
                    onCheckedChange = onAllowScreenshotsChange,
                    modifier = Modifier.testTag("settings_allow_screenshots_private_switch")
                )
            }

            // Auto-lock dropdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { autoLockMenuOpen = true }
                    .padding(vertical = 10.dp)
                    .testTag("settings_vault_autolock_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-lock vault", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(vaultAutoLock.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(expanded = autoLockMenuOpen, onDismissRequest = { autoLockMenuOpen = false }) {
                    VaultAutoLockOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                onAutoLockChange(option)
                                autoLockMenuOpen = false
                            }
                        )
                    }
                }
            }

            if (isConfigured) {
                if (canUseBiometrics) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fingerprint / Face unlock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Unlock vault with Android biometrics", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = { vaultManager.setBiometricEnabled(it) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Screen-lock reset (Hide-in-app only)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Only works when no protected-storage files exist", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = allowDevCredReset,
                        onCheckedChange = { vaultManager.setAllowDeviceCredentialResetHideOnly(it) }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showChangePassword = true }
                        .padding(vertical = 10.dp)
                        .testTag("settings_change_vault_password"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Password, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Change password / PIN", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDeleteVault = true }
                        .padding(vertical = 10.dp)
                        .testTag("settings_delete_vault"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Delete Private vault", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (showChangePassword) {
        ChangeVaultPasswordDialog(
            currentType = secretType,
            onDismiss = { showChangePassword = false },
            onSubmit = { oldSec, newSec, newType, onResult ->
                scope.launch {
                    val res = vaultManager.changeSecret(oldSec, newSec, newType)
                    if (res.isSuccess) onMessage("Private lock updated.")
                    onResult(res.exceptionOrNull()?.message)
                }
            }
        )
    }

    if (showDeleteVault) {
        DeleteVaultDialog(
            onDismiss = { showDeleteVault = false },
            onDelete = { restoreItems ->
                showDeleteVault = false
                scope.launch {
                    val res = vaultManager.deleteVault(restoreItems)
                    onMessage(
                        if (res.isSuccess) {
                            if (restoreItems) "Vault deleted and items restored." else "Private vault deleted."
                        } else {
                            res.exceptionOrNull()?.message ?: "Could not delete vault."
                        }
                    )
                }
            }
        )
    }
}
