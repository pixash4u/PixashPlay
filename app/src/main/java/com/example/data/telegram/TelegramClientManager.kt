package com.example.data.telegram

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.local.TelegramMediaEntity
import com.example.util.CrashLogManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

sealed interface TelegramAuthState {
    data object Idle : TelegramAuthState
    data object NeedsApiCredentials : TelegramAuthState
    data object Connecting : TelegramAuthState
    data object WaitPhoneNumber : TelegramAuthState
    data class WaitCode(val hint: String = "") : TelegramAuthState
    data class WaitPassword(val passwordHint: String = "") : TelegramAuthState
    data class Ready(val userId: Long = 0L, val displayName: String = "") : TelegramAuthState
    data object LoggingOut : TelegramAuthState
}

sealed interface TelegramLiveEvent {
    data class NewMessage(val message: TdApi.Message) : TelegramLiveEvent
    data class MessageContentChanged(
        val chatId: Long,
        val messageId: Long,
        val newContent: TdApi.MessageContent?
    ) : TelegramLiveEvent
    data class MessagesDeleted(val chatId: Long, val messageIds: LongArray) : TelegramLiveEvent
    data class FileUpdated(val file: TdApi.File) : TelegramLiveEvent
    data class ChatTitleOrPhotoUpdated(val chatId: Long) : TelegramLiveEvent
}

class TdApiException(
    val code: Int,
    override val message: String,
    val rawMessage: String = message,
    val floodWaitSeconds: Int? = parseFloodWaitSeconds(message),
    val isNetworkError: Boolean = isNetworkTdError(code, message),
    val isFileReferenceExpired: Boolean = rawMessage.contains("FILE_REFERENCE", ignoreCase = true),
    val isFileUnavailable: Boolean = isFileUnavailableTdError(code, rawMessage)
) : Exception(message)

