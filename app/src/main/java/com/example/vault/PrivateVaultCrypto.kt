package com.example.vault

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

interface VaultSecretCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(encoded: String): String?
}

class AndroidKeyStoreVaultCipher(
    private val keyAlias: String = "pixash_vault_master_v1"
) : VaultSecretCipher {

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    override fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ct, Base64.NO_WRAP)
        return "$PREFIX_V1:$ivB64:$ctB64"
    }

    override fun decrypt(encoded: String): String? = runCatching {
        val parts = encoded.split(":")
        if (parts.size != 3 || parts[0] != PREFIX_V1) return null
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val ct = Base64.decode(parts[2], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    }.getOrNull()

    fun deleteKeyIfPresent() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(keyAlias)) {
                ks.deleteEntry(keyAlias)
            }
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val PREFIX_V1 = "v1"
    }
}

object PrivateVaultBiometricKey {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "pixash_vault_bio_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun createBiometricEncryptCipher(): Cipher? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        val key = existing ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val builder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setInvalidatedByBiometricEnrollment(true)
            }
            generator.init(builder.build())
            generator.generateKey()
        }
        Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
    }.getOrNull()

    fun deleteKey() {
        runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
        }
    }
}

data class SaltedHashRecord(
    val saltBase64: String,
    val hashBase64: String,
    val iterations: Int
)

object PrivateVaultCrypto {
    const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 200_000
    const val SALT_BYTES = 16
    const val HASH_BITS = 256
    const val MIN_PASSWORD_LENGTH = 6
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 8
    const val RECOVERY_CODE_LENGTH = 24
    const val LOCKOUT_THRESHOLD = 5
    const val BASE_LOCKOUT_MS = 30_000L

    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun isValidSecret(secret: String, type: VaultSecretType): Boolean = when (type) {
        VaultSecretType.PASSWORD -> secret.length >= MIN_PASSWORD_LENGTH
        VaultSecretType.PIN -> secret.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && secret.all { it in '0'..'9' }
    }

    fun validationError(secret: String, type: VaultSecretType): String? = when (type) {
        VaultSecretType.PASSWORD ->
            if (secret.length < MIN_PASSWORD_LENGTH) "Password must be at least $MIN_PASSWORD_LENGTH characters." else null
        VaultSecretType.PIN -> when {
            secret.isEmpty() || !secret.all { it in '0'..'9' } -> "PIN must contain digits only."
            secret.length !in MIN_PIN_LENGTH..MAX_PIN_LENGTH -> "PIN must be $MIN_PIN_LENGTH to $MAX_PIN_LENGTH digits."
            else -> null
        }
    }

    fun evaluateStrength(secret: String, type: VaultSecretType): Pair<VaultPasswordStrength, String> {
        if (secret.isEmpty()) return VaultPasswordStrength.EMPTY to when (type) {
            VaultSecretType.PASSWORD -> "Use at least 6 characters"
            VaultSecretType.PIN -> "Use 4 to 8 digits"
        }
        if (!isValidSecret(secret, type)) {
            return VaultPasswordStrength.INVALID to (validationError(secret, type) ?: "Invalid")
        }
        if (type == VaultSecretType.PIN) {
            val allSame = secret.all { it == secret[0] }
            val sequentialAsc = secret.zipWithNext().all { (a, b) -> b - a == 1 }
            val sequentialDesc = secret.zipWithNext().all { (a, b) -> a - b == 1 }
            return when {
                allSame || sequentialAsc || sequentialDesc ->
                    VaultPasswordStrength.WEAK to "Avoid repeated or sequential digits"
                secret.length >= 6 ->
                    VaultPasswordStrength.STRONG to "Strong numeric PIN"
                else ->
                    VaultPasswordStrength.FAIR to "6–8 digits is harder to guess"
            }
        }
        var score = 0
        if (secret.length >= 8) score++
        if (secret.length >= 12) score++
        if (secret.any { it.isLowerCase() } && secret.any { it.isUpperCase() }) score++
        if (secret.any { it.isDigit() }) score++
        if (secret.any { !it.isLetterOrDigit() }) score++
        return when {
            score >= 4 -> VaultPasswordStrength.STRONG to "Strong password"
            score >= 2 -> VaultPasswordStrength.FAIR to "Add symbols, numbers, or length to strengthen"
            else -> VaultPasswordStrength.WEAK to "Mix uppercase, numbers, or symbols"
        }
    }

