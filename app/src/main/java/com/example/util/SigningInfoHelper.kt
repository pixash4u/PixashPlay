package com.example.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

object SigningInfoHelper {

    fun formatSha256FingerprintPrefix16(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val hex = buildString(digest.size * 2) {
            for (b in digest) {
                val i = b.toInt() and 0xFF
                val h = Integer.toHexString(i).uppercase()
                if (h.length == 1) append('0')
                append(h)
            }
        }
        return hex.take(16)
    }

    fun formatSha256ColonFingerprint(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { b ->
            String.format("%02X", b.toInt() and 0xFF)
        }
    }

    @Suppress("DEPRECATION")
    fun getSigningSha256Prefix16(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signers = info.signingInfo?.apkContentsSigners
                    ?: info.signingInfo?.signingCertificateHistory
                signers?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes != null && certBytes.isNotEmpty()) {
                formatSha256FingerprintPrefix16(certBytes)
            } else {
                "Unavailable"
            }
        }.getOrDefault("Unavailable")
    }
}
