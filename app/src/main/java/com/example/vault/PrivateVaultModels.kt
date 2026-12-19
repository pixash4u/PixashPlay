package com.example.vault

import androidx.compose.runtime.Immutable
import com.example.data.local.PrivateFolderRuleEntity
import com.example.data.local.PrivateItemEntity
import com.example.data.model.MediaItemModel

enum class PrivateStorageMode(val label: String) {
    HIDE_IN_APP("Hide in Pixash Play"),
    MOVE_TO_VAULT("Move to protected storage");

    companion object {
        fun fromStored(raw: String?): PrivateStorageMode =
            entries.firstOrNull { it.name == raw } ?: HIDE_IN_APP
    }
}

enum class VaultSecretType(val label: String) {
    PASSWORD("Password"),
    PIN("Numeric PIN");

    companion object {
        fun fromStored(raw: String?): VaultSecretType =
            entries.firstOrNull { it.name == raw } ?: PASSWORD
    }
}

enum class VaultAutoLockOption(val label: String, val delayMs: Long) {
    IMMEDIATELY("Immediately", 0L),
    ONE_MINUTE("After 1 minute", 60_000L),
    FIVE_MINUTES("After 5 minutes", 5 * 60_000L),
    NEVER("Never", Long.MAX_VALUE);

    companion object {
        fun fromStored(raw: String?): VaultAutoLockOption =
            entries.firstOrNull { it.name == raw } ?: IMMEDIATELY
    }
}

enum class VaultPasswordStrength(val label: String) {
    EMPTY("Enter a secret"),
    INVALID("Too short"),
    WEAK("Weak"),
    FAIR("Fair"),
    STRONG("Strong")
}

@Immutable
data class VaultLockoutState(
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
) {
    fun remainingMs(nowEpochMs: Long = System.currentTimeMillis()): Long =
        (lockoutUntilEpochMs - nowEpochMs).coerceAtLeast(0L)

    fun isLockedOut(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        remainingMs(nowEpochMs) > 0L
}

@Immutable
data class PrivateMoveProgress(
    val active: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val currentBytesCopied: Long = 0L,
    val currentFileBytes: Long = 0L,
    val label: String = "Moving to protected storage…"
)

@Immutable
data class PrivateVaultItem(
    val id: String,
    val mediaItem: MediaItemModel,
    val originalUri: String,
    val originalRelativePath: String,
    val storageMode: PrivateStorageMode,
    val privateThumbPath: String?,
    val lastPositionMs: Long,
    val addedAt: Long,
    val isFromFolderRule: Boolean = false
)

@Immutable
data class PrivateFolderRule(
    val id: String,
    val folderPath: String,
    val folderName: String,
    val storageMode: PrivateStorageMode,
    val createdAt: Long
)

data class PendingMoveDeleteRequest(
    val pendingEntities: List<PrivateItemEntity>,
    val deleteUris: List<String>,
    val failedCount: Int = 0
)

sealed interface VaultUnlockResult {
    data object Success : VaultUnlockResult
    data class WrongSecret(val attemptsRemainingBeforeLock: Int, val lockoutState: VaultLockoutState) : VaultUnlockResult
    data class LockedOut(val remainingMs: Long, val lockoutState: VaultLockoutState) : VaultUnlockResult
    data object NotConfigured : VaultUnlockResult
}

sealed interface MakePrivateResult {
    data class Completed(
        val addedCount: Int,
        val removedFromPlaylistsCount: Int,
        val failedCount: Int = 0,
        val message: String? = null
    ) : MakePrivateResult

    data class NeedsDeleteConsent(
        val intentSender: android.content.IntentSender,
        val pendingRequest: PendingMoveDeleteRequest,
        val removedFromPlaylistsCount: Int
    ) : MakePrivateResult

    data class Failed(val reason: String) : MakePrivateResult
}

fun PrivateItemEntity.toPrivateVaultItem(): PrivateVaultItem {
    val mode = PrivateStorageMode.fromStored(storageMode)
    val thumbUri = privateThumbPath?.takeIf { it.isNotBlank() }?.let { "file://$it" }
    return PrivateVaultItem(
        id = id,
        mediaItem = MediaItemModel(
            id = if (mediaId != 0L) mediaId else id.hashCode().toLong(),
            uri = mediaUri,
            title = title,
            artist = artist,
            album = album,
            albumArtUri = thumbUri,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            dateAddedSec = dateAddedSec,
            folderName = folderName,
            folderPath = folderPath,
            mimeType = mimeType,
            width = width,
            height = height,
            isVideo = isVideo,
            formatLabel = formatLabel,
            filePath = if (mediaUri.startsWith("file://")) mediaUri.removePrefix("file://") else originalFilePath,
            displayName = displayName
        ),
        originalUri = originalUri,
        originalRelativePath = originalRelativePath,
        storageMode = mode,
        privateThumbPath = privateThumbPath,
        lastPositionMs = lastPositionMs,
        addedAt = addedAt,
        isFromFolderRule = false
    )
}

fun PrivateFolderRuleEntity.toDomain(): PrivateFolderRule = PrivateFolderRule(
    id = id,
    folderPath = folderPath,
    folderName = folderName,
    storageMode = PrivateStorageMode.fromStored(storageMode),
    createdAt = createdAt
)

fun normalizeVaultFolderPath(rawPath: String): String {
    val normalized = rawPath.trim().replace('\\', '/').trimEnd('/')
    return if (normalized.isEmpty()) "/" else normalized
}

fun isPathInPrivateRules(folderPath: String, rulePaths: Set<String>): Boolean {
    if (folderPath.isBlank() || rulePaths.isEmpty()) return false
    val target = normalizeVaultFolderPath(folderPath).lowercase()
    return rulePaths.any { rawRule ->
        val rule = normalizeVaultFolderPath(rawRule).lowercase()
        rule.isNotEmpty() && rule != "/" && (target == rule || target.startsWith("$rule/"))
    }
}
