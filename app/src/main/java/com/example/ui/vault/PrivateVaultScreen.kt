package com.example.ui.vault

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MediaItemModel
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.vault.PrivateFolderRule
import com.example.vault.PrivateStorageMode
import com.example.vault.PrivateVaultCrypto
import com.example.vault.PrivateVaultItem
import com.example.vault.PrivateVaultManager
import com.example.vault.VaultLockoutState
import com.example.vault.VaultPasswordStrength
import com.example.vault.VaultSecretType
import com.example.vault.VaultUnlockResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class VaultTab(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    FOLDERS("Folders")
}

private enum class VaultSort(val label: String) {
    DATE_ADDED("Date added"),
    NAME("Name"),
    SIZE("Size")
}

@Composable
fun PrivateVaultScreen(
    vaultManager: PrivateVaultManager,
    canUseBiometrics: Boolean,
    onBack: () -> Unit,
    onRequestBiometricUnlock: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onRequestDeviceCredentialReset: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onPlayPrivateVideo: (items: List<MediaItemModel>, startIndex: Int, privateIds: Map<String, String>) -> Unit,
    onPlayPrivateAudio: (items: List<MediaItemModel>, startIndex: Int, privateIds: Map<String, String>) -> Unit
) {
    val isConfigured by vaultManager.isConfigured.collectAsState()
    val isUnlocked by vaultManager.isUnlocked.collectAsState()
    val secretType by vaultManager.secretType.collectAsState()
    val biometricEnabled by vaultManager.biometricEnabled.collectAsState()
    val allowDevCredReset by vaultManager.allowDeviceCredentialResetHideOnly.collectAsState()
    val hasProtectedFiles by vaultManager.hasMoveToVaultItemsFlow.collectAsState()
    val lockoutState by vaultManager.lockoutState.collectAsState()
    val privateItems by vaultManager.privateItemsFlow.collectAsState(initial = emptyList())
    val folderRules by vaultManager.privateFolderRulesFlow.collectAsState(initial = emptyList())

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showForgotDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            when {
                !isConfigured -> PrivateVaultSetupView(
                    canUseBiometrics = canUseBiometrics,
                    onBack = onBack,
                    onCompleteSetup = { secret, type, recoveryCode, enableBio, allowDevCred, onDone ->
                        scope.launch {
                            val res = vaultManager.setupVault(
                                secret = secret,
                                type = type,
                                recoveryCode = recoveryCode,
                                enableBiometric = enableBio,
                                allowDeviceCredentialResetHideOnly = allowDevCred
                            )
                            onDone(res.exceptionOrNull()?.message)
                        }
                    }
                )

                !isUnlocked -> PrivateVaultUnlockView(
                    secretType = secretType,
                    lockoutState = lockoutState,
                    biometricEnabled = biometricEnabled && canUseBiometrics,
                    onBack = onBack,
                    onUnlock = { secret, onResult ->
                        scope.launch {
                            onResult(vaultManager.unlockWithSecret(secret))
                        }
                    },
                    onBiometricUnlock = {
                        onRequestBiometricUnlock(
                            { vaultManager.unlockWithBiometricSuccess() },
                            { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    },
                    onForgotPassword = { showForgotDialog = true }
                )

                else -> PrivateVaultBrowserView(
                    items = privateItems,
                    folderRules = folderRules,
                    onBack = onBack,
                    onLock = {
                        vaultManager.lock("manual")
                        onBack()
                    },
                    onPlayItem = { clicked, currentList ->
                        val sameType = currentList.filter { it.mediaItem.isVideo == clicked.mediaItem.isVideo }
                        val idx = sameType.indexOfFirst { it.id == clicked.id }.coerceAtLeast(0)
                        val models = sameType.map { it.mediaItem }
                        val ids = sameType.associate { it.mediaItem.uri to it.id }
                        if (clicked.mediaItem.isVideo) {
                            onPlayPrivateVideo(models, idx, ids)
                        } else {
                            onPlayPrivateAudio(models, idx, ids)
                        }
                    },
                    onRemoveItems = { ids ->
                        scope.launch {
                            val res = vaultManager.removeFromPrivate(ids)
                            res.onSuccess { count ->
                                snackbarHostState.showSnackbar("Restored $count item(s) to library.")
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Could not restore items.")
                            }
                        }
                    },
                    onExportItem = { id ->
                        scope.launch {
                            val res = vaultManager.exportToPhone(id)
                            res.onSuccess {
                                snackbarHostState.showSnackbar("Exported copy to your phone.")
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Export failed.")
                            }
                        }
                    },
                    onDeletePermanently = { ids ->
                        scope.launch {
                            val count = vaultManager.deletePrivateItemsPermanently(ids)
                            snackbarHostState.showSnackbar("Deleted $count item(s) permanently.")
                        }
                    },
                    onRemoveFolderRule = { folderPath ->
                        scope.launch {
                            vaultManager.removeFolderRule(folderPath)
                            snackbarHostState.showSnackbar("Folder rule removed.")
                        }
                    }
                )
            }
        }
    }

    if (showForgotDialog) {
        ForgotPasswordDialog(
            canUseDeviceCredentialReset = allowDevCredReset,
            hasProtectedFiles = hasProtectedFiles,
            onDismiss = { showForgotDialog = false },
            onResetWithRecoveryCode = { code, newSecret, newType, onResult ->
                scope.launch {
                    val res = vaultManager.resetSecretWithRecoveryCode(code, newSecret, newType)
                    onResult(res.exceptionOrNull()?.message)
                }
            },
            onTriggerDeviceCredentialReset = { newSecret, newType, onResult ->
                onRequestDeviceCredentialReset(
                    {
                        scope.launch {
                            val res = vaultManager.resetHideInAppWithDeviceCredential(newSecret, newType)
                            onResult(res.exceptionOrNull()?.message)
                        }
                    },
                    { err -> onResult(err) }
                )
            }
        )
    }
}

