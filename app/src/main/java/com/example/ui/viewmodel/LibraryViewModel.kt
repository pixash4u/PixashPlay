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
import com.example.PixashApplication
import com.example.data.local.FolderPreferencesEntity
import com.example.vault.VaultAutoLockOption
import com.example.vault.isPathInPrivateRules
import com.example.vault.normalizeVaultFolderPath
import com.example.data.local.NetworkSourceEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.PlaylistSummary
import com.example.data.local.TmdbCacheEntity
import com.example.data.local.TrackMetadataEntity
import com.example.data.local.VideoMetadataEntity
import com.example.data.model.AppMode
import com.example.data.model.AudioLibraryChip
import com.example.data.model.AudioNavTab
import com.example.data.model.CastDeviceInfo
import com.example.data.model.DamagedVideoAction
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaTab
import com.example.data.model.NetworkEntry
import com.example.data.model.NetworkProtocol
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.SongsChip
import com.example.data.model.SongsCollectionsData
import com.example.data.model.SongsHomeRowType
import com.example.data.model.SortOption
import com.example.data.model.SortOrder
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.TabScrollPosition
import com.example.data.model.ThemeMode
import com.example.data.model.TmdbSearchResult
import com.example.data.model.VideoCardShape
import com.example.data.model.VideoClassification
import com.example.data.model.VideoClassificationThresholds
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoEffectsConfig
import com.example.data.model.VideoEnrichedItem
import com.example.data.model.VideoFilterOption
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoItemTitleOverride
import com.example.data.model.VideoMiniPlayerStyle
import com.example.data.model.VideoNavTab
import com.example.data.model.VideoPlayerControlsMode
import com.example.data.model.VideoStartMode
import com.example.data.model.VideoThumbnailPositionOption
import com.example.data.model.VideoTitleDisplayMode
import com.example.data.model.VideoViewMode
import com.example.data.model.VideosChip
import com.example.data.model.VideosCollectionsData
import com.example.data.model.VolumeBoostOption
import com.example.data.model.defaultVideoCardShapesMap
import com.example.data.model.defaultVideoCardsPerRowMap
import com.example.data.model.defaultVideoViewModesMap
import com.example.data.model.extractFileNameWithoutExtension
import com.example.data.model.normalizeSongsHomeRowOrder
import com.example.data.model.videosChipForNavTab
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
import com.example.data.repository.decodeAudioQueueJson
import com.example.data.video.TmdbRepository
import com.example.data.video.VideoCollectionsBuilder
import com.example.data.video.VideoTimelineThumbnailer
import com.example.data.video.VideoTrackScanner
import com.example.playback.CastHelper
import com.example.playback.PlaybackContentionGuard
import com.example.playback.VideoQueueManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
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
    val hasLoadedCache: Boolean = false,
    val hasCompletedInitialScan: Boolean = false,
    val scrollPositions: Map<String, TabScrollPosition> = emptyMap(),
    val listeningHistoryEnabled: Boolean = true,
    val songsChip: SongsChip = SongsChip.HOME,
    val songsHomeRowOrder: List<SongsHomeRowType> = SongsHomeRowType.entries,
    val hiddenSongsHomeRows: Set<SongsHomeRowType> = emptySet(),
    val topTracksMinPlays: Int = 2,
    val songsCollections: SongsCollectionsData = SongsCollectionsData(),
    val videosChip: VideosChip = VideosChip.HOME,
    val videoViewModes: Map<VideosChip, VideoViewMode> = defaultVideoViewModesMap(),
    val videoCardShapes: Map<VideosChip, VideoCardShape> = defaultVideoCardShapesMap(),
    val videoCardsPerRow: Map<VideosChip, Int> = defaultVideoCardsPerRowMap(),
    val videoTitleDisplayMode: VideoTitleDisplayMode = VideoTitleDisplayMode.FILE_NAME,
    val videoThumbnailPosition: VideoThumbnailPositionOption = VideoThumbnailPositionOption.AUTO,
    val videoClassificationThresholds: VideoClassificationThresholds = VideoClassificationThresholds(),
    val fetchTmdbPosters: Boolean = true,
    val tmdbWifiOnly: Boolean = true,
    val hasTmdbApiKey: Boolean = false,
    val isSyncingTmdb: Boolean = false,
    val videosCollections: VideosCollectionsData = VideosCollectionsData(),
    val appMode: AppMode = AppMode.AUDIO,
    val audioNavTab: AudioNavTab = AudioNavTab.HOME,
    val audioLibraryChip: AudioLibraryChip = AudioLibraryChip.ALBUMS,
    val videoNavTab: VideoNavTab = VideoNavTab.HOME,
    val audioSearchQuery: String = "",
    val isAudioSearchActive: Boolean = false,
    val videoSearchQuery: String = "",
    val isVideoSearchActive: Boolean = false,
    val audioSearchHistory: List<String> = emptyList(),
    val videoSearchHistory: List<String> = emptyList(),
    val audioFavorites: List<MediaItemModel> = emptyList(),
    val watchLaterUris: Set<String> = emptySet(),
    val watchLaterVideos: List<VideoEnrichedItem> = emptyList(),
    val videoQualityFilter: String? = null,
    val videoLanguageFilter: String? = null,
    val videoPlayerControlsMode: VideoPlayerControlsMode = VideoPlayerControlsMode.MINIMAL,
    val defaultVideoEffectsPreset: VideoFilterPreset = VideoFilterPreset.NORMAL,
    val videoEffectsApplyGlobally: Boolean = false,
    val gestureHoldSpeedEnabled: Boolean = true,
    val holdToSpeedValue: Float = 2.0f,
    val gestureHoldSlideSpeedEnabled: Boolean = true,
    val holdMuteAbove4x: Boolean = true,
    val videoStartMode: VideoStartMode = VideoStartMode.PORTRAIT,
    val backMinimizesVideoToMiniPlayer: Boolean = true,
    val videoMiniPlayerStyle: VideoMiniPlayerStyle = VideoMiniPlayerStyle.FLOATING,
    val playVideoAudioInBackground: Boolean = false,
    val hidePrivateFolder: Boolean = false,
    val allowScreenshotsInPrivate: Boolean = false,
    val vaultAutoLock: VaultAutoLockOption = VaultAutoLockOption.IMMEDIATELY,
    val fetchLyricsOnline: Boolean = false,
    val lyricsTextSize: com.example.data.model.LyricsTextSize = com.example.data.model.LyricsTextSize.MEDIUM,
    val notInterestedUris: Set<String> = emptySet()
)