class TelegramClientManager(
    private val appContext: Context,
    private val credentialsStore: TelegramCredentialsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var client: Client? = null

    @Volatile
    private var recreateOnClose: Boolean = false

    @Volatile
    private var activeUiCount: Int = 0

    @Volatile
    private var periodicOptimizeJob: Job? = null

    private val clientLock = Any()
    private val loggingConfigured = AtomicBoolean(false)

    sealed interface ResolvedTelegramMedia {
        data class Ready(val entity: TelegramMediaEntity) : ResolvedTelegramMedia
        data class Unavailable(val message: String) : ResolvedTelegramMedia
        data class LoggedOut(val message: String) : ResolvedTelegramMedia
        data class NetworkError(val message: String) : ResolvedTelegramMedia
    }

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Idle)
    val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _liveEvents = MutableSharedFlow<TelegramLiveEvent>(extraBufferCapacity = 256)
    val liveEvents: SharedFlow<TelegramLiveEvent> = _liveEvents.asSharedFlow()

    private val _fileUpdates = MutableSharedFlow<TdApi.File>(extraBufferCapacity = 256)
    val fileUpdates: SharedFlow<TdApi.File> = _fileUpdates.asSharedFlow()

    fun isClientActive(): Boolean = synchronized(clientLock) { client != null }

    fun hasPersistedSession(): Boolean {
        val dbDir = File(appContext.filesDir, "tdlib_db")
        return credentialsStore.hasCredentials() &&
            (File(dbDir, "td.binlog").exists() || File(dbDir, "db.sqlite").exists())
    }

    fun acquireUi() {
        activeUiCount++
    }

    fun releaseUi() {
        activeUiCount = (activeUiCount - 1).coerceAtLeast(0)
    }

    fun clearError() {
        _lastError.value = null
    }

    fun ensureStarted(): Boolean {
        val creds = credentialsStore.loadCredentials()
        if (creds == null) {
            _authState.value = TelegramAuthState.NeedsApiCredentials
            return false
        }

        synchronized(clientLock) {
            if (client != null) {
                if (_authState.value == TelegramAuthState.NeedsApiCredentials ||
                    _authState.value == TelegramAuthState.Idle
                ) {
                    _authState.value = TelegramAuthState.Connecting
                }
                return true
            }
            if (loggingConfigured.compareAndSet(false, true)) {
                runCatching {
                    Client.setLogMessageHandler(1) { _, _ -> }
                    Client.execute(TdApi.SetLogVerbosityLevel(1))
                }
            }
            _authState.value = TelegramAuthState.Connecting
            recreateOnClose = false
            client = Client.create(
                { obj -> handleUpdate(obj) },
                { err ->
                    CrashLogManager.logError(appContext, "Telegram", "TDLib update exception", err)
                },
                { err ->
                    CrashLogManager.logError(appContext, "Telegram", "TDLib default exception", err)
                }
            )
            CrashLogManager.logEvent(appContext, "Telegram", "TDLib client lazily initialized")
            return true
        }
    }

    fun onCredentialsUpdated() {
        val hasCreds = credentialsStore.hasCredentials()
        if (!hasCreds) {
            _authState.value = TelegramAuthState.NeedsApiCredentials
            closeClient(recreate = false)
            return
        }
        if (client != null && _authState.value is TelegramAuthState.NeedsApiCredentials) {
            sendTdlibParameters()
        } else if (client == null && activeUiCount > 0) {
            ensureStarted()
        }
    }

    fun closeIfUiInactive() {
        if (activeUiCount <= 0) {
            closeClient(recreate = false)
        }
    }

    fun closeClient(recreate: Boolean = false) {
        val existing = synchronized(clientLock) {
            val c = client
            if (c != null) {
                recreateOnClose = recreate
            }
            c
        } ?: return
        runCatching {
            existing.send(TdApi.Close()) { }
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthorizationState(obj.authorizationState)
            is TdApi.UpdateNewMessage -> {
                _liveEvents.tryEmit(TelegramLiveEvent.NewMessage(obj.message))
            }
            is TdApi.UpdateMessageContent -> {
                _liveEvents.tryEmit(
                    TelegramLiveEvent.MessageContentChanged(
                        chatId = obj.chatId,
                        messageId = obj.messageId,
                        newContent = obj.newContent
                    )
                )
            }
            is TdApi.UpdateDeleteMessages -> {
                if (!obj.fromCache && obj.messageIds != null && obj.messageIds.isNotEmpty()) {
                    _liveEvents.tryEmit(
                        TelegramLiveEvent.MessagesDeleted(obj.chatId, obj.messageIds)
                    )
                }
            }
            is TdApi.UpdateFile -> {
                val file = obj.file
                if (file != null) {
                    _fileUpdates.tryEmit(file)
                    _liveEvents.tryEmit(TelegramLiveEvent.FileUpdated(file))
                }
            }
            is TdApi.UpdateChatTitle -> {
                _liveEvents.tryEmit(TelegramLiveEvent.ChatTitleOrPhotoUpdated(obj.chatId))
            }
            is TdApi.UpdateChatPhoto -> {
                _liveEvents.tryEmit(TelegramLiveEvent.ChatTitleOrPhotoUpdated(obj.chatId))
            }
        }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState?) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                sendTdlibParameters()
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TelegramAuthState.WaitPhoneNumber
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val hint = state.codeInfo?.type?.let { type ->
                    when (type) {
                        is TdApi.AuthenticationCodeTypeTelegramMessage -> "Sent via Telegram app"
                        is TdApi.AuthenticationCodeTypeSms -> "Sent via SMS"
                        is TdApi.AuthenticationCodeTypeCall -> "Phone call code"
                        else -> "Verification code sent"
                    }
                }.orEmpty()
                _authState.value = TelegramAuthState.WaitCode(hint)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TelegramAuthState.WaitPassword(state.passwordHint.orEmpty())
            }
            is TdApi.AuthorizationStateReady -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.Ready()
                scope.launch {
                    disableAllAutoDownloads()
                    optimizeStorage(maxSizeBytes = DEFAULT_OPTIMIZE_MAX_BYTES)
                    startPeriodicOptimizeLoop()
                    val meResult = send(TdApi.GetMe())
                    meResult.onSuccess { user ->
                        val name = listOfNotNull(user.firstName, user.lastName)
                            .joinToString(" ")
                            .trim()
                            .ifBlank { user.phoneNumber.orEmpty() }
                        _authState.value = TelegramAuthState.Ready(
                            userId = user.id,
                            displayName = name
                        )
                    }
                }
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                periodicOptimizeJob?.cancel()
                periodicOptimizeJob = null
                _authState.value = TelegramAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosing -> {
                periodicOptimizeJob?.cancel()
                periodicOptimizeJob = null
            }
            is TdApi.AuthorizationStateClosed -> {
                periodicOptimizeJob?.cancel()
                periodicOptimizeJob = null
                val shouldRecreate = synchronized(clientLock) {
                    client = null
                    val flag = recreateOnClose
                    recreateOnClose = false
                    flag
                }
                _authState.value = if (credentialsStore.hasCredentials()) {
                    TelegramAuthState.Idle
                } else {
                    TelegramAuthState.NeedsApiCredentials
                }
                if (shouldRecreate && activeUiCount > 0) {
                    ensureStarted()
                }
            }
            else -> Unit
        }
    }

    private suspend fun disableAllAutoDownloads() {
        val disabledSettings = TdApi.AutoDownloadSettings(
            false, // isAutoDownloadEnabled
            0,     // maxPhotoFileSize
            0L,    // maxVideoFileSize
            0L,    // maxOtherFileSize
            0,     // videoUploadBitrate
            false, // preloadLargeVideos
            false, // preloadNextAudio
            false, // preloadStories
            true   // useLessDataForCalls
        )
        runCatching {
            send(TdApi.SetAutoDownloadSettings(disabledSettings, TdApi.NetworkTypeMobile()))
            send(TdApi.SetAutoDownloadSettings(disabledSettings, TdApi.NetworkTypeWiFi()))
            send(TdApi.SetAutoDownloadSettings(disabledSettings, TdApi.NetworkTypeOther()))
        }
    }

    private fun startPeriodicOptimizeLoop() {
        periodicOptimizeJob?.cancel()
        periodicOptimizeJob = scope.launch {
            while (isActive && isClientActive()) {
                delay(PERIODIC_OPTIMIZE_INTERVAL_MS)
                if (!isActive || !isClientActive()) break
                optimizeStorage(maxSizeBytes = DEFAULT_OPTIMIZE_MAX_BYTES)
            }
        }
    }

    suspend fun optimizeStorage(
        maxSizeBytes: Long = DEFAULT_OPTIMIZE_MAX_BYTES,
        ttlSeconds: Int = 1800,
        immunityDelaySeconds: Int = 120
    ): Result<Unit> {
        if (!isClientActive()) return Result.success(Unit)
        val req = TdApi.OptimizeStorage(
            maxSizeBytes.coerceAtLeast(20L * 1024L * 1024L),
            ttlSeconds.coerceAtLeast(60),
            -1,
            immunityDelaySeconds.coerceAtLeast(0),
            null,
            null,
            null,
            false,
            20
        )
        return send(req).map { Unit }
    }

    private fun sendTdlibParameters() {
        val creds = credentialsStore.loadCredentials()
        if (creds == null) {
            _authState.value = TelegramAuthState.NeedsApiCredentials
            return
        }
        val dbDir = File(appContext.filesDir, "tdlib_db").apply { mkdirs() }
        val filesDir = File(appContext.cacheDir, "tdlib_files").apply { mkdirs() }
        val params = TdApi.SetTdlibParameters(
            false,
            dbDir.absolutePath,
            filesDir.absolutePath,
            ByteArray(0),
            false, // useFileDatabase = false (App Room DB keeps metadata)
            true,  // useChatInfoDatabase
            false, // useMessageDatabase = false (minimal TDLib storage)
            false, // useSecretChats
            creds.apiId,
            creds.apiHash,
            Locale.getDefault().language.ifBlank { "en" },
            "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            "Android ${Build.VERSION.RELEASE}",
            BuildConfig.VERSION_NAME
        )
        scope.launch {
            val res = send(params)
            res.onFailure { err ->
                _lastError.value = err.message ?: "Failed to initialize TDLib parameters."
            }
        }
    }

    suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): Result<T> {
        val activeClient = synchronized(clientLock) { client }
            ?: return Result.failure(TdApiException(-1, "Telegram client is not started."))

        return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            activeClient.send(function) { result ->
                if (!cont.isActive) return@send
                when (result) {
                    is TdApi.Error -> {
                        val msg = formatTdErrorMessage(result.code, result.message)
                        cont.resumeWith(
                            Result.success(
                                Result.failure(
                                    TdApiException(
                                        code = result.code,
                                        message = msg,
                                        rawMessage = result.message.orEmpty()
                                    )
                                )
                            )
                        )
                    }
                    else -> {
                        @Suppress("UNCHECKED_CAST")
                        cont.resumeWith(Result.success(Result.success(result as T)))
                    }
                }
            }
        }
    }

    suspend fun submitPhoneNumber(phone: String): Result<Unit> {
        val clean = phone.trim()
        if (clean.length < 5) {
            return Result.failure(IllegalArgumentException("Enter a valid phone number with country code."))
        }
        if (!ensureStarted()) {
            return Result.failure(IllegalStateException("Configure api_id and api_hash in Settings > Telegram first."))
        }
        val settings = TdApi.PhoneNumberAuthenticationSettings(false, false, false, false, false, null, null)
        return send(TdApi.SetAuthenticationPhoneNumber(clean, settings)).map { Unit }
    }

    suspend fun submitAuthCode(code: String): Result<Unit> {
        val clean = code.trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter the verification code."))
        }
        return send(TdApi.CheckAuthenticationCode(clean)).map { Unit }
    }

    suspend fun submitPassword(password: String): Result<Unit> {
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your two-step verification password."))
        }
        return send(TdApi.CheckAuthenticationPassword(password)).map { Unit }
    }

    suspend fun logOut(): Result<Unit> {
        val activeClient = synchronized(clientLock) { client }
        if (activeClient == null) {
            runCatching { File(appContext.filesDir, "tdlib_db").deleteRecursively() }
            runCatching { File(appContext.filesDir, "tdlib_files").deleteRecursively() }
            runCatching { File(appContext.cacheDir, "tdlib_files").deleteRecursively() }
            _authState.value = if (credentialsStore.hasCredentials()) {
                TelegramAuthState.Idle
            } else {
                TelegramAuthState.NeedsApiCredentials
            }
            return Result.success(Unit)
        }
        synchronized(clientLock) {
            recreateOnClose = true
        }
        return send(TdApi.LogOut()).map { Unit }
    }

    suspend fun awaitReady(timeoutMs: Long = 15_000L): TelegramAuthState {
        if (!ensureStarted()) return _authState.value
        val cur = _authState.value
        if (cur is TelegramAuthState.Ready) return cur
        return withTimeoutOrNull(timeoutMs) {
            authState.first {
                it is TelegramAuthState.Ready ||
                    it is TelegramAuthState.WaitPhoneNumber ||
                    it is TelegramAuthState.WaitCode ||
                    it is TelegramAuthState.WaitPassword ||
                    it is TelegramAuthState.NeedsApiCredentials
            }
        } ?: _authState.value
    }

    fun requestSmallFileDownload(fileId: Int, priority: Int = 2) {
        if (fileId <= 0) return
        val activeClient = synchronized(clientLock) { client } ?: return
        activeClient.send(TdApi.DownloadFile(fileId, priority.coerceIn(1, 32), 0L, 0L, false)) { }
    }

    fun pauseDownload(fileId: Int) {
        if (fileId <= 0) return
        val activeClient = synchronized(clientLock) { client } ?: return
        activeClient.send(TdApi.CancelDownloadFile(fileId, false)) { }
    }

    fun cancelDownload(fileId: Int, onlyIfPending: Boolean = false) {
        if (fileId <= 0) return
        val activeClient = synchronized(clientLock) { client } ?: return
        activeClient.send(TdApi.CancelDownloadFile(fileId, onlyIfPending)) { }
    }

    suspend fun startDownload(
        fileId: Int,
        priority: Int = 16,
        offset: Long = 0L,
        limit: Long = 0L
    ): Result<TdApi.File> {
        if (fileId <= 0) return Result.failure(TdApiException(404, "File not available."))
        return send(
            TdApi.DownloadFile(
                fileId,
                priority.coerceIn(1, 32),
                offset.coerceAtLeast(0L),
                limit.coerceAtLeast(0L),
                false
            )
        )
    }

    suspend fun getFile(fileId: Int): Result<TdApi.File> {
        if (fileId <= 0) return Result.failure(TdApiException(404, "File not available."))
        return send(TdApi.GetFile(fileId))
    }

    suspend fun deleteTdFile(fileId: Int): Result<Unit> {
        if (fileId <= 0) return Result.success(Unit)
        return send(TdApi.DeleteFile(fileId)).map { Unit }
    }

    suspend fun cancelAndDeleteFile(fileId: Int, localPathHint: String? = null): Boolean {
        var cleaned = false
        if (fileId > 0 && isClientActive()) {
            runCatching { send(TdApi.CancelDownloadFile(fileId, false)) }
            cleaned = send(TdApi.DeleteFile(fileId)).isSuccess
        }
        if (!localPathHint.isNullOrBlank()) {
            runCatching {
                val f = File(localPathHint)
                if (f.exists() && f.delete()) {
                    cleaned = true
                }
            }
        }
        return cleaned
    }

    suspend fun getMessage(chatId: Long, messageId: Long): Result<TdApi.Message> {
        if (chatId == 0L || messageId == 0L) {
            return Result.failure(TdApiException(404, "Message not available."))
        }
        return send(TdApi.GetMessage(chatId, messageId))
    }

    suspend fun resolveFreshMessageMedia(
        chatId: Long,
        messageId: Long,
        channelTitleFallback: String = "Telegram"
    ): ResolvedTelegramMedia {
        if (chatId == 0L || messageId == 0L) {
            return ResolvedTelegramMedia.Unavailable("This Telegram item is missing message details.")
        }
        if (!ensureStarted()) {
            return ResolvedTelegramMedia.LoggedOut("Sign in to Telegram to play this item.")
        }
        val ready = awaitReady(timeoutMs = 12_000L)
        if (ready is TelegramAuthState.WaitPhoneNumber ||
            ready is TelegramAuthState.WaitCode ||
            ready is TelegramAuthState.WaitPassword ||
            ready is TelegramAuthState.NeedsApiCredentials
        ) {
            return ResolvedTelegramMedia.LoggedOut("Sign in to Telegram to play this item.")
        }
        if (ready !is TelegramAuthState.Ready) {
            return ResolvedTelegramMedia.NetworkError(
                _lastError.value ?: "Unable to connect to Telegram. Check your internet and try again."
            )
        }
        val msgRes = getMessage(chatId, messageId)
        val msg = msgRes.getOrElse { throwable ->
            val tdErr = throwable as? TdApiException
            return when {
                tdErr?.isFileUnavailable == true ->
                    ResolvedTelegramMedia.Unavailable("No longer available on Telegram.")
                tdErr?.isNetworkError == true ->
                    ResolvedTelegramMedia.NetworkError(tdErr.message)
                else ->
                    ResolvedTelegramMedia.Unavailable(throwable.message ?: "No longer available on Telegram.")
            }
        }
        val extracted = extractTelegramMediaFromMessage(msg, channelTitleFallback)
            ?: return ResolvedTelegramMedia.Unavailable("No longer available on Telegram.")
        return ResolvedTelegramMedia.Ready(extracted)
    }

    suspend fun getMessageLink(chatId: Long, messageId: Long): Result<String> {
        if (chatId == 0L || messageId == 0L) {
            return Result.failure(TdApiException(404, "Telegram link unavailable for this item."))
        }
        if (ensureStarted()) {
            val ready = awaitReady(timeoutMs = 8_000L)
            if (ready is TelegramAuthState.Ready) {
                val res = send(TdApi.GetMessageLink(chatId, messageId, 0, 0, "", false, false))
                val link = res.getOrNull()?.link?.trim()
                if (!link.isNullOrBlank()) {
                    return Result.success(link)
                }
            }
        }
        val fallback = buildFallbackTelegramMessageLink(chatId, messageId)
        return if (fallback != null) {
            Result.success(fallback)
        } else {
            Result.failure(TdApiException(404, "No public or channel link available for this message."))
        }
    }

    suspend fun ensureFileAvailableForStreaming(
        fileId: Int,
        offset: Long,
        minBytesNeeded: Long,
        timeoutMs: Long = 20_000L
    ): TdApi.File? {
        return ensureFileAvailableForStreamingResult(fileId, offset, minBytesNeeded, timeoutMs).getOrNull()
    }

    suspend fun ensureFileAvailableForStreamingResult(
        fileId: Int,
        offset: Long,
        minBytesNeeded: Long,
        timeoutMs: Long = 20_000L,
        limitBytes: Long = DEFAULT_STREAM_LOOKAHEAD_BYTES
    ): Result<TdApi.File> {
        if (fileId <= 0) return Result.failure(TdApiException(404, "This Telegram file is unavailable."))
        if (!ensureStarted()) {
            return Result.failure(TdApiException(401, "Configure Telegram API credentials in Settings > Telegram."))
        }

        val readyState = awaitReady(timeoutMs = 12_000L)
        if (readyState !is TelegramAuthState.Ready) {
            return Result.failure(
                TdApiException(
                    0,
                    _lastError.value ?: "No network connection or Telegram is not signed in."
                )
            )
        }

        val initialRes = send(TdApi.GetFile(fileId))
        val initial = initialRes.getOrNull()
        if (initial == null) {
            return Result.failure(initialRes.exceptionOrNull() ?: TdApiException(404, "File not available on Telegram."))
        }
        if (hasBytesAvailable(initial, offset, minBytesNeeded)) {
            return Result.success(initial)
        }

        val safeOffset = offset.coerceAtLeast(0L)
        val safeLimit = limitBytes.coerceAtLeast(minBytesNeeded.coerceAtLeast(DEFAULT_STREAM_LOOKAHEAD_BYTES))
        val downloadRes = send(TdApi.DownloadFile(fileId, 32, safeOffset, safeLimit, false))
        if (downloadRes.isFailure) {
            return Result.failure(downloadRes.exceptionOrNull() ?: TdApiException(500, "Failed to start Telegram download."))
        }

        val waited = withTimeoutOrNull(timeoutMs) {
            fileUpdates.first { updated ->
                updated.id == fileId && (
                    hasBytesAvailable(updated, safeOffset, minBytesNeeded) ||
                        (!updated.local.isDownloadingActive && !updated.local.canBeDownloaded && !updated.local.isDownloadingCompleted)
                    )
            }
        } ?: send(TdApi.GetFile(fileId)).getOrNull()

        if (waited != null && hasBytesAvailable(waited, safeOffset, 1L)) {
            return Result.success(waited)
        }
        if (waited != null && waited.local != null && !waited.local.canBeDownloaded && !waited.local.isDownloadingCompleted) {
            return Result.failure(TdApiException(404, "This Telegram file is no longer available."))
        }
        return Result.failure(TdApiException(0, "Timed out waiting for Telegram file data. Check your network and retry."))
    }

    fun hasBytesAvailable(file: TdApi.File, offset: Long, minBytesNeeded: Long): Boolean {
        val local = file.local ?: return false
        val path = local.path
        if (path.isNullOrBlank()) return false
        val diskFile = File(path)
        if (!diskFile.exists()) return false
        if (local.isDownloadingCompleted) return true
        val start = local.downloadOffset
        val endExclusive = start + local.downloadedPrefixSize
        val targetEnd = offset + minBytesNeeded.coerceAtLeast(1L)
        return offset >= start && endExclusive >= targetEnd
    }

    private fun formatTdErrorMessage(code: Int, rawMessage: String?): String {
        val msg = rawMessage.orEmpty().trim()
        val floodSec = parseFloodWaitSeconds(msg)
        if (floodSec != null) {
            return "Telegram rate limit (flood wait). Please wait ${floodSec}s and try again."
        }
        if (isNetworkTdError(code, msg)) {
            return "No network connection to Telegram. Check your internet and try again."
        }
        if (msg.contains("FILE_REFERENCE", ignoreCase = true)) {
            return "Telegram file reference expired. Tap Retry to refresh."
        }
        if (isFileUnavailableTdError(code, msg)) {
            return "This file is no longer available on Telegram."
        }
        return when {
            msg.contains("PHONE_NUMBER_INVALID", ignoreCase = true) ->
                "Invalid phone number. Include country code (e.g. +1...)."
            msg.contains("PHONE_CODE_INVALID", ignoreCase = true) ->
                "Invalid verification code. Please check and try again."
            msg.contains("PHONE_CODE_EXPIRED", ignoreCase = true) ->
                "Verification code expired. Request a new code."
            msg.contains("PASSWORD_HASH_INVALID", ignoreCase = true) ->
                "Incorrect two-step verification password."
            msg.contains("API_ID_INVALID", ignoreCase = true) ||
                msg.contains("API_ID_PUBLISHED_FLOOD", ignoreCase = true) ->
                "Invalid Telegram api_id or api_hash. Check Settings > Telegram."
            msg.isNotBlank() -> msg
            else -> "Telegram request failed (code $code)."
        }
    }

    companion object {
        const val DEFAULT_STREAM_LOOKAHEAD_BYTES: Long = 28L * 1024L * 1024L
        private const val DEFAULT_OPTIMIZE_MAX_BYTES: Long = 256L * 1024L * 1024L
        private const val PERIODIC_OPTIMIZE_INTERVAL_MS: Long = 30L * 60L * 1000L
    }
}
