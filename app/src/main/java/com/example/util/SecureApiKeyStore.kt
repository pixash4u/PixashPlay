package com.example.util

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class SecretKeyId(val prefKey: String) {
    TMDB_API_KEY("tmdb_api_key")
}

interface SecretCipher {
    fun encrypt(plainText: String): String
    fun decrypt(encoded: String): String?
}

class AndroidKeystoreAesGcmCipher(
    private val keyAlias: String = MASTER_KEY_ALIAS
) : SecretCipher {

    override fun encrypt(plainText: String): String {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$VERSION_PREFIX:$ivB64:$dataB64"
    }

    override fun decrypt(encoded: String): String? = runCatching {
        val parts = encoded.split(':')
        if (parts.size != 3 || parts[0] != VERSION_PREFIX) return@runCatching null
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
        val secretKey = getExistingSecretKey() ?: return@runCatching null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        String(plainBytes, Charsets.UTF_8)
    }.getOrNull()

    private fun getExistingSecretKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return (ks.getKey(keyAlias, null) as? SecretKey)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MASTER_KEY_ALIAS = "pixash_api_keys_master_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val VERSION_PREFIX = "v1"
    }
}

class SecureApiKeyStore(
    context: Context,
    private val cipher: SecretCipher = AndroidKeystoreAesGcmCipher(),
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)
) {
    private val lock = Any()
    private val savedKeysState = MutableStateFlow(readPresenceMap())

    fun hasKey(id: SecretKeyId): Boolean = synchronized(lock) {
        !prefs.getString(id.prefKey, null).isNullOrBlank()
    }

    fun hasKeyFlow(id: SecretKeyId): Flow<Boolean> =
        savedKeysState.map { it[id] == true }.distinctUntilChanged()

    fun saveKey(id: SecretKeyId, rawKey: String): Boolean {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            removeKey(id)
            return true
        }
        return synchronized(lock) {
            val previous = decryptUnlocked(id)
            val encrypted = runCatching { cipher.encrypt(clean) }.getOrNull() ?: return@synchronized false
            val committed = prefs.edit().putString(id.prefKey, encrypted).commit()
            if (committed) {
                if (!previous.isNullOrBlank() && previous != clean) {
                    CrashLogManager.unregisterSecret(previous)
                }
                CrashLogManager.registerSecret(clean)
                savedKeysState.value = readPresenceMap()
            }
            committed
        }
    }

    fun getKey(id: SecretKeyId): String = synchronized(lock) {
        val decrypted = decryptUnlocked(id).orEmpty().trim()
        if (decrypted.isNotEmpty()) {
            CrashLogManager.registerSecret(decrypted)
        }
        decrypted
    }

    fun removeKey(id: SecretKeyId) {
        synchronized(lock) {
            val previous = decryptUnlocked(id)
            prefs.edit().remove(id.prefKey).commit()
            if (!previous.isNullOrBlank()) {
                CrashLogManager.unregisterSecret(previous)
            }
            savedKeysState.value = readPresenceMap()
        }
    }

    fun registerAllSecretsForRedaction() {
        synchronized(lock) {
            SecretKeyId.entries.forEach { id ->
                val value = decryptUnlocked(id)
                if (!value.isNullOrBlank()) {
                    CrashLogManager.registerSecret(value)
                }
            }
        }
    }

    private fun decryptUnlocked(id: SecretKeyId): String? {
        val stored = prefs.getString(id.prefKey, null) ?: return null
        return cipher.decrypt(stored)
    }

    private fun readPresenceMap(): Map<SecretKeyId, Boolean> =
        SecretKeyId.entries.associateWith { !prefs.getString(it.prefKey, null).isNullOrBlank() }

    companion object {
        const val PREFS_FILE_NAME = "pixash_encrypted_secrets"
        const val MASKED_DISPLAY_VALUE = "••••••••••••"
    }
}
