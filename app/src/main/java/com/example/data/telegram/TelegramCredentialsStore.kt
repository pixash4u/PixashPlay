package com.example.data.telegram

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class TelegramApiCredentials(
    val apiId: Int,
    val apiHash: String
)

data class TelegramCredentialsStatus(
    val hasCredentials: Boolean = false,
    val maskedApiId: String = ""
)

class TelegramCredentialsStore(
    private val context: Context,
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _statusFlow = MutableStateFlow(readStatusLocked())
    val statusFlow: StateFlow<TelegramCredentialsStatus> = _statusFlow.asStateFlow()

    @Synchronized
    fun loadCredentials(): TelegramApiCredentials? {
        val encoded = prefs.getString(KEY_ENCRYPTED_PAYLOAD, null) ?: return null
        return runCatching {
            val raw = Base64.decode(encoded, Base64.NO_WRAP)
            if (raw.size <= GCM_IV_LENGTH_BYTES) return null
            val iv = raw.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val cipherText = raw.copyOfRange(GCM_IV_LENGTH_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(cipherText)
            val buf = ByteBuffer.wrap(plain)
            val apiId = buf.int
            val hashLen = buf.int
            if (hashLen <= 0 || hashLen > buf.remaining()) return null
            val hashBytes = ByteArray(hashLen)
            buf.get(hashBytes)
            val apiHash = String(hashBytes, Charsets.UTF_8)
            if (apiId <= 0 || !isValidApiHash(apiHash)) null
            else TelegramApiCredentials(apiId = apiId, apiHash = apiHash)
        }.getOrNull()
    }

    @Synchronized
    fun saveCredentials(apiIdRaw: String, apiHashRaw: String): Result<TelegramCredentialsStatus> {
        val apiId = apiIdRaw.trim().toIntOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid numeric api_id."))
        if (apiId <= 0) {
            return Result.failure(IllegalArgumentException("api_id must be a positive integer."))
        }
        val apiHash = apiHashRaw.trim()
        if (!isValidApiHash(apiHash)) {
            return Result.failure(IllegalArgumentException("Enter a valid api_hash (16-64 characters)."))
        }

        return runCatching {
            val hashBytes = apiHash.toByteArray(Charsets.UTF_8)
            val plain = ByteBuffer.allocate(8 + hashBytes.size)
                .putInt(apiId)
                .putInt(hashBytes.size)
                .put(hashBytes)
                .array()

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain)
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)

            val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
            prefs.edit()
                .putString(KEY_ENCRYPTED_PAYLOAD, encoded)
                .putString(KEY_MASKED_API_ID, maskApiId(apiId))
                .apply()

            val status = TelegramCredentialsStatus(
                hasCredentials = true,
                maskedApiId = maskApiId(apiId)
            )
            _statusFlow.value = status
            status
        }
    }

    @Synchronized
    fun clearCredentials() {
        prefs.edit().clear().apply()
        _statusFlow.value = TelegramCredentialsStatus()
    }

    fun hasCredentials(): Boolean = _statusFlow.value.hasCredentials

    private fun readStatusLocked(): TelegramCredentialsStatus {
        val hasPayload = !prefs.getString(KEY_ENCRYPTED_PAYLOAD, null).isNullOrBlank()
        val masked = prefs.getString(KEY_MASKED_API_ID, "").orEmpty()
        return TelegramCredentialsStatus(
            hasCredentials = hasPayload,
            maskedApiId = if (hasPayload) masked else ""
        )
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "pixash_telegram_api_key"
        private const val PREFS_NAME = "pixash_telegram_secure"
        private const val KEY_ENCRYPTED_PAYLOAD = "encrypted_api_creds_v1"
        private const val KEY_MASKED_API_ID = "masked_api_id_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_BITS = 128

        fun isValidApiHash(hash: String): Boolean {
            val trimmed = hash.trim()
            return trimmed.length in 16..64 && trimmed.all { it.isLetterOrDigit() || it == '_' || it == '-' }
        }

        fun maskApiId(apiId: Int): String {
            val raw = apiId.toString()
            return if (raw.length <= 4) "••••" else "${raw.take(2)}••••${raw.takeLast(2)}"
        }
    }
}
