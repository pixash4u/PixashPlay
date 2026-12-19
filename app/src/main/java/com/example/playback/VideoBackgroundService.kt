package com.example.playback

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.util.CrashLogManager
import java.util.concurrent.atomic.AtomicBoolean

object PixashVideoSessionBridge {
    interface Callbacks {
        fun onNotificationPlayPause()
        fun onNotificationPrevious()
        fun onNotificationNext()
        fun onNotificationStopBackgroundPlay()
    }

    @Volatile
    var callbacks: Callbacks? = null
    @Volatile
    var currentTitle: String = "Pixash Play Video"
    @Volatile
    var currentSubtitle: String = "Video playback active"
    @Volatile
    var isPlaying: Boolean = false
    @Volatile
    var isAudioOnlyMode: Boolean = false
    @Volatile
    var isPrivate: Boolean = false
}

enum class ForegroundDispatchAction {
    NONE,
    START_FOREGROUND,
    UPDATE_SERVICE,
    SCHEDULE_STOP
}

fun decideForegroundServiceDispatch(
    isForegroundActive: Boolean,
    isPlaying: Boolean,
    audioOnlyMode: Boolean,
    inPipMode: Boolean
): ForegroundDispatchAction {
    val needsForegroundStart = isPlaying && (audioOnlyMode || inPipMode)
    return when {
        !isForegroundActive && needsForegroundStart -> ForegroundDispatchAction.START_FOREGROUND
        isForegroundActive && (needsForegroundStart || audioOnlyMode) -> ForegroundDispatchAction.UPDATE_SERVICE
        isForegroundActive -> ForegroundDispatchAction.SCHEDULE_STOP
        else -> ForegroundDispatchAction.NONE
    }
}

class VideoBackgroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        promoteToForegroundSafely("onCreate")
        CrashLogManager.logEvent(applicationContext, "VideoService", "onCreate")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        // Always promote synchronously as the first action before any branch or stopSelf().
        val promoted = promoteToForegroundSafely("onStartCommand:${intent?.action ?: "null"}")

        val action = intent?.action
        CrashLogManager.logEvent(
            applicationContext,
            "VideoService",
            "onStartCommand action=${action ?: "null"} startId=$startId promoted=$promoted isPlaying=${PixashVideoSessionBridge.isPlaying} audioOnly=${PixashVideoSessionBridge.isAudioOnlyMode}"
        )

        if (!promoted) {
            isForegroundActive.set(false)
            stopSelf()
            return START_NOT_STICKY
        }

        if (action != ACTION_STOP && action != ACTION_STOP_SERVICE_ONLY) {
            cancelPendingStop()
        }

        when (action) {
            ACTION_PLAY_PAUSE -> PixashVideoSessionBridge.callbacks?.onNotificationPlayPause()
            ACTION_PREVIOUS -> PixashVideoSessionBridge.callbacks?.onNotificationPrevious()
            ACTION_NEXT -> PixashVideoSessionBridge.callbacks?.onNotificationNext()
            ACTION_STOP -> {
                PixashVideoSessionBridge.callbacks?.onNotificationStopBackgroundPlay()
                stopForegroundNow("ACTION_STOP")
                return START_NOT_STICKY
            }
            ACTION_STOP_SERVICE_ONLY -> {
                stopForegroundNow("ACTION_STOP_SERVICE_ONLY")
                return START_NOT_STICKY
            }
        }

        runCatching {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            mgr.notify(NOTIFICATION_ID, buildNotification())
        }
        return START_NOT_STICKY
    }

    private fun promoteToForegroundSafely(reason: String): Boolean {
        val minimal = buildMinimalNotification()
        return try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                minimal,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
            isForegroundActive.set(true)
            CrashLogManager.logEvent(
                applicationContext,
                "VideoService",
                "Promoted foreground synchronously ($reason) id=$NOTIFICATION_ID"
            )
            true
        } catch (e: SecurityException) {
            isForegroundActive.set(false)
            CrashLogManager.logError(applicationContext, "VideoService", "startForeground SecurityException ($reason)", e)
            false
        } catch (t: Throwable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && t is ForegroundServiceStartNotAllowedException) {
                isForegroundActive.set(false)
                CrashLogManager.logError(
                    applicationContext,
                    "VideoService",
                    "ForegroundServiceStartNotAllowedException ($reason)",
                    t
                )
            } else {
                isForegroundActive.set(false)
                CrashLogManager.logError(applicationContext, "VideoService", "startForeground failed ($reason)", t)
            }
            false
        }
    }

    private fun stopForegroundNow(reason: String) {
        synchronized(stateLock) {
            cancelPendingStopLocked()
            lastSignature = null
            isForegroundActive.set(false)
        }
        CrashLogManager.logEvent(applicationContext, "VideoService", "Stopping foreground service ($reason)")
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        CrashLogManager.logEvent(
            applicationContext,
            "VideoService",
            "onTaskRemoved isPlaying=${PixashVideoSessionBridge.isPlaying}"
        )
        if (!PixashVideoSessionBridge.isPlaying) {
            stopForegroundNow("onTaskRemoved")
        }
    }

    override fun onDestroy() {
        isForegroundActive.set(false)
        CrashLogManager.logEvent(applicationContext, "VideoService", "onDestroy")
        super.onDestroy()
    }

    private fun ensureChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = mgr.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pixash Play Video Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls and background keep-alive for Pixash Play video playback"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildMinimalNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_VIDEO_PLAYER, true)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            2001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val isPrivate = PixashVideoSessionBridge.isPrivate
        val title = if (isPrivate) "Private media" else PixashVideoSessionBridge.currentTitle.ifBlank { "Pixash Play Video" }
        val text = if (isPrivate) "" else "Pixash Play media playback"
        val visibility = if (isPrivate) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PUBLIC
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pixash_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(visibility)
            .build()
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_VIDEO_PLAYER, true)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            2001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = serviceActionPending(ACTION_PREVIOUS, 2002)
        val playPausePending = serviceActionPending(ACTION_PLAY_PAUSE, 2003)
        val nextPending = serviceActionPending(ACTION_NEXT, 2004)
        val stopPending = serviceActionPending(ACTION_STOP, 2005)

        val isPrivate = PixashVideoSessionBridge.isPrivate
        val isPlaying = PixashVideoSessionBridge.isPlaying
        val subText = when {
            isPrivate -> ""
            PixashVideoSessionBridge.isAudioOnlyMode -> "Pixash Play • Audio-only background play"
            else -> "Pixash Play • Playing video"
        }
        val title = if (isPrivate) "Private media" else PixashVideoSessionBridge.currentTitle
        val contentText = if (isPrivate) "" else PixashVideoSessionBridge.currentSubtitle
        val visibility = if (isPrivate) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PUBLIC

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pixash_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setSubText(subText)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPausePending
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(visibility)
            .build()
    }

    private fun serviceActionPending(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, VideoBackgroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val CHANNEL_ID = "pixash_video_bg"
        private const val NOTIFICATION_ID = 3042
        private const val STOP_DEBOUNCE_MS = 500L

        private val isForegroundActive = AtomicBoolean(false)
        private val stateLock = Any()
        private val mainHandler = Handler(Looper.getMainLooper())
        private var pendingStopRunnable: Runnable? = null

        @Volatile
        private var lastSignature: String? = null

        const val EXTRA_OPEN_VIDEO_PLAYER = "extra_open_video_player"
        const val ACTION_UPDATE = "com.example.pixash.video.ACTION_UPDATE"
        const val ACTION_PLAY_PAUSE = "com.example.pixash.video.ACTION_PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.example.pixash.video.ACTION_PREVIOUS"
        const val ACTION_NEXT = "com.example.pixash.video.ACTION_NEXT"
        const val ACTION_STOP = "com.example.pixash.video.ACTION_STOP"
        const val ACTION_STOP_SERVICE_ONLY = "com.example.pixash.video.ACTION_STOP_SERVICE_ONLY"

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean,
            audioOnlyMode: Boolean = false,
            inPipMode: Boolean = false,
            isPrivate: Boolean = false
        ) {
            val appCtx = context.applicationContext
            val safeTitle = if (isPrivate) "Private media" else title
            val safeSubtitle = if (isPrivate) "" else subtitle
            val actionToRun = synchronized(stateLock) {
                PixashVideoSessionBridge.currentTitle = safeTitle
                PixashVideoSessionBridge.currentSubtitle = safeSubtitle
                PixashVideoSessionBridge.isPlaying = isPlaying
                PixashVideoSessionBridge.isAudioOnlyMode = audioOnlyMode
                PixashVideoSessionBridge.isPrivate = isPrivate

                val dispatch = decideForegroundServiceDispatch(
                    isForegroundActive = isForegroundActive.get(),
                    isPlaying = isPlaying,
                    audioOnlyMode = audioOnlyMode,
                    inPipMode = inPipMode
                )

                val sig = "$safeTitle|$safeSubtitle|$isPlaying|$audioOnlyMode|$inPipMode|$isPrivate"
                when (dispatch) {
                    ForegroundDispatchAction.START_FOREGROUND -> {
                        cancelPendingStopLocked()
                        lastSignature = sig
                        dispatch
                    }
                    ForegroundDispatchAction.UPDATE_SERVICE -> {
                        cancelPendingStopLocked()
                        if (lastSignature == sig) ForegroundDispatchAction.NONE else {
                            lastSignature = sig
                            dispatch
                        }
                    }
                    ForegroundDispatchAction.SCHEDULE_STOP -> dispatch
                    ForegroundDispatchAction.NONE -> ForegroundDispatchAction.NONE
                }
            }

            when (actionToRun) {
                ForegroundDispatchAction.START_FOREGROUND -> {
                    val intent = Intent(appCtx, VideoBackgroundService::class.java).apply {
                        action = ACTION_UPDATE
                    }
                    try {
                        ContextCompat.startForegroundService(appCtx, intent)
                        isForegroundActive.set(true)
                    } catch (e: SecurityException) {
                        isForegroundActive.set(false)
                        CrashLogManager.logError(appCtx, "VideoService", "startForegroundService SecurityException", e)
                    } catch (t: Throwable) {
                        isForegroundActive.set(false)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && t is ForegroundServiceStartNotAllowedException) {
                            CrashLogManager.logError(appCtx, "VideoService", "startForegroundService not allowed", t)
                        } else {
                            CrashLogManager.logError(appCtx, "VideoService", "startForegroundService failed", t)
                        }
                    }
                }
                ForegroundDispatchAction.UPDATE_SERVICE -> {
                    val intent = Intent(appCtx, VideoBackgroundService::class.java).apply {
                        action = ACTION_UPDATE
                    }
                    try {
                        appCtx.startService(intent)
                    } catch (t: Throwable) {
                        CrashLogManager.logError(appCtx, "VideoService", "startService update failed", t)
                    }
                }
                ForegroundDispatchAction.SCHEDULE_STOP -> scheduleDebouncedStop(appCtx)
                ForegroundDispatchAction.NONE -> Unit
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            val shouldSchedule = synchronized(stateLock) {
                PixashVideoSessionBridge.isPlaying = false
                PixashVideoSessionBridge.isAudioOnlyMode = false
                lastSignature = null
                isForegroundActive.get() || pendingStopRunnable != null
            }
            if (!shouldSchedule) return
            scheduleDebouncedStop(appCtx)
        }

        fun stopImmediately(context: Context) {
            val appCtx = context.applicationContext
            val shouldStop = synchronized(stateLock) {
                PixashVideoSessionBridge.isPlaying = false
                PixashVideoSessionBridge.isAudioOnlyMode = false
                PixashVideoSessionBridge.isPrivate = false
                lastSignature = null
                val hadPending = pendingStopRunnable != null
                cancelPendingStopLocked()
                isForegroundActive.getAndSet(false) || hadPending
            }
            if (!shouldStop) return
            runCatching {
                val stopIntent = Intent(appCtx, VideoBackgroundService::class.java).apply {
                    action = ACTION_STOP_SERVICE_ONLY
                }
                appCtx.startService(stopIntent)
            }.onFailure {
                runCatching { appCtx.stopService(Intent(appCtx, VideoBackgroundService::class.java)) }
            }
        }

        private fun cancelPendingStop() {
            synchronized(stateLock) {
                cancelPendingStopLocked()
            }
        }

        private fun cancelPendingStopLocked() {
            pendingStopRunnable?.let {
                mainHandler.removeCallbacks(it)
                pendingStopRunnable = null
            }
        }

        private fun scheduleDebouncedStop(appCtx: Context) {
            synchronized(stateLock) {
                cancelPendingStopLocked()
                val runnable = Runnable {
                    val stillStop = synchronized(stateLock) {
                        pendingStopRunnable = null
                        val activePlayback = PixashVideoSessionBridge.isPlaying && PixashVideoSessionBridge.isAudioOnlyMode
                        if (activePlayback) {
                            false
                        } else {
                            lastSignature = null
                            isForegroundActive.getAndSet(false)
                        }
                    }
                    if (stillStop) {
                        CrashLogManager.logEvent(appCtx, "VideoService", "Debounced stop executing")
                        runCatching {
                            appCtx.stopService(Intent(appCtx, VideoBackgroundService::class.java))
                        }.onFailure { err ->
                            CrashLogManager.logError(appCtx, "VideoService", "stopService failed", err)
                        }
                    }
                }
                pendingStopRunnable = runnable
                mainHandler.postDelayed(runnable, STOP_DEBOUNCE_MS)
            }
        }
    }
}