    fun generateRecoveryCode(): String {
        val raw = buildString(RECOVERY_CODE_LENGTH) {
            repeat(RECOVERY_CODE_LENGTH) {
                append(RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)])
            }
        }
        return raw.chunked(4).joinToString("-")
    }

    fun normalizeRecoveryCode(input: String): String =
        input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    fun hashSecret(
        secret: String,
        iterations: Int = DEFAULT_ITERATIONS,
        saltOverride: ByteArray? = null
    ): SaltedHashRecord {
        require(iterations >= DEFAULT_ITERATIONS || saltOverride != null) {
            "PBKDF2 iterations must be at least $DEFAULT_ITERATIONS"
        }
        val salt = saltOverride?.copyOf() ?: ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val chars = secret.toCharArray()
        val derived = deriveKey(chars, salt, iterations)
        chars.fill('\u0000')
        return SaltedHashRecord(
            saltBase64 = encodeBase64(salt),
            hashBase64 = encodeBase64(derived),
            iterations = iterations
        )
    }

    fun verifySecret(secret: String, record: SaltedHashRecord): Boolean {
        if (secret.isEmpty() || record.saltBase64.isBlank() || record.hashBase64.isBlank()) return false
        val salt = decodeBase64(record.saltBase64) ?: return false
        val expected = decodeBase64(record.hashBase64) ?: return false
        val chars = secret.toCharArray()
        val actual = deriveKey(chars, salt, record.iterations.coerceAtLeast(1))
        chars.fill('\u0000')
        return MessageDigest.isEqual(expected, actual)
    }

    fun computeLockoutDurationMs(failedAttempts: Int): Long {
        if (failedAttempts < LOCKOUT_THRESHOLD || failedAttempts % LOCKOUT_THRESHOLD != 0) {
            return 0L
        }
        val sets = (failedAttempts / LOCKOUT_THRESHOLD) - 1
        val shift = sets.coerceIn(0, 10)
        return BASE_LOCKOUT_MS * (1L shl shift)
    }

    fun nextLockoutStateAfterFailure(
        current: VaultLockoutState,
        nowEpochMs: Long = System.currentTimeMillis()
    ): VaultLockoutState {
        val nextAttempts = current.failedAttempts + 1
        val lockoutMs = computeLockoutDurationMs(nextAttempts)
        return VaultLockoutState(
            failedAttempts = nextAttempts,
            lockoutUntilEpochMs = if (lockoutMs > 0L) nowEpochMs + lockoutMs else current.lockoutUntilEpochMs
        )
    }

    fun attemptsRemainingUntilLockout(failedAttempts: Int): Int {
        val remainder = failedAttempts % LOCKOUT_THRESHOLD
        return if (remainder == 0 && failedAttempts > 0) 0 else LOCKOUT_THRESHOLD - remainder
    }

    fun encodeRecord(record: SaltedHashRecord): String =
        "${record.iterations}|${record.saltBase64}|${record.hashBase64}"

    fun decodeRecord(encoded: String?): SaltedHashRecord? {
        if (encoded.isNullOrBlank()) return null
        val parts = encoded.split("|")
        if (parts.size != 3) return null
        val iterations = parts[0].toIntOrNull() ?: return null
        if (iterations < 1 || parts[1].isBlank() || parts[2].isBlank()) return null
        return SaltedHashRecord(
            saltBase64 = parts[1],
            hashBase64 = parts[2],
            iterations = iterations
        )
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encodeBase64(bytes: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(bytes)

    private fun decodeBase64(value: String): ByteArray? = runCatching {
        java.util.Base64.getDecoder().decode(value)
    }.getOrNull()
}
