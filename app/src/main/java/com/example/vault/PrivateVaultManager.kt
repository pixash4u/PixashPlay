package com.example.vault

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import com.example.data.local.PixashDao
import com.example.data.local.PrivateFolderRuleEntity
import com.example.data.local.PrivateItemEntity
import com.example.data.model.MediaItemModel
import com.example.util.CrashLogManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PrivateVaultManager(
    private val context: Context,
    private val dao: PixashDao,
    private val storage: PrivateVaultStorage = PrivateVaultStorage(context),
    private val cipher: VaultSecretCipher = AndroidKeyStoreVaultCipher(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val iterations: Int = PrivateVaultCrypto.DEFAULT_ITERATIONS,
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isConfigured = MutableStateFlow(readConfigured())
    val isConfigured: StateFlow<Boolean> = _isConfigured.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _secretType = MutableStateFlow(readSecretType())
    val secretType: StateFlow<VaultSecretType> = _secretType.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIO_ENABLED, false))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _allowDeviceCredentialResetHideOnly = MutableStateFlow(
        prefs.getBoolean(KEY_DEVICE_CRED_RESET_HIDE_ONLY, false)
    )
    val allowDeviceCredentialResetHideOnly: StateFlow<Boolean> =
        _allowDeviceCredentialResetHideOnly.asStateFlow()

    private val _lockoutState = MutableStateFlow(readLockoutState())
    val lockoutState: StateFlow<VaultLockoutState> = _lockoutState.asStateFlow()

    private val _moveProgress = MutableStateFlow(PrivateMoveProgress())
    val moveProgress: StateFlow<PrivateMoveProgress> = _moveProgress.asStateFlow()

    private var pendingMoveDelete: PendingMoveDeleteRequest? = null
    private var lastBackgroundedAtMs: Long = 0L

    val privateItemsFlow: Flow<List<PrivateVaultItem>> = dao.observePrivateItems().map { list ->
        list.map { it.toPrivateVaultItem() }
    }

    val privateFolderRulesFlow: Flow<List<PrivateFolderRule>> = dao.observePrivateFolderRules().map { list ->
        list.map { it.toDomain() }
    }

    val privateUrisFlow: StateFlow<Set<String>> = dao.observePrivateItems()
        .map { list ->
            buildSet {
                list.forEach { entity ->
                    if (entity.mediaUri.isNotBlank()) add(entity.mediaUri)
                    if (entity.originalUri.isNotBlank()) add(entity.originalUri)
                }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    val privateFolderRulePathsFlow: StateFlow<Set<String>> = dao.observePrivateFolderRules()
        .map { list ->
            list.map { normalizeVaultFolderPath(it.folderPath) }.toSet()
        }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    val hasMoveToVaultItemsFlow: StateFlow<Boolean> = dao.observePrivateItems()
        .map { list -> list.any { it.storageMode == PrivateStorageMode.MOVE_TO_VAULT.name } }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private var lockListener: (() -> Unit)? = null

    fun setOnLockListener(listener: () -> Unit) {
        lockListener = listener
    }

    fun isUriPrivate(uri: String): Boolean {
        if (uri.isBlank()) return false
        if (uri.contains("/private_vault/")) return true
        return uri in privateUrisFlow.value
    }

    suspend fun setupVault(
        secret: String,
        type: VaultSecretType,
        recoveryCode: String,
        enableBiometric: Boolean,
        allowDeviceCredentialResetHideOnly: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            PrivateVaultCrypto.validationError(secret, type)?.let {
                throw IllegalArgumentException(it)
            }
            val normalizedRecovery = PrivateVaultCrypto.normalizeRecoveryCode(recoveryCode)
            require(normalizedRecovery.length >= PrivateVaultCrypto.RECOVERY_CODE_LENGTH) {
                "Recovery code is incomplete."
            }
            val secretRecord = PrivateVaultCrypto.hashSecret(secret, iterations = iterations)
            val recoveryRecord = PrivateVaultCrypto.hashSecret(normalizedRecovery, iterations = iterations)
            writeEncryptedString(KEY_SECRET_HASH_ENC, PrivateVaultCrypto.encodeRecord(secretRecord))
            writeEncryptedString(KEY_RECOVERY_HASH_ENC, PrivateVaultCrypto.encodeRecord(recoveryRecord))
            prefs.edit()
                .putBoolean(KEY_CONFIGURED, true)
                .putString(KEY_SECRET_TYPE, type.name)
                .putBoolean(KEY_BIO_ENABLED, enableBiometric)
                .putBoolean(KEY_DEVICE_CRED_RESET_HIDE_ONLY, allowDeviceCredentialResetHideOnly)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .commit()
            _secretType.value = type
            _biometricEnabled.value = enableBiometric
            _allowDeviceCredentialResetHideOnly.value = allowDeviceCredentialResetHideOnly
            _lockoutState.value = VaultLockoutState()
            _isConfigured.value = true
            _isUnlocked.value = true
            storage.ensureDirs()
            CrashLogManager.logPrivateEvent(context, "vault", "configured")
        }
    }

    suspend fun unlockWithSecret(secret: String): VaultUnlockResult = withContext(Dispatchers.IO) {
        if (!_isConfigured.value) return@withContext VaultUnlockResult.NotConfigured
        val now = clockMs()
        val currentLockout = _lockoutState.value
        if (currentLockout.isLockedOut(now)) {
            return@withContext VaultUnlockResult.LockedOut(
                remainingMs = currentLockout.remainingMs(now),
                lockoutState = currentLockout
            )
        }
        val stored = readEncryptedRecord(KEY_SECRET_HASH_ENC)
            ?: return@withContext VaultUnlockResult.NotConfigured
        if (PrivateVaultCrypto.verifySecret(secret, stored)) {
            resetLockoutState()
            _isUnlocked.value = true
            lastBackgroundedAtMs = 0L
            CrashLogManager.logPrivateEvent(context, "vault", "unlocked")
            VaultUnlockResult.Success
        } else {
            val next = PrivateVaultCrypto.nextLockoutStateAfterFailure(currentLockout, now)
            saveLockoutState(next)
            val remainingBefore = PrivateVaultCrypto.attemptsRemainingUntilLockout(next.failedAttempts)
            CrashLogManager.logPrivateEvent(context, "vault", "unlock_failed")
            if (next.isLockedOut(now)) {
                VaultUnlockResult.LockedOut(next.remainingMs(now), next)
            } else {
                VaultUnlockResult.WrongSecret(remainingBefore, next)
            }
        }
    }

    fun unlockWithBiometricSuccess() {
        if (!_isConfigured.value || !_biometricEnabled.value) return
        if (_lockoutState.value.isLockedOut(clockMs())) return
        resetLockoutState()
        _isUnlocked.value = true
        lastBackgroundedAtMs = 0L
        CrashLogManager.logPrivateEvent(context, "vault", "unlocked_bio")
    }

    suspend fun changeSecret(
        oldSecret: String,
        newSecret: String,
        newType: VaultSecretType
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val now = clockMs()
            if (_lockoutState.value.isLockedOut(now)) {
                throw IllegalStateException("Vault is temporarily locked. Try again shortly.")
            }
            val stored = readEncryptedRecord(KEY_SECRET_HASH_ENC)
                ?: throw IllegalStateException("Vault is not configured.")
            if (!PrivateVaultCrypto.verifySecret(oldSecret, stored)) {
                val next = PrivateVaultCrypto.nextLockoutStateAfterFailure(_lockoutState.value, now)
                saveLockoutState(next)
                throw IllegalArgumentException("Current password/PIN is incorrect.")
            }
            PrivateVaultCrypto.validationError(newSecret, newType)?.let {
                throw IllegalArgumentException(it)
            }
            val record = PrivateVaultCrypto.hashSecret(newSecret, iterations = iterations)
            writeEncryptedString(KEY_SECRET_HASH_ENC, PrivateVaultCrypto.encodeRecord(record))
            prefs.edit().putString(KEY_SECRET_TYPE, newType.name).commit()
            _secretType.value = newType
            resetLockoutState()
            CrashLogManager.logPrivateEvent(context, "vault", "secret_changed")
        }
    }

    suspend fun resetSecretWithRecoveryCode(
        recoveryCode: String,
        newSecret: String,
        newType: VaultSecretType
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val now = clockMs()
            if (_lockoutState.value.isLockedOut(now)) {
                throw IllegalStateException("Vault is temporarily locked. Try again shortly.")
            }
            val storedRecovery = readEncryptedRecord(KEY_RECOVERY_HASH_ENC)
                ?: throw IllegalStateException("No recovery code is configured.")
            val normalized = PrivateVaultCrypto.normalizeRecoveryCode(recoveryCode)
            if (!PrivateVaultCrypto.verifySecret(normalized, storedRecovery)) {
                val next = PrivateVaultCrypto.nextLockoutStateAfterFailure(_lockoutState.value, now)
                saveLockoutState(next)
                throw IllegalArgumentException("Recovery code does not match.")
            }
            PrivateVaultCrypto.validationError(newSecret, newType)?.let {
                throw IllegalArgumentException(it)
            }
            val record = PrivateVaultCrypto.hashSecret(newSecret, iterations = iterations)
            writeEncryptedString(KEY_SECRET_HASH_ENC, PrivateVaultCrypto.encodeRecord(record))
            prefs.edit().putString(KEY_SECRET_TYPE, newType.name).commit()
            _secretType.value = newType
            resetLockoutState()
            _isUnlocked.value = true
            CrashLogManager.logPrivateEvent(context, "vault", "secret_reset_recovery")
        }
    }

    suspend fun canResetWithDeviceCredential(): Boolean = withContext(Dispatchers.IO) {
        if (!_allowDeviceCredentialResetHideOnly.value) return@withContext false
        val items = dao.getPrivateItemsSnapshot()
        items.none { it.storageMode == PrivateStorageMode.MOVE_TO_VAULT.name }
    }

    suspend fun resetHideInAppWithDeviceCredential(
        newSecret: String,
        newType: VaultSecretType
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!canResetWithDeviceCredential()) {
                throw IllegalStateException(
                    "Screen lock reset is only allowed when enabled and no files are in protected storage."
                )
            }
            PrivateVaultCrypto.validationError(newSecret, newType)?.let {
                throw IllegalArgumentException(it)
            }
            val record = PrivateVaultCrypto.hashSecret(newSecret, iterations = iterations)
            writeEncryptedString(KEY_SECRET_HASH_ENC, PrivateVaultCrypto.encodeRecord(record))
            prefs.edit().putString(KEY_SECRET_TYPE, newType.name).commit()
            _secretType.value = newType
            resetLockoutState()
            _isUnlocked.value = true
            CrashLogManager.logPrivateEvent(context, "vault", "secret_reset_device_cred")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIO_ENABLED, enabled).apply()
        _biometricEnabled.value = enabled
        if (!enabled) {
            PrivateVaultBiometricKey.deleteKey()
        }
    }

    fun setAllowDeviceCredentialResetHideOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEVICE_CRED_RESET_HIDE_ONLY, enabled).apply()
        _allowDeviceCredentialResetHideOnly.value = enabled
    }

    fun lock(reason: String = "manual") {
        val wasUnlocked = _isUnlocked.value
        _isUnlocked.value = false
        lastBackgroundedAtMs = 0L
        if (wasUnlocked) {
            CrashLogManager.logPrivateEvent(context, "vault", "locked_$reason")
        }
        lockListener?.invoke()
    }

    fun onAppBackgrounded(autoLockOption: VaultAutoLockOption) {
        if (autoLockOption == VaultAutoLockOption.IMMEDIATELY) {
            lock("background")
        } else if (autoLockOption != VaultAutoLockOption.NEVER && _isUnlocked.value) {
            lastBackgroundedAtMs = clockMs()
        }
    }

    fun onAppForegrounded(autoLockOption: VaultAutoLockOption) {
        if (!_isUnlocked.value || lastBackgroundedAtMs == 0L) return
        if (autoLockOption == VaultAutoLockOption.NEVER) {
            lastBackgroundedAtMs = 0L
            return
        }
        val elapsed = clockMs() - lastBackgroundedAtMs
        lastBackgroundedAtMs = 0L
        if (elapsed >= autoLockOption.delayMs) {
            lock("timeout")
        }
    }

    fun onScreenOff() {
        lock("screen_off")
    }

    suspend fun makeItemsPrivate(
        items: List<MediaItemModel>,
        mode: PrivateStorageMode
    ): MakePrivateResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext MakePrivateResult.Completed(0, 0)
        val distinct = items.distinctBy { it.uri }
        val uris = distinct.map { it.uri }
        val removedPlaylists = runCatching { dao.countPlaylistsContainingUris(uris) }.getOrDefault(0)

        if (mode == PrivateStorageMode.HIDE_IN_APP) {
            var added = 0
            for (item in distinct) {
                val opaqueId = newOpaqueId()
                val existingMeta = runCatching { dao.getVideoMetadata(item.uri) }.getOrNull()
                val thumbPath = storage.createPrivateThumbnail(
                    opaqueId = opaqueId,
                    mediaUriString = item.uri,
                    isVideo = item.isVideo,
                    existingPublicThumbPath = existingMeta?.autoThumbPath
                )
                val historyPos = runCatching { dao.getHistory(item.uri)?.lastPositionMs ?: 0L }.getOrDefault(0L)
                val entity = PrivateItemEntity(
                    id = opaqueId,
                    mediaUri = item.uri,
                    originalUri = item.uri,
                    originalRelativePath = extractRelativePath(item.filePath, item.folderName, item.isVideo),
                    originalFilePath = item.filePath,
                    storageMode = PrivateStorageMode.HIDE_IN_APP.name,
                    isVideo = item.isVideo,
                    mediaId = item.id,
                    title = item.title,
                    artist = item.artist,
                    album = item.album,
                    displayName = item.displayName,
                    mimeType = item.mimeType,
                    formatLabel = item.formatLabel,
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    width = item.width,
                    height = item.height,
                    dateAddedSec = item.dateAddedSec,
                    folderName = item.folderName,
                    folderPath = normalizeVaultFolderPath(item.folderPath),
                    privateThumbPath = thumbPath,
                    lastPositionMs = historyPos
                )
                dao.upsertPrivateItem(entity)
                CrashLogManager.logPrivateEvent(context, opaqueId, "hidden_in_app")
                added++
            }
            storage.purgePublicCachesForItem(dao, uris)
            return@withContext MakePrivateResult.Completed(added, removedPlaylists)
        }

        // MOVE_TO_VAULT flow
        val pendingEntities = mutableListOf<PrivateItemEntity>()
        val deleteUris = mutableListOf<Uri>()
        var failed = 0
        var lastError: String? = null
        try {
            distinct.forEachIndexed { index, item ->
                _moveProgress.value = PrivateMoveProgress(
                    active = true,
                    currentIndex = index + 1,
                    totalCount = distinct.size,
                    currentBytesCopied = 0L,
                    currentFileBytes = item.sizeBytes
                )
                val opaqueId = newOpaqueId()
                val copyResult = storage.copyMediaToProtectedStorage(item, opaqueId) { copied, total ->
                    _moveProgress.value = _moveProgress.value.copy(
                        currentBytesCopied = copied,
                        currentFileBytes = total
                    )
                }
                val protectedFile = copyResult.getOrElse { err ->
                    failed++
                    lastError = err.message
                    return@forEachIndexed
                }
                val existingMeta = runCatching { dao.getVideoMetadata(item.uri) }.getOrNull()
                val thumbPath = storage.createPrivateThumbnail(
                    opaqueId = opaqueId,
                    mediaUriString = Uri.fromFile(protectedFile).toString(),
                    isVideo = item.isVideo,
                    existingPublicThumbPath = existingMeta?.autoThumbPath
                )
                val historyPos = runCatching { dao.getHistory(item.uri)?.lastPositionMs ?: 0L }.getOrDefault(0L)
                pendingEntities.add(
                    PrivateItemEntity(
                        id = opaqueId,
                        mediaUri = Uri.fromFile(protectedFile).toString(),
                        originalUri = item.uri,
                        originalRelativePath = extractRelativePath(item.filePath, item.folderName, item.isVideo),
                        originalFilePath = item.filePath,
                        storageMode = PrivateStorageMode.MOVE_TO_VAULT.name,
                        isVideo = item.isVideo,
                        mediaId = 0L,
                        title = item.title,
                        artist = item.artist,
                        album = item.album,
                        displayName = item.displayName.ifBlank { protectedFile.name },
                        mimeType = item.mimeType,
                        formatLabel = item.formatLabel,
                        durationMs = item.durationMs,
                        sizeBytes = protectedFile.length(),
                        width = item.width,
                        height = item.height,
                        dateAddedSec = item.dateAddedSec,
                        folderName = item.folderName,
                        folderPath = normalizeVaultFolderPath(item.folderPath),
                        privateThumbPath = thumbPath,
                        lastPositionMs = historyPos
                    )
                )
                deleteUris.add(Uri.parse(item.uri))
            }
        } finally {
            _moveProgress.value = PrivateMoveProgress(active = false)
        }

        if (pendingEntities.isEmpty()) {
            return@withContext MakePrivateResult.Failed(lastError ?: "Could not move files to protected storage.")
        }

        // Store rows immediately so even if user postpones delete consent, items are tracked privately.
        dao.upsertPrivateItems(pendingEntities)
        storage.purgePublicCachesForItem(dao, pendingEntities.map { it.originalUri })
        pendingEntities.forEach { entity ->
            CrashLogManager.logPrivateEvent(context, entity.id, "moved_to_vault")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = storage.buildDeleteConsentRequest(deleteUris)
            if (sender != null) {
                val req = PendingMoveDeleteRequest(
                    pendingEntities = pendingEntities,
                    deleteUris = deleteUris.map { it.toString() },
                    failedCount = failed
                )
                pendingMoveDelete = req
                return@withContext MakePrivateResult.NeedsDeleteConsent(sender, req, removedPlaylists)
            }
        } else {
            when (val direct = storage.deleteOriginalMediaDirect(deleteUris)) {
                is PrivateVaultStorage.DeleteDirectOutcome.NeedsConsent -> {
                    val req = PendingMoveDeleteRequest(
                        pendingEntities = pendingEntities,
                        deleteUris = deleteUris.map { it.toString() },
                        failedCount = failed
                    )
                    pendingMoveDelete = req
                    return@withContext MakePrivateResult.NeedsDeleteConsent(direct.intentSender, req, removedPlaylists)
                }
                is PrivateVaultStorage.DeleteDirectOutcome.Done -> Unit
            }
        }
        MakePrivateResult.Completed(pendingEntities.size, removedPlaylists, failed)
    }

    suspend fun finalizePendingMoveDeletes(approved: Boolean): String = withContext(Dispatchers.IO) {
        val req = pendingMoveDelete
        pendingMoveDelete = null
        if (req == null) return@withContext "Done"
        if (approved) {
            val ids = req.pendingEntities.map { it.id }
            ids.forEach { CrashLogManager.logPrivateEvent(context, it, "original_deleted") }
            "Moved ${req.pendingEntities.size} item(s) to protected storage."
        } else {
            // User declined deleting the original MediaStore copy; keep the vault copy as hidden in-app fallback note.
            "Protected copy saved. Original file stayed in your gallery."
        }
    }

    suspend fun makeFolderPrivate(
        folderPath: String,
        folderName: String,
        mode: PrivateStorageMode,
        itemsInFolder: List<MediaItemModel>
    ): MakePrivateResult = withContext(Dispatchers.IO) {
        val normalized = normalizeVaultFolderPath(folderPath)
        val ruleId = newOpaqueId()
        dao.upsertPrivateFolderRule(
            PrivateFolderRuleEntity(
                folderPath = normalized,
                id = ruleId,
                folderName = folderName.ifBlank { normalized.substringAfterLast('/') },
                storageMode = mode.name
            )
        )
        CrashLogManager.logPrivateEvent(context, ruleId, "folder_rule_added")
        if (itemsInFolder.isNotEmpty()) {
            makeItemsPrivate(itemsInFolder, mode)
        } else {
            MakePrivateResult.Completed(0, 0, message = "Folder hidden in Private.")
        }
    }

    suspend fun removeFolderRule(folderPath: String) = withContext(Dispatchers.IO) {
        val normalized = normalizeVaultFolderPath(folderPath)
        val existing = dao.getPrivateFolderRule(normalized)
        dao.deletePrivateFolderRule(normalized)
        if (existing != null) {
            CrashLogManager.logPrivateEvent(context, existing.id, "folder_rule_removed")
        }
    }

    suspend fun removeFromPrivate(ids: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var restored = 0
            for (id in ids) {
                val entity = dao.getPrivateItemById(id) ?: continue
                if (entity.storageMode == PrivateStorageMode.MOVE_TO_VAULT.name) {
                    val file = File(Uri.parse(entity.mediaUri).path.orEmpty())
                    if (file.exists()) {
                        storage.exportProtectedFileToPhone(
                            protectedFile = file,
                            displayName = entity.displayName,
                            mimeType = entity.mimeType,
                            isVideo = entity.isVideo,
                            relativeSubDir = entity.originalRelativePath
                        ).getOrThrow()
                        storage.deleteFileSafely(entity.mediaUri)
                    }
                }
                storage.deleteFileSafely(entity.privateThumbPath)
                dao.deletePrivateItemById(entity.id)
                CrashLogManager.logPrivateEvent(context, entity.id, "removed_from_private")
                restored++
            }
            restored
        }
    }

    suspend fun exportToPhone(id: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val entity = dao.getPrivateItemById(id)
                ?: throw IllegalStateException("Private item not found.")
            if (entity.storageMode != PrivateStorageMode.MOVE_TO_VAULT.name) {
                return@runCatching entity.originalUri
            }
            val file = File(Uri.parse(entity.mediaUri).path.orEmpty())
            val out = storage.exportProtectedFileToPhone(
                protectedFile = file,
                displayName = entity.displayName,
                mimeType = entity.mimeType,
                isVideo = entity.isVideo,
                relativeSubDir = entity.originalRelativePath
            ).getOrThrow()
            CrashLogManager.logPrivateEvent(context, entity.id, "exported")
            out
        }
    }

    suspend fun deletePrivateItemsPermanently(ids: List<String>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (id in ids) {
            val entity = dao.getPrivateItemById(id) ?: continue
            if (entity.storageMode == PrivateStorageMode.MOVE_TO_VAULT.name) {
                storage.deleteFileSafely(entity.mediaUri)
            }
            storage.deleteFileSafely(entity.privateThumbPath)
            dao.deletePrivateItemById(entity.id)
            CrashLogManager.logPrivateEvent(context, entity.id, "deleted_perm")
            deleted++
        }
        deleted
    }

    suspend fun updatePrivatePlaybackPosition(id: String, positionMs: Long) = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext
        runCatching {
            dao.updatePrivateItemPosition(id, positionMs.coerceAtLeast(0L))
        }
    }

    suspend fun deleteVault(restoreItems: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val items = dao.getPrivateItemsSnapshot()
            if (restoreItems) {
                removeFromPrivate(items.map { it.id }).getOrThrow()
            } else {
                items.forEach { entity ->
                    if (entity.storageMode == PrivateStorageMode.MOVE_TO_VAULT.name) {
                        storage.deleteFileSafely(entity.mediaUri)
                    }
                    storage.deleteFileSafely(entity.privateThumbPath)
                }
            }
            storage.deleteAllVaultFiles()
            dao.clearAllPrivateItems()
            dao.clearAllPrivateFolderRules()
            prefs.edit().clear().commit()
            if (cipher is AndroidKeyStoreVaultCipher) {
                cipher.deleteKeyIfPresent()
            }
            PrivateVaultBiometricKey.deleteKey()
            _isConfigured.value = false
            _isUnlocked.value = false
            _biometricEnabled.value = false
            _allowDeviceCredentialResetHideOnly.value = false
            _lockoutState.value = VaultLockoutState()
            lockListener?.invoke()
            CrashLogManager.logPrivateEvent(context, "vault", if (restoreItems) "deleted_restored" else "deleted_purged")
        }
    }

    private fun readConfigured(): Boolean = prefs.getBoolean(KEY_CONFIGURED, false)

    private fun readSecretType(): VaultSecretType =
        VaultSecretType.fromStored(prefs.getString(KEY_SECRET_TYPE, null))

    private fun readLockoutState(): VaultLockoutState = VaultLockoutState(
        failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
        lockoutUntilEpochMs = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
    )

    private fun saveLockoutState(state: VaultLockoutState) {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, state.failedAttempts)
            .putLong(KEY_LOCKOUT_UNTIL_MS, state.lockoutUntilEpochMs)
            .commit()
        _lockoutState.value = state
    }

    private fun resetLockoutState() {
        saveLockoutState(VaultLockoutState(0, 0L))
    }

    private fun writeEncryptedString(key: String, plaintext: String) {
        val encrypted = cipher.encrypt(plaintext)
        prefs.edit().putString(key, encrypted).commit()
    }

    private fun readEncryptedRecord(key: String): SaltedHashRecord? {
        val raw = prefs.getString(key, null) ?: return null
        val decrypted = cipher.decrypt(raw) ?: return null
        return PrivateVaultCrypto.decodeRecord(decrypted)
    }

    private fun extractRelativePath(filePath: String, folderName: String, isVideo: Boolean): String {
        val defaultRoot = if (isVideo) "Movies" else "Music"
        val normalized = filePath.replace('\\', '/')
        val marker = "/0/"
        val idx = normalized.indexOf(marker)
        if (idx >= 0) {
            val relWithFile = normalized.substring(idx + marker.length)
            val parent = relWithFile.substringBeforeLast('/', "")
            if (parent.isNotBlank()) return parent
        }
        return if (folderName.isNotBlank()) "$defaultRoot/$folderName" else "$defaultRoot/Pixash Play"
    }

    private fun newOpaqueId(): String = "pv_" + UUID.randomUUID().toString().replace("-", "").take(16)

    companion object {
        const val PREFS_NAME = "pixash_vault_prefs"
        private const val KEY_CONFIGURED = "vault_configured"
        private const val KEY_SECRET_TYPE = "vault_secret_type"
        private const val KEY_SECRET_HASH_ENC = "vault_secret_hash_enc"
        private const val KEY_RECOVERY_HASH_ENC = "vault_recovery_hash_enc"
        private const val KEY_BIO_ENABLED = "vault_bio_enabled"
        private const val KEY_DEVICE_CRED_RESET_HIDE_ONLY = "vault_dev_cred_reset_hide_only"
        private const val KEY_FAILED_ATTEMPTS = "vault_failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "vault_lockout_until_ms"
    }
}