@OptIn(FlowPreview::class)
class LibraryViewModel(
    private val appContext: Context,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val videoQueueManager: VideoQueueManager,
    private val localStreamProxyServer: LocalStreamProxyServer,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val videoTimelineThumbnailer: VideoTimelineThumbnailer? = null,
    private val tmdbRepository: TmdbRepository? = null,
    private val videoTrackScanner: VideoTrackScanner? = null
) : ViewModel() {

    private val rawSongs = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val rawVideos = MutableStateFlow<List<MediaItemModel>>(emptyList())
    private val currentTab = MutableStateFlow(MediaTab.SONGS)
    private val appMode = MutableStateFlow(AppMode.AUDIO)
    private val audioNavTab = MutableStateFlow(AudioNavTab.HOME)
    private val audioLibraryChip = MutableStateFlow(AudioLibraryChip.ALBUMS)
    private val videoNavTab = MutableStateFlow(VideoNavTab.HOME)
    private val audioSearchQuery = MutableStateFlow("")
    private val isAudioSearchActive = MutableStateFlow(false)
    private val videoSearchQuery = MutableStateFlow("")
    private val isVideoSearchActive = MutableStateFlow(false)
    private val selectedFolderPath = MutableStateFlow<String?>(null)
    private val videoFilter = MutableStateFlow(VideoFilterOption.ALL)
    private val videoQualityFilter = MutableStateFlow<String?>(null)
    private val videoLanguageFilter = MutableStateFlow<String?>(null)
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
    private val hasLoadedCache = MutableStateFlow(false)
    private val hasCompletedInitialScanState = MutableStateFlow(false)
    private val rebuildCollectionsTrigger = MutableStateFlow(0)
    private val isSyncingTmdb = MutableStateFlow(false)
    private val scanMutex = Mutex()
    private var tmdbSyncJob: Job? = null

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

    @Volatile
    private var hasUserChangedMode: Boolean = false

    @Volatile
    private var hasUserChangedAudioTab: Boolean = false

    @Volatile
    private var hasUserChangedAudioChip: Boolean = false

    @Volatile
    private var hasUserChangedVideoTab: Boolean = false

    private data class ModeSearchState(
        val mode: AppMode,
        val audioNav: AudioNavTab,
        val audioChip: AudioLibraryChip,
        val videoNav: VideoNavTab,
        val audioQuery: String,
        val audioSearchActive: Boolean,
        val videoQuery: String,
        val videoSearchActive: Boolean
    )

    private val modeNavFlow = combine(
        appMode,
        audioNavTab,
        audioLibraryChip,
        videoNavTab
    ) { mode, aNav, aChip, vNav ->
        listOf(mode, aNav, aChip, vNav)
    }

    private val modeSearchTextFlow = combine(
        audioSearchQuery,
        isAudioSearchActive,
        videoSearchQuery,
        isVideoSearchActive
    ) { aQ, aOn, vQ, vOn ->
        listOf(aQ, aOn, vQ, vOn)
    }

    private val modeSearchFlow = combine(
        modeNavFlow,
        modeSearchTextFlow
    ) { navVals, searchVals ->
        ModeSearchState(
            mode = navVals[0] as AppMode,
            audioNav = navVals[1] as AudioNavTab,
            audioChip = navVals[2] as AudioLibraryChip,
            videoNav = navVals[3] as VideoNavTab,
            audioQuery = searchVals[0] as String,
            audioSearchActive = searchVals[1] as Boolean,
            videoQuery = searchVals[2] as String,
            videoSearchActive = searchVals[3] as Boolean
        )
    }

    private val combinedVideoFiltersFlow = combine(
        videoFilter,
        videoQualityFilter,
        videoLanguageFilter
    ) { vFilter, vQuality, vLang ->
        Triple(vFilter, vQuality, vLang)
    }

    private val filterAndSortFlow = combine(
        currentTab,
        modeSearchFlow,
        selectedFolderPath,
        combinedVideoFiltersFlow,
        preferencesRepository.preferencesFlow
    ) { tab, modeSearch, selectedFolder, vFilters, prefs ->
        FilterParams(
            tab = tab,
            modeSearch = modeSearch,
            folderView = resolveFolderViewForTab(
                tab = tab,
                folderViewSongs = prefs.folderViewSongs,
                folderViewVideos = prefs.folderViewVideos
            ),
            selectedFolder = selectedFolder,
            videoFilter = vFilters.first,
            videoQualityFilter = vFilters.second,
            videoLanguageFilter = vFilters.third,
            prefs = prefs
        )
    }

    private val folderPrefsFlow = mediaRepository.observeAllFolderPreferences()

    private val privateExclusionFlow: Flow<Pair<Set<String>, Set<String>>> = run {
        val vault = (appContext as? PixashApplication)?.privateVaultManager
        if (vault != null) {
            combine(vault.privateUrisFlow, vault.privateFolderRulePathsFlow) { uris, paths ->
                uris to paths
            }
        } else {
            kotlinx.coroutines.flow.flowOf(emptySet<String>() to emptySet())
        }
    }

    private val staticLibraryFlow = combine(
        rawSongs,
        rawVideos,
        mediaRepository.observePickedMedia(),
        mediaRepository.observeFavorites(),
        mediaRepository.observeFavoriteUris(),
        mediaRepository.observePlaylists(),
        mediaRepository.observeAllTrackMetadata(),
        folderPrefsFlow,
        privateExclusionFlow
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
        val rawFavUris = values[4] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val metadataMap = values[6] as Map<String, TrackMetadataEntity>
        @Suppress("UNCHECKED_CAST")
        val folderPrefs = values[7] as Map<String, FolderPreferencesEntity>
        @Suppress("UNCHECKED_CAST")
        val privatePair = values[8] as Pair<Set<String>, Set<String>>
        val privateUris = privatePair.first
        val privateRulePaths = privatePair.second

        val hiddenPaths = folderPrefs.values.filter { it.isHidden }.map { it.folderPath }.toSet()

        val pickedAudio = picked.filter { !it.isVideo }
        val pickedVideo = picked.filter { it.isVideo }

        val allSongs = (scannedSongs + pickedAudio).distinctBy { it.uri }
        val allVideos = (scannedVideos + pickedVideo).distinctBy { it.uri }
        val isExcludedItem: (MediaItemModel) -> Boolean = { item ->
            item.folderPath in hiddenPaths ||
                item.uri in privateUris ||
                isPathInPrivateRules(item.folderPath, privateRulePaths)
        }
        val hiddenUris = buildSet {
            addAll(privateUris)
            (allSongs + allVideos).forEach { item ->
                if (isExcludedItem(item)) add(item.uri)
            }
        }

        val visibleSongs = allSongs
            .filterNot(isExcludedItem)
            .map { applyMetadataOverride(it, metadataMap[it.uri]) }
        val visibleVideos = allVideos
            .filterNot(isExcludedItem)
            .map { applyMetadataOverride(it, metadataMap[it.uri]) }
        val mergedFavorites = rawFavs
            .filterNot { it.uri in hiddenUris || isPathInPrivateRules(it.folderPath, privateRulePaths) }
            .map { fav ->
                val live = visibleSongs.firstOrNull { it.uri == fav.uri }
                    ?: visibleVideos.firstOrNull { it.uri == fav.uri }
                live ?: applyMetadataOverride(fav, metadataMap[fav.uri])
            }
        val visibleFavoriteUris = rawFavUris.filterNot { it in hiddenUris }.toSet()

        @Suppress("UNCHECKED_CAST")
        StaticLibraryData(
            songs = visibleSongs,
            videos = visibleVideos,
            favorites = mergedFavorites,
            favoriteUris = visibleFavoriteUris,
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

    private data class LibraryExtras(
        val queueState: com.example.playback.VideoQueueState,
        val netSlice: NetworkUiSlice,
        val castSlice: CastUiSlice,
        val allHistory: List<PlaybackHistoryEntity>,
        val continueWatching: List<PlaybackHistoryEntity>
    )

    private val combinedExtrasFlow = combine(
        videoQueueManager.state,
        networkUiFlow,
        castUiFlow,
        mediaRepository.observeAllHistory(),
        mediaRepository.observeContinueWatchingVideos()
    ) { queueState, netSlice, castSlice, allHistory, continueWatching ->
        LibraryExtras(
            queueState = queueState,
            netSlice = netSlice,
            castSlice = castSlice,
            allHistory = allHistory,
            continueWatching = continueWatching
        )
    }.distinctUntilChanged()

    private val savedContinueQueueFlow = combine(
        mediaRepository.observeSavedAudioSession(),
        privateExclusionFlow
    ) { session, privatePair ->
        val privateUris = privatePair.first
        val privateRules = privatePair.second
        if (session == null || session.queueJson.isBlank()) {
            emptyList()
        } else {
            val queue = decodeAudioQueueJson(session.queueJson)
                .filterNot { it.uri in privateUris || isPathInPrivateRules(it.folderPath, privateRules) }
            if (queue.isEmpty()) {
                emptyList()
            } else {
                val idx = session.currentIndex.coerceIn(0, queue.lastIndex)
                queue.subList(idx, queue.size) + queue.subList(0, idx)
            }
        }
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()

    private data class SongsCollectionPrefsBundle(
        val rowOrder: List<SongsHomeRowType>,
        val hiddenRows: Set<SongsHomeRowType>,
        val minPlays: Int,
        val notInterestedUris: Set<String>
    )

    private val songsCollectionPrefsFlow = preferencesRepository.preferencesFlow
        .map {
            SongsCollectionPrefsBundle(
                rowOrder = it.songsHomeRowOrder,
                hiddenRows = it.hiddenSongsHomeRows,
                minPlays = it.topTracksMinPlays,
                notInterestedUris = it.notInterestedUris
            )
        }
        .distinctUntilChanged()

    private val songsCollectionsFlow = combine(
        staticLibraryFlow,
        mediaRepository.observeSongPlayStats(),
        mediaRepository.observeAllSongPlayEvents(),
        mediaRepository.observeAllHistory(),
        savedContinueQueueFlow,
        songsCollectionPrefsFlow,
        rebuildCollectionsTrigger
    ) { vals ->
        val data = vals[0] as StaticLibraryData
        @Suppress("UNCHECKED_CAST")
        val stats = vals[1] as List<com.example.data.local.SongPlayStatsEntity>
        @Suppress("UNCHECKED_CAST")
        val events = vals[2] as List<com.example.data.local.SongPlayEventEntity>
        @Suppress("UNCHECKED_CAST")
        val allHistory = vals[3] as List<PlaybackHistoryEntity>
        @Suppress("UNCHECKED_CAST")
        val continueQueue = vals[4] as List<MediaItemModel>
        val colPrefs = vals[5] as SongsCollectionPrefsBundle

        SongCollectionsBuilder.build(
            songs = data.songs,
            stats = stats,
            events = events,
            audioPlaybackHistory = allHistory.filter { !it.isVideo },
            favoriteUris = data.favoriteUris,
            continueListeningQueue = continueQueue,
            folderPrefs = data.folderPrefs,
            homeRowOrder = colPrefs.rowOrder,
            hiddenHomeRows = colPrefs.hiddenRows,
            topTracksMinPlays = colPrefs.minPlays,
            notInterestedUris = colPrefs.notInterestedUris
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()

    private data class VideoCollectionPrefs(
        val thresholds: VideoClassificationThresholds,
        val sortOption: SortOption,
        val sortOrder: SortOrder,
        val titleDisplayMode: VideoTitleDisplayMode
    )

    private val videoCollectionPrefsFlow = preferencesRepository.preferencesFlow
        .map {
            VideoCollectionPrefs(
                thresholds = it.videoClassificationThresholds,
                sortOption = it.sortOption,
                sortOrder = it.sortOrder,
                titleDisplayMode = it.videoTitleDisplayMode
            )
        }
        .distinctUntilChanged()

    private val videosCollectionsFlow = combine(
        staticLibraryFlow,
        mediaRepository.observeAllVideoMetadata(),
        mediaRepository.observeAllTmdbCache(),
        mediaRepository.observeAllHistory(),
        videoCollectionPrefsFlow,
        rebuildCollectionsTrigger
    ) { vals ->
        val data = vals[0] as StaticLibraryData
        @Suppress("UNCHECKED_CAST")
        val videoMetaMap = vals[1] as Map<String, VideoMetadataEntity>
        @Suppress("UNCHECKED_CAST")
        val tmdbCacheMap = vals[2] as Map<String, TmdbCacheEntity>
        @Suppress("UNCHECKED_CAST")
        val allHistory = vals[3] as List<PlaybackHistoryEntity>
        val colPrefs = vals[4] as VideoCollectionPrefs

        VideoCollectionsBuilder.build(
            videos = data.videos,
            trackMetaMap = data.metadataMap,
            videoMetaMap = videoMetaMap,
            tmdbCacheMap = tmdbCacheMap,
            historyList = allHistory.filter { it.isVideo },
            folderPrefsMap = data.folderPrefs,
            thresholds = colPrefs.thresholds,
            sortOption = colPrefs.sortOption,
            sortOrder = colPrefs.sortOrder,
            titleDisplayMode = colPrefs.titleDisplayMode
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()

    private data class CollectionsBundle(
        val songs: SongsCollectionsData,
        val videos: VideosCollectionsData,
        val syncingTmdb: Boolean
    )

    private val collectionsBundleFlow = combine(
        songsCollectionsFlow,
        videosCollectionsFlow,
        isSyncingTmdb
    ) { songsCol, videosCol, syncing ->
        CollectionsBundle(songsCol, videosCol, syncing)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        filterAndSortFlow,
        staticLibraryFlow,
        overlayFlow,
        combinedExtrasFlow,
        collectionsBundleFlow
    ) { params, data, overlay, extras, bundle ->
        val songsCollections = bundle.songs
        val videosCollections = bundle.videos
        val queueState = extras.queueState
        val netSlice = extras.netSlice
        val castSlice = extras.castSlice
        val visibleHistory = extras.allHistory.filterNot { it.mediaUri in data.hiddenUris }
        val historyMap = extras.allHistory.associateBy { it.mediaUri }
        val prefs = params.prefs
        val ms = params.modeSearch
        val activeQuery = if (ms.mode == AppMode.AUDIO) ms.audioQuery else ms.videoQuery
        val activeSearchOn = if (ms.mode == AppMode.AUDIO) ms.audioSearchActive else ms.videoSearchActive

        val filteredSongs = applyFilterAndSort(
            items = data.songs,
            query = ms.audioQuery,
            folderPath = if (params.folderView) params.selectedFolder else null,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder
        )
        val filteredVideos = applyVideoFilterAndSort(
            items = data.videos,
            query = ms.videoQuery,
            folderPath = if (params.folderView) params.selectedFolder else null,
            videoFilter = params.videoFilter,
            historyMap = historyMap,
            enrichedByUri = videosCollections.enrichedByUri,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder
        )
        val filteredAudioFavorites = applyFilterAndSort(
            items = data.favorites.filter { !it.isVideo },
            query = ms.audioQuery,
            folderPath = null,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder,
            historyMap = historyMap
        )
        val filteredFavorites = applyFilterAndSort(
            items = data.favorites,
            query = activeQuery,
            folderPath = null,
            sortOption = prefs.sortOption,
            sortOrder = prefs.sortOrder,
            historyMap = historyMap
        )
        val filteredPlaylists = if (ms.audioQuery.isBlank()) {
            data.playlists
        } else {
            data.playlists.filter { it.name.contains(ms.audioQuery, ignoreCase = true) }
        }
        val watchLaterSet = prefs.videoWatchLaterUris
        val filteredWatchLaterVideos = videosCollections.allEnriched.filter { enriched ->
            val inWatchLater = enriched.mediaItem.uri in watchLaterSet
            if (!inWatchLater) return@filter false
            val q = ms.videoQuery.trim()
            q.isBlank() ||
                enriched.rawFileNameNoExt.contains(q, ignoreCase = true) ||
                enriched.mediaItem.displayName.contains(q, ignoreCase = true) ||
                enriched.displayTitle.contains(q, ignoreCase = true) ||
                enriched.cleanedTitle.contains(q, ignoreCase = true) ||
                enriched.mediaItem.title.contains(q, ignoreCase = true) ||
                enriched.seriesName.contains(q, ignoreCase = true)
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

        LibraryUiState(
            currentTab = params.tab,
            searchQuery = activeQuery,
            isSearchActive = activeSearchOn,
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
            hasLoadedCache = overlay.cacheLoaded,
            hasCompletedInitialScan = overlay.initialScanDone,
            scrollPositions = prefs.scrollPositions,
            listeningHistoryEnabled = prefs.listeningHistoryEnabled,
            songsChip = prefs.lastSongsChip,
            songsHomeRowOrder = prefs.songsHomeRowOrder,
            hiddenSongsHomeRows = prefs.hiddenSongsHomeRows,
            topTracksMinPlays = prefs.topTracksMinPlays,
            songsCollections = songsCollections,
            videosChip = prefs.lastVideosChip,
            videoViewModes = prefs.videoViewModes,
            videoCardShapes = prefs.videoCardShapes,
            videoCardsPerRow = prefs.videoCardsPerRow,
            videoTitleDisplayMode = prefs.videoTitleDisplayMode,
            videoThumbnailPosition = prefs.videoThumbnailPosition,
            videoClassificationThresholds = prefs.videoClassificationThresholds,
            fetchTmdbPosters = prefs.fetchTmdbPosters,
            tmdbWifiOnly = prefs.tmdbWifiOnly,
            hasTmdbApiKey = prefs.hasTmdbApiKey,
            isSyncingTmdb = bundle.syncingTmdb,
            videosCollections = videosCollections,
            appMode = ms.mode,
            audioNavTab = ms.audioNav,
            audioLibraryChip = ms.audioChip,
            videoNavTab = ms.videoNav,
            audioSearchQuery = ms.audioQuery,
            isAudioSearchActive = ms.audioSearchActive,
            videoSearchQuery = ms.videoQuery,
            isVideoSearchActive = ms.videoSearchActive,
            audioSearchHistory = prefs.audioSearchHistory,
            videoSearchHistory = prefs.videoSearchHistory,
            audioFavorites = filteredAudioFavorites,
            watchLaterUris = watchLaterSet,
            watchLaterVideos = filteredWatchLaterVideos,
            videoQualityFilter = params.videoQualityFilter,
            videoLanguageFilter = params.videoLanguageFilter,
            videoPlayerControlsMode = prefs.videoPlayerControlsMode,
            defaultVideoEffectsPreset = prefs.defaultVideoEffectsPreset,
            videoEffectsApplyGlobally = prefs.videoEffectsApplyGlobally,
            gestureHoldSpeedEnabled = prefs.gestureHoldSpeedEnabled,
            holdToSpeedValue = prefs.holdToSpeedValue,
            gestureHoldSlideSpeedEnabled = prefs.gestureHoldSlideSpeedEnabled,
            holdMuteAbove4x = prefs.holdMuteAbove4x,
            videoStartMode = prefs.videoStartMode,
            backMinimizesVideoToMiniPlayer = prefs.backMinimizesVideoToMiniPlayer,
            videoMiniPlayerStyle = prefs.videoMiniPlayerStyle,
            playVideoAudioInBackground = prefs.playVideoAudioInBackground,
            hidePrivateFolder = prefs.hidePrivateFolder,
            allowScreenshotsInPrivate = prefs.allowScreenshotsInPrivate,
            vaultAutoLock = prefs.vaultAutoLock,
            fetchLyricsOnline = prefs.fetchLyricsOnline,
            lyricsTextSize = prefs.lyricsTextSize,
            notInterestedUris = prefs.notInterestedUris
        )
    }
        .flowOn(defaultDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LibraryUiState()
        )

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
                    if (!hasUserChangedMode) {
                        appMode.value = prefs.lastAppMode
                    }
                    if (!hasUserChangedAudioTab) {
                        audioNavTab.value = prefs.lastAudioNavTab
                    }
                    if (!hasUserChangedAudioChip) {
                        audioLibraryChip.value = prefs.lastAudioLibraryChip
                    }
                    if (!hasUserChangedVideoTab) {
                        videoNavTab.value = prefs.lastVideoNavTab
                    }
                    if (!hasUserChangedTab) {
                        currentTab.value = if (appMode.value == AppMode.VIDEO) MediaTab.VIDEOS else MediaTab.SONGS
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
                        "Cached lists shown in ${elapsedMs}ms (mode=${appMode.value.name}, songs=${cachedSongs.size}, videos=${cachedVideos.size})"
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
                if (!videoActive) {
                    scheduleTmdbSyncIfNeeded()
                }
            }
        }

        viewModelScope.launch {
            preferencesRepository.preferencesFlow
                .map { Triple(it.fetchTmdbPosters, it.tmdbWifiOnly, it.hasTmdbApiKey) }
                .distinctUntilChanged()
                .debounce(700L)
                .collect {
                    scheduleTmdbSyncIfNeeded()
                }
        }
    }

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
                            scheduleTmdbSyncIfNeeded(finalVideos)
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
        when (tab) {
            MediaTab.SONGS -> {
                hasUserChangedMode = true
                appMode.value = AppMode.AUDIO
            }
            MediaTab.PLAYLISTS -> {
                hasUserChangedMode = true
                hasUserChangedAudioTab = true
                appMode.value = AppMode.AUDIO
                audioNavTab.value = AudioNavTab.PLAYLISTS
            }
            MediaTab.VIDEOS -> {
                hasUserChangedMode = true
                appMode.value = AppMode.VIDEO
            }
            MediaTab.SETTINGS -> Unit
        }
        selectedFolderPath.value = null
        viewModelScope.launch {
            preferencesRepository.setLastSelectedTab(tab)
            preferencesRepository.setLastAppMode(appMode.value)
        }
    }

    fun selectAppMode(mode: AppMode) {
        hasUserChangedMode = true
        hasUserChangedTab = true
        if (appMode.value != mode) {
            appMode.value = mode
            currentTab.value = if (mode == AppMode.VIDEO) MediaTab.VIDEOS else MediaTab.SONGS
            viewModelScope.launch {
                preferencesRepository.setLastAppMode(mode)
                preferencesRepository.setLastSelectedTab(currentTab.value)
            }
        }
    }

    fun selectAudioNavTab(tab: AudioNavTab) {
        hasUserChangedAudioTab = true
        audioNavTab.value = tab
        selectedFolderPath.value = null
        viewModelScope.launch {
            preferencesRepository.setLastAudioNavTab(tab)
        }
    }

    fun selectAudioLibraryChip(chip: AudioLibraryChip) {
        hasUserChangedAudioChip = true
        audioLibraryChip.value = chip
        selectedFolderPath.value = null
        viewModelScope.launch {
            preferencesRepository.setLastAudioLibraryChip(chip)
            preferencesRepository.setFolderViewSongs(chip == AudioLibraryChip.FOLDERS)
        }
    }

    fun selectVideoNavTab(tab: VideoNavTab) {
        hasUserChangedVideoTab = true
        videoNavTab.value = tab
        if (tab != VideoNavTab.FOLDERS) {
            selectedFolderPath.value = null
        }
        val mappedChip = videosChipForNavTab(tab)
        viewModelScope.launch {
            preferencesRepository.setLastVideoNavTab(tab)
            preferencesRepository.setLastVideosChip(mappedChip)
            preferencesRepository.setFolderViewVideos(tab == VideoNavTab.FOLDERS)
        }
    }

    fun saveScrollPosition(tabKey: String, index: Int, offset: Int) {
        viewModelScope.launch {
            preferencesRepository.setTabScrollPosition(tabKey, index, offset)
        }
    }

    fun setSearchActive(active: Boolean) {
        setSearchActiveForMode(appMode.value, active)
    }

    fun setSearchQuery(query: String) {
        setSearchQueryForMode(appMode.value, query)
    }

    fun setSearchActiveForMode(mode: AppMode, active: Boolean) {
        if (mode == AppMode.AUDIO) {
            isAudioSearchActive.value = active
            if (!active) audioSearchQuery.value = ""
        } else {
            isVideoSearchActive.value = active
            if (!active) videoSearchQuery.value = ""
        }
    }

    fun setSearchQueryForMode(mode: AppMode, query: String) {
        if (mode == AppMode.AUDIO) {
            audioSearchQuery.value = query
        } else {
            videoSearchQuery.value = query
        }
    }

    fun submitSearchQuery(mode: AppMode = appMode.value, query: String = if (mode == AppMode.AUDIO) audioSearchQuery.value else videoSearchQuery.value) {
        val clean = query.trim()
        if (clean.isBlank()) return
        setSearchQueryForMode(mode, clean)
        viewModelScope.launch {
            preferencesRepository.addSearchHistory(mode, clean)
        }
    }

    fun selectSearchHistoryItem(mode: AppMode, query: String) {
        setSearchActiveForMode(mode, true)
        setSearchQueryForMode(mode, query)
        viewModelScope.launch {
            preferencesRepository.addSearchHistory(mode, query)
        }
    }

    fun removeSearchHistoryItem(mode: AppMode, query: String) {
        viewModelScope.launch {
            preferencesRepository.removeSearchHistory(mode, query)
        }
    }

    fun clearSearchHistoryForMode(mode: AppMode) {
        viewModelScope.launch {
            preferencesRepository.clearSearchHistory(mode)
        }
    }

    fun toggleWatchLater(item: MediaItemModel) {
        if (!item.isVideo) return
        viewModelScope.launch {
            val added = preferencesRepository.toggleVideoWatchLater(item.uri)
            statusMessage.value = if (added) {
                "Added \"${item.title}\" to Watch Later"
            } else {
                "Removed \"${item.title}\" from Watch Later"
            }
        }
    }

    fun selectSongsChip(chip: SongsChip) {
        selectedFolderPath.value = null
        viewModelScope.launch {
            preferencesRepository.setLastSongsChip(chip)
            preferencesRepository.setFolderViewSongs(chip == SongsChip.FOLDERS)
        }
    }

    fun toggleFolderView() {
        val activeMode = appMode.value
        viewModelScope.launch {
            when (activeMode) {
                AppMode.AUDIO -> {
                    val currentIsFolders = audioNavTab.value == AudioNavTab.LIBRARY &&
                        audioLibraryChip.value == AudioLibraryChip.FOLDERS
                    if (currentIsFolders) {
                        hasUserChangedAudioChip = true
                        audioLibraryChip.value = AudioLibraryChip.ALBUMS
                        preferencesRepository.setLastAudioLibraryChip(AudioLibraryChip.ALBUMS)
                        preferencesRepository.setFolderViewSongs(false)
                        selectedFolderPath.value = null
                    } else {
                        hasUserChangedAudioTab = true
                        hasUserChangedAudioChip = true
                        audioNavTab.value = AudioNavTab.LIBRARY
                        audioLibraryChip.value = AudioLibraryChip.FOLDERS
                        preferencesRepository.setLastAudioNavTab(AudioNavTab.LIBRARY)
                        preferencesRepository.setLastAudioLibraryChip(AudioLibraryChip.FOLDERS)
                        preferencesRepository.setFolderViewSongs(true)
                    }
                }
                AppMode.VIDEO -> {
                    val currentIsFolders = videoNavTab.value == VideoNavTab.FOLDERS
                    val nextTab = if (currentIsFolders) VideoNavTab.HOME else VideoNavTab.FOLDERS
                    hasUserChangedVideoTab = true
                    videoNavTab.value = nextTab
                    preferencesRepository.setLastVideoNavTab(nextTab)
                    preferencesRepository.setLastVideosChip(videosChipForNavTab(nextTab))
                    preferencesRepository.setFolderViewVideos(nextTab == VideoNavTab.FOLDERS)
                    if (nextTab != VideoNavTab.FOLDERS) selectedFolderPath.value = null
                }
            }
        }
    }

    fun selectVideosChip(chip: VideosChip) {
        if (chip != VideosChip.FOLDERS) {
            selectedFolderPath.value = null
        }
        viewModelScope.launch {
            preferencesRepository.setLastVideosChip(chip)
            preferencesRepository.setFolderViewVideos(chip == VideosChip.FOLDERS)
        }
    }

    fun setVideoViewMode(chip: VideosChip, mode: VideoViewMode) {
        viewModelScope.launch {
            preferencesRepository.setVideoViewMode(chip, mode)
        }
    }

    fun setVideoCardShape(chip: VideosChip, shape: VideoCardShape) {
        viewModelScope.launch {
            preferencesRepository.setVideoCardShape(chip, shape)
        }
    }

    fun setVideoCardShapeForAllChips(shape: VideoCardShape) {
        viewModelScope.launch {
            preferencesRepository.setVideoCardShapeForAllChips(shape)
        }
    }

    fun setVideoCardsPerRow(chip: VideosChip, count: Int) {
        viewModelScope.launch {
            preferencesRepository.setVideoCardsPerRow(chip, count)
        }
    }

    fun setVideoCardsPerRowForAllChips(count: Int) {
        viewModelScope.launch {
            preferencesRepository.setVideoCardsPerRowForAllChips(count)
        }
    }

    fun setVideoTitleDisplayMode(mode: VideoTitleDisplayMode) {
        viewModelScope.launch {
            preferencesRepository.setVideoTitleDisplayMode(mode)
        }
    }

    fun setVideoTitleOverride(
        item: MediaItemModel,
        overrideMode: VideoItemTitleOverride,
        customTitle: String? = null
    ) {
        viewModelScope.launch {
            mediaRepository.setVideoTitleOverride(item, overrideMode, customTitle)
            statusMessage.value = when (overrideMode) {
                VideoItemTitleOverride.GLOBAL -> "Using global title setting"
                VideoItemTitleOverride.FILE_NAME -> "Showing original file name"
                VideoItemTitleOverride.CLEANED_NAME -> "Showing cleaned name"
                VideoItemTitleOverride.CUSTOM -> {
                    val clean = customTitle?.trim().orEmpty()
                    if (clean.isNotBlank()) "Display title set to \"$clean\"" else "Using global title setting"
                }
            }
        }
    }

    fun setVideoThumbnailPosition(option: VideoThumbnailPositionOption) {
        viewModelScope.launch {
            preferencesRepository.setVideoThumbnailPosition(option)
        }
    }

    fun regenerateVideoThumbnails() {
        val thumbnailer = videoTimelineThumbnailer ?: return
        viewModelScope.launch {
            thumbnailer.regenerateAll()
            com.example.ui.components.VideoThumbCache.cache.evictAll()
            rebuildCollectionsTrigger.value += 1
            statusMessage.value = "Auto video thumbnails reset — regenerating as you browse"
        }
    }

    fun setVideoClassificationThresholds(thresholds: VideoClassificationThresholds) {
        viewModelScope.launch {
            preferencesRepository.setVideoClassificationThresholds(thresholds)
        }
    }

    fun setFetchTmdbPosters(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFetchTmdbPosters(enabled)
        }
    }

    fun setTmdbWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTmdbWifiOnly(wifiOnly)
        }
    }

    fun setTmdbApiKey(apiKey: String) {
        viewModelScope.launch {
            val clean = apiKey.trim()
            val saved = preferencesRepository.setTmdbApiKey(clean)
            statusMessage.value = when {
                !saved -> "Could not save API key securely"
                clean.isBlank() -> "TMDB API key removed"
                else -> "TMDB API key saved securely"
            }
        }
    }

    fun requestVisibleVideoThumbnail(item: MediaItemModel) {
        val thumbnailer = videoTimelineThumbnailer ?: return
        if (!item.isVideo || PlaybackContentionGuard.isVideoPlaybackActive) return
        val enriched = uiState.value.videosCollections.enrichedByUri[item.uri]
        if (enriched?.hasManualCustomThumb == true) return
        val posOpt = uiState.value.videoThumbnailPosition
        viewModelScope.launch(Dispatchers.IO) {
            thumbnailer.getOrGenerateThumbnail(
                item = item,
                option = posOpt,
                hasManualCustomThumb = enriched?.hasManualCustomThumb == true
            )
        }
    }

    fun requestVisibleVideoTracks(item: MediaItemModel) {
        val scanner = videoTrackScanner ?: return
        if (!item.isVideo || PlaybackContentionGuard.isVideoPlaybackActive) return
        val enriched = uiState.value.videosCollections.enrichedByUri[item.uri]
        if (enriched?.tracksScanned == true) return
        viewModelScope.launch(Dispatchers.IO) {
            scanner.requestScan(item)
        }
    }

    fun removeFromContinueWatching(mediaUri: String) {
        viewModelScope.launch {
            mediaRepository.clearContinueWatchingItem(mediaUri)
            statusMessage.value = "Removed from Continue watching"
        }
    }

    fun clearContinueWatching() {
        viewModelScope.launch {
            mediaRepository.clearAllContinueWatchingVideos()
            statusMessage.value = "Cleared Continue watching"
        }
    }

    fun setVideoClassification(item: MediaItemModel, classification: VideoClassification?) {
        viewModelScope.launch {
            mediaRepository.setVideoClassification(item, classification)
            statusMessage.value = if (classification != null) {
                "Marked \"${item.title}\" as ${classification.label}"
            } else {
                "Reset type for \"${item.title}\" to Auto"
            }
        }
    }

    fun setVideoSeriesInfo(
        item: MediaItemModel,
        seriesName: String,
        season: Int?,
        episode: Int?
    ) {
        viewModelScope.launch {
            mediaRepository.setVideoSeriesInfo(item, seriesName, season, episode)
            statusMessage.value = "Updated series info for \"${item.title}\""
        }
    }

    fun toggleUseVideoFrameOverride(item: MediaItemModel) {
        val enriched = uiState.value.videosCollections.enrichedByUri[item.uri]
        val nextUseFrame = !(enriched?.useVideoFrameOverride ?: false)
        viewModelScope.launch {
            mediaRepository.setUseVideoFrameOverride(item, nextUseFrame)
            if (nextUseFrame) {
                requestVisibleVideoThumbnail(item)
            }
        }
    }

    fun toggleDontFetchTmdb(item: MediaItemModel) {
        val enriched = uiState.value.videosCollections.enrichedByUri[item.uri]
        val next = !(enriched?.dontFetchTmdb ?: false)
        viewModelScope.launch {
            mediaRepository.setDontFetchTmdb(item, next)
            statusMessage.value = if (next) {
                "Online poster fetch disabled for \"${item.title}\""
            } else {
                "Online poster fetch re-enabled for \"${item.title}\""
            }
            if (!next) {
                scheduleTmdbSyncIfNeeded()
            }
        }
    }

    suspend fun searchTmdbInteractive(query: String, mediaType: String): List<TmdbSearchResult> {
        val repo = tmdbRepository ?: return emptyList()
        val key = preferencesRepository.getTmdbApiKey()
        return repo.searchInteractive(query, mediaType, key)
    }

    fun applyTmdbMatch(
        item: MediaItemModel,
        chosen: TmdbSearchResult,
        applyToWholeSeries: Boolean
    ) {
        val repo = tmdbRepository ?: return
        viewModelScope.launch {
            isProcessingEdit.value = true
            val targets = if (applyToWholeSeries) {
                val col = uiState.value.videosCollections
                val enriched = col.enrichedByUri[item.uri]
                val seriesName = enriched?.seriesName?.takeIf { it.isNotBlank() }
                if (seriesName != null) {
                    val matchingSeries = col.series.firstOrNull { s ->
                        s.allEpisodesOrdered.any { it.mediaItem.uri == item.uri }
                    }
                    matchingSeries?.allEpisodesOrdered?.map { it.mediaItem }?.takeIf { it.isNotEmpty() }
                        ?: listOf(item)
                } else {
                    listOf(item)
                }
            } else {
                listOf(item)
            }
            val key = preferencesRepository.getTmdbApiKey()
            repo.applyManualMatch(targets, chosen, key)
            isProcessingEdit.value = false
            statusMessage.value = if (targets.size > 1) {
                "Matched ${targets.size} episodes to \"${chosen.title}\""
            } else {
                "Matched \"${chosen.title}\""
            }
        }
    }

    private fun scheduleTmdbSyncIfNeeded(explicitVideos: List<MediaItemModel>? = null) {
        val repo = tmdbRepository ?: return
        if (PlaybackContentionGuard.isVideoPlaybackActive) return
        val videos = explicitVideos ?: rawVideos.value
        if (videos.isEmpty()) return

        tmdbSyncJob?.cancel()
        tmdbSyncJob = viewModelScope.launch(Dispatchers.IO) {
            delay(900L)
            if (PlaybackContentionGuard.isVideoPlaybackActive) return@launch
            val prefs = preferencesRepository.preferencesFlow.first()
            if (!prefs.fetchTmdbPosters || !prefs.hasTmdbApiKey) return@launch
            val apiKey = preferencesRepository.getTmdbApiKey()
            if (apiKey.isBlank()) return@launch
            val vault = (appContext as? PixashApplication)?.privateVaultManager
            val privateUris = vault?.privateUrisFlow?.value.orEmpty()
            val privateRules = vault?.privateFolderRulePathsFlow?.value.orEmpty()
            val publicVideos = videos.filterNot {
                it.uri in privateUris || isPathInPrivateRules(it.folderPath, privateRules)
            }
            if (publicVideos.isEmpty()) return@launch
            isSyncingTmdb.value = true
            try {
                repo.syncMissingPostersAndMetadata(
                    videos = publicVideos,
                    apiKey = apiKey,
                    fetchEnabled = prefs.fetchTmdbPosters,
                    wifiOnly = prefs.tmdbWifiOnly
                )
            } finally {
                isSyncingTmdb.value = false
            }
        }
    }

    fun setHidePrivateFolder(hide: Boolean) {
        viewModelScope.launch { preferencesRepository.setHidePrivateFolder(hide) }
    }

    fun setAllowScreenshotsInPrivate(allow: Boolean) {
        viewModelScope.launch { preferencesRepository.setAllowScreenshotsInPrivate(allow) }
    }

    fun setVaultAutoLock(option: VaultAutoLockOption) {
        viewModelScope.launch { preferencesRepository.setVaultAutoLock(option) }
    }

    fun getMediaItemsInFolder(folderPath: String, isVideo: Boolean): List<MediaItemModel> {
        val target = normalizeVaultFolderPath(folderPath).lowercase()
        val pool = if (isVideo) rawVideos.value else rawSongs.value
        return pool.filter {
            val itemFolder = normalizeVaultFolderPath(it.folderPath).lowercase()
            itemFolder == target || itemFolder.startsWith("$target/")
        }
    }

    fun setFolderViewSongs(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFolderViewSongs(enabled)
            preferencesRepository.setLastSongsChip(if (enabled) SongsChip.FOLDERS else SongsChip.SONGS)
            if (enabled) {
                hasUserChangedAudioChip = true
                audioLibraryChip.value = AudioLibraryChip.FOLDERS
                preferencesRepository.setLastAudioLibraryChip(AudioLibraryChip.FOLDERS)
            } else {
                if (audioLibraryChip.value == AudioLibraryChip.FOLDERS) {
                    hasUserChangedAudioChip = true
                    audioLibraryChip.value = AudioLibraryChip.ALBUMS
                    preferencesRepository.setLastAudioLibraryChip(AudioLibraryChip.ALBUMS)
                }
                if (appMode.value == AppMode.AUDIO) {
                    selectedFolderPath.value = null
                }
            }
        }
    }

    fun setListeningHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setListeningHistoryEnabled(enabled)
        }
    }

    fun clearListeningHistory() {
        viewModelScope.launch {
            mediaRepository.clearSongListeningHistory()
            rebuildCollectionsTrigger.value += 1
            statusMessage.value = "Listening history cleared"
        }
    }

    fun setTopTracksMinPlays(minPlays: Int) {
        viewModelScope.launch {
            preferencesRepository.setTopTracksMinPlays(minPlays)
        }
    }

    fun toggleSongsHomeRowVisibility(rowType: SongsHomeRowType) {
        viewModelScope.launch {
            val current = uiState.value.hiddenSongsHomeRows
            val updated = if (rowType in current) current - rowType else current + rowType
            preferencesRepository.setHiddenSongsHomeRows(updated)
        }
    }

    fun moveSongsHomeRow(rowType: SongsHomeRowType, delta: Int) {
        viewModelScope.launch {
            val order = normalizeSongsHomeRowOrder(uiState.value.songsHomeRowOrder).toMutableList()
            val idx = order.indexOf(rowType)
            if (idx < 0) return@launch
            val targetIdx = (idx + delta).coerceIn(0, order.lastIndex)
            if (idx == targetIdx) return@launch
            val moved = order.removeAt(idx)
            order.add(targetIdx, moved)
            preferencesRepository.setSongsHomeRowOrder(order)
        }
    }

    fun rebuildCollections() {
        rebuildCollectionsTrigger.value += 1
        statusMessage.value = "Collections rebuilt"
    }

    fun setFetchLyricsOnline(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFetchLyricsOnline(enabled)
        }
    }

    fun setLyricsTextSize(size: com.example.data.model.LyricsTextSize) {
        viewModelScope.launch {
            preferencesRepository.setLyricsTextSize(size)
        }
    }

    fun markNotInterested(mediaUri: String) {
        viewModelScope.launch {
            preferencesRepository.addNotInterestedUri(mediaUri)
        }
    }

    fun undoNotInterested(mediaUri: String) {
        viewModelScope.launch {
            preferencesRepository.removeNotInterestedUri(mediaUri)
        }
    }

    fun setFolderViewVideos(enabled: Boolean) {
        viewModelScope.launch {
            val nextTab = if (enabled) VideoNavTab.FOLDERS else VideoNavTab.HOME
            hasUserChangedVideoTab = true
            videoNavTab.value = nextTab
            preferencesRepository.setFolderViewVideos(enabled)
            preferencesRepository.setLastVideoNavTab(nextTab)
            preferencesRepository.setLastVideosChip(videosChipForNavTab(nextTab))
            if (!enabled && appMode.value == AppMode.VIDEO) {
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

    fun setVideoQualityFilter(quality: String?) {
        videoQualityFilter.value = quality
    }

    fun setVideoLanguageFilter(languageCode: String?) {
        videoLanguageFilter.value = languageCode
    }

    fun clearAllVideoFilters() {
        videoFilter.value = VideoFilterOption.ALL
        videoQualityFilter.value = null
        videoLanguageFilter.value = null
    }

    fun setVideoPlayerControlsMode(mode: VideoPlayerControlsMode) {
        viewModelScope.launch {
            preferencesRepository.setVideoPlayerControlsMode(mode)
        }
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

    fun setDefaultVideoEffectsPreset(preset: VideoFilterPreset) {
        viewModelScope.launch {
            preferencesRepository.setDefaultVideoEffectsPreset(preset)
            if (preferencesRepository.preferencesFlow.first().videoEffectsApplyGlobally) {
                preferencesRepository.setGlobalVideoEffectsJson(
                    VideoEffectsConfig.encodeToJson(VideoEffectsConfig.fromPreset(preset))
                )
            }
            statusMessage.value = "Default video effect: ${preset.label}"
        }
    }

    fun setVideoEffectsApplyGlobally(applyGlobally: Boolean) {
        viewModelScope.launch { preferencesRepository.setVideoEffectsApplyGlobally(applyGlobally) }
    }

    fun resetGlobalVideoEffects() {
        viewModelScope.launch {
            preferencesRepository.setGlobalVideoEffectsJson("")
            preferencesRepository.setDefaultVideoEffectsPreset(VideoFilterPreset.NORMAL)
            statusMessage.value = "Video effects defaults reset to Original"
        }
    }

    fun setGestureHoldSpeedEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGestureHoldSpeedEnabled(enabled) }
    }

    fun setHoldToSpeedValue(speed: Float) {
        viewModelScope.launch { preferencesRepository.setHoldToSpeedValue(speed) }
    }

    fun setGestureHoldSlideSpeedEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setGestureHoldSlideSpeedEnabled(enabled) }
    }

    fun setHoldMuteAbove4x(mute: Boolean) {
        viewModelScope.launch { preferencesRepository.setHoldMuteAbove4x(mute) }
    }

    fun setVideoStartMode(mode: VideoStartMode) {
        viewModelScope.launch { preferencesRepository.setVideoStartMode(mode) }
    }

    fun setBackMinimizesVideoToMiniPlayer(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBackMinimizesVideoToMiniPlayer(enabled) }
    }

    fun setVideoMiniPlayerStyle(style: VideoMiniPlayerStyle) {
        viewModelScope.launch { preferencesRepository.setVideoMiniPlayerStyle(style) }
    }

    fun setPlayVideoAudioInBackground(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPlayVideoAudioInBackground(enabled) }
    }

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
        enrichedByUri: Map<String, VideoEnrichedItem>,
        sortOption: SortOption,
        sortOrder: SortOrder
    ): List<MediaItemModel> {
        val nowSec = System.currentTimeMillis() / 1000L
        val weekAgo = nowSec - (7L * 24L * 3600L)
        val filtered = items.filter { item ->
            val matchesFolder = folderPath == null || item.folderPath == folderPath
            val hist = historyMap[item.uri]
            val posMs = hist?.lastPositionMs ?: 0L
            val matchesFilter = when (videoFilter) {
                VideoFilterOption.ALL -> true
                VideoFilterOption.NEW -> posMs <= 2000L && item.dateAddedSec >= weekAgo
                VideoFilterOption.UNWATCHED -> posMs <= 2000L
                VideoFilterOption.IN_PROGRESS -> posMs > 2000L && (item.durationMs <= 0L || posMs < item.durationMs - 4000L)
                VideoFilterOption.HD_PLUS -> maxOf(item.width, item.height) >= 1280
            }
            val enriched = enrichedByUri[item.uri]
            val matchesQuery = if (query.isBlank()) {
                true
            } else if (enriched != null) {
                VideoCollectionsBuilder.matchesVideoSearchQuery(enriched, query)
            } else {
                item.title.contains(query, ignoreCase = true) ||
                    item.displayName.contains(query, ignoreCase = true) ||
                    extractFileNameWithoutExtension(item).contains(query, ignoreCase = true) ||
                    item.folderName.contains(query, ignoreCase = true)
            }
            matchesFolder && matchesFilter && matchesQuery
        }

        fun displayNameForSort(item: MediaItemModel): String =
            enrichedByUri[item.uri]?.displayTitle ?: extractFileNameWithoutExtension(item)

        val comparator: Comparator<MediaItemModel> = when (sortOption) {
            SortOption.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { displayNameForSort(it) }
            SortOption.DATE -> compareBy { it.dateAddedSec }
            SortOption.YEAR -> compareBy<MediaItemModel> {
                enrichedByUri[it.uri]?.effectiveYear?.takeIf { y -> y > 0 } ?: it.year
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { displayNameForSort(it) }
            SortOption.DURATION -> compareBy { it.durationMs }
            SortOption.RECENTLY_PLAYED -> compareBy<MediaItemModel> { historyMap[it.uri]?.lastPlayedAt ?: 0L }
                .thenBy { it.dateAddedSec }
            SortOption.SIZE -> compareBy { it.sizeBytes }
        }

        return if (sortOrder == SortOrder.ASC) {
            filtered.sortedWith(comparator)
        } else {
            filtered.sortedWith(comparator.reversed())
        }
    }

    private fun applyFilterAndSort(
        items: List<MediaItemModel>,
        query: String,
        folderPath: String?,
        sortOption: SortOption,
        sortOrder: SortOrder,
        historyMap: Map<String, PlaybackHistoryEntity> = emptyMap()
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
            SortOption.YEAR -> compareBy<MediaItemModel> { it.year }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortOption.DURATION -> compareBy { it.durationMs }
            SortOption.RECENTLY_PLAYED -> compareBy<MediaItemModel> { historyMap[it.uri]?.lastPlayedAt ?: 0L }
                .thenBy { it.dateAddedSec }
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
        val modeSearch: ModeSearchState,
        val folderView: Boolean,
        val selectedFolder: String?,
        val videoFilter: VideoFilterOption,
        val videoQualityFilter: String?,
        val videoLanguageFilter: String?,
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
        private val videoTimelineThumbnailer: VideoTimelineThumbnailer? = null,
        private val tmdbRepository: TmdbRepository? = null,
        private val videoTrackScanner: VideoTrackScanner? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                appContext = appContext,
                mediaRepository = mediaRepository,
                preferencesRepository = preferencesRepository,
                videoQueueManager = videoQueueManager,
                localStreamProxyServer = localStreamProxyServer,
                videoTimelineThumbnailer = videoTimelineThumbnailer,
                tmdbRepository = tmdbRepository,
                videoTrackScanner = videoTrackScanner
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
    val exactUri = videos.firstOrNull { it.uri == audioItem.uri }
    if (exactUri != null) return exactUri

    val cleanTitle = audioItem.title.trim()
    val audioArtist = audioItem.artist.trim().takeIf {
        it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true)
    }
    val audioFileBase = audioItem.displayName.substringBeforeLast('.', "")
        .ifBlank { audioItem.filePath.substringAfterLast('/').substringBeforeLast('.', "") }
        .trim()
    val baseAudioTitle = cleanTitle.substringBeforeLast(" (").substringBeforeLast(" [").trim()

    fun durationCompatible(video: MediaItemModel): Boolean {
        val aDur = audioItem.durationMs
        val vDur = video.durationMs
        return aDur <= 0L || vDur <= 0L || kotlin.math.abs(aDur - vDur) <= 3_000L
    }

    fun norm(s: String): String = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

    val normAudioFile = norm(audioFileBase)
    val normAudioTitle = norm(baseAudioTitle)
    val normAudioArtist = audioArtist?.let(::norm).orEmpty()

    var bestVideo: MediaItemModel? = null
    var bestScore = 0

    for (vid in videos) {
        if (!durationCompatible(vid)) continue
        val vidTitle = vid.title.trim()
        val baseVidTitle = vidTitle.substringBeforeLast(" (").substringBeforeLast(" [").trim()
        val vidFileBase = vid.displayName.substringBeforeLast('.', "")
            .ifBlank { vid.filePath.substringAfterLast('/').substringBeforeLast('.', "") }
            .trim()
        val normVidFile = norm(vidFileBase)
        val normVidTitle = norm(baseVidTitle)
        val vidArtist = vid.artist.trim().takeIf {
            it.isNotBlank() && !it.equals("Unknown Artist", ignoreCase = true)
        }
        val normVidArtist = vidArtist?.let(::norm).orEmpty()

        var score = 0
        if (normAudioFile.length >= 3 && normVidFile == normAudioFile) {
            score = maxOf(score, 100)
        }
        if (cleanTitle.isNotBlank() && vidTitle.equals(cleanTitle, ignoreCase = true)) {
            score = maxOf(score, 90)
        } else if (baseAudioTitle.length >= 3 && baseVidTitle.equals(baseAudioTitle, ignoreCase = true)) {
            score = maxOf(score, 80)
        } else if (normAudioTitle.length >= 3 && normVidTitle == normAudioTitle) {
            score = maxOf(score, 75)
        }
        if (score > 0 && normAudioArtist.length >= 2) {
            if (normVidArtist == normAudioArtist || normVidTitle.contains(normAudioArtist) || normVidFile.contains(normAudioArtist)) {
                score += 15
            }
        }
        if (score > bestScore) {
            bestScore = score
            bestVideo = vid
        }
    }
    return bestVideo
}