@Composable
private fun PrivateVaultSetupView(
    canUseBiometrics: Boolean,
    onBack: () -> Unit,
    onCompleteSetup: (
        secret: String,
        type: VaultSecretType,
        recoveryCode: String,
        enableBio: Boolean,
        allowDevCred: Boolean,
        onDone: (String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(0) } // 0 = secret, 1 = recovery code
    var secretType by remember { mutableStateOf(VaultSecretType.PASSWORD) }
    var secret by remember { mutableStateOf("") }
    var confirmSecret by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var recoveryCode by remember { mutableStateOf(PrivateVaultCrypto.generateRecoveryCode()) }
    var savedConfirmed by remember { mutableStateOf(false) }
    var enableBiometrics by remember { mutableStateOf(canUseBiometrics) }
    var allowDevCredReset by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val (strength, hint) = remember(secret, secretType) {
        PrivateVaultCrypto.evaluateStrength(secret, secretType)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("vault_setup_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Set up Private Vault",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        if (step == 0) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "One shared password-protected vault for private videos, audio, files, and folders.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = secretType == VaultSecretType.PASSWORD,
                    onClick = {
                        secretType = VaultSecretType.PASSWORD
                        secret = ""
                        confirmSecret = ""
                        errorMsg = null
                    },
                    label = { Text("Password (6+)") },
                    modifier = Modifier.testTag("vault_setup_type_password")
                )
                FilterChip(
                    selected = secretType == VaultSecretType.PIN,
                    onClick = {
                        secretType = VaultSecretType.PIN
                        secret = ""
                        confirmSecret = ""
                        errorMsg = null
                    },
                    label = { Text("Numeric PIN (4–8)") },
                    modifier = Modifier.testTag("vault_setup_type_pin")
                )
            }

            OutlinedTextField(
                value = secret,
                onValueChange = {
                    secret = if (secretType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                    errorMsg = null
                },
                label = { Text("Create ${secretType.label.lowercase()}") },
                singleLine = true,
                visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (secretType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                ),
                trailingIcon = {
                    IconButton(onClick = { showSecret = !showSecret }) {
                        Icon(
                            if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle visibility"
                        )
                    }
                },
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
                modifier = Modifier.fillMaxWidth().testTag("vault_setup_secret_input")
            )

            OutlinedTextField(
                value = confirmSecret,
                onValueChange = {
                    confirmSecret = if (secretType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                    errorMsg = null
                },
                label = { Text("Confirm ${secretType.label.lowercase()}") },
                singleLine = true,
                visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (secretType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                ),
                modifier = Modifier.fillMaxWidth().testTag("vault_setup_confirm_input")
            )

            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val err = PrivateVaultCrypto.validationError(secret, secretType)
                    when {
                        err != null -> errorMsg = err
                        secret != confirmSecret -> errorMsg = "Entries do not match."
                        else -> {
                            errorMsg = null
                            step = 1
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vault_setup_next_button")
            ) {
                Text("Continue to Recovery Code")
            }
        } else {
            Text(
                text = "Save your one-time recovery code",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "This 24-character code is shown only once and is never stored as plain text. Protected-storage files cannot be recovered without your password or this code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = recoveryCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp).testTag("vault_setup_recovery_code")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Pixash Private Recovery Code", recoveryCode))
                    },
                    modifier = Modifier.weight(1f).testTag("vault_setup_copy_code")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Pixash Play Private Recovery Code")
                            putExtra(Intent.EXTRA_TEXT, recoveryCode)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Save recovery code"))
                    },
                    modifier = Modifier.weight(1f).testTag("vault_setup_share_code")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { savedConfirmed = !savedConfirmed }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = savedConfirmed,
                    onCheckedChange = { savedConfirmed = it },
                    modifier = Modifier.testTag("vault_setup_saved_checkbox")
                )
                Text("I saved it somewhere safe", style = MaterialTheme.typography.bodyMedium)
            }

            if (canUseBiometrics) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fingerprint / Face unlock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Use your device biometrics to open Private", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = enableBiometrics,
                        onCheckedChange = { enableBiometrics = it }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Allow screen-lock reset (Hide-in-app only)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Disabled whenever protected-storage files exist", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = allowDevCredReset,
                    onCheckedChange = { allowDevCredReset = it }
                )
            }

            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                enabled = savedConfirmed && !busy,
                onClick = {
                    busy = true
                    onCompleteSetup(secret, secretType, recoveryCode, enableBiometrics, allowDevCredReset) { err ->
                        busy = false
                        if (err != null) errorMsg = err
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vault_setup_finish_button")
            ) {
                Text(if (busy) "Securing Vault…" else "Create Private Vault")
            }

            TextButton(onClick = { step = 0 }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Back to password")
            }
        }
    }
}

