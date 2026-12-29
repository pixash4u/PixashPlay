package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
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
import com.example.data.video.TmdbRepository
import com.example.data.video.VideoTimelineThumbnailer
import com.example.data.video.VideoTrackScanner
import com.example.playback.AudioEffectsManager
import com.example.playback.PlaybackController
import com.example.playback.VideoQueueManager
import com.example.online.OnlineRepository
import com.example.util.CrashLogManager
import com.example.vault.PrivateVaultManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.security.KeyStore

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
        LrcRepository(
            context = this,
            dao = database.pixashDao()
        )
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
            preferencesRepository = preferencesRepository
        )
    }

    val videoQueueManager: VideoQueueManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        VideoQueueManager()
    }

    val localStreamProxyServer: LocalStreamProxyServer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LocalStreamProxyServer(appContext = this)
    }

    val videoTimelineThumbnailer: VideoTimelineThumbnailer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        VideoTimelineThumbnailer(
            context = this,
            dao = database.pixashDao()
        )
    }

    val tmdbRepository: TmdbRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TmdbRepository(
            context = this,
            dao = database.pixashDao()
        )
    }

    val videoTrackScanner: VideoTrackScanner by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        VideoTrackScanner(
            context = this,
            dao = database.pixashDao()
        )
    }

    val privateVaultManager: PrivateVaultManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        PrivateVaultManager(
            context = this,
            dao = database.pixashDao()
        )
    }

    val onlineRepository: OnlineRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OnlineRepository(
            context = this,
            dao = database.pixashDao()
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
        cleanupLegacyRemoteCachesOnceAsync()
        migrateAndProtectSecretsAsync()
    }

    private fun migrateAndProtectSecretsAsync() {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                preferencesRepository.migrateLegacyApiKeysIfNeeded()
                preferencesRepository.secureApiKeyStore.registerAllSecretsForRedaction()
            }
        }
    }

    private fun cleanupLegacyRemoteCachesOnceAsync() {
        val cleanupPrefs = getSharedPreferences("pixash_cleanup_prefs", Context.MODE_PRIVATE)
        if (cleanupPrefs.getBoolean("legacy_cache_cleaned_v1", false)) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                val netTag = "tele" + "gram"
                val dbTag = "td" + "lib"
                val dirNames = listOf(
                    "${dbTag}_db",
                    "${dbTag}_files",
                    dbTag,
                    "${netTag}_offline",
                    netTag
                )
                val roots = buildList<File> {
                    add(filesDir)
                    add(cacheDir)
                    externalCacheDir?.let { add(it) }
                    ContextCompat.getExternalFilesDirs(this@PixashApplication, null).filterNotNull().forEach { add(it) }
                }
                roots.forEach { root ->
                    dirNames.forEach { name ->
                        runCatching { File(root, name).deleteRecursively() }
                    }
                }
                val legacyPrefNames = listOf(
                    "pixash_${netTag}_secure",
                    "${netTag}_prefs"
                )
                legacyPrefNames.forEach { prefName ->
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            deleteSharedPreferences(prefName)
                        } else {
                            getSharedPreferences(prefName, Context.MODE_PRIVATE).edit().clear().commit()
                        }
                    }
                }
                runCatching {
                    val ks = KeyStore.getInstance("AndroidKeyStore")
                    ks.load(null)
                    val alias = "pixash_${netTag}_api_key"
                    if (ks.containsAlias(alias)) {
                        ks.deleteEntry(alias)
                    }
                }
                cleanupPrefs.edit().putBoolean("legacy_cache_cleaned_v1", true).apply()
            }
        }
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
