package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolderPreferencesEntity
import com.example.data.local.NetworkSourceEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.TrackMetadataEntity
import com.example.data.model.CastDeviceInfo
import com.example.data.model.DamagedVideoAction
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaTab
import com.example.data.model.NetworkEntry
import com.example.data.model.NetworkProtocol
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.TabScrollPosition
import com.example.data.model.ThemeMode
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoFilterOption
import com.example.data.model.VolumeBoostOption
import com.example.data.network.DiscoveredLanHost
import com.example.data.network.LanDiscoveryHelper
import com.example.data.network.LocalStreamProxyServer
import com.example.data.network.NetworkShareBrowser
import com.example.data.network.inferMediaInfoFromFileName
import com.example.data.repository.BatchDeleteResult
import com.example.data.repository.MediaActionResult
import com.example.data.repository.MediaDetailsInfo
import com.example.data.repository.MediaRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.UserPreferences
import com.example.PixashApplication
import com.example.data.local.TelegramPlayedItemEntity
import com.example.data.model.TelegramPlayedSortOption
import com.example.data.telegram.TelegramClientManager
import com.example.data.telegram.TelegramCredentialsStatus
import com.example.data.telegram.TelegramCredentialsStore
import com.example.data.telegram.TelegramDownloadManager
import com.example.data.telegram.TelegramRepository
import com.example.data.telegram.TelegramSyncWorker
import com.example.data.telegram.sortAndFilterTelegramPlayedItems
import com.example.playback.CastHelper
import com.example.playback.PlaybackContentionGuard
import com.example.playback.VideoQueueManager
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlin.math.abs

enum class PermissionState {
    UNKNOWN,
    GRANTED,
    PARTIAL,
    DENIED
}

@Immutable
data class PermissionAccess(
    val state: PermissionState = PermissionState.UNKNOWN,
    val hasAudioAccess: Boolean = false,
    val hasVideoAccess: Boolean = false,
    val isPartialVideoAccess: Boolean = false
)

sealed interface PendingSystemAction {
    data class DeleteIntentSender(
        val intentSender: IntentSender,
        val item: MediaItemModel
    ) : PendingSystemAction

    data class BatchDeleteIntentSender(
        val intentSender: IntentSender,
        val items: List<MediaItemModel>,
        val fileDeletedUris: List<String>,
        val summaryLabel: String
    ) : PendingSystemAction

    data class RenameIntentSender(
        val intentSender: IntentSender,
        val item: MediaItemModel,
        val requestedName: String
    ) : PendingSystemAction

    data class WriteSettingsForRingtone(
        val item: MediaItemModel
    ) : PendingSystemAction
}

@Immutable
data class NetworkUiSlice(
    val sources: List<NetworkSourceEntity> = emptyList(),
    val browsingSource: NetworkSourceEntity? = null,
    val browsingPath: String = "/",
    val entries: List<NetworkEntry> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val discoveredHosts: List<DiscoveredLanHost> = emptyList(),
    val isDiscoveringLan: Boolean = false
)

@Immutable
data class CastUiSlice(
    val devices: List<CastDeviceInfo> = emptyList(),
    val isDiscovering: Boolean = false,
    val activeDeviceName: String? = null
)

