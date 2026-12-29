package com.example.playback

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.util.CrashLogManager
import java.io.ByteArrayOutputStream
import com.example.data.local.SavedAudioSessionEntity
import com.example.data.model.MediaItemModel
import com.example.data.model.shouldCountSongPlay
import com.example.data.network.LocalStreamProxyServer
import com.example.data.repository.MediaRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.decodeAudioQueueJson
import com.example.data.repository.encodeAudioQueueJson
import com.example.data.repository.resolveRestoredAudioQueue
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SleepTimerOption(val label: String, val minutes: Int) {
    OFF("Off", 0),
    FIVE_MIN("5 min", 5),
    TEN_MIN("10 min", 10),
    FIFTEEN_MIN("15 min", 15),
    THIRTY_MIN("30 min", 30),
    FORTY_FIVE_MIN("45 min", 45),
    SIXTY_MIN("60 min", 60),
    END_OF_TRACK("End of track", -1),
    CUSTOM("Custom", -2)
}

@Immutable
data class AudioPlaybackState(
    val currentItem: MediaItemModel? = null,
    val queue: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val sourceLabel: String = "Songs",
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSeconds: Int = 0,
    val sleepTotalMinutes: Int = 0,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
    val isPrivate: Boolean = false
)

class PlaybackController(
    private val context: Context,
    private val mediaRepository: MediaRepository,
    val audioEffectsManager: AudioEffectsManager,
    private val localStreamProxyServerProvider: (() -> LocalStreamProxyServer)? = null,
    private val preferencesRepository: PreferencesRepository? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var persistenceTickerJob: Job? = null
    private var sleepTimerJob: Job? = null

    private var queueItems: List<MediaItemModel> = emptyList()
    private var currentSourceLabel: String = "Songs"
    private var pendingAction: ((MediaController) -> Unit)? = null

    @Volatile
    private var isUiVisible: Boolean = true

    @Volatile
    private var hasAttemptedLaunchRestore: Boolean = false

    @Volatile
    private var lastPersistedFingerprint: String? = null

    @Volatile
    private var listeningHistoryEnabled: Boolean = true

    @Volatile
    private var privatePlaybackActive: Boolean = false

    private var privateItemIdsByUri: Map<String, String> = emptyMap()

    private var trackedItem: MediaItemModel? = null
    private var trackedAccumulatedMs: Long = 0L
    private var trackedUnflushedMs: Long = 0L
    private var trackedLastElapsedMs: Long = 0L
    private var trackedPlayCounted: Boolean = false

    private var cachedQueueRef: List<MediaItemModel>? = null
    private var cachedQueueJson: String = "[]"
    private var artworkLoadJob: Job? = null
    private val artworkBytesCache = LruCache<String, ByteArray>(8)

    @Volatile
    private var playbackNotificationCheckHandler: (() -> Unit)? = null

    init {
        if (preferencesRepository != null) {
            ioScope.launch {
                preferencesRepository.preferencesFlow.collect { prefs ->
                    listeningHistoryEnabled = prefs.listeningHistoryEnabled
                }
            }
        }
    }

    fun setPlaybackNotificationCheckHandler(handler: (() -> Unit)?) {
        playbackNotificationCheckHandler = handler
    }

    private fun notifyPlaybackStarting(trigger: String) {
        val permGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        CrashLogManager.logEvent(
            context,
            "MediaNotification",
            "Playback starting ($trigger), POST_NOTIFICATIONS granted=$permGranted"
        )
        playbackNotificationCheckHandler?.invoke()
    }

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMsFlow: StateFlow<Long> = _positionMs.asStateFlow()

    private val _closeAppEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val closeAppEvents: SharedFlow<Unit> = _closeAppEvents.asSharedFlow()

    fun setUiVisible(visible: Boolean) {
        isUiVisible = visible
        if (!visible) {
            stopTicker()
            persistSessionNow()
        } else {
            val controller = mediaController
            if (controller != null) {
                val pos = controller.currentPosition.coerceAtLeast(0L)
                _positionMs.value = pos
                _state.update {
                    it.copy(
                        positionMs = pos,
                        durationMs = controller.duration.coerceAtLeast(it.currentItem?.durationMs ?: 0L)
                    )
                }
                if (controller.isPlaying) startTicker()
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PixashPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    attachPlayerListener(controller)
                    syncStateFromPlayer(controller)
                    pendingAction?.invoke(controller)
                    pendingAction = null
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun restoreSavedSessionIfEnabled(preferencesRepository: PreferencesRepository) {
        if (hasAttemptedLaunchRestore) return
        hasAttemptedLaunchRestore = true

        ioScope.launch {
            val shouldRestore = runCatching {
                preferencesRepository.preferencesFlow.first().restoreLastSessionOnLaunch
            }.getOrDefault(true)
            if (!shouldRestore) return@launch

            val saved = mediaRepository.getSavedAudioSession() ?: return@launch
            val decodedQueue = decodeAudioQueueJson(saved.queueJson)
            val resolved = resolveRestoredAudioQueue(
                queue = decodedQueue,
                savedIndex = saved.currentIndex,
                savedPositionMs = saved.positionMs,
                isReadable = { uri -> mediaRepository.isMediaReadable(uri) }
            )
            if (resolved == null) {
                mediaRepository.clearSavedAudioSession()
                return@launch
            }

            val restoredTrack = resolved.validQueue[resolved.startIndex]
            val restoredSpeed = saved.playbackSpeed.coerceIn(0.5f, 2.0f)
            val restoredSource = saved.sourceLabel.ifBlank { "Songs" }

            // Ensure restored track is also represented in Recently Played history
            runCatching {
                mediaRepository.savePlaybackProgress(restoredTrack, resolved.startPositionMs)
            }

            withContext(Dispatchers.Main.immediate) {
                val activeController = mediaController
                if (queueItems.isNotEmpty() ||
                    activeController?.isPlaying == true ||
                    (activeController?.mediaItemCount ?: 0) > 0
                ) {
                    return@withContext
                }

                queueItems = resolved.validQueue
                currentSourceLabel = restoredSource
                val mediaItems = resolved.validQueue.map { it.toPlayableMedia3AudioItem() }

                _positionMs.value = resolved.startPositionMs
                _state.update {
                    it.copy(
                        currentItem = restoredTrack,
                        queue = resolved.validQueue,
                        currentIndex = resolved.startIndex,
                        isPlaying = false,
                        positionMs = resolved.startPositionMs,
                        durationMs = restoredTrack.durationMs.coerceAtLeast(0L),
                        shuffleEnabled = saved.shuffleEnabled,
                        repeatMode = saved.repeatMode,
                        playbackSpeed = restoredSpeed,
                        sourceLabel = restoredSource,
                        errorMessage = null
                    )
                }

                val preparePaused: (MediaController) -> Unit = { controller ->
                    if (controller.mediaItemCount == 0 && !controller.isPlaying) {
                        controller.shuffleModeEnabled = saved.shuffleEnabled
                        controller.repeatMode = saved.repeatMode
                        controller.setPlaybackSpeed(restoredSpeed)
                        controller.setMediaItems(mediaItems, resolved.startIndex, resolved.startPositionMs)
                        controller.prepare()
                        loadAndAttachArtworkAsync(restoredTrack)
                        // Stay strictly paused on launch restore
                    }
                }

                if (activeController != null) {
                    preparePaused(activeController)
                } else {
                    pendingAction = preparePaused
                    connect()
                }
            }
        }
    }

    private fun attachPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val pos = controller.currentPosition.coerceAtLeast(0L)
                _positionMs.value = pos
                _state.update { it.copy(isPlaying = isPlaying, positionMs = pos) }
                if (isPlaying) {
                    ensureTrackedSpinStarted(_state.value.currentItem, isPlaying = true)
                    startTicker()
                    startPersistenceTicker()
                } else {
                    flushTrackedListening(controller, forceFlushTime = true)
                    trackedLastElapsedMs = 0L
                    stopTicker()
                    stopPersistenceTicker()
                    schedulePersistSession(positionOverrideMs = pos)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_TRACK &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    onSleepTimerExpired()
                    return
                }
                flushTrackedListening(controller, forceFlushTime = true)
                syncStateFromPlayer(controller)
                val current = _state.value.currentItem
                resetTrackedSpin(current, isPlaying = controller.isPlaying)
                if (current != null) {
                    if (!privatePlaybackActive) {
                        loadAndAttachArtworkAsync(current)
                        if (listeningHistoryEnabled) {
                            ioScope.launch {
                                mediaRepository.savePlaybackProgress(current, 0L)
                            }
                        }
                        schedulePersistSession(positionOverrideMs = controller.currentPosition.coerceAtLeast(0L))
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncStateFromPlayer(controller)
                _state.update {
                    it.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING
                    )
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_TRACK) {
                        onSleepTimerExpired()
                    }
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
                schedulePersistSession()
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _state.update { it.copy(repeatMode = repeatMode) }
                schedulePersistSession()
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _state.update { it.copy(playbackSpeed = playbackParameters.speed) }
                schedulePersistSession()
            }

            override fun onPlayerError(error: PlaybackException) {
                val friendly = "Unable to play audio file (${error.errorCodeName}). It may be unsupported or missing."
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = friendly
                    )
                }
            }
        })
    }

    fun playAudioQueue(
        items: List<MediaItemModel>,
        startIndex: Int = 0,
        sourceLabel: String = "Songs"
    ) {
        playAudioQueueInternal(items, startIndex, sourceLabel, isPrivate = false, privateIds = emptyMap())
    }

    fun playPrivateAudioQueue(
        items: List<MediaItemModel>,
        startIndex: Int = 0,
        privateIds: Map<String, String> = emptyMap()
    ) {
        playAudioQueueInternal(items, startIndex, "Private", isPrivate = true, privateIds = privateIds)
    }

    private fun playAudioQueueInternal(
        items: List<MediaItemModel>,
        startIndex: Int,
        sourceLabel: String,
        isPrivate: Boolean,
        privateIds: Map<String, String>
    ) {
        if (items.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        val target = items[safeIndex]
        val resolvedSource = if (isPrivate) "Private" else sourceLabel.ifBlank { "Songs" }

        scope.launch {
            val readable = mediaRepository.isMediaReadable(target.uri)
            if (!readable) {
                _state.update {
                    it.copy(errorMessage = "This audio file is no longer available on your device.")
                }
                return@launch
            }

            privatePlaybackActive = isPrivate
            privateItemIdsByUri = if (isPrivate) privateIds else emptyMap()
            queueItems = items
            currentSourceLabel = resolvedSource
            val mediaItems = items.map { it.toPlayableMedia3AudioItem(isPrivate = isPrivate) }

            if (!isPrivate) {
                ioScope.launch {
                    if (listeningHistoryEnabled) {
                        mediaRepository.savePlaybackProgress(target, 0L)
                    }
                }
            }

            val execute: (MediaController) -> Unit = { controller ->
                flushTrackedListening(controller, forceFlushTime = true)
                resetTrackedSpin(if (isPrivate) null else target, isPlaying = !isPrivate)
                notifyPlaybackStarting(if (isPrivate) "playPrivateAudio" else "playAudioQueue:${target.title}")
                controller.setMediaItems(mediaItems, safeIndex, 0L)
                controller.prepare()
                controller.play()
                if (!isPrivate) {
                    loadAndAttachArtworkAsync(target)
                }
                _positionMs.value = 0L
                _state.update {
                    it.copy(
                        currentItem = target,
                        queue = items,
                        currentIndex = safeIndex,
                        positionMs = 0L,
                        durationMs = target.durationMs.coerceAtLeast(0L),
                        sourceLabel = resolvedSource,
                        errorMessage = null,
                        isPrivate = isPrivate
                    )
                }
                if (!isPrivate) {
                    schedulePersistSession(positionOverrideMs = 0L)
                }
            }

            val controller = mediaController
            if (controller != null) {
                execute(controller)
            } else {
                pendingAction = execute
                connect()
            }
        }
    }

    fun stopAndClearIfPrivate() {
        if (!privatePlaybackActive && !_state.value.isPrivate) return
        privatePlaybackActive = false
        privateItemIdsByUri = emptyMap()
        queueItems = emptyList()
        stopTicker()
        stopPersistenceTicker()
        runCatching {
            mediaController?.stop()
            mediaController?.clearMediaItems()
        }
        runCatching {
            val stopIntent = Intent(context, PixashPlaybackService::class.java).apply {
                action = PixashPlaybackService.ACTION_SLEEP_STOP
            }
            context.startService(stopIntent)
        }.onFailure {
            runCatching { context.stopService(Intent(context, PixashPlaybackService::class.java)) }
        }
        _positionMs.value = 0L
        _state.update {
            AudioPlaybackState(
                sleepTimerOption = SleepTimerOption.OFF
            )
        }
    }

    fun playAudioQueueShuffled(
        items: List<MediaItemModel>,
        sourceLabel: String = "Songs"
    ) {
        if (items.isEmpty()) return
        val shuffled = items.shuffled()
        playAudioQueue(shuffled, 0, sourceLabel)
    }

    fun playNext(item: MediaItemModel) {
        val controller = mediaController
        if (controller == null || queueItems.isEmpty() || controller.mediaItemCount == 0) {
            playAudioQueue(listOf(item), 0)
            return
        }
        scope.launch {
            if (!mediaRepository.isMediaReadable(item.uri)) {
                _state.update { it.copy(errorMessage = "This audio file is no longer available on your device.") }
                return@launch
            }
            val insertIndex = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(insertIndex, item.toPlayableMedia3AudioItem())
            val updatedQueue = queueItems.toMutableList().apply {
                add(insertIndex.coerceIn(0, size), item)
            }
            queueItems = updatedQueue
            _state.update { it.copy(queue = updatedQueue) }
            schedulePersistSession()
        }
    }

    fun addToQueue(item: MediaItemModel) {
        addAllToQueue(listOf(item))
    }

    fun addAllToQueue(items: List<MediaItemModel>, sourceLabel: String = "Songs") {
        if (items.isEmpty()) return
        val controller = mediaController
        if (controller == null || queueItems.isEmpty() || controller.mediaItemCount == 0) {
            playAudioQueue(items, 0, sourceLabel)
            return
        }
        scope.launch {
            val readableItems = items.filter { mediaRepository.isMediaReadable(it.uri) }
            if (readableItems.isEmpty()) {
                _state.update { it.copy(errorMessage = "Selected audio files are no longer available on your device.") }
                return@launch
            }
            controller.addMediaItems(readableItems.map { it.toPlayableMedia3AudioItem() })
            val updatedQueue = queueItems + readableItems
            queueItems = updatedQueue
            _state.update { it.copy(queue = updatedQueue) }
            schedulePersistSession()
        }
    }

    fun updateTrackInQueue(updated: MediaItemModel) {
        if (queueItems.none { it.uri == updated.uri }) return
        val newQueue = queueItems.map { if (it.uri == updated.uri) updated else it }
        queueItems = newQueue
        _state.update { state ->
            state.copy(
                queue = newQueue,
                currentItem = if (state.currentItem?.uri == updated.uri) updated else state.currentItem
            )
        }
        schedulePersistSession()
    }

    fun removeTrackFromQueue(mediaUri: String) {
        val controller = mediaController ?: return
        val idx = queueItems.indexOfFirst { it.uri == mediaUri }
        if (idx >= 0) {
            runCatching { controller.removeMediaItem(idx) }
            val newQueue = queueItems.filterNot { it.uri == mediaUri }
            queueItems = newQueue
            syncStateFromPlayer(controller)
            if (newQueue.isEmpty()) {
                ioScope.launch { mediaRepository.clearSavedAudioSession() }
                lastPersistedFingerprint = null
            } else {
                schedulePersistSession()
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queueItems.indices || toIndex !in queueItems.indices || fromIndex == toIndex) return
        val mutable = queueItems.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        queueItems = mutable

        val controller = mediaController
        if (controller != null) {
            runCatching { controller.moveMediaItem(fromIndex, toIndex) }
            syncStateFromPlayer(controller)
        } else {
            val currentIdx = _state.value.currentIndex
            val nextIdx = when {
                currentIdx == fromIndex -> toIndex
                fromIndex < currentIdx && toIndex >= currentIdx -> currentIdx - 1
                fromIndex > currentIdx && toIndex <= currentIdx -> currentIdx + 1
                else -> currentIdx
            }
            _state.update { it.copy(queue = mutable, currentIndex = nextIdx) }
        }
        schedulePersistSession()
    }

    fun removeQueueItemAt(index: Int) {
        if (index !in queueItems.indices) return
        val mutable = queueItems.toMutableList()
        mutable.removeAt(index)
        queueItems = mutable
        val controller = mediaController
        if (controller != null) {
            runCatching { controller.removeMediaItem(index) }
            syncStateFromPlayer(controller)
        } else {
            val cur = _state.value.currentIndex
            val nextIdx = when {
                mutable.isEmpty() -> 0
                index < cur -> (cur - 1).coerceAtLeast(0)
                else -> cur.coerceAtMost(mutable.lastIndex)
            }
            _state.update {
                it.copy(
                    queue = mutable,
                    currentIndex = nextIdx,
                    currentItem = mutable.getOrNull(nextIdx)
                )
            }
        }
        if (mutable.isEmpty()) {
            ioScope.launch { mediaRepository.clearSavedAudioSession() }
            lastPersistedFingerprint = null
        } else {
            schedulePersistSession()
        }
    }

    fun shuffleRemainingQueue() {
        if (queueItems.size <= 2) return
        val curIdx = _state.value.currentIndex.coerceIn(0, queueItems.lastIndex)
        if (curIdx >= queueItems.lastIndex - 1) return
        val tail = queueItems.subList(curIdx + 1, queueItems.size).shuffled()
        val reordered = queueItems.subList(0, curIdx + 1) + tail
        queueItems = reordered

        val controller = mediaController
        if (controller != null) {
            runCatching {
                val startAfterCurrent = curIdx + 1
                val removeCount = controller.mediaItemCount - startAfterCurrent
                if (removeCount > 0) {
                    controller.removeMediaItems(startAfterCurrent, controller.mediaItemCount)
                    val tailItems = tail.map { it.toPlayableMedia3AudioItem(isPrivate = _state.value.isPrivate) }
                    controller.addMediaItems(startAfterCurrent, tailItems)
                }
            }
            syncStateFromPlayer(controller)
        } else {
            _state.update { it.copy(queue = reordered) }
        }
        schedulePersistSession()
    }

    fun clearQueueKeepingCurrent() {
        if (queueItems.size <= 1) return
        val curIdx = _state.value.currentIndex.coerceIn(0, queueItems.lastIndex)
        val current = queueItems[curIdx]
        queueItems = listOf(current)

        val controller = mediaController
        if (controller != null) {
            runCatching {
                if (curIdx < controller.mediaItemCount - 1) {
                    controller.removeMediaItems(curIdx + 1, controller.mediaItemCount)
                }
                if (curIdx > 0) {
                    controller.removeMediaItems(0, curIdx)
                }
            }
            syncStateFromPlayer(controller)
        } else {
            _state.update {
                it.copy(
                    queue = listOf(current),
                    currentIndex = 0,
                    currentItem = current
                )
            }
        }
        schedulePersistSession()
    }

    fun pauseForVideo() {
        pauseAndClearForVideo()
    }

    fun pauseAndClearForVideo() {
        val controller = mediaController
        flushTrackedListening(controller, forceFlushTime = true)
        trackedLastElapsedMs = 0L
        stopTicker()
        stopPersistenceTicker()
        persistSessionNow()
        if (controller != null) {
            runCatching {
                if (controller.isPlaying) controller.pause()
                controller.clearMediaItems()
            }
        }
        queueItems = emptyList()
        _positionMs.value = 0L
        _state.update {
            it.copy(
                currentItem = null,
                queue = emptyList(),
                currentIndex = 0,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                errorMessage = null
            )
        }
        runCatching {
            val stopIntent = Intent(context, PixashPlaybackService::class.java).apply {
                action = PixashPlaybackService.ACTION_SLEEP_STOP
            }
            context.startService(stopIntent)
        }.onFailure {
            runCatching { context.stopService(Intent(context, PixashPlaybackService::class.java)) }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: run {
            connect()
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            notifyPlaybackStarting("togglePlayPause")
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
            _state.value.currentItem?.let { loadAndAttachArtworkAsync(it) }
        }
    }

    fun skipToNext() {
        mediaController?.let {
            if (it.hasNextMediaItem()) it.seekToNextMediaItem()
        }
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun skipToIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            notifyPlaybackStarting("skipToIndex:$index")
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(target)
        _positionMs.value = target
        _state.update { it.copy(positionMs = target) }
        schedulePersistSession(positionOverrideMs = target)
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
        schedulePersistSession()
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            _state.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.OFF,
                    sleepRemainingSeconds = 0,
                    sleepTotalMinutes = 0
                )
            }
            return
        }
        if (option == SleepTimerOption.END_OF_TRACK) {
            _state.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.END_OF_TRACK,
                    sleepRemainingSeconds = 0,
                    sleepTotalMinutes = 0
                )
            }
            return
        }
        if (option.minutes > 0) {
            startSleepCountdown(option, option.minutes)
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val clamped = minutes.coerceIn(1, 180)
        val matchedOption = SleepTimerOption.entries.firstOrNull { it.minutes == clamped }
            ?: SleepTimerOption.CUSTOM
        startSleepCountdown(matchedOption, clamped)
    }

    private fun startSleepCountdown(option: SleepTimerOption, minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSeconds = minutes * 60
        _state.update {
            it.copy(
                sleepTimerOption = option,
                sleepRemainingSeconds = totalSeconds,
                sleepTotalMinutes = minutes
            )
        }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepRemainingSeconds = remaining) }
            }
            if (isActive && remaining == 0) {
                onSleepTimerExpired()
            }
        }
    }

    private fun onSleepTimerExpired() {
        flushTrackedListening(mediaController, forceFlushTime = true)
        trackedLastElapsedMs = 0L
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopTicker()
        stopPersistenceTicker()
        persistSessionNow()
        runCatching { mediaController?.pause() }
        _state.update {
            it.copy(
                isPlaying = false,
                sleepTimerOption = SleepTimerOption.OFF,
                sleepRemainingSeconds = 0,
                sleepTotalMinutes = 0
            )
        }
        runCatching {
            controllerFuture?.let { future ->
                MediaController.releaseFuture(future)
            }
        }
        controllerFuture = null
        mediaController = null
        runCatching {
            val stopIntent = Intent(context, PixashPlaybackService::class.java).apply {
                action = PixashPlaybackService.ACTION_SLEEP_STOP
            }
            context.startService(stopIntent)
        }.onFailure {
            runCatching { context.stopService(Intent(context, PixashPlaybackService::class.java)) }
        }
        _closeAppEvents.tryEmit(Unit)
    }

    fun cancelSleepTimer() = setSleepTimer(SleepTimerOption.OFF)

    fun retryCurrentTrack() {
        val controller = mediaController ?: run {
            connect()
            return
        }
        val pos = _positionMs.value.coerceAtLeast(0L)
        _state.update { it.copy(errorMessage = null, isBuffering = true) }
        if (controller.mediaItemCount > 0) {
            notifyPlaybackStarting("retryCurrentTrack")
            if (pos > 0L) controller.seekTo(pos)
            controller.prepare()
            controller.play()
        } else {
            val st = _state.value
            if (st.queue.isNotEmpty()) {
                playAudioQueue(st.queue, st.currentIndex, st.sourceLabel)
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun persistSessionNow() {
        val controller = mediaController
        val livePos = controller?.currentPosition?.takeIf { it >= 0L }
        schedulePersistSession(positionOverrideMs = livePos)
    }

    fun persistServiceSnapshot(
        currentIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int,
        playbackSpeed: Float
    ) {
        val snapshotQueue = queueItems
        if (snapshotQueue.isEmpty()) return
        val safeIdx = currentIndex.coerceIn(0, snapshotQueue.lastIndex)
        val item = snapshotQueue[safeIdx]
        val safePos = positionMs.coerceAtLeast(0L)
        val safeSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)
        persistSnapshotInternal(
            queue = snapshotQueue,
            currentItem = item,
            currentIndex = safeIdx,
            positionMs = safePos,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            playbackSpeed = safeSpeed,
            sourceLabel = currentSourceLabel
        )
    }

    fun restoreQueueMetadataFromService(
        items: List<MediaItemModel>,
        sourceLabel: String
    ) {
        if (queueItems.isEmpty() && items.isNotEmpty()) {
            queueItems = items
            currentSourceLabel = sourceLabel.ifBlank { "Songs" }
        }
    }

    private fun schedulePersistSession(positionOverrideMs: Long? = null) {
        val st = _state.value
        val queue = if (queueItems.isNotEmpty()) queueItems else st.queue
        val current = st.currentItem ?: queue.getOrNull(st.currentIndex) ?: return
        if (queue.isEmpty()) return
        val safeIdx = st.currentIndex.coerceIn(0, queue.lastIndex)
        val posMs = (positionOverrideMs ?: _positionMs.value.takeIf { it > 0L } ?: st.positionMs).coerceAtLeast(0L)

        persistSnapshotInternal(
            queue = queue,
            currentItem = current,
            currentIndex = safeIdx,
            positionMs = posMs,
            shuffleEnabled = st.shuffleEnabled,
            repeatMode = st.repeatMode,
            playbackSpeed = st.playbackSpeed,
            sourceLabel = currentSourceLabel
        )
    }

    private fun persistSnapshotInternal(
        queue: List<MediaItemModel>,
        currentItem: MediaItemModel,
        currentIndex: Int,
        positionMs: Long,
        shuffleEnabled: Boolean,
        repeatMode: Int,
        playbackSpeed: Float,
        sourceLabel: String
    ) {
        if (queue.isEmpty() || privatePlaybackActive) return
        val fingerprint =
            "${currentItem.uri}|$currentIndex|$positionMs|$shuffleEnabled|$repeatMode|$playbackSpeed|$sourceLabel|${queue.size}|${queue.hashCode()}"
        if (fingerprint == lastPersistedFingerprint) return
        lastPersistedFingerprint = fingerprint

        ioScope.launch {
            val encodedJson = synchronized(this@PlaybackController) {
                if (cachedQueueRef === queue || cachedQueueRef == queue) {
                    cachedQueueJson
                } else {
                    val encoded = encodeAudioQueueJson(queue)
                    cachedQueueRef = queue
                    cachedQueueJson = encoded
                    encoded
                }
            }
            mediaRepository.saveAudioSession(
                SavedAudioSessionEntity(
                    id = 0,
                    currentMediaUri = currentItem.uri,
                    currentIndex = currentIndex,
                    positionMs = positionMs,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    playbackSpeed = playbackSpeed,
                    sourceLabel = sourceLabel,
                    queueJson = encodedJson,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun syncStateFromPlayer(controller: MediaController) {
        val index = controller.currentMediaItemIndex
        val item = if (controller.mediaItemCount == 0) {
            null
        } else {
            queueItems.getOrNull(index) ?: controller.currentMediaItem?.let { m ->
                MediaItemModel(
                    id = m.mediaId.hashCode().toLong(),
                    uri = m.mediaId,
                    title = m.mediaMetadata.title?.toString() ?: "Audio Track",
                    artist = m.mediaMetadata.artist?.toString() ?: "Unknown Artist",
                    album = m.mediaMetadata.albumTitle?.toString() ?: "",
                    albumArtUri = m.mediaMetadata.artworkUri?.toString(),
                    durationMs = controller.duration.coerceAtLeast(0L),
                    sizeBytes = 0L,
                    dateAddedSec = 0L,
                    folderName = "",
                    folderPath = "",
                    mimeType = "audio/*",
                    isVideo = false,
                    formatLabel = "AUDIO"
                )
            }
        }
        val livePos = controller.currentPosition.coerceAtLeast(0L)
        _positionMs.value = livePos
        _state.update {
            it.copy(
                currentItem = item,
                queue = queueItems,
                currentIndex = index.coerceAtLeast(0),
                isPlaying = controller.isPlaying,
                positionMs = livePos,
                durationMs = controller.duration.coerceAtLeast(item?.durationMs ?: 0L),
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                playbackSpeed = controller.playbackParameters.speed,
                sourceLabel = currentSourceLabel
            )
        }
        if (controller.isPlaying) {
            if (isUiVisible) startTicker() else stopTicker()
            startPersistenceTicker()
        } else {
            stopTicker()
            stopPersistenceTicker()
        }
    }

    private fun startTicker() {
        if (!isUiVisible || positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive && isUiVisible) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val livePos = controller.currentPosition.coerceAtLeast(0L)
                    _positionMs.value = livePos
                    val liveDur = controller.duration.coerceAtLeast(_state.value.currentItem?.durationMs ?: 0L)
                    if (liveDur != _state.value.durationMs) {
                        _state.update { it.copy(durationMs = liveDur) }
                    }
                } else {
                    break
                }
                delay(250L)
            }
            positionTickerJob = null
        }
    }

    private fun stopTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun startPersistenceTicker() {
        if (persistenceTickerJob?.isActive == true) return
        persistenceTickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                delay(LISTENING_TRACKER_INTERVAL_MS)
                tickCount++
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    flushTrackedListening(controller, forceFlushTime = false)
                    if (tickCount % 3 == 0) {
                        schedulePersistSession(positionOverrideMs = controller.currentPosition.coerceAtLeast(0L))
                    }
                } else {
                    break
                }
            }
            persistenceTickerJob = null
        }
    }

    private fun stopPersistenceTicker() {
        persistenceTickerJob?.cancel()
        persistenceTickerJob = null
    }

    private fun ensureTrackedSpinStarted(item: MediaItemModel?, isPlaying: Boolean) {
        if (item == null || item.isVideo || privatePlaybackActive) return
        if (trackedItem?.uri != item.uri) {
            resetTrackedSpin(item, isPlaying)
        } else if (isPlaying && trackedLastElapsedMs <= 0L) {
            trackedLastElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    private fun resetTrackedSpin(item: MediaItemModel?, isPlaying: Boolean) {
        trackedItem = item?.takeIf { !it.isVideo && !privatePlaybackActive }
        trackedAccumulatedMs = 0L
        trackedUnflushedMs = 0L
        trackedPlayCounted = false
        trackedLastElapsedMs = if (isPlaying && trackedItem != null) SystemClock.elapsedRealtime() else 0L
    }

    private fun flushTrackedListening(controller: MediaController?, forceFlushTime: Boolean) {
        if (privatePlaybackActive) return
        val item = trackedItem ?: return
        if (item.isVideo) return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (trackedLastElapsedMs > 0L) {
            val delta = (nowElapsed - trackedLastElapsedMs).coerceIn(0L, 15_000L)
            trackedAccumulatedMs += delta
            if (listeningHistoryEnabled) {
                trackedUnflushedMs += delta
            } else {
                trackedUnflushedMs = 0L
            }
            trackedLastElapsedMs = if (controller?.isPlaying == true) nowElapsed else 0L
        } else if (controller?.isPlaying == true) {
            trackedLastElapsedMs = nowElapsed
        }

        if (!listeningHistoryEnabled) {
            trackedUnflushedMs = 0L
            return
        }

        val resolvedDuration = maxOf(
            item.durationMs,
            controller?.duration?.takeIf { it > 0L } ?: 0L
        )
        val nowWallMs = System.currentTimeMillis()
        if (!trackedPlayCounted && shouldCountSongPlay(trackedAccumulatedMs, resolvedDuration)) {
            trackedPlayCounted = true
            val listened = trackedUnflushedMs.coerceAtLeast(0L)
            trackedUnflushedMs = 0L
            ioScope.launch {
                mediaRepository.recordSongPlay(item, nowWallMs, listened)
            }
        } else if ((forceFlushTime && trackedUnflushedMs >= 1_000L) || trackedUnflushedMs >= 10_000L) {
            val deltaToFlush = trackedUnflushedMs
            trackedUnflushedMs = 0L
            ioScope.launch {
                mediaRepository.addSongListeningTime(item, nowWallMs, deltaToFlush)
            }
        }
    }

    private fun loadAndAttachArtworkAsync(item: MediaItemModel) {
        if (privatePlaybackActive) return
        val artUri = item.albumArtUri?.takeIf { it.isNotBlank() } ?: return
        artworkLoadJob?.cancel()
        artworkLoadJob = scope.launch {
            val cached = artworkBytesCache.get(artUri)
            val bytes = cached ?: withContext(Dispatchers.IO) {
                decodeScaledArtworkBytes(artUri)?.also { loaded ->
                    artworkBytesCache.put(artUri, loaded)
                }
            }
            if (bytes == null || bytes.isEmpty()) return@launch
            val controller = mediaController ?: return@launch
            val idx = controller.currentMediaItemIndex
            val curItem = controller.currentMediaItem ?: return@launch
            if (curItem.mediaId != item.uri) return@launch
            if (curItem.mediaMetadata.artworkData != null) return@launch
            val updatedMeta = curItem.mediaMetadata.buildUpon()
                .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                .build()
            val updatedMedia = curItem.buildUpon()
                .setMediaMetadata(updatedMeta)
                .build()
            if (idx in 0 until controller.mediaItemCount) {
                runCatching { controller.replaceMediaItem(idx, updatedMedia) }
            }
        }
    }

    private fun decodeScaledArtworkBytes(artUri: String): ByteArray? {
        return runCatching {
            val uri = Uri.parse(artUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
                val path = uri.path ?: artUri
                BitmapFactory.decodeFile(path, bounds)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
            }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxSide / (sample * 2) >= 256) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
                val path = uri.path ?: artUri
                BitmapFactory.decodeFile(path, decodeOpts)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
            } ?: return null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            bmp.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    private fun MediaItemModel.toPlayableMedia3AudioItem(isPrivate: Boolean = false): MediaItem {
        val resolvedUri = Uri.parse(uri)
        val extras = Bundle().apply {
            putString("format", if (isPrivate) "" else formatLabel)
            putBoolean(PixashPlaybackService.EXTRA_IS_PRIVATE, isPrivate)
        }
        val metaBuilder = if (isPrivate) {
            MediaMetadata.Builder()
                .setTitle("Private media")
                .setDisplayTitle("Private media")
                .setArtist("")
                .setAlbumTitle("")
                .setSubtitle("")
                .setExtras(extras)
        } else {
            val cachedBytes = albumArtUri?.let { artworkBytesCache.get(it) }
            MediaMetadata.Builder()
                .setTitle(title)
                .setDisplayTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setSubtitle(album.ifBlank { artist })
                .setArtworkUri(albumArtUri?.let { Uri.parse(it) })
                .setExtras(extras)
                .also { b ->
                    if (cachedBytes != null && cachedBytes.isNotEmpty()) {
                        b.setArtworkData(cachedBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    }
                }
        }

        return MediaItem.Builder()
            .setMediaId(uri)
            .setUri(resolvedUri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    companion object {
        private const val SESSION_SAVE_INTERVAL_MS = 5000L
        private const val LISTENING_TRACKER_INTERVAL_MS = 2000L
    }
}

fun MediaItemModel.toMedia3AudioItem(): MediaItem {
    val extras = Bundle().apply {
        putString("format", formatLabel)
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setDisplayTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setSubtitle(album.ifBlank { artist })
        .setArtworkUri(albumArtUri?.let { Uri.parse(it) })
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId(uri)
        .setUri(Uri.parse(uri))
        .setMediaMetadata(metadata)
        .build()
}

