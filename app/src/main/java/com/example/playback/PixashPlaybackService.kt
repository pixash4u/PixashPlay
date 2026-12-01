package com.example.playback

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.PixashApplication
import com.example.R
import com.example.data.repository.decodeAudioQueueJson
import com.example.data.repository.resolveRestoredAudioQueue
import com.example.data.telegram.RoutingDataSourceFactory
import com.example.util.CrashLogManager
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PixashPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingStopRunnable: Runnable? = null

    @OptIn(UnstableApi::class)
    private val sessionCallback = object : MediaSession.Callback {
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            val app = application as PixashApplication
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
                        future.set(
                            MediaSession.MediaItemsWithStartPosition(
                                mediaItems,
                                resolved.startIndex,
                                resolved.startPositionMs
                            )
                        )
                    }
                }.onFailure { err ->
                    future.setException(err)
                }
            }
            return future
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        ensureAudioChannel()
        CrashLogManager.logEvent(applicationContext, "AudioService", "onCreate")
        val app = application as PixashApplication

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val dataSourceFactory = RoutingDataSourceFactory(
            defaultFactory = DefaultDataSource.Factory(this),
            telegramFactory = app.telegramDataSourceFactory
        )

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                runCatching { app.audioEffectsManager.attachToSession(audioSessionId) }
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
        mediaSession = runCatching {
            MediaSession.Builder(this, exoPlayer)
                .setSessionActivity(pendingIntent)
                .setCallback(sessionCallback)
                .build()
        }.getOrNull()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureAudioChannel()
        val action = intent?.action
        // Promote synchronously before any conditional branch or stopSelf().
        val promoted = promoteToForegroundSafely("onStartCommand:${action ?: "null"}")
        CrashLogManager.logEvent(
            applicationContext,
            "AudioService",
            "onStartCommand action=${action ?: "null"} promoted=$promoted"
        )
        if (!promoted) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (action == ACTION_SLEEP_STOP) {
            player?.pause()
            scheduleDebouncedStop()
            return START_NOT_STICKY
        }

        cancelPendingStop()
        return super.onStartCommand(intent, flags, startId)
    }

    private fun promoteToForegroundSafely(reason: String): Boolean {
        val notification = buildMinimalAudioNotification()
        return try {
            ServiceCompat.startForeground(
                this,
                AUDIO_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
            true
        } catch (e: SecurityException) {
            CrashLogManager.logError(applicationContext, "AudioService", "startForeground SecurityException ($reason)", e)
            false
        } catch (t: Throwable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && t is ForegroundServiceStartNotAllowedException) {
                CrashLogManager.logError(
                    applicationContext,
                    "AudioService",
                    "ForegroundServiceStartNotAllowedException ($reason)",
                    t
                )
            } else {
                CrashLogManager.logError(applicationContext, "AudioService", "startForeground failed ($reason)", t)
            }
            false
        }
    }

    private fun cancelPendingStop() {
        pendingStopRunnable?.let {
            mainHandler.removeCallbacks(it)
            pendingStopRunnable = null
        }
    }

    private fun scheduleDebouncedStop() {
        cancelPendingStop()
        val runnable = Runnable {
            pendingStopRunnable = null
            if (player?.isPlaying != true) {
                runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
                stopSelf()
            }
        }
        pendingStopRunnable = runnable
        mainHandler.postDelayed(runnable, 500L)
    }

    private fun ensureAudioChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(AUDIO_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                AUDIO_CHANNEL_ID,
                "Pixash Play Audio",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background audio playback for Pixash Play"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildMinimalAudioNotification(): Notification {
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
        return NotificationCompat.Builder(this, AUDIO_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pixash_notification)
            .setContentTitle("Pixash Play")
            .setContentText("Audio playback active")
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun persistCurrentPlaybackSnapshot() {
        val currentPlayer = player ?: return
        if (currentPlayer.mediaItemCount == 0) return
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
        CrashLogManager.logEvent(
            applicationContext,
            "AudioService",
            "onTaskRemoved playWhenReady=${currentPlayer?.playWhenReady == true}"
        )
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        cancelPendingStop()
        persistCurrentPlaybackSnapshot()
        runCatching {
            val app = application as PixashApplication
            if (app.telegramClientManager.isClientActive()) {
                app.telegramDownloadManager.stopActiveNonPinnedStreamingDownloads()
            }
        }
        serviceScope.cancel()
        CrashLogManager.logEvent(applicationContext, "AudioService", "onDestroy")
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    companion object {
        private const val AUDIO_CHANNEL_ID = "default_channel_id"
        private const val AUDIO_NOTIFICATION_ID = 1001
        const val EXTRA_OPEN_NOW_PLAYING = "extra_open_now_playing"
        const val ACTION_SLEEP_STOP = "com.example.pixash.ACTION_SLEEP_STOP"
    }
}