@Composable
private fun PrivateVaultUnlockView(
    secretType: VaultSecretType,
    lockoutState: VaultLockoutState,
    biometricEnabled: Boolean,
    onBack: () -> Unit,
    onUnlock: (String, (VaultUnlockResult) -> Unit) -> Unit,
    onBiometricUnlock: () -> Unit,
    onForgotPassword: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var remainingSec by remember { mutableStateOf((lockoutState.remainingMs() / 1000L).coerceAtLeast(0L)) }

    LaunchedEffect(lockoutState.lockoutUntilEpochMs) {
        while (true) {
            val remMs = lockoutState.remainingMs()
            remainingSec = ((remMs + 999L) / 1000L).coerceAtLeast(0L)
            if (remMs <= 0L) break
            delay(500L)
        }
    }

    val isLockedOut = remainingSec > 0L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("vault_unlock_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Private", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.weight(0.6f))

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Private vault locked",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isLockedOut) "Try again in ${remainingSec}s" else "Unlock Private Vault",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = input,
            onValueChange = {
                input = if (secretType == VaultSecretType.PIN) it.filter(Char::isDigit).take(8) else it
                errorMsg = null
            },
            enabled = !isLockedOut && !busy,
            label = { Text("Enter ${secretType.label.lowercase()}") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (secretType == VaultSecretType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
            ),
            modifier = Modifier.fillMaxWidth().testTag("vault_unlock_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        errorMsg?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(6.dp))
        }

        Button(
            enabled = !isLockedOut && !busy && input.isNotEmpty(),
            onClick = {
                busy = true
                val attempt = input
                onUnlock(attempt) { res ->
                    busy = false
                    when (res) {
                        VaultUnlockResult.Success -> input = ""
                        is VaultUnlockResult.WrongSecret -> {
                            input = ""
                            errorMsg = "Wrong ${secretType.label.lowercase()}. ${res.attemptsRemainingBeforeLock} tries left before temporary lock."
                        }
                        is VaultUnlockResult.LockedOut -> {
                            input = ""
                            val secs = ((res.remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                            remainingSec = secs
                            errorMsg = "Too many failed tries. Locked for ${secs}s."
                        }
                        VaultUnlockResult.NotConfigured -> errorMsg = "Vault is not set up."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vault_unlock_button")
        ) {
            Text(if (busy) "Checking…" else "Unlock")
        }

        if (biometricEnabled && !isLockedOut) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onBiometricUnlock,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("vault_unlock_biometric_button")
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Use fingerprint / face")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        TextButton(
            onClick = onForgotPassword,
            modifier = Modifier.testTag("vault_forgot_password_button")
        ) {
            Text("Forgot password?")
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PrivateVaultBrowserView(
    items: List<PrivateVaultItem>,
    folderRules: List<PrivateFolderRule>,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onPlayItem: (PrivateVaultItem, List<PrivateVaultItem>) -> Unit,
    onRemoveItems: (List<String>) -> Unit,
    onExportItem: (String) -> Unit,
    onDeletePermanently: (List<String>) -> Unit,
    onRemoveFolderRule: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(VaultTab.ALL) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isGrid by remember { mutableStateOf(true) }
    var sortOption by remember { mutableStateOf(VaultSort.DATE_ADDED) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedFolderPath by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var pendingDeleteIds by remember { mutableStateOf<List<String>?>(null) }

    val filteredItems = remember(items, selectedTab, searchQuery, sortOption, selectedFolderPath) {
        val base = items.filter { item ->
            val tabMatch = when (selectedTab) {
                VaultTab.ALL -> true
                VaultTab.VIDEOS -> item.mediaItem.isVideo
                VaultTab.AUDIO -> !item.mediaItem.isVideo
                VaultTab.FOLDERS -> selectedFolderPath == null || item.mediaItem.folderPath == selectedFolderPath
            }
            val queryMatch = searchQuery.isBlank() ||
                item.mediaItem.title.contains(searchQuery, ignoreCase = true) ||
                item.mediaItem.folderName.contains(searchQuery, ignoreCase = true)
            tabMatch && queryMatch
        }
        when (sortOption) {
            VaultSort.DATE_ADDED -> base.sortedByDescending { it.addedAt }
            VaultSort.NAME -> base.sortedBy { it.mediaItem.title.lowercase() }
            VaultSort.SIZE -> base.sortedByDescending { it.mediaItem.sizeBytes }
        }
    }

    val groupedFolders = remember(items, folderRules) {
        val byPath = items.groupBy { it.mediaItem.folderPath }
        val allPaths = (byPath.keys + folderRules.map { it.folderPath }).distinct().sorted()
        allPaths.map { path ->
            val list = byPath[path].orEmpty()
            val rule = folderRules.firstOrNull { it.folderPath == path }
            Triple(path, rule?.folderName ?: list.firstOrNull()?.mediaItem?.folderName ?: path.substringAfterLast('/'), list)
        }
    }

    BackHandler(enabled = selectedIds.isNotEmpty() || selectedFolderPath != null || searchOpen) {
        when {
            selectedIds.isNotEmpty() -> selectedIds = emptySet()
            selectedFolderPath != null -> selectedFolderPath = null
            searchOpen -> { searchOpen = false; searchQuery = "" }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar
        if (selectedIds.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedIds = emptySet() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel selection")
                }
                Text(
                    "${selectedIds.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    onRemoveItems(selectedIds.toList())
                    selectedIds = emptySet()
                }) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Remove from Private")
                }
                IconButton(onClick = {
                    pendingDeleteIds = selectedIds.toList()
                    selectedIds = emptySet()
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete permanently")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (selectedFolderPath != null) selectedFolderPath = null else onBack()
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = selectedFolderPath?.substringAfterLast('/')?.ifBlank { "Private" } ?: "Private",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search inside Private")
                }
                IconButton(onClick = { isGrid = !isGrid }) {
                    Icon(
                        if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Toggle view"
                    )
                }
                Box {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        VaultSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = { sortOption = option; sortMenuExpanded = false }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onLock,
                    modifier = Modifier.testTag("vault_lock_now_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Lock vault", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search inside Private…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("vault_search_input")
            )
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VaultTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = {
                        selectedTab = tab
                        selectedFolderPath = null
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("vault_tab_${tab.name.lowercase()}")
                )
            }
        }

        if (selectedTab == VaultTab.FOLDERS && selectedFolderPath == null) {
            if (groupedFolders.isEmpty()) {
                EmptyVaultState("No private folders yet.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(groupedFolders, key = { it.first }) { (path, name, list) ->
                        val hasRule = folderRules.any { it.folderPath == path }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFolderPath = path }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${list.size} item(s)" + if (hasRule) " • Auto-hide rule" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (hasRule) {
                                    TextButton(onClick = { onRemoveFolderRule(path) }) {
                                        Text("Unprotect")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (filteredItems.isEmpty()) {
            EmptyVaultState("Your Private vault is empty.\nUse \"Make private\" on any video, song, or folder.")
        } else if (isGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredItems, key = { it.id }) { item ->
                    VaultGridCard(
                        item = item,
                        selected = item.id in selectedIds,
                        onClick = {
                            if (selectedIds.isNotEmpty()) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                            } else {
                                onPlayItem(item, filteredItems)
                            }
                        },
                        onLongClick = { selectedIds = selectedIds + item.id },
                        onRemove = { onRemoveItems(listOf(item.id)) },
                        onExport = { onExportItem(item.id) },
                        onDelete = { pendingDeleteIds = listOf(item.id) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredItems, key = { it.id }) { item ->
                    VaultListRow(
                        item = item,
                        selected = item.id in selectedIds,
                        onClick = {
                            if (selectedIds.isNotEmpty()) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                            } else {
                                onPlayItem(item, filteredItems)
                            }
                        },
                        onLongClick = { selectedIds = selectedIds + item.id },
                        onRemove = { onRemoveItems(listOf(item.id)) },
                        onExport = { onExportItem(item.id) },
                        onDelete = { pendingDeleteIds = listOf(item.id) }
                    )
                }
            }
        }
    }

    pendingDeleteIds?.let { ids ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDeleteIds = null },
            title = { Text("Delete ${ids.size} item(s)?") },
            text = { Text("This removes the item from Private and deletes any copy in protected storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePermanently(ids)
                        pendingDeleteIds = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteIds = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultGridCard(
    item: PrivateVaultItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (!item.privateThumbPath.isNullOrBlank()) {
                    AsyncImage(
                        model = item.privateThumbPath,
                        contentDescription = item.mediaItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.mediaItem.isVideo) Icons.Rounded.Movie else Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                ) {
                    Text(
                        text = if (item.storageMode == PrivateStorageMode.MOVE_TO_VAULT) "Protected" else "Hidden",
                        style = MaterialTheme.typography.labelSmall,
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.mediaItem.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatDuration(item.mediaItem.durationMs)} • ${formatFileSize(item.mediaItem.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Options")
                    }
                    VaultItemMenu(
                        expanded = menuOpen,
                        isProtected = item.storageMode == PrivateStorageMode.MOVE_TO_VAULT,
                        onDismiss = { menuOpen = false },
                        onRemove = { menuOpen = false; onRemove() },
                        onExport = { menuOpen = false; onExport() },
                        onDelete = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultListRow(
    item: PrivateVaultItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (!item.privateThumbPath.isNullOrBlank()) {
                    AsyncImage(
                        model = item.privateThumbPath,
                        contentDescription = item.mediaItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        if (item.mediaItem.isVideo) Icons.Rounded.Movie else Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.mediaItem.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${if (item.storageMode == PrivateStorageMode.MOVE_TO_VAULT) "Protected" else "Hidden"} • ${formatDuration(item.mediaItem.durationMs)} • ${formatFileSize(item.mediaItem.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options")
                }
                VaultItemMenu(
                    expanded = menuOpen,
                    isProtected = item.storageMode == PrivateStorageMode.MOVE_TO_VAULT,
                    onDismiss = { menuOpen = false },
                    onRemove = { menuOpen = false; onRemove() },
                    onExport = { menuOpen = false; onExport() },
                    onDelete = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun VaultItemMenu(
    expanded: Boolean,
    isProtected: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Remove from Private") },
            leadingIcon = { Icon(Icons.Rounded.LockOpen, contentDescription = null) },
            onClick = onRemove
        )
        if (isProtected) {
            DropdownMenuItem(
                text = { Text("Export / Restore to phone") },
                leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null) },
                onClick = onExport
            )
        }
        DropdownMenuItem(
            text = { Text("Delete permanently", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDelete
        )
    }
}

@Composable
private fun EmptyVaultState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
