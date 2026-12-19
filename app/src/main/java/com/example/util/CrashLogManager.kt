package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

object CrashLogManager {
    private const val TAG = "PixashCrashLog"
    private const val LOGS_DIR = "logs"
    private const val CRASH_FILE = "pixash_crash.log"
    private const val DIAG_FILE = "pixash_diag.log"
    private const val SHARE_FILE = "pixash_diagnostic_report.txt"
    private const val PREFS_NAME = "pixash_crash_prefs"
    private const val KEY_HAS_PENDING_CRASH = "has_pending_crash"
    private const val MAX_DIAG_BYTES = 64 * 1024

    @Volatile
    private var installed = false
    private var previousHandler: Thread.UncaughtExceptionHandler? = null
    private val fileLock = Any()
    private val registeredSecrets = CopyOnWriteArraySet<String>()
    private val apiKeyQueryRegex = Regex("(?i)(api_key=)[^&\\s\"']+")
    private val bearerHeaderRegex = Regex("(?i)(Bearer\\s+)[A-Za-z0-9._\\-+/=]+")
    private val jwtRegex = Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b")

    fun registerSecret(secret: String) {
        val clean = secret.trim()
        if (clean.length >= 6) {
            registeredSecrets.add(clean)
        }
    }

    fun unregisterSecret(secret: String) {
        val clean = secret.trim()
        if (clean.isNotEmpty()) {
            registeredSecrets.remove(clean)
        }
    }

    fun clearRegisteredSecrets() {
        registeredSecrets.clear()
    }

    fun redactSecrets(input: String): String {
        if (input.isEmpty()) return input
        var out = input
        for (secret in registeredSecrets) {
            if (secret.length >= 6 && out.contains(secret)) {
                out = out.replace(secret, "[REDACTED]")
            }
        }
        out = apiKeyQueryRegex.replace(out, "$1[REDACTED]")
        out = bearerHeaderRegex.replace(out, "$1[REDACTED]")
        out = jwtRegex.replace(out, "[REDACTED_TOKEN]")
        return out
    }

