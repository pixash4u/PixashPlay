package com.example.data.telegram

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.PixashApplication
import com.example.R
import com.example.util.CrashLogManager
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class TelegramSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PixashApplication ?: return Result.success()
        val interval = runCatching {
            app.preferencesRepository.preferencesFlow.first().telegramSyncIntervalMinutes
        }.getOrDefault(0)
        if (interval <= 0) return Result.success()

        val clientManager = app.telegramClientManager
        if (!clientManager.hasPersistedSession()) return Result.success()

        return try {
            val alerts = app.telegramRepository.checkFollowedChannelsForSync()
            if (alerts.isNotEmpty()) {
                postGroupedNotifications(alerts)
            }
            Result.success()
        } catch (t: Throwable) {
            CrashLogManager.logError(applicationContext, "TelegramSync", "Periodic sync failed", t)
            Result.retry()
        } finally {
            clientManager.closeIfUiInactive()
        }
    }

    private fun postGroupedNotifications(alerts: List<TelegramSyncChannelAlert>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureNotificationChannel(applicationContext)
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TELEGRAM, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1901,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = NotificationManagerCompat.from(applicationContext)
        alerts.forEach { alert ->
            val fileWord = if (alert.newCount == 1) "new file" else "new files"
            val summary = "${alert.newCount} $fileWord in ${alert.channelTitle}"
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Telegram media")
                .setContentText(summary)
                .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setGroup(NOTIFICATION_GROUP)
                .build()
            nm.notify(NOTIFICATION_BASE_ID + (alert.chatId.hashCode() and 0x7FFF), notification)
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "pixash_telegram_periodic_sync"
        const val EXTRA_OPEN_TELEGRAM = "extra_open_telegram"
        private const val CHANNEL_ID = "pixash_telegram_updates"
        private const val NOTIFICATION_GROUP = "pixash_telegram_group"
        private const val NOTIFICATION_BASE_ID = 42000

        fun scheduleOrCancel(context: Context, intervalMinutes: Int) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (intervalMinutes !in setOf(15, 30, 60)) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<TelegramSyncWorker>(
                intervalMinutes.toLong(),
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        private fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Telegram Media Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies when followed Telegram channels add new audio or video files"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
