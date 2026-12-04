package com.example

import android.app.Application
import android.os.SystemClock
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.PixashDatabase
import com.example.data.lyrics.LrcRepository
import com.example.data.network.LocalStreamProxyServer
import com.example.data.repository.MediaRepository
import com.example.data.repository.MediaStoreScanner
import com.example.data.repository.PreferencesRepository
import com.example.data.telegram.TelegramClientManager
import com.example.data.telegram.TelegramCredentialsStore
import com.example.data.telegram.TelegramDataSource
import com.example.data.telegram.TelegramDownloadManager
import com.example.data.telegram.TelegramRepository
import com.example.playback.AudioEffectsManager
import com.example.playback.PlaybackController
import com.example.playback.VideoQueueManager
import com.example.util.CrashLogManager

class PixashApplication : Application(), ImageLoaderFactory {

    val appStartElapsedMs: Long = SystemClock.elapsedRealtime()

    val database: PixashDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PixashDatabase.getInstance(this)
    }

    val preferencesRepository: PreferencesRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PreferencesRepository(this)
    }

    val mediaRepository: MediaRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MediaRepository(
            context = this,
            scanner = MediaStoreScanner(this),
            dao = database.pixashDao()
        )
    }

    val lrcRepository: LrcRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LrcRepository(this)
    }

    val audioEffectsManager: AudioEffectsManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AudioEffectsManager()
    }

    val playbackController: PlaybackController by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PlaybackController(
            context = this,
            mediaRepository = mediaRepository,
            audioEffectsManager = audioEffectsManager,
            localStreamProxyServerProvider = { localStreamProxyServer },
            telegramDownloadManagerProvider = { telegramDownloadManager },
            preferencesRepositoryProvider = { preferencesRepository }
        )
    }

    val videoQueueManager: VideoQueueManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        VideoQueueManager()
    }

    val localStreamProxyServer: LocalStreamProxyServer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LocalStreamProxyServer(
            appContext = this,
            telegramClientManagerProvider = { telegramClientManager },
            telegramDownloadManagerProvider = { telegramDownloadManager },
            preferencesRepositoryProvider = { preferencesRepository }
        )
    }

    val telegramCredentialsStore: TelegramCredentialsStore by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramCredentialsStore(this)
    }

    val telegramClientManager: TelegramClientManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramClientManager(
            appContext = this,
            credentialsStore = telegramCredentialsStore
        )
    }

    val telegramDownloadManager: TelegramDownloadManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramDownloadManager(
            appContext = this,
            daoProvider = { database.pixashDao() },
            clientManagerProvider = { telegramClientManager },
            preferencesRepositoryProvider = { preferencesRepository }
        )
    }

    val telegramDataSourceFactory: TelegramDataSource.Factory by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramDataSource.Factory(
            clientManagerProvider = { telegramClientManager },
            daoProvider = { database.pixashDao() },
            downloadManagerProvider = { telegramDownloadManager },
            preferencesRepositoryProvider = { preferencesRepository }
        )
    }

    val telegramRepository: TelegramRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TelegramRepository(
            appContext = this,
            dao = database.pixashDao(),
            clientManager = telegramClientManager
        )
    }

    @Volatile
    var firstFrameElapsedMs: Long = -1L
        private set

    fun recordFirstFrameRendered(): Long {
        if (firstFrameElapsedMs >= 0L) return firstFrameElapsedMs
        val elapsed = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(0L)
        firstFrameElapsedMs = elapsed
        runCatching {
            CrashLogManager.logEvent(this, "Timing", "First frame rendered (+${elapsed}ms from Application.onCreate)")
        }
        return elapsed
    }

    override fun onCreate() {
        super.onCreate()
        val elapsedSinceProcessMs = (SystemClock.elapsedRealtime() - processInitElapsedMs).coerceAtLeast(0L)
        runCatching {
            CrashLogManager.installUncaughtExceptionHandler(this)
            CrashLogManager.logEvent(this, "Timing", "Application.onCreate (+${elapsedSinceProcessMs}ms from class init)")
        }
        // Clean orphaned non-pinned Telegram temp files asynchronously without initializing TDLib
        telegramDownloadManager.cleanupOrphanedTempFilesOnStartupAsync()
    }

    companion object {
        val processInitElapsedMs: Long = SystemClock.elapsedRealtime()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(48L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }
}