    fun installUncaughtExceptionHandler(appContext: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val safeContext = appContext.applicationContext
            previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    recordCrash(safeContext, thread.name, throwable)
                }
                val prev = previousHandler
                if (prev != null && prev !== Thread.getDefaultUncaughtExceptionHandler()) {
                    prev.uncaughtException(thread, throwable)
                } else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                }
            }
            installed = true
        }
    }

    fun recordCrash(context: Context, threadName: String, throwable: Throwable) {
        val versionName = readAppVersion(context)
        val safeTrace = redactSecrets(stackTraceToString(throwable))
        val safeMsg = redactSecrets(throwable.message.orEmpty())
        val report = formatCrashReport(
            timestamp = nowTimestamp(),
            appVersion = versionName,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            threadName = threadName,
            stackTrace = safeTrace
        )
        synchronized(fileLock) {
            runCatching {
                val dir = ensureLogsDir(context)
                File(dir, CRASH_FILE).writeText(report, Charsets.UTF_8)
                appendToFileLocked(File(dir, DIAG_FILE), "[CRASH] ${throwable::class.java.simpleName}: $safeMsg\n")
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_HAS_PENDING_CRASH, true)
                    .commit()
            }
        }
    }

    fun logEvent(context: Context, tag: String, message: String) {
        val line = "${nowTimestamp()} [$tag] ${redactSecrets(message)}\n"
        synchronized(fileLock) {
            runCatching {
                val dir = ensureLogsDir(context)
                appendToFileLocked(File(dir, DIAG_FILE), line)
            }
        }
    }

    fun logError(context: Context, tag: String, message: String, error: Throwable? = null) {
        val safeMessage = redactSecrets(message)
        val extra = error?.let { " | ${formatExceptionCauseChain(it)}" }.orEmpty()
        Log.e(TAG, "[$tag] $safeMessage$extra")
        logEvent(context, "$tag/ERR", "$safeMessage$extra")
    }

    /**
     * Logs a Private vault event using strictly an opaque item ID and action token.
     * Never pass titles, file paths, URIs, passwords, PINs, or recovery codes.
     */
    fun logPrivateEvent(context: Context, opaqueId: String, action: String) {
        val safeId = opaqueId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(24).ifBlank { "item" }
        val safeAction = action.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(32).ifBlank { "event" }
        logEvent(context, "Private", "id=$safeId action=$safeAction")
    }

    fun getPendingCrashReport(context: Context): String? {
        val hasPending = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_PENDING_CRASH, false)
        }.getOrDefault(false)
        if (!hasPending) return null
        return synchronized(fileLock) {
            runCatching {
                val file = File(ensureLogsDir(context), CRASH_FILE)
                if (file.exists()) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
            }.getOrNull()
        }
    }

    fun getLastCrashReport(context: Context): String? = synchronized(fileLock) {
        runCatching {
            val file = File(ensureLogsDir(context), CRASH_FILE)
            if (file.exists()) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
        }.getOrNull()
    }

    fun clearPendingCrash(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HAS_PENDING_CRASH, false)
                .apply()
        }
    }

    fun buildFullDiagnosticReport(context: Context): String = synchronized(fileLock) {
        val dir = ensureLogsDir(context)
        val crash = runCatching {
            File(dir, CRASH_FILE).takeIf { it.exists() }?.readText(Charsets.UTF_8)
        }.getOrNull()
        val diag = runCatching {
            File(dir, DIAG_FILE).takeIf { it.exists() }?.readText(Charsets.UTF_8)
        }.getOrNull()

        buildString {
            appendLine("=== Pixash Play Diagnostic Report ===")
            appendLine("Generated: ${nowTimestamp()}")
            appendLine("App Version: ${readAppVersion(context)}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine()
            if (!crash.isNullOrBlank()) {
                appendLine("--- Last Crash Report ---")
                appendLine(crash.trim())
                appendLine()
            } else {
                appendLine("No crash recorded.")
                appendLine()
            }
            appendLine("--- Recent Events ---")
            if (!diag.isNullOrBlank()) {
                appendLine(redactSecrets(diag.trim()))
            } else {
                appendLine("(No events logged yet)")
            }
        }.let(::redactSecrets)
    }

    fun createShareDiagnosticLogIntent(context: Context): Intent? {
        return runCatching {
            val report = buildFullDiagnosticReport(context)
            val shareFile = synchronized(fileLock) {
                File(ensureLogsDir(context), SHARE_FILE).apply {
                    writeText(report, Charsets.UTF_8)
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Pixash Play Diagnostic Log")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Share Pixash Play Diagnostic Log")
        }.getOrNull()
    }

    private fun ensureLogsDir(context: Context): File {
        val dir = File(context.filesDir, LOGS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun appendToFileLocked(file: File, line: String) {
        val current = if (file.exists()) file.readText(Charsets.UTF_8) else ""
        val combined = trimRollingLog(current + line, MAX_DIAG_BYTES)
        file.writeText(combined, Charsets.UTF_8)
    }

    private fun readAppVersion(context: Context): String {
        return runCatching {
            val pkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkg.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkg.versionCode.toLong()
            }
            "${pkg.versionName ?: "1.0"} ($code)"
        }.getOrDefault("1.0")
    }

    private fun stackTraceToString(t: Throwable): String {
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        return sw.toString()
    }

    private fun nowTimestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    fun formatCrashReport(
        timestamp: String,
        appVersion: String,
        androidVersion: String,
        deviceModel: String,
        threadName: String,
        stackTrace: String
    ): String = buildString {
        appendLine("Time: $timestamp")
        appendLine("App: $appVersion")
        appendLine("OS: Android $androidVersion")
        appendLine("Device: $deviceModel")
        appendLine("Thread: $threadName")
        appendLine()
        append(stackTrace.trim())
    }

    fun trimRollingLog(content: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return content
        val sliceStart = bytes.size - maxBytes
        val trimmed = String(bytes, sliceStart, maxBytes, Charsets.UTF_8)
        val firstNewline = trimmed.indexOf('\n')
        return if (firstNewline in 0 until trimmed.length - 1) {
            trimmed.substring(firstNewline + 1)
        } else {
            trimmed
        }
    }

    fun formatExceptionCauseChain(throwable: Throwable?, maxDepth: Int = 6): String {
        if (throwable == null) return "Unknown cause"
        val seen = HashSet<Throwable>()
        val parts = mutableListOf<String>()
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < maxDepth && seen.add(current)) {
            val cls = current::class.java.simpleName.ifBlank { current::class.java.name }
            val msg = current.message?.trim()?.takeIf { it.isNotEmpty() }?.let(::redactSecrets) ?: "(no message)"
            parts.add("$cls: $msg")
            current = current.cause
            depth++
        }
        return parts.joinToString(" <- ")
    }

    fun buildPlaybackErrorDetails(
        errorCodeName: String,
        errorCode: Int,
        throwable: Throwable?,
        mediaUri: String,
        positionFormatted: String,
        durationFormatted: String,
        elapsedPlaybackSeconds: Long,
        decoderLabel: String,
        attemptCount: Int,
        recoveryStep: String? = null
    ): String {
        val scheme = runCatching {
            android.net.Uri.parse(mediaUri).scheme?.ifBlank { "file/none" } ?: "none"
        }.getOrDefault("unknown")
        val causeChain = formatExceptionCauseChain(throwable)
        return buildString {
            appendLine("Code: $errorCodeName ($errorCode)")
            appendLine("Cause: $causeChain")
            if (!recoveryStep.isNullOrBlank()) {
                appendLine("Recovery step: ${redactSecrets(recoveryStep)}")
            }
            appendLine("URI scheme: $scheme | Decoder: $decoderLabel | Attempts: $attemptCount")
            appendLine("Position: $positionFormatted / $durationFormatted | Elapsed: ${elapsedPlaybackSeconds}s")
            append("URI: ${redactSecrets(mediaUri)}")
        }
    }
}