@Immutable
data class LibraryUiState(
    val currentTab: MediaTab = MediaTab.SONGS,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val sortOption: SortOption = SortOption.DATE,
    val sortOrder: SortOrder = SortOrder.DESC,
    val folderViewEnabled: Boolean = false,
    val folderViewSongs: Boolean = false,
    val folderViewVideos: Boolean = true,
    val selectedFolderPath: String? = null,
    val videoFilter: VideoFilterOption = VideoFilterOption.ALL,
    val videoGridViewEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val volumeBoostOption: VolumeBoostOption = VolumeBoostOption.OFF,
    val playerCustomize: PlayerCustomizeConfig = PlayerCustomizeConfig(),
    val hiddenFolders: List<FolderPreferencesEntity> = emptyList(),
    val batteryHintDismissed: Boolean = false,
    val restoreLastSessionOnLaunch: Boolean = true,
    val videoDecoderMode: VideoDecoderMode = VideoDecoderMode.HARDWARE,
    val damagedVideoAction: DamagedVideoAction = DamagedVideoAction.SKIP_AUTO,
    val autoPipEnabled: Boolean = true,
    val subtitleSize: SubtitleSizeOption = SubtitleSizeOption.MEDIUM,
    val defaultAudioLanguage: String = "auto",
    val defaultSubtitleLanguage: String = "auto",
    val seekStepSeconds: Int = 10,
    val gestureSeekEnabled: Boolean = true,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureDoubleTapEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val autoPlayNextEnabled: Boolean = true,
    val recentNetworkStreams: List<String> = emptyList(),
    val permissionState: PermissionState = PermissionState.UNKNOWN,
    val hasAudioAccess: Boolean = false,
    val hasVideoAccess: Boolean = false,
    val isPartialVideoAccess: Boolean = false,
    val isScanning: Boolean = false,
    val isProcessingEdit: Boolean = false,
    val totalSongsCount: Int = 0,
    val totalVideosCount: Int = 0,
    val songs: List<MediaItemModel> = emptyList(),
    val videos: List<MediaItemModel> = emptyList(),
    val songFolders: List<FolderGroup> = emptyList(),
    val videoFolders: List<FolderGroup> = emptyList(),
    val favorites: List<MediaItemModel> = emptyList(),
    val favoriteUris: Set<String> = emptySet(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val recentHistory: List<PlaybackHistoryEntity> = emptyList(),
    val continueWatchingVideos: List<PlaybackHistoryEntity> = emptyList(),
    val allHistory: List<PlaybackHistoryEntity> = emptyList(),
    val historyMap: Map<String, PlaybackHistoryEntity> = emptyMap(),
    val videoQueue: List<MediaItemModel> = emptyList(),
    val videoQueueCurrentIndex: Int = 0,
    val networkSources: List<NetworkSourceEntity> = emptyList(),
    val browsingSource: NetworkSourceEntity? = null,
    val browsingPath: String = "/",
    val networkEntries: List<NetworkEntry> = emptyList(),
    val isLoadingNetwork: Boolean = false,
    val networkError: String? = null,
    val discoveredLanHosts: List<DiscoveredLanHost> = emptyList(),
    val isDiscoveringLan: Boolean = false,
    val castDevices: List<CastDeviceInfo> = emptyList(),
    val isDiscoveringCast: Boolean = false,
    val activeCastDeviceName: String? = null,
    val pendingSystemAction: PendingSystemAction? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val startupTimeMs: Long = 0L,
    val lastLibraryLoadMs: Long = 0L,
    val libraryRefreshCount: Int = 0,
    val telegramHasCredentials: Boolean = false,
    val telegramMaskedApiId: String = "",
    val telegramSyncIntervalMinutes: Int = 0,
    val telegramUnseenCount: Int = 0,
    val telegramHasSession: Boolean = false,
    val telegramTempStorageLimitMb: Int = 300,
    val telegramTempStorageUsedBytes: Long = 0L,
    val telegramDeviceFreeBytes: Long = Long.MAX_VALUE,
    val telegramIsLowStorage: Boolean = false,
    val autoAddPlayedTelegramToList: Boolean = true,
    val streamTelegramWifiOnly: Boolean = false,
    val telegramMobileDataBytes: Long = 0L,
    val telegramPlayedSongs: List<TelegramPlayedItemEntity> = emptyList(),
    val telegramPlayedVideos: List<TelegramPlayedItemEntity> = emptyList(),
    val telegramPlayedSongsTotalCount: Int = 0,
    val telegramPlayedVideosTotalCount: Int = 0,
    val telegramPlayedSongsSort: TelegramPlayedSortOption = TelegramPlayedSortOption.LAST_PLAYED,
    val telegramPlayedVideosSort: TelegramPlayedSortOption = TelegramPlayedSortOption.LAST_PLAYED,
    val telegramPlayedSongsChannelFilter: Long? = null,
    val telegramPlayedVideosChannelFilter: Long? = null,
    val telegramPlayedChannelsSongs: List<Pair<Long, String>> = emptyList(),
    val telegramPlayedChannelsVideos: List<Pair<Long, String>> = emptyList(),
    val hasLoadedCache: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val scrollPositions: Map<String, TabScrollPosition> = emptyMap()
)

@OptIn(FlowPreview::class)
class LibraryViewModel(
    private val appContext: Context,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val videoQueueManager: VideoQueueManager,
    private val localStreamProxyServer: LocalStreamProxyServer,
    private val telegramCredentialsStore: TelegramCredentialsStore? = null,
    private val telegramClientManagerProvider: (() -> TelegramClientManager)? = null,
    private val telegramRepositoryProvider: (() -> TelegramRepository)? = null,
    private val telegramDownloadManagerProvider: (() -> TelegramDownloadManager)? = null,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val rawSongs = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val rawVideos = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val currentTab = MutableStateFlow(MediaTab.SONGS)
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val selectedFolderPath = MutableStateFlow<String?>(null)
    private val videoFilter = MutableStateFlow(VideoFilterOption.ALL)
    private val permissionAccess = MutableStateFlow(PermissionAccess())
    private val isScanning = MutableStateFlow(false)
    private val isProcessingEdit = MutableStateFlow(false)
    private val pendingSystemAction = MutableStateFlow<PendingSystemAction?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val browsingSource = MutableStateFlow<NetworkSourceEntity?>(null)
    private val browsingPath = MutableStateFlow("/")
    private val networkEntries = MutableStateFlow<List<NetworkEntry>>(emptyList())
    private val isLoadingNetwork = MutableStateFlow(false)
    private val networkError = MutableStateFlow<String?>(null)
    private val discoveredLanHosts = MutableStateFlow<List<DiscoveredLanHost>>(emptyList())
    private val isDiscoveringLan = MutableStateFlow(false)

    private val castDevices = MutableStateFlow<List<CastDeviceInfo>>(emptyList())
    private val isDiscoveringCast = MutableStateFlow(false)
    private val activeCastDeviceName = MutableStateFlow<String?>(null)

    private var lanScanJob: Job? = null

    private val startupTimeMs = MutableStateFlow(0L)
    private val lastLibraryLoadMs = MutableStateFlow(0L)
    private val libraryRefreshCount = MutableStateFlow(0)
    private val telegramSessionVersion = MutableStateFlow(0)
    private val telegramPlayedSongsSort = MutableStateFlow(TelegramPlayedSortOption.LAST_PLAYED)
    private val telegramPlayedVideosSort = MutableStateFlow(TelegramPlayedSortOption.LAST_PLAYED)
    private val telegramPlayedSongsChannelFilter = MutableStateFlow<Long?>(null)
    private val telegramPlayedVideosChannelFilter = MutableStateFlow<Long?>(null)
    private val hasLoadedCache = MutableStateFlow(false)
    private val hasCompletedInitialScanState = MutableStateFlow(false)
    private val scanMutex = Mutex()

    @Volatile
    private var hasFirstFrameRendered: Boolean = false

    @Volatile
    private var lastScanCompletedAtMs: Long = 0L

    @Volatile
    private var hasCompletedInitialScan: Boolean = false

    @Volatile
    private var pendingObserverRescan: Boolean = false

    @Volatile
    private var hasUserChangedTab: Boolean = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheStartMs = SystemClock.elapsedRealtime()
            runCatching {
                coroutineScope {
                    val prefsDeferred = async { preferencesRepository.preferencesFlow.first() }
                    val cachedSongsDeferred = async { mediaRepository.getCachedAudioLibrary() }
                    val cachedVideosDeferred = async { mediaRepository.getCachedVideoLibrary() }
                    val prefs = prefsDeferred.await()
                    val cachedSongs = cachedSongsDeferred.await()
                    val cachedVideos = cachedVideosDeferred.await()
                    if (!hasUserChangedTab) {
                        currentTab.value = prefs.lastSelectedTab
                    }
                    if (!hasCompletedInitialScan) {
                        if (rawSongs.value.isEmpty() && cachedSongs.isNotEmpty()) {
                            rawSongs.value = cachedSongs
                        }
                        if (rawVideos.value.isEmpty() && cachedVideos.isNotEmpty()) {
                            rawVideos.value = cachedVideos
                        }
                    }
                    val elapsedMs = (SystemClock.elapsedRealtime() - cacheStartMs).coerceAtLeast(0L)
                    com.example.util.CrashLogManager.logEvent(
                        appContext,
                        "Timing",
                        "Cached lists shown in ${elapsedMs}ms (tab=${currentTab.value.name}, songs=${cachedSongs.size}, videos=${cachedVideos.size})"
                    )
                }
            }
            hasLoadedCache.value = true
        }

        viewModelScope.launch {
            mediaRepository.observeMediaStoreChanges()
                .debounce(OBSERVER_DEBOUNCE_MS)
                .collect {
                    if (mediaRepository.isWithinAppWriteSuppression()) return@collect
                    val access = permissionAccess.value
                    val hasAnyAccess = access.hasAudioAccess || access.hasVideoAccess || access.isPartialVideoAccess
                    if (!hasAnyAccess) return@collect
                    if (PlaybackContentionGuard.isVideoPlaybackActive) {
                        pendingObserverRescan = true
                        return@collect
                    }
                    if (!shouldSkipObserverRescan(
                            nowMs = System.currentTimeMillis(),
                            lastScanCompletedAtMs = lastScanCompletedAtMs,
                            isScanning = scanMutex.isLocked || isScanning.value,
                            isVideoPlaying = PlaybackContentionGuard.isVideoPlaybackActive
                        )
                    ) {
                        pendingObserverRescan = false
                        refreshLibrarySilently()
                    }
                }
        }

        viewModelScope.launch {
            PlaybackContentionGuard.videoPlaybackActiveFlow.collect { videoActive ->
                if (!videoActive && pendingObserverRescan) {
                    pendingObserverRescan = false
                    if (mediaRepository.isWithinAppWriteSuppression()) return@collect
                    val access = permissionAccess.value
                    val hasAnyAccess = access.hasAudioAccess || access.hasVideoAccess || access.isPartialVideoAccess
                    if (hasAnyAccess && !shouldSkipObserverRescan(
                            nowMs = System.currentTimeMillis(),
                            lastScanCompletedAtMs = lastScanCompletedAtMs,
                            isScanning = scanMutex.isLocked || isScanning.value,
                            isVideoPlaying = false
                        )
                    ) {
                        refreshLibrarySilently()
                    }
                }
            }
        }
    }

    private val filterAndSortFlow = combine(
        currentTab,
        searchQuery,
        isSearchActive,
        selectedFolderPath,
        videoFilter,
        preferencesRepository.preferencesFlow
    ) { values ->
        val tab = values[0] as MediaTab
        val prefs = values[5] as UserPreferences
        FilterParams(
            tab = tab,
            query = values[1] as String,
            searchActive = values[2] as Boolean,
            folderView = resolveFolderViewForTab(
                tab = tab,
                folderViewSongs = prefs.folderViewSongs,
                folderViewVideos = prefs.folderViewVideos
            ),
            selectedFolder = values[3] as String?,
            videoFilter = values[4] as VideoFilterOption,
            prefs = prefs
        )
    }

    private val folderPrefsFlow = mediaRepository.observeAllFolderPreferences()

    private val staticLibraryFlow = combine(
        rawSongs,
        rawVideos,
        mediaRepository.observePickedMedia(),
        mediaRepository.observeFavorites(),
        mediaRepository.observeFavoriteUris(),
        mediaRepository.observePlaylists(),
        mediaRepository.observeAllTrackMetadata(),
        folderPrefsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val scannedSongs = values[0] as List<MediaItemModel>
        @Suppress("UNCHECKED_CAST")
        val scannedVideos = values[1] as List<MediaItemModel>
        @Suppress("UNCHECKED_CAST")
        val picked = values[2] as List<MediaItemModel>
        @Suppress("UNCHECKED_CAST")
        val rawFavs = values[3] as List<MediaItemModel>
        @Suppress("UNCHECKED_CAST")
        val metadataMap = values[6] as Map<String, TrackMetadataEntity>
        @Suppress("UNCHECKED_CAST")
        val folderPrefs = values[7] as Map<String, FolderPreferencesEntity>

        val hiddenPaths = folderPrefs.values.filter { it.isHidden }.map { it.folderPath }.toSet()

        val pickedAudio = picked.filter { !it.isVideo }
        val pickedVideo = picked.filter { it.isVideo }

        val allSongs = (scannedSongs + pickedAudio).distinctBy { it.uri }
        val allVideos = (scannedVideos + pickedVideo).distinctBy { it.uri }
        val hiddenUris = (allSongs + allVideos)
            .filter { it.folderPath in hiddenPaths }
            .map { it.uri }
            .toSet()

        val visibleSongs = allSongs
            .filterNot { it.folderPath in hiddenPaths }
            .map { applyMetadataOverride(it, metadataMap[it.uri]) }
        val visibleVideos = allVideos
            .filterNot { it.folderPath in hiddenPaths }
            .map { applyMetadataOverride(it, metadataMap[it.uri]) }
        val mergedFavorites = rawFavs
            .filterNot { it.uri in hiddenUris }
            .map { fav ->
                val live = visibleSongs.firstOrNull { it.uri == fav.uri }
                    ?: visibleVideos.firstOrNull { it.uri == fav.uri }
                live ?: applyMetadataOverride(fav, metadataMap[fav.uri])
            }

        @Suppress("UNCHECKED_CAST")
        StaticLibraryData(
            songs = visibleSongs,
            videos = visibleVideos,
            favorites = mergedFavorites,
            favoriteUris = values[4] as Set<String>,
            playlists = values[5] as List<PlaylistSummary>,
            metadataMap = metadataMap,
            folderPrefs = folderPrefs,
            hiddenFolders = folderPrefs.values.filter { it.isHidden }.sortedBy { it.folderPath.lowercase() },
            songFolders = groupByFolder(visibleSongs, isVideo = false, folderPrefs = folderPrefs),
            videoFolders = groupByFolder(visibleVideos, isVideo = true, folderPrefs = folderPrefs),
            hiddenUris = hiddenUris
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()

    private val networkUiFlow = combine(
        mediaRepository.observeNetworkSources(),
        browsingSource,
        browsingPath,
        networkEntries,
        isLoadingNetwork,
        networkError,
        discoveredLanHosts,
        isDiscoveringLan
    ) { vals ->
        @Suppress("UNCHECKED_CAST")
        NetworkUiSlice(
            sources = vals[0] as List<NetworkSourceEntity>,
            browsingSource = vals[1] as NetworkSourceEntity?,
            browsingPath = vals[2] as String,
            entries = vals[3] as List<NetworkEntry>,
            isLoading = vals[4] as Boolean,
            error = vals[5] as String?,
            discoveredHosts = vals[6] as List<DiscoveredLanHost>,
            isDiscoveringLan = vals[7] as Boolean
        )
    }

    private val castUiFlow = combine(
        castDevices,
        isDiscoveringCast,
        activeCastDeviceName
    ) { devices, discovering, activeName ->
        CastUiSlice(
            devices = devices,
            isDiscovering = discovering,
            activeDeviceName = activeName
        )
    }

    private data class OverlayFlags(
        val perm: PermissionAccess,
        val scanning: Boolean,
        val processing: Boolean,
        val pending: PendingSystemAction?,
        val status: String?,
        val error: String?,
        val startupMs: Long,
        val lastLoadMs: Long,
        val refreshCount: Int,
        val cacheLoaded: Boolean,
        val initialScanDone: Boolean
    )

    private data class MetricsSnapshot(
        val startupMs: Long,
        val lastLoadMs: Long,
        val refreshCount: Int,
        val cacheLoaded: Boolean,
        val initialScanDone: Boolean
    )

    private val metricsFlow = combine(
        startupTimeMs,
        lastLibraryLoadMs,
        libraryRefreshCount,
        hasLoadedCache,
        hasCompletedInitialScanState
    ) { startup, load, refreshes, cacheLoaded, initialDone ->
        MetricsSnapshot(startup, load, refreshes, cacheLoaded, initialDone)
    }

    private val overlayFlow = combine(
        permissionAccess,
        isScanning,
        isProcessingEdit,
        pendingSystemAction,
        statusMessage,
        errorMessage,
        metricsFlow
    ) { vals ->
        val metrics = vals[6] as MetricsSnapshot
        OverlayFlags(
            perm = vals[0] as PermissionAccess,
            scanning = vals[1] as Boolean,
            processing = vals[2] as Boolean,
            pending = vals[3] as PendingSystemAction?,
            status = vals[4] as String?,
            error = vals[5] as String?,
            startupMs = metrics.startupMs,
            lastLoadMs = metrics.lastLoadMs,
            refreshCount = metrics.refreshCount,
            cacheLoaded = metrics.cacheLoaded,
            initialScanDone = metrics.initialScanDone
        )
    }

    private data class TelegramSettingsSlice(
        val credsStatus: TelegramCredentialsStatus,
        val unseenCount: Int,
        val hasSession: Boolean,
        val tempStorageUsedBytes: Long,
        val deviceFreeBytes: Long,
        val isLowStorage: Boolean
    )

    private data class TelegramPlayedSlice(
        val songs: List<TelegramPlayedItemEntity>,
        val videos: List<TelegramPlayedItemEntity>,
        val songsSort: TelegramPlayedSortOption,
        val videosSort: TelegramPlayedSortOption,
        val songsChannelFilter: Long?,
        val videosChannelFilter: Long?
    )

    private fun resolveDownloadManager(): TelegramDownloadManager? =
        telegramDownloadManagerProvider?.invoke()
            ?: (appContext.applicationContext as? PixashApplication)?.telegramDownloadManager

    private val telegramCredsFlow = telegramCredentialsStore?.statusFlow
        ?: MutableStateFlow(TelegramCredentialsStatus())

    private val telegramCacheUsedFlow: StateFlow<Long> by lazy {
        resolveDownloadManager()?.cacheUsedBytes ?: MutableStateFlow(0L)
    }

    private val telegramDeviceFreeFlow: StateFlow<Long> by lazy {
        resolveDownloadManager()?.deviceFreeBytes ?: MutableStateFlow(Long.MAX_VALUE)
    }

    private val telegramLowStorageFlow: StateFlow<Boolean> by lazy {
        resolveDownloadManager()?.isLowStorage ?: MutableStateFlow(false)
    }

    private val telegramSettingsFlow = combine(
        telegramCredsFlow,
        mediaRepository.observeTelegramUnseenCount(),
        telegramSessionVersion,
        telegramCacheUsedFlow,
        combine(telegramDeviceFreeFlow, telegramLowStorageFlow) { freeBytes, low -> freeBytes to low }
    ) { creds, unseen, _, cacheUsed, (freeBytes, lowStorage) ->
        val dbDir = File(appContext.filesDir, "tdlib_db")
        val hasSession = creds.hasCredentials &&
            (File(dbDir, "td.binlog").exists() || File(dbDir, "db.sqlite").exists())
        TelegramSettingsSlice(
            credsStatus = creds,
            unseenCount = unseen,
            hasSession = hasSession,
            tempStorageUsedBytes = cacheUsed,
            deviceFreeBytes = freeBytes,
            isLowStorage = lowStorage
        )
    }.distinctUntilChanged()

    private val telegramPlayedFlow = combine(
        mediaRepository.observeTelegramPlayedSongs(),
        mediaRepository.observeTelegramPlayedVideos(),
        combine(telegramPlayedSongsSort, telegramPlayedVideosSort) { sSort, vSort -> sSort to vSort },
        combine(telegramPlayedSongsChannelFilter, telegramPlayedVideosChannelFilter) { sCh, vCh -> sCh to vCh }
    ) { songs, videos, (sSort, vSort), (sCh, vCh) ->
        TelegramPlayedSlice(
            songs = songs,
            videos = videos,
            songsSort = sSort,
            videosSort = vSort,
            songsChannelFilter = sCh,
            videosChannelFilter = vCh
        )
    }.distinctUntilChanged()

    private data class LibraryExtras(
        val queueState: com.example.playback.VideoQueueState,
        val netSlice: NetworkUiSlice,
        val castSlice: CastUiSlice,
        val allHistory: List<PlaybackHistoryEntity>,
        val continueWatching: List<PlaybackHistoryEntity>,
        val telegramSlice: TelegramSettingsSlice
    )

    private val combinedExtrasFlow = combine(
        videoQueueManager.state,
        networkUiFlow,
        castUiFlow,
        mediaRepository.observeAllHistory(),
        mediaRepository.observeContinueWatchingVideos(),
        telegramSettingsFlow
    ) { vals ->
        @Suppress("UNCHECKED_CAST")
        LibraryExtras(
            queueState = vals[0] as com.example.playback.VideoQueueState,
            netSlice = vals[1] as NetworkUiSlice,
            castSlice = vals[2] as CastUiSlice,
            allHistory = vals[3] as List<PlaybackHistoryEntity>,
            continueWatching = vals[4] as List<PlaybackHistoryEntity>,
            telegramSlice = vals[5] as TelegramSettingsSlice
        )
    }.distinctUntilChanged()

    val uiState: StateFlow<LibraryUiState> = combine(
        filterAndSortFlow,
        staticLibraryFlow,
        overlayFlow,
        combinedExtrasFlow,
        telegramPlayedFlow
    ) { params, data, overlay, extras, tgPlayed ->
        val queueState = extras.queueState
        val netSlice = extras.netSlice
        val castSlice = extras.castSlice
        val visibleHistory = extras.allHistory.filterNot { it.mediaUri in data.hiddenUris }
        val historyMap = extras.allHistory.associateBy { it.mediaUri }
        val prefs = params.prefs
        val filteredSongs = applyFilterAndSort(
            items = data.songs,
            query = params.query,
            folderPath = if (params.folderView) params.selectedFolder else null,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder
        )
        val filteredVideos = applyVideoFilterAndSort(
            items = data.videos,
            query = params.query,
            folderPath = if (params.folderView) params.selectedFolder else null,
            videoFilter = params.videoFilter,
            historyMap = historyMap,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder
        )
        val filteredFavorites = applyFilterAndSort(
            items = data.favorites,
            query = params.query,
            folderPath = null,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder
        )
        val filteredPlaylists = if (params.query.isBlank()) {
            data.playlists
        } else {
            data.playlists.filter { it.name.contains(params.query, ignoreCase = true) }
        }

        val continueWatchingWithOverrides = extras.continueWatching
            .filterNot { it.mediaUri in data.hiddenUris }
            .map { hist ->
                val customArt = data.metadataMap[hist.mediaUri]?.customArtUri
                val customTitle = data.metadataMap[hist.mediaUri]?.title?.takeIf { it.isNotBlank() }
                hist.copy(
                    albumArtUri = customArt ?: hist.albumArtUri,
                    title = customTitle ?: hist.title
                )
            }

        val tgSongsChannels = tgPlayed.songs
            .map { it.chatId to it.channelTitle.ifBlank { "Telegram" } }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        val tgVideosChannels = tgPlayed.videos
            .map { it.chatId to it.channelTitle.ifBlank { "Telegram" } }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        val filteredTgSongs = sortAndFilterTelegramPlayedItems(
            items = tgPlayed.songs,
            sortOption = tgPlayed.songsSort,
            selectedChatId = tgPlayed.songsChannelFilter,
            query = if (params.tab == MediaTab.SONGS) params.query else ""
        )
        val filteredTgVideos = sortAndFilterTelegramPlayedItems(
            items = tgPlayed.videos,
            sortOption = tgPlayed.videosSort,
            selectedChatId = tgPlayed.videosChannelFilter,
            query = if (params.tab == MediaTab.VIDEOS) params.query else ""
        )

        LibraryUiState(
            currentTab = params.tab,
            searchQuery = params.query,
            isSearchActive = params.searchActive,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder,
            folderViewEnabled = params.folderView,
            folderViewSongs = prefs.folderViewSongs,
            folderViewVideos = prefs.folderViewVideos,
            selectedFolderPath = params.selectedFolder,
            videoFilter = params.videoFilter,
            videoGridViewEnabled = prefs.videoGridViewEnabled,
            themeMode = prefs.themeMode,
            volumeBoostOption = prefs.volumeBoostOption,
            playerCustomize = prefs.playerCustomize,
            hiddenFolders = data.hiddenFolders,
            batteryHintDismissed = prefs.batteryHintDismissed,
            restoreLastSessionOnLaunch = prefs.restoreLastSessionOnLaunch,
            videoDecoderMode = prefs.videoDecoderMode,
            damagedVideoAction = prefs.damagedVideoAction,
            autoPipEnabled = prefs.autoPipEnabled,
            subtitleSize = prefs.subtitleSize,
            defaultAudioLanguage = prefs.defaultAudioLanguage,
            defaultSubtitleLanguage = prefs.defaultSubtitleLanguage,
            seekStepSeconds = prefs.seekStepSeconds,
            gestureSeekEnabled = prefs.gestureSeekEnabled,
            gestureBrightnessEnabled = prefs.gestureBrightnessEnabled,
            gestureVolumeEnabled = prefs.gestureVolumeEnabled,
            gestureDoubleTapEnabled = prefs.gestureDoubleTapEnabled,
            gesturePinchZoomEnabled = prefs.gesturePinchZoomEnabled,
            autoPlayNextEnabled = prefs.autoPlayNextEnabled,
            recentNetworkStreams = prefs.recentNetworkStreams,
            permissionState = overlay.perm.state,
            hasAudioAccess = overlay.perm.hasAudioAccess,
            hasVideoAccess = overlay.perm.hasVideoAccess,
            isPartialVideoAccess = overlay.perm.isPartialVideoAccess,
            isScanning = overlay.scanning,
            isProcessingEdit = overlay.processing,
            totalSongsCount = data.songs.size,
            totalVideosCount = data.videos.size,
            songs = filteredSongs,
            videos = filteredVideos,
            songFolders = data.songFolders,
            videoFolders = data.videoFolders,
            favorites = filteredFavorites,
            favoriteUris = data.favoriteUris,
            playlists = filteredPlaylists,
            recentHistory = visibleHistory.take(25),
            continueWatchingVideos = continueWatchingWithOverrides,
            allHistory = visibleHistory,
            historyMap = historyMap,
            videoQueue = queueState.queue,
            videoQueueCurrentIndex = queueState.currentIndex,
            networkSources = netSlice.sources,
            browsingSource = netSlice.browsingSource,
            browsingPath = netSlice.browsingPath,
            networkEntries = netSlice.entries,
            isLoadingNetwork = netSlice.isLoading,
            networkError = netSlice.error,
            discoveredLanHosts = netSlice.discoveredHosts,
            isDiscoveringLan = netSlice.isDiscoveringLan,
            castDevices = castSlice.devices,
            isDiscoveringCast = castSlice.isDiscovering,
            activeCastDeviceName = castSlice.activeDeviceName,
            pendingSystemAction = overlay.pending,
            statusMessage = overlay.status,
            errorMessage = overlay.error,
            startupTimeMs = overlay.startupMs,
            lastLibraryLoadMs = overlay.lastLoadMs,
            libraryRefreshCount = overlay.refreshCount,
            telegramHasCredentials = extras.telegramSlice.credsStatus.hasCredentials,
            telegramMaskedApiId = extras.telegramSlice.credsStatus.maskedApiId,
            telegramSyncIntervalMinutes = prefs.telegramSyncIntervalMinutes,
            telegramUnseenCount = extras.telegramSlice.unseenCount,
            telegramHasSession = extras.telegramSlice.hasSession,
            telegramTempStorageLimitMb = prefs.telegramTempStorageLimitMb,
            telegramTempStorageUsedBytes = extras.telegramSlice.tempStorageUsedBytes,
            telegramDeviceFreeBytes = extras.telegramSlice.deviceFreeBytes,
            telegramIsLowStorage = extras.telegramSlice.isLowStorage,
            autoAddPlayedTelegramToList = prefs.autoAddPlayedTelegramToList,
            streamTelegramWifiOnly = prefs.streamTelegramWifiOnly,
            telegramMobileDataBytes = prefs.telegramMobileDataBytes,
            telegramPlayedSongs = filteredTgSongs,
            telegramPlayedVideos = filteredTgVideos,
            telegramPlayedSongsTotalCount = tgPlayed.songs.size,
            telegramPlayedVideosTotalCount = tgPlayed.videos.size,
            telegramPlayedSongsSort = tgPlayed.songsSort,
            telegramPlayedVideosSort = tgPlayed.videosSort,
            telegramPlayedSongsChannelFilter = tgPlayed.songsChannelFilter,
            telegramPlayedVideosChannelFilter = tgPlayed.videosChannelFilter,
            telegramPlayedChannelsSongs = tgSongsChannels,
            telegramPlayedChannelsVideos = tgVideosChannels,
            hasLoadedCache = overlay.cacheLoaded,
            hasCompletedInitialScan = overlay.initialScanDone,
            scrollPositions = prefs.scrollPositions
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LibraryUiState()
        )

    fun onFirstFrameRendered(elapsedMs: Long) {
        if (elapsedMs > 0L && startupTimeMs.value == 0L) {
            startupTimeMs.value = elapsedMs
        }
        if (hasFirstFrameRendered) return
        hasFirstFrameRendered = true
        val access = permissionAccess.value
        val gainedAccess = access.hasAudioAccess || access.hasVideoAccess || access.isPartialVideoAccess
        if (gainedAccess && !hasCompletedInitialScan) {
            refreshLibrarySilently()
        }
    }

    fun onPermissionsUpdated(access: PermissionAccess, deferScanUntilFirstFrame: Boolean = false) {
        val previous = permissionAccess.value
        permissionAccess.value = access
        val gainedAccess = access.hasAudioAccess || access.hasVideoAccess || access.isPartialVideoAccess
        if (!gainedAccess) return
        if (deferScanUntilFirstFrame && !hasFirstFrameRendered) return
        if (!hasCompletedInitialScan || previous != access) {
            refreshLibrarySilently()
        }
    }

    fun refreshLibrary() = triggerLibraryScan(showLoadingIndicator = true)

    fun refreshLibrarySilently() = triggerLibraryScan(showLoadingIndicator = false)

    private fun triggerLibraryScan(showLoadingIndicator: Boolean) {
        val access = permissionAccess.value
        viewModelScope.launch {
            if (!scanMutex.tryLock()) return@launch
            val showUiLoader = showLoadingIndicator ||
                (!hasCompletedInitialScan && rawSongs.value.isEmpty() && rawVideos.value.isEmpty())
            if (showUiLoader) {
                isScanning.value = true
            }
            val scanStartMs = SystemClock.elapsedRealtime()
            var scannedSongs: List<MediaItemModel>? = null
            var scannedVideos: List<MediaItemModel>? = null
            try {
                runCatching {
                    coroutineScope {
                        val audioDeferred = async {
                            if (access.hasAudioAccess) mediaRepository.scanAudioLibrary() else emptyList()
                        }
                        val videoDeferred = async {
                            if (access.hasVideoAccess || access.isPartialVideoAccess) {
                                mediaRepository.scanVideoLibrary()
                            } else emptyList()
                        }
                        val songs = audioDeferred.await()
                        val videos = videoDeferred.await()
                        scannedSongs = songs
                        scannedVideos = videos
                        if (rawSongs.value != songs) rawSongs.value = songs
                        if (rawVideos.value != videos) rawVideos.value = videos
                    }
                }.onSuccess {
                    hasCompletedInitialScan = true
                    hasCompletedInitialScanState.value = true
                    lastScanCompletedAtMs = System.currentTimeMillis()
                    val elapsedMs = (SystemClock.elapsedRealtime() - scanStartMs).coerceAtLeast(0L)
                    lastLibraryLoadMs.value = elapsedMs
                    libraryRefreshCount.value = libraryRefreshCount.value + 1
                    val songCount = scannedSongs?.size ?: 0
                    val videoCount = scannedVideos?.size ?: 0
                    com.example.util.CrashLogManager.logEvent(
                        appContext,
                        "Timing",
                        "MediaStore refresh done in ${elapsedMs}ms (songs=$songCount, videos=$videoCount, uiLoader=$showUiLoader)"
                    )
                    val finalSongs = scannedSongs
                    val finalVideos = scannedVideos
                    if (finalSongs != null && finalVideos != null) {
                        viewModelScope.launch(Dispatchers.IO) {
                            runCatching {
                                if (access.hasAudioAccess) {
                                    mediaRepository.replaceCachedAudioIfChanged(finalSongs)
                                }
                                if (access.hasVideoAccess || access.isPartialVideoAccess) {
                                    mediaRepository.replaceCachedVideoIfChanged(finalVideos)
                                }
                            }
                        }
                    }
                }.onFailure { err ->
                    com.example.util.CrashLogManager.logError(appContext, "LibraryScan", "MediaStore scan failed", err)
                    errorMessage.value = "Failed to scan device media library."
                }
            } finally {
                isScanning.value = false
                scanMutex.unlock()
            }
        }
    }

    fun selectTab(tab: MediaTab) {
        hasUserChangedTab = true
        if (currentTab.value != tab) {
            com.example.util.CrashLogManager.logEvent(
                appContext,
                "Timing",
                "Tab changed: ${currentTab.value.name} -> ${tab.name}"
            )
        }
        currentTab.value = tab
        selectedFolderPath.value = null
        viewModelScope.launch {
            preferencesRepository.setLastSelectedTab(tab)
        }
    }

    fun saveScrollPosition(tabKey: String, index: Int, offset: Int) {
        viewModelScope.launch {
            preferencesRepository.setTabScrollPosition(tabKey, index, offset)
        }
    }

    fun setSearchActive(active: Boolean) {
        isSearchActive.value = active
        if (!active) searchQuery.value = ""
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleFolderView() {
        val tab = currentTab.value
        viewModelScope.launch {
            when (tab) {
                MediaTab.SONGS -> {
                    val next = !uiState.value.folderViewSongs
                    preferencesRepository.setFolderViewSongs(next)
                    if (!next) selectedFolderPath.value = null
                }
                MediaTab.VIDEOS -> {
                    val next = !uiState.value.folderViewVideos
                    preferencesRepository.setFolderViewVideos(next)
                    if (!next) selectedFolderPath.value = null
                }
                else -> Unit
            }
        }
    }

    fun setFolderViewSongs(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFolderViewSongs(enabled)
            if (!enabled && currentTab.value == MediaTab.SONGS) {
                selectedFolderPath.value = null
            }
        }
    }

    fun setFolderViewVideos(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFolderViewVideos(enabled)
            if (!enabled && currentTab.value == MediaTab.VIDEOS) {
                selectedFolderPath.value = null
            }
        }
    }

    fun ensureVolumeBoostMigrated() {
        viewModelScope.launch {
            preferencesRepository.ensureVolumeBoostMigrated()
        }
    }

    fun setVolumeBoostOption(option: VolumeBoostOption) {
        viewModelScope.launch {
            preferencesRepository.setVolumeBoostOption(option)
        }
    }

    fun updatePlayerCustomize(transform: (PlayerCustomizeConfig) -> PlayerCustomizeConfig) {
        viewModelScope.launch {
            val next = transform(uiState.value.playerCustomize)
            preferencesRepository.setPlayerCustomize(next)
        }
    }

    fun resetPlayerCustomize() {
        viewModelScope.launch {
            preferencesRepository.resetPlayerCustomize()
            statusMessage.value = "Now Playing theme reset to default"
        }
    }

    fun dismissBatteryHint() {
        viewModelScope.launch {
            preferencesRepository.setBatteryHintDismissed(true)
        }
    }

    fun setRestoreLastSessionOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRestoreLastSessionOnLaunch(enabled)
        }
    }

    fun selectFolder(folderPath: String?) {
        selectedFolderPath.value = folderPath
    }

    fun setVideoFilter(option: VideoFilterOption) {
        videoFilter.value = option
    }

    fun toggleVideoGridView() {
        viewModelScope.launch {
            preferencesRepository.setVideoGridViewEnabled(!uiState.value.videoGridViewEnabled)
        }
    }

    fun setSort(option: SortOption, order: SortOrder) {
        viewModelScope.launch {
            preferencesRepository.setSort(option, order)
        }
    }

    fun cycleThemeMode() {
        viewModelScope.launch {
            val current = uiState.value.themeMode
            val next = when (current) {
                ThemeMode.DARK -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.SYSTEM
                ThemeMode.SYSTEM -> ThemeMode.DARK
            }
            preferencesRepository.setThemeMode(next)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setVideoDecoderMode(mode: VideoDecoderMode) {
        viewModelScope.launch { preferencesRepository.setVideoDecoderMode(mode) }
    }

    fun setDamagedVideoAction(action: DamagedVideoAction) {
        viewModelScope.launch { preferencesRepository.setDamagedVideoAction(action) }
    }

    fun setAutoPipEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoPipEnabled(enabled) }
    }

    fun setSubtitleSize(size: SubtitleSizeOption) {
        viewModelScope.launch { preferencesRepository.setSubtitleSize(size) }
    }

    fun setDefaultAudioLanguage(langCode: String) {
        viewModelScope.launch { preferencesRepository.setDefaultAudioLanguage(langCode) }
    }

    fun setDefaultSubtitleLanguage(langCode: String) {
        viewModelScope.launch { preferencesRepository.setDefaultSubtitleLanguage(langCode) }
    }

    fun setSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setSeekStepSeconds(seconds) }
    }

    fun setGestureSeekEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGestureSeekEnabled(enabled) }
    }

    fun setGestureBrightnessEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGestureBrightnessEnabled(enabled) }
    }

    fun setGestureVolumeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGestureVolumeEnabled(enabled) }
    }

    fun setGestureDoubleTapEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGestureDoubleTapEnabled(enabled) }
    }

    fun setGesturePinchZoomEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGesturePinchZoomEnabled(enabled) }
    }

    fun setAutoPlayNextEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoPlayNextEnabled(enabled) }
    }

    // Telegram Settings (no eager TDLib init)
    fun saveTelegramCredentials(apiId: String, apiHash: String) {
        val store = telegramCredentialsStore ?: return
        store.saveCredentials(apiId, apiHash)
            .onSuccess {
                telegramClientManagerProvider?.invoke()?.onCredentialsUpdated()
                telegramSessionVersion.value += 1
                statusMessage.value = "Telegram API credentials saved securely"
            }
            .onFailure { err ->
                errorMessage.value = err.message ?: "Invalid api_id or api_hash"
            }
    }

    fun clearTelegramCredentials() {
        val store = telegramCredentialsStore ?: return
        viewModelScope.launch {
            runCatching {
                telegramClientManagerProvider?.invoke()?.logOut()
                telegramRepositoryProvider?.invoke()?.clearAllCacheOnLogout()
            }
            store.clearCredentials()
            preferencesRepository.setTelegramSyncIntervalMinutes(0)
            TelegramSyncWorker.scheduleOrCancel(appContext, 0)
            telegramSessionVersion.value += 1
            statusMessage.value = "Telegram API credentials cleared"
        }
    }

    fun setTelegramSyncIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setTelegramSyncIntervalMinutes(minutes)
            TelegramSyncWorker.scheduleOrCancel(appContext, minutes)
            statusMessage.value = if (minutes > 0) {
                "Telegram background sync set to every $minutes minutes"
            } else {
                "Telegram background sync turned off"
            }
        }
    }

    fun logOutTelegramFromSettings() {
        viewModelScope.launch {
            runCatching {
                telegramClientManagerProvider?.invoke()?.logOut()
                telegramRepositoryProvider?.invoke()?.clearAllCacheOnLogout()
            }.onSuccess {
                preferencesRepository.setTelegramSyncIntervalMinutes(0)
                TelegramSyncWorker.scheduleOrCancel(appContext, 0)
                telegramSessionVersion.value += 1
                statusMessage.value = "Logged out of Telegram"
            }.onFailure { err ->
                errorMessage.value = err.message ?: "Failed to log out of Telegram"
            }
        }
    }

    fun refreshTelegramSessionBadge() {
        telegramSessionVersion.value += 1
    }

    fun refreshTelegramCacheUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val mgr = resolveDownloadManager()
            mgr?.refreshStorageStats()
            mgr?.calculateCacheUsedBytes()
        }
    }

    fun setTelegramTempStorageLimitMb(limitMb: Int) {
        viewModelScope.launch {
            preferencesRepository.setTelegramTempStorageLimitMb(limitMb)
            val mgr = resolveDownloadManager()
            mgr?.refreshStorageStats()
            mgr?.enforceCacheLimit(limitMb)
            val lowStorage = mgr?.isLowStorage?.value == true
            val label = if (limitMb >= 1024) "${limitMb / 1024} GB" else "$limitMb MB"
            statusMessage.value = if (lowStorage && limitMb > 100) {
                "Limit saved ($label); capped at 100 MB while device storage is low"
            } else {
                "Temporary storage limit set to $label"
            }
        }
    }

    fun clearTelegramCache() {
        viewModelScope.launch {
            val mgr = resolveDownloadManager()
            mgr?.clearStreamedCache()
            runCatching {
                val cm = telegramClientManagerProvider?.invoke()
                    ?: (appContext.applicationContext as? PixashApplication)?.telegramClientManager
                if (cm != null && cm.authState.value is com.example.data.telegram.TelegramAuthState.Ready) {
                    cm.optimizeStorage(
                        maxSizeBytes = 20L * 1024L * 1024L,
                        ttlSeconds = 60,
                        immunityDelaySeconds = 0
                    )
                }
            }
            mgr?.refreshStorageStats()
            statusMessage.value = "Temporary Telegram files cleared"
        }
    }

    fun setAutoAddPlayedTelegramToList(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoAddPlayedTelegramToList(enabled)
        }
    }

    fun setStreamTelegramWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setStreamTelegramWifiOnly(enabled)
        }
    }

    fun resetTelegramMobileDataBytes() {
        viewModelScope.launch {
            preferencesRepository.resetTelegramMobileDataBytes()
            statusMessage.value = "Telegram mobile data counter reset"
        }
    }

    fun setTelegramPlayedSort(isVideo: Boolean, option: TelegramPlayedSortOption) {
        if (isVideo) {
            telegramPlayedVideosSort.value = option
        } else {
            telegramPlayedSongsSort.value = option
        }
    }

    fun setTelegramPlayedChannelFilter(isVideo: Boolean, chatId: Long?) {
        if (isVideo) {
            telegramPlayedVideosChannelFilter.value = chatId
        } else {
            telegramPlayedSongsChannelFilter.value = chatId
        }
    }

    fun removeTelegramPlayedItem(messageKey: String) {
        viewModelScope.launch {
            mediaRepository.removeTelegramPlayedItem(messageKey)
            statusMessage.value = "Removed from Telegram list"
        }
    }

    fun clearTelegramPlayedList(isVideo: Boolean) {
        viewModelScope.launch {
            mediaRepository.clearTelegramPlayedList(isVideo)
            if (isVideo) {
                telegramPlayedVideosChannelFilter.value = null
            } else {
                telegramPlayedSongsChannelFilter.value = null
            }
            statusMessage.value = if (isVideo) "Telegram Videos list cleared" else "Telegram Songs list cleared"
        }
    }

    suspend fun resolveTelegramPlayedItem(item: TelegramPlayedItemEntity): TelegramClientManager.ResolvedTelegramMedia {
        val cm = telegramClientManagerProvider?.invoke()
            ?: (appContext.applicationContext as? PixashApplication)?.telegramClientManager
            ?: return TelegramClientManager.ResolvedTelegramMedia.Unavailable("Telegram client unavailable.")
        val res = cm.resolveFreshMessageMedia(
            chatId = item.chatId,
            messageId = item.messageId,
            channelTitleFallback = item.channelTitle
        )
        if (res is TelegramClientManager.ResolvedTelegramMedia.Ready) {
            val repo = telegramRepositoryProvider?.invoke()
                ?: (appContext.applicationContext as? PixashApplication)?.telegramRepository
            runCatching { repo?.upsertResolvedMedia(res.entity) }
        }
        return res
    }

    fun isOnUnmeteredWifi(): Boolean = resolveDownloadManager()?.isOnUnmeteredWifi() == true

    fun isOnMobileOrMeteredNetwork(): Boolean = resolveDownloadManager()?.isOnMobileOrMeteredNetwork() == true

    // Video Queue Operations
    fun playVideoNext(item: MediaItemModel) {
        videoQueueManager.playNext(item)
        statusMessage.value = "Playing next: ${item.title}"
    }

    fun addVideoToQueue(item: MediaItemModel) {
        videoQueueManager.addToQueue(item)
        statusMessage.value = "Added to video queue: ${item.title}"
    }

    fun reorderVideoQueue(fromIndex: Int, toIndex: Int) {
        videoQueueManager.reorder(fromIndex, toIndex)
    }

    fun removeFromVideoQueue(index: Int) {
        videoQueueManager.removeAt(index)
    }

    fun clearVideoQueue() {
        videoQueueManager.clearQueueKeepingCurrent()
    }

    // History
    fun clearAllHistory() {
        viewModelScope.launch {
            mediaRepository.clearAllHistory()
            statusMessage.value = "Playback history cleared"
        }
    }

    // Network Streaming & SMB/FTP/WebDAV
    fun addRecentNetworkStream(url: String) {
        viewModelScope.launch {
            preferencesRepository.addRecentNetworkStream(url)
        }
    }

    fun removeRecentNetworkStream(url: String) {
        viewModelScope.launch {
            preferencesRepository.removeRecentNetworkStream(url)
        }
    }

    fun buildNetworkMediaItem(
        url: String,
        titleHint: String? = null,
        mimeTypeHint: String? = null,
        isVideoHint: Boolean? = null
    ): MediaItemModel {
        val cleanUrl = url.trim()
        val parsed = runCatching { Uri.parse(cleanUrl) }.getOrNull()
        val lastSeg = parsed?.lastPathSegment?.takeIf { it.isNotBlank() } ?: "Network Stream"
        val (inferredVideo, inferredMime) = inferMediaInfoFromFileName(lastSeg)
        val isVideo = isVideoHint ?: inferredVideo
        val mime = mimeTypeHint ?: inferredMime
        val ext = lastSeg.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..5 }
            ?: when {
                cleanUrl.contains(".m3u8", true) -> "HLS"
                cleanUrl.contains(".mpd", true) -> "DASH"
                cleanUrl.startsWith("rtsp://", true) -> "RTSP"
                else -> "STREAM"
            }
        return MediaItemModel(
            id = abs(cleanUrl.hashCode()).toLong().coerceAtLeast(1L),
            uri = cleanUrl,
            title = titleHint?.takeIf { it.isNotBlank() } ?: lastSeg.substringBeforeLast('.').ifBlank { cleanUrl },
            artist = parsed?.host ?: "Network Stream",
            album = parsed?.scheme?.uppercase() ?: "STREAM",
            albumArtUri = null,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            folderName = parsed?.host ?: "Network",
            folderPath = cleanUrl,
            mimeType = mime,
            isVideo = isVideo,
            formatLabel = ext,
            filePath = cleanUrl,
            displayName = lastSeg
        )
    }

    fun buildPlayableItemForNetworkEntry(entry: NetworkEntry, source: NetworkSourceEntity?): MediaItemModel {
        val rawUri = entry.uri
        val playableUri = if (source != null && source.protocol == NetworkProtocol.WEBDAV.name &&
            (source.username.isNotBlank() || source.password.isNotBlank())
        ) {
            localStreamProxyServer.buildHttpAuthProxyUrl(rawUri, source.username, source.password)
        } else {
            rawUri
        }
        return buildNetworkMediaItem(
            url = playableUri,
            titleHint = entry.name.substringBeforeLast('.').ifBlank { entry.name },
            mimeTypeHint = entry.mimeType,
            isVideoHint = entry.isVideo
        ).copy(sizeBytes = entry.sizeBytes, filePath = rawUri)
    }

    fun saveAndBrowseNetworkSource(
        name: String,
        protocol: NetworkProtocol,
        host: String,
        port: Int,
        basePath: String,
        username: String,
        password: String,
        useTls: Boolean
    ) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            networkError.value = "Please enter a valid host or IP address."
            return
        }
        viewModelScope.launch {
            val entity = NetworkSourceEntity(
                name = name.trim().ifBlank { "$cleanHost (${protocol.label})" },
                protocol = protocol.name,
                host = cleanHost,
                port = port.coerceIn(1, 65535),
                basePath = basePath.trim().ifBlank { "/" },
                username = username.trim(),
                password = password,
                useTls = useTls
            )
            val id = mediaRepository.saveNetworkSource(entity)
            browseNetworkSource(entity.copy(id = id), entity.basePath)
        }
    }

    fun deleteNetworkSource(id: Long) {
        viewModelScope.launch {
            mediaRepository.deleteNetworkSource(id)
            if (browsingSource.value?.id == id) {
                closeNetworkSourceBrowser()
            }
        }
    }

    fun browseNetworkSource(source: NetworkSourceEntity, path: String = source.basePath) {
        val cleanPath = "/" + path.trim('/')
        browsingSource.value = source
        browsingPath.value = cleanPath
        networkError.value = null
        networkEntries.value = emptyList()
        viewModelScope.launch {
            isLoadingNetwork.value = true
            NetworkShareBrowser.browse(source, cleanPath)
                .onSuccess { list ->
                    networkEntries.value = list
                    if (list.isEmpty()) {
                        networkError.value = "Folder is empty or contains no supported audio/video files."
                    }
                }
                .onFailure { err ->
                    networkError.value = err.localizedMessage ?: "Failed to connect to ${source.host}"
                }
            isLoadingNetwork.value = false
        }
    }

    fun closeNetworkSourceBrowser() {
        browsingSource.value = null
        networkEntries.value = emptyList()
        networkError.value = null
    }

    fun scanLanHosts() {
        lanScanJob?.cancel()
        discoveredLanHosts.value = emptyList()
        isDiscoveringLan.value = true
        lanScanJob = viewModelScope.launch {
            val seen = linkedMapOf<String, DiscoveredLanHost>()
            val collector = launch {
                LanDiscoveryHelper.discoverServices(appContext).collect { host ->
                    seen["${host.protocol}:${host.host}:${host.port}"] = host
                    discoveredLanHosts.value = seen.values.toList()
                }
            }
            delay(5000L)
            collector.cancel()
            isDiscoveringLan.value = false
        }
    }

    // Cast / DLNA Discovery & Control
    fun refreshCastDevices() {
        viewModelScope.launch {
            isDiscoveringCast.value = true
            castDevices.value = CastHelper.discoverCastDevices(appContext)
            isDiscoveringCast.value = false
        }
    }

    fun castMediaToDevice(device: CastDeviceInfo, item: MediaItemModel?) {
        viewModelScope.launch {
            CastHelper.castMediaToDevice(appContext, device, item, localStreamProxyServer)
                .onSuccess { msg ->
                    activeCastDeviceName.value = device.name
                    statusMessage.value = msg
                }
                .onFailure { err ->
                    errorMessage.value = err.localizedMessage ?: "Failed to cast to ${device.name}"
                }
        }
    }

    fun toggleFavorite(item: MediaItemModel) {
        viewModelScope.launch {
            mediaRepository.toggleFavorite(item)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            runCatching { mediaRepository.createPlaylist(name) }
                .onFailure { errorMessage.value = "Please enter a valid playlist name." }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            mediaRepository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            mediaRepository.deletePlaylist(playlistId)
        }
    }

    fun addItemToPlaylist(playlistId: Long, item: MediaItemModel) {
        viewModelScope.launch {
            mediaRepository.addItemToPlaylist(playlistId, item)
        }
    }

    fun removeItemFromPlaylist(playlistId: Long, mediaUri: String) {
        viewModelScope.launch {
            mediaRepository.removeItemFromPlaylist(playlistId, mediaUri)
        }
    }

    fun observePlaylist(playlistId: Long) = mediaRepository.observePlaylistById(playlistId)

    fun observePlaylistItems(playlistId: Long) = mediaRepository.observePlaylistItems(playlistId)

    suspend fun resolveAndSavePickedMedia(uri: Uri): MediaItemModel? {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") {
            return buildNetworkMediaItem(uri.toString())
        }
        val item = mediaRepository.inspectUri(uri)
        if (item == null) {
            errorMessage.value = "Unsupported or unreadable media file."
            return null
        }
        mediaRepository.savePickedMedia(item)
        return item
    }

    suspend fun verifyReadable(uri: String): Boolean {
        val ok = mediaRepository.isMediaReadable(uri)
        if (!ok) {
            errorMessage.value = "This media file is no longer available on your device."
        }
        return ok
    }

    fun findMediaByUri(uri: String): MediaItemModel? {
        return uiState.value.songs.firstOrNull { it.uri == uri }
            ?: uiState.value.videos.firstOrNull { it.uri == uri }
            ?: rawSongs.value.firstOrNull { it.uri == uri }
            ?: rawVideos.value.firstOrNull { it.uri == uri }
    }

    fun showError(message: String) {
        errorMessage.value = message
    }

    fun clearError() {
        errorMessage.value = null
    }

    fun showStatus(message: String) {
        statusMessage.value = message
    }

    fun clearStatus() {
        statusMessage.value = null
    }

    fun clearPendingSystemAction() {
        pendingSystemAction.value = null
    }

    suspend fun loadMediaDetails(item: MediaItemModel): MediaDetailsInfo =
        mediaRepository.extractDetails(item)

    fun buildShareIntent(item: MediaItemModel): Intent? =
        mediaRepository.buildShareIntent(item)

    fun buildMultiShareIntent(items: List<MediaItemModel>): Intent? =
        mediaRepository.buildMultiShareIntent(items)

    suspend fun extractVideoFramePreview(mediaUri: String, positionMs: Long): Bitmap? =
        mediaRepository.extractVideoFramePreview(mediaUri, positionMs)

    fun saveVideoFrameThumbnail(
        item: MediaItemModel,
        positionMs: Long,
        onUpdatedItem: (MediaItemModel) -> Unit = {}
    ) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            mediaRepository.saveVideoFrameThumbnail(item, positionMs)
                .onSuccess { artUri ->
                    com.example.ui.components.VideoThumbCache.invalidateUri(artUri)
                    com.example.ui.components.VideoThumbCache.invalidateUri(item.uri)
                    onUpdatedItem(item.copy(albumArtUri = artUri))
                    refreshLibrarySilently()
                    statusMessage.value = "Video thumbnail updated"
                }
                .onFailure { err ->
                    errorMessage.value = "Failed to save frame thumbnail: ${err.localizedMessage ?: "error"}"
                }
            isProcessingEdit.value = false
        }
    }

    fun renameFolderDisplayName(folder: FolderGroup, newName: String) {
        viewModelScope.launch {
            mediaRepository.renameFolderDisplayName(folder.path, newName)
            statusMessage.value = if (newName.isBlank()) {
                "Folder display name reset"
            } else {
                "Folder renamed to \"${newName.trim()}\""
            }
        }
    }

    fun hideFolder(folder: FolderGroup) {
        viewModelScope.launch {
            mediaRepository.hideFolder(folder.path, folder.name)
            if (selectedFolderPath.value == folder.path) {
                selectedFolderPath.value = null
            }
            statusMessage.value = "Hidden \"${folder.name}\" from library"
        }
    }

    fun unhideFolder(folderPath: String) {
        viewModelScope.launch {
            mediaRepository.unhideFolder(folderPath)
            statusMessage.value = "Folder restored to library"
        }
    }

    fun saveTrackMetadata(
        item: MediaItemModel,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: Int,
        onUpdatedItem: (MediaItemModel) -> Unit = {}
    ) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            runCatching {
                mediaRepository.saveTrackMetadata(item, title, artist, album, genre, year)
                onUpdatedItem(
                    item.copy(
                        title = title.trim().ifBlank { item.title },
                        artist = artist.trim().ifBlank { item.artist },
                        album = album.trim().ifBlank { item.album },
                        genre = genre.trim(),
                        year = year
                    )
                )
                refreshLibrarySilently()
                statusMessage.value = "Updated track info for \"${title.trim().ifBlank { item.title }}\""
            }.onFailure {
                errorMessage.value = "Could not save track info."
            }
            isProcessingEdit.value = false
        }
    }

    fun renameMedia(item: MediaItemModel, newName: String) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            when (val res = mediaRepository.renameMediaFile(item, newName)) {
                is MediaActionResult.Success -> {
                    val targetUri = res.updatedUri ?: item.uri
                    mediaRepository.saveRenamedOverride(targetUri, newName.trim())
                    refreshLibrarySilently()
                    statusMessage.value = res.message
                }
                is MediaActionResult.NeedsIntentSender -> {
                    pendingSystemAction.value = PendingSystemAction.RenameIntentSender(
                        intentSender = res.intentSender,
                        item = item,
                        requestedName = newName
                    )
                }
                is MediaActionResult.Failure -> errorMessage.value = res.message
                MediaActionResult.NeedsWriteSettingsPermission -> Unit
            }
            isProcessingEdit.value = false
        }
    }

    fun saveCustomArtwork(
        item: MediaItemModel,
        sourceImageUri: Uri,
        zoom: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        onUpdatedItem: (MediaItemModel) -> Unit = {}
    ) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            val aspect = if (item.isVideo) 16f / 9f else 1f
            mediaRepository.saveCustomArtwork(item, sourceImageUri, zoom, offsetXFraction, offsetYFraction, aspect)
                .onSuccess { artUri ->
                    com.example.ui.components.VideoThumbCache.invalidateUri(artUri)
                    com.example.ui.components.VideoThumbCache.invalidateUri(item.uri)
                    onUpdatedItem(item.copy(albumArtUri = artUri))
                    refreshLibrarySilently()
                    statusMessage.value = if (item.isVideo) "Video thumbnail updated" else "Album art updated"
                }
                .onFailure { err ->
                    errorMessage.value = "Failed to save thumbnail: ${err.localizedMessage ?: "error"}"
                }
            isProcessingEdit.value = false
        }
    }

    fun trimAudio(item: MediaItemModel, startMs: Long, endMs: Long, outputName: String) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            when (val res = mediaRepository.trimAudioFile(item, startMs, endMs, outputName)) {
                is MediaActionResult.Success -> {
                    refreshLibrarySilently()
                    statusMessage.value = res.message
                }
                is MediaActionResult.Failure -> errorMessage.value = res.message
                else -> Unit
            }
            isProcessingEdit.value = false
        }
    }

    fun setAsRingtone(item: MediaItemModel) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            when (val res = mediaRepository.setAsRingtone(item)) {
                is MediaActionResult.Success -> statusMessage.value = res.message
                MediaActionResult.NeedsWriteSettingsPermission -> {
                    pendingSystemAction.value = PendingSystemAction.WriteSettingsForRingtone(item)
                }
                is MediaActionResult.Failure -> errorMessage.value = res.message
                else -> Unit
            }
            isProcessingEdit.value = false
        }
    }

    fun deleteMedia(item: MediaItemModel, onRemovedFromQueue: (String) -> Unit = {}) {
        viewModelScope.launch {
            isProcessingEdit.value = true
            when (val res = mediaRepository.deleteMediaItem(item)) {
                is MediaActionResult.Success -> {
                    mediaRepository.cleanupRemovedMedia(item.uri)
                    videoQueueManager.removeByUri(item.uri)
                    onRemovedFromQueue(item.uri)
                    refreshLibrarySilently()
                    statusMessage.value = res.message
                }
                is MediaActionResult.NeedsIntentSender -> {
                    pendingSystemAction.value = PendingSystemAction.DeleteIntentSender(res.intentSender, item)
                }
                is MediaActionResult.Failure -> errorMessage.value = res.message
                else -> Unit
            }
            isProcessingEdit.value = false
        }
    }

    fun deleteMediaBatch(
        items: List<MediaItemModel>,
        summaryLabel: String,
        onRemovedFromQueue: (String) -> Unit = {}
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            isProcessingEdit.value = true
            when (val res = mediaRepository.deleteMediaItemsBatch(items)) {
                is BatchDeleteResult.Success -> {
                    res.deletedUris.forEach { uri ->
                        mediaRepository.cleanupRemovedMedia(uri)
                        videoQueueManager.removeByUri(uri)
                        onRemovedFromQueue(uri)
                    }
                    refreshLibrarySilently()
                    statusMessage.value = if (summaryLabel.isNotBlank()) summaryLabel else res.message
                }
                is BatchDeleteResult.NeedsIntentSender -> {
                    res.fileDeletedUris.forEach { uri ->
                        mediaRepository.cleanupRemovedMedia(uri)
                        videoQueueManager.removeByUri(uri)
                        onRemovedFromQueue(uri)
                    }
                    pendingSystemAction.value = PendingSystemAction.BatchDeleteIntentSender(
                        intentSender = res.intentSender,
                        items = res.targetItems,
                        fileDeletedUris = res.fileDeletedUris,
                        summaryLabel = summaryLabel
                    )
                }
                is BatchDeleteResult.Failure -> errorMessage.value = res.message
            }
            isProcessingEdit.value = false
        }
    }

    fun deleteFolderWithAllMedia(
        folder: FolderGroup,
        onRemovedFromQueue: (String) -> Unit = {}
    ) {
        val allItems = (rawSongs.value + rawVideos.value).distinctBy { it.uri }
        val folderItems = allItems.filter {
            it.folderPath == folder.path && it.isVideo == folder.isVideoFolder
        }
        if (folderItems.isEmpty()) {
            errorMessage.value = "No files found inside ${folder.name}."
            return
        }
        deleteMediaBatch(
            items = folderItems,
            summaryLabel = "Deleted ${folderItems.size} file(s) from ${folder.name}",
            onRemovedFromQueue = onRemovedFromQueue
        )
    }

    fun handleIntentSenderResult(
        action: PendingSystemAction,
        approved: Boolean,
        onRemovedFromQueue: (String) -> Unit = {}
    ) {
        pendingSystemAction.value = null
        if (!approved) {
            errorMessage.value = "Permission cancelled."
            return
        }
        viewModelScope.launch {
            when (action) {
                is PendingSystemAction.DeleteIntentSender -> {
                    if (android.os.Build.VERSION.SDK_INT == android.os.Build.VERSION_CODES.Q) {
                        mediaRepository.deleteMediaItem(action.item)
                    }
                    mediaRepository.cleanupRemovedMedia(action.item.uri)
                    videoQueueManager.removeByUri(action.item.uri)
                    onRemovedFromQueue(action.item.uri)
                    refreshLibrarySilently()
                    statusMessage.value = "Deleted \"${action.item.title}\""
                }
                is PendingSystemAction.BatchDeleteIntentSender -> {
                    isProcessingEdit.value = true
                    if (android.os.Build.VERSION.SDK_INT == android.os.Build.VERSION_CODES.Q) {
                        action.items.forEach { item ->
                            runCatching { mediaRepository.deleteMediaItem(item) }
                        }
                    }
                    action.items.forEach { item ->
                        mediaRepository.cleanupRemovedMedia(item.uri)
                        videoQueueManager.removeByUri(item.uri)
                        onRemovedFromQueue(item.uri)
                    }
                    if (selectedFolderPath.value != null &&
                        action.items.any { it.folderPath == selectedFolderPath.value }
                    ) {
                        selectedFolderPath.value = null
                    }
                    refreshLibrarySilently()
                    isProcessingEdit.value = false
                    statusMessage.value = action.summaryLabel.ifBlank {
                        "Deleted ${action.items.size + action.fileDeletedUris.size} item(s)"
                    }
                }
                is PendingSystemAction.RenameIntentSender -> {
                    renameMedia(action.item, action.requestedName)
                }
                is PendingSystemAction.WriteSettingsForRingtone -> {
                    setAsRingtone(action.item)
                }
            }
        }
    }

    private fun applyMetadataOverride(
        item: MediaItemModel,
        override: TrackMetadataEntity?
    ): MediaItemModel {
        if (override == null) return item
        return item.copy(
            title = override.title?.takeIf { it.isNotBlank() } ?: item.title,
            artist = override.artist?.takeIf { it.isNotBlank() } ?: item.artist,
            album = override.album?.takeIf { it.isNotBlank() } ?: item.album,
            genre = override.genre ?: item.genre,
            year = override.year?.takeIf { it > 0 } ?: item.year,
            albumArtUri = override.customArtUri ?: item.albumArtUri,
            displayName = override.customDisplayName ?: item.displayName
        )
    }

    private fun applyVideoFilterAndSort(
        items: List<MediaItemModel>,
        query: String,
        folderPath: String?,
        videoFilter: VideoFilterOption,
        historyMap: Map<String, PlaybackHistoryEntity>,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): List<MediaItemModel> {
        val nowSec = System.currentTimeMillis() / 1000L
        val weekAgo = nowSec - (7L * 24L * 3600L)
        val filtered = items.filter { item ->
            val hist = historyMap[item.uri]
            val posMs = hist?.lastPositionMs ?: 0L
            when (videoFilter) {
                VideoFilterOption.ALL -> true
                VideoFilterOption.NEW -> posMs <= 2000L && item.dateAddedSec >= weekAgo
                VideoFilterOption.UNWATCHED -> posMs <= 2000L
                VideoFilterOption.IN_PROGRESS -> posMs > 2000L && (item.durationMs <= 0L || posMs < item.durationMs - 4000L)
                VideoFilterOption.HD_PLUS -> maxOf(item.width, item.height) >= 1280
            }
        }
        return applyFilterAndSort(filtered, query, folderPath, sortOption, sortOrder)
    }

    private fun applyFilterAndSort(
        items: List<MediaItemModel>,
        query: String,
        folderPath: String?,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): List<MediaItemModel> {
        val filtered = items.filter { item ->
            val matchesFolder = folderPath == null || item.folderPath == folderPath
            val matchesQuery = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.artist.contains(query, ignoreCase = true) ||
                item.album.contains(query, ignoreCase = true) ||
                item.folderName.contains(query, ignoreCase = true)
            matchesFolder && matchesQuery
        }

        val comparator: Comparator<MediaItemModel> = when (sortOption) {
            SortOption.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortOption.DATE -> compareBy { it.dateAddedSec }
            SortOption.DURATION -> compareBy { it.durationMs }
            SortOption.SIZE -> compareBy { it.sizeBytes }
        }

        return if (sortOrder == SortOrder.ASC) {
            filtered.sortedWith(comparator)
        } else {
            filtered.sortedWith(comparator.reversed())
        }
    }

    private fun groupByFolder(
        items: List<MediaItemModel>,
        isVideo: Boolean,
        folderPrefs: Map<String, FolderPreferencesEntity>
    ): List<FolderGroup> {
        return items.groupBy { it.folderPath }
            .map { (path, groupItems) ->
                val first = groupItems.first()
                val customName = folderPrefs[path]?.customDisplayName?.takeIf { it.isNotBlank() }
                FolderGroup(
                    name = customName ?: first.folderName,
                    path = path,
                    itemCount = groupItems.size,
                    totalDurationMs = groupItems.sumOf { it.durationMs },
                    sampleArtUri = groupItems.firstOrNull { it.albumArtUri != null }?.albumArtUri,
                    isVideoFolder = isVideo,
                    totalSizeBytes = groupItems.sumOf { it.sizeBytes },
                    rawFolderName = first.folderName
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private data class FilterParams(
        val tab: MediaTab,
        val query: String,
        val searchActive: Boolean,
        val folderView: Boolean,
        val selectedFolder: String?,
        val videoFilter: VideoFilterOption,
        val prefs: UserPreferences
    )

    private data class StaticLibraryData(
        val songs: List<MediaItemModel>,
        val videos: List<MediaItemModel>,
        val favorites: List<MediaItemModel>,
        val favoriteUris: Set<String>,
        val playlists: List<PlaylistSummary>,
        val metadataMap: Map<String, TrackMetadataEntity>,
        val folderPrefs: Map<String, FolderPreferencesEntity>,
        val hiddenFolders: List<FolderPreferencesEntity>,
        val songFolders: List<FolderGroup>,
        val videoFolders: List<FolderGroup>,
        val hiddenUris: Set<String>
    )

    companion object {
        const val OBSERVER_DEBOUNCE_MS = 5000L
        const val OBSERVER_COOLDOWN_MS = 5000L
    }

    class Factory(
        private val appContext: Context,
        private val mediaRepository: MediaRepository,
        private val preferencesRepository: PreferencesRepository,
        private val videoQueueManager: VideoQueueManager,
        private val localStreamProxyServer: LocalStreamProxyServer,
        private val telegramCredentialsStore: TelegramCredentialsStore? = null,
        private val telegramClientManagerProvider: (() -> TelegramClientManager)? = null,
        private val telegramRepositoryProvider: (() -> TelegramRepository)? = null,
        private val telegramDownloadManagerProvider: (() -> TelegramDownloadManager)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                appContext = appContext,
                mediaRepository = mediaRepository,
                preferencesRepository = preferencesRepository,
                videoQueueManager = videoQueueManager,
                localStreamProxyServer = localStreamProxyServer,
                telegramCredentialsStore = telegramCredentialsStore,
                telegramClientManagerProvider = telegramClientManagerProvider,
                telegramRepositoryProvider = telegramRepositoryProvider,
                telegramDownloadManagerProvider = telegramDownloadManagerProvider
            ) as T
        }
    }
}

