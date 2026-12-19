package com.example.playback

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.collect.ImmutableList
import com.example.MainActivity
import com.example.PixashApplication
import com.example.R
import com.example.data.repository.decodeAudioQueueJson
import com.example.data.repository.resolveRestoredAudioQueue
import com.example.util.CrashLogManager
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PixashPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingStopRunnable: Runnable? = null

    private val sessionCallback = object : MediaSession.Callback {
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val app = application as PixashApplication
            CrashLogManager.logEvent(
                applicationContext,
                "MediaNotification",
                "onPlaybackResumption requested by ${controller.packageName}"
            )
            serviceScope.launch {
                runCatching {
                    val saved = app.mediaRepository.getSavedAudioSession()
                    val decodedQueue = saved?.let { decodeAudioQueueJson(it.queueJson) }.orEmpty()
                    val resolved = saved?.let {
                        resolveRestoredAudioQueue(
                            queue = decodedQueue,
                            savedIndex = it.currentIndex,
                            savedPositionMs = it.positionMs,
                            isReadable = { uri -> app.mediaRepository.isMediaReadable(uri) }
                        )
                    }
                    if (resolved == null) {
                        app.mediaRepository.clearSavedAudioSession()
                        CrashLogManager.logEvent(
                            applicationContext,
                            "MediaNotification",
                            "onPlaybackResumption found no saved playable session"
                        )
                        future.setException(IllegalStateException("No saved audio session available to resume"))
                        return@launch
                    }
                    val mediaItems = resolved.validQueue.map { it.toMedia3AudioItem() }
                    mainHandler.post {
                        runCatching {
                            app.playbackController.restoreQueueMetadataFromService(
                                items = resolved.validQueue,
                                sourceLabel = saved.sourceLabel
                            )
                            player?.let { p ->
                                p.shuffleModeEnabled = saved.shuffleEnabled
                                p.repeatMode = saved.repeatMode
                                p.setPlaybackSpeed(saved.playbackSpeed.coerceIn(0.5f, 2.0f))
                            }
                        }
                        CrashLogManager.logEvent(
                            applicationContext,
                            "MediaNotification",
                            "onPlaybackResumption restored track='${resolved.validQueue[resolved.startIndex].title}' index=${resolved.startIndex}"
                        )
                        future.set(
                            MediaSession.MediaItemsWithStartPosition(
                                mediaItems,
                                resolved.startIndex,
                                resolved.startPositionMs
                            )
                        )
                    }
                }.onFailure { err ->
                    CrashLogManager.logError(applicationContext, "MediaNotification", "onPlaybackResumption failed", err)
                    future.setException(err)
                }
            }
            return future
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensurePlaybackChannel()
        val permGranted = hasNotificationPermission()
        CrashLogManager.logEvent(
            applicationContext,
            "MediaNotification",
            "Service onCreate (POST_NOTIFICATIONS granted=$permGranted)"
        )

        val delegateProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(PLAYBACK_CHANNEL_ID)
            .setChannelName(R.string.playback_notification_channel_name)
            .setNotificationId(PLAYBACK_NOTIFICATION_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_pixash_notification)
            }
        val notificationProvider = object : MediaNotification.Provider {
            override fun createNotification(
                mediaSession: MediaSession,
                customLayout: ImmutableList<CommandButton>,
                actionFactory: MediaNotification.ActionFactory,
                onNotificationChangedCallback: MediaNotification.Provider.Callback
            ): MediaNotification {
                val base = delegateProvider.createNotification(
                    mediaSession,
                    customLayout,
                    actionFactory,
                    onNotificationChangedCallback
                )
                val isPrivate = isCurrentItemPrivate(mediaSession.player)
                if (!isPrivate) return base
                val masked = Notification.Builder.recoverBuilder(this@PixashPlaybackService, base.notification)
                    .setContentTitle("Private media")
                    .setContentText("")
                    .setSubText("")
                    .setLargeIcon(null as android.graphics.Bitmap?)
                    .setVisibility(Notification.VISIBILITY_SECRET)
                    .build()
                return MediaNotification(base.notificationId, masked)
            }

            override fun handleCustomCommand(
                session: MediaSession,
                action: String,
                extras: android.os.Bundle
            ): Boolean = delegateProvider.handleCustomCommand(session, action, extras)
        }
        setMediaNotificationProvider(notificationProvider)

        setListener(object : Listener {
            override fun onForegroundServiceStartNotAllowedException() {
                CrashLogManager.logEvent(
                    applicationContext,
                    "MediaNotification",
                    "ForegroundServiceStartNotAllowedException while posting playback notification"
                )
            }
        })

        val app = application as PixashApplication
        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this)))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                runCatching { app.audioEffectsManager.attachToSession(audioSessionId) }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady) {
                    cancelPendingStop()
                }
                triggerNotificationRefresh("playWhenReady=$playWhenReady")
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    cancelPendingStop()
                }
                triggerNotificationRefresh("isPlaying=$isPlaying")
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val label = if (mediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_IS_PRIVATE) == true) "private" else (mediaItem?.mediaMetadata?.title ?: "unknown")
                triggerNotificationRefresh("mediaTransition=$label")
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    triggerNotificationRefresh("playbackState=$playbackState")
                }
            }
        })

        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            runCatching { app.audioEffectsManager.attachToSession(exoPlayer.audioSessionId) }
        }

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            1001,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(pendingIntent)
            .setCallback(sessionCallback)
            .build()

        preloadSavedSessionAtStart(app, exoPlayer)
    }

    private fun preloadSavedSessionAtStart(app: PixashApplication, exoPlayer: ExoPlayer) {
        serviceScope.launch {
            val saved = runCatching { app.mediaRepository.getSavedAudioSession() }.getOrNull() ?: return@launch
            val decoded = decodeAudioQueueJson(saved.queueJson)
            val resolved = resolveRestoredAudioQueue(
                queue = decoded,
                savedIndex = saved.currentIndex,
                savedPositionMs = saved.positionMs,
                isReadable = { uri -> app.mediaRepository.isMediaReadable(uri) }
            ) ?: return@launch
            val mediaItems = resolved.validQueue.map { it.toMedia3AudioItem() }
            mainHandler.post {
                if (player === exoPlayer && exoPlayer.mediaItemCount == 0 && !exoPlayer.playWhenReady) {
                    app.playbackController.restoreQueueMetadataFromService(
                        items = resolved.validQueue,
                        sourceLabel = saved.sourceLabel
                    )
                    exoPlayer.shuffleModeEnabled = saved.shuffleEnabled
                    exoPlayer.repeatMode = saved.repeatMode
                    exoPlayer.setPlaybackSpeed(saved.playbackSpeed.coerceIn(0.5f, 2.0f))
                    exoPlayer.setMediaItems(mediaItems, resolved.startIndex, resolved.startPositionMs)
                    exoPlayer.prepare()
                    CrashLogManager.logEvent(
                        applicationContext,
                        "MediaNotification",
                        "Session preloaded paused track='${resolved.validQueue[resolved.startIndex].title}'"
                    )
                }
            }
        }
    }

    private fun triggerNotificationRefresh(reason: String) {
        val session = mediaSession ?: return
        val currentPlayer = player ?: return
        if (currentPlayer.mediaItemCount > 0 && (currentPlayer.playWhenReady || currentPlayer.isPlaying)) {
            mainHandler.post {
                mediaSession?.let { activeSession ->
                    runCatching { onUpdateNotification(activeSession, true) }
                }
            }
            val safeTrackLabel = if (isCurrentItemPrivate(currentPlayer)) "private" else (currentPlayer.currentMediaItem?.mediaMetadata?.title ?: "")
            CrashLogManager.logEvent(
                applicationContext,
                "MediaNotification",
                "Notification refresh ($reason) track='$safeTrackLabel'"
            )
        }
    }

    private fun isCurrentItemPrivate(p: Player): Boolean =
        p.currentMediaItem?.mediaMetadata?.extras?.getBoolean(EXTRA_IS_PRIVATE) == true

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensurePlaybackChannel()
        val action = intent?.action
        CrashLogManager.logEvent(
            applicationContext,
            "MediaNotification",
            "Service onStartCommand action=${action ?: "null"} permission=${hasNotificationPermission()}"
        )
        if (action == ACTION_SLEEP_STOP) {
            player?.pause()
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            CrashLogManager.logEvent(applicationContext, "MediaNotification", "Notification dismissed (sleep timer)")
            stopSelf()
            return START_NOT_STICKY
        }
        cancelPendingStop()
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        ensurePlaybackChannel()
        CrashLogManager.logEvent(
            applicationContext,
            "MediaNotification",
            "Notification posted/updated (startInForeground=$startInForegroundRequired, playing=${session.player.playWhenReady}, permission=${hasNotificationPermission()})"
        )
        super.onUpdateNotification(session, startInForegroundRequired)
    }

    private fun cancelPendingStop() {
        pendingStopRunnable?.let {
            mainHandler.removeCallbacks(it)
            pendingStopRunnable = null
        }
    }

    private fun schedulePausedGraceStop() {
        cancelPendingStop()
        val runnable = Runnable {
            pendingStopRunnable = null
            val currentPlayer = player
            if (currentPlayer == null || !currentPlayer.playWhenReady) {
                runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
                CrashLogManager.logEvent(
                    applicationContext,
                    "MediaNotification",
                    "Notification dismissed after paused grace window"
                )
                stopSelf()
            }
        }
        pendingStopRunnable = runnable
        mainHandler.postDelayed(runnable, PAUSED_TASK_REMOVED_GRACE_MS)
    }

    private fun ensurePlaybackChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = mgr.getNotificationChannel(PLAYBACK_CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                PLAYBACK_CHANNEL_ID,
                getString(R.string.playback_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_notification_channel_desc)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        } else if (existing.lockscreenVisibility != Notification.VISIBILITY_PUBLIC) {
            existing.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            mgr.createNotificationChannel(existing)
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun persistCurrentPlaybackSnapshot() {
        val currentPlayer = player ?: return
        if (currentPlayer.mediaItemCount == 0) return
        if (isCurrentItemPrivate(currentPlayer)) return
        val app = application as PixashApplication
        app.playbackController.persistServiceSnapshot(
            currentIndex = currentPlayer.currentMediaItemIndex,
            positionMs = currentPlayer.currentPosition.coerceAtLeast(0L),
            shuffleEnabled = currentPlayer.shuffleModeEnabled,
            repeatMode = currentPlayer.repeatMode,
            playbackSpeed = currentPlayer.playbackParameters.speed
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistCurrentPlaybackSnapshot()
        val currentPlayer = mediaSession?.player
        val decision = resolveTaskRemovedDecision(
            hasPlayer = currentPlayer != null,
            mediaItemCount = currentPlayer?.mediaItemCount ?: 0,
            playWhenReady = currentPlayer?.playWhenReady == true
        )
        CrashLogManager.logEvent(
            applicationContext,
            "MediaNotification",
            "onTaskRemoved decision=$decision items=${currentPlayer?.mediaItemCount ?: 0}"
        )
        when (decision) {
            TaskRemovedAction.KEEP_PLAYING -> cancelPendingStop()
            TaskRemovedAction.KEEP_PAUSED_WITH_GRACE -> schedulePausedGraceStop()
            TaskRemovedAction.STOP_IMMEDIATELY -> {
                CrashLogManager.logEvent(applicationContext, "MediaNotification", "Notification dismissed (empty onTaskRemoved)")
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        cancelPendingStop()
        persistCurrentPlaybackSnapshot()
        serviceScope.cancel()
        CrashLogManager.logEvent(applicationContext, "MediaNotification", "Notification dismissed / Service onDestroy")
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "pixash_playback_channel"
        const val PLAYBACK_NOTIFICATION_ID = 2001
        const val PAUSED_TASK_REMOVED_GRACE_MS = 5L * 60_000L
        const val EXTRA_OPEN_NOW_PLAYING = "extra_open_now_playing"
        const val ACTION_SLEEP_STOP = "com.example.pixash.ACTION_SLEEP_STOP"
        const val EXTRA_IS_PRIVATE = "pixash_private"
    }
}

enum class TaskRemovedAction {
    KEEP_PLAYING,
    KEEP_PAUSED_WITH_GRACE,
    STOP_IMMEDIATELY
}

fun resolveTaskRemovedDecision(
    hasPlayer: Boolean,
    mediaItemCount: Int,
    playWhenReady: Boolean
): TaskRemovedAction {
    if (!hasPlayer || mediaItemCount <= 0) return TaskRemovedAction.STOP_IMMEDIATELY
    return if (playWhenReady) {
        TaskRemovedAction.KEEP_PLAYING
    } else {
        TaskRemovedAction.KEEP_PAUSED_WITH_GRACE
    }
}