fun shouldSkipObserverRescan(
    nowMs: Long,
    lastScanCompletedAtMs: Long,
    isScanning: Boolean,
    minCooldownMs: Long = LibraryViewModel.OBSERVER_COOLDOWN_MS,
    isVideoPlaying: Boolean = false
): Boolean {
    if (isScanning || isVideoPlaying) return true
    if (lastScanCompletedAtMs <= 0L) return false
    return (nowMs - lastScanCompletedAtMs) < minCooldownMs
}

fun resolveFolderViewForTab(
    tab: MediaTab,
    folderViewSongs: Boolean,
    folderViewVideos: Boolean
): Boolean = when (tab) {
    MediaTab.SONGS -> folderViewSongs
    MediaTab.VIDEOS -> folderViewVideos
    else -> false
}

fun shouldShowEmptyLibraryState(
    isEmpty: Boolean,
    isPermissionDenied: Boolean,
    isScanning: Boolean,
    hasLoadedCache: Boolean,
    hasCompletedInitialScan: Boolean
): Boolean {
    if (!isEmpty || isPermissionDenied || isScanning || !hasLoadedCache) return false
    return hasCompletedInitialScan
}

fun findMatchingVideoForAudio(
    audioItem: MediaItemModel?,
    videos: List<MediaItemModel>
): MediaItemModel? {
    if (audioItem == null || videos.isEmpty()) return null
    if (audioItem.isVideo) {
        return videos.firstOrNull { it.uri == audioItem.uri } ?: audioItem
    }
    val cleanTitle = audioItem.title.trim()
    val exactUri = videos.firstOrNull { it.uri == audioItem.uri }
    if (exactUri != null) return exactUri
    if (cleanTitle.isBlank()) return null
    val baseAudioName = cleanTitle.substringBeforeLast(" (").substringBeforeLast(" [").trim()
    return videos.firstOrNull { vid ->
        val vidTitle = vid.title.trim()
        val baseVidName = vidTitle.substringBeforeLast(" (").substringBeforeLast(" [").trim()
        vidTitle.equals(cleanTitle, ignoreCase = true) ||
            (baseAudioName.length >= 3 && baseVidName.equals(baseAudioName, ignoreCase = true))
    }
}
