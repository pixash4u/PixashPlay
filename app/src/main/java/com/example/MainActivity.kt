package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.PlaylistSummary
import com.example.data.local.TelegramPlayedItemEntity
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaTab
import com.example.data.model.ScrollTabKeys
import com.example.data.model.TabScrollPosition
import com.example.data.model.formatFileSize
import com.example.data.repository.MediaDetailsInfo
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramClientManager
import com.example.data.telegram.TelegramSyncWorker
import com.example.data.telegram.telegramMediaToModel
import com.example.data.telegram.telegramPlayedItemToModel
import com.example.playback.AudioPlaybackState
import com.example.playback.EqualizerUiState
import com.example.playback.PixashPlaybackService
import com.example.playback.VideoBackgroundService
import com.example.playback.VisualizerUiState
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CastDeviceDialog
import com.example.ui.components.CropImageDialog
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DeleteFolderWarningDialog
import com.example.ui.components.EditTrackInfoDialog
import com.example.ui.components.FolderOptionsSheet
import com.example.ui.components.HistoryDialog
import com.example.ui.components.LiquidGlassBackground
import com.example.ui.components.LiquidGlassDialog
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.MediaDetailsDialog
import com.example.ui.components.MediaItemOptionsSheet
import com.example.ui.components.NetworkStreamDialog
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.PlaylistOptionsSheet
import com.example.ui.components.RenameFileDialog
import com.example.ui.components.RenameFolderDialog
import com.example.ui.components.SortBottomSheet
import com.example.ui.components.ThumbnailSourceDialog
import com.example.ui.components.TrimAudioDialog
import com.example.ui.components.VideoFramePickerDialog
import com.example.ui.components.VideoQueueBottomSheet
import com.example.ui.screens.CrashReportDialog
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TelegramScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashTheme
import com.example.ui.viewmodel.AudioPlayerViewModel
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.LyricsUiState
import com.example.ui.viewmodel.PendingSystemAction
import com.example.ui.viewmodel.PermissionAccess
import com.example.ui.viewmodel.PermissionState
import com.example.ui.viewmodel.TelegramViewModel
import com.example.ui.viewmodel.VideoPlayerUiState
import com.example.ui.viewmodel.VideoPlayerViewModel
import com.example.ui.viewmodel.findMatchingVideoForAudio
import com.example.util.CrashLogManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
object LibraryRoute

@Serializable
object NowPlayingRoute

@Serializable
object VideoPlayerRoute

@Serializable
object SettingsRoute

@Serializable
object CustomizeRoute

@Serializable
data class PlaylistDetailRoute(val playlistId: Long)

class MainActivity : ComponentActivity() {

    private var externalUriState = mutableStateOf<Uri?>(null)
    private var openNowPlayingTrigger = mutableStateOf(false)
    private var openVideoPlayerTrigger = mutableStateOf(false)
    private var openTelegramTrigger = mutableStateOf(false)
    private var inPipModeState = mutableStateOf(false)
    @Volatile
    private var keepSplashOnScreen = true

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { keepSplashOnScreen }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val app = application as PixashApplication
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.Factory(
                    appContext = app,
                    mediaRepository = app.mediaRepository,
                    preferencesRepository = app.preferencesRepository,
                    videoQueueManager = app.videoQueueManager,
                    localStreamProxyServer = app.localStreamProxyServer,
                    telegramCredentialsStore = app.telegramCredentialsStore,
                    telegramClientManagerProvider = { app.telegramClientManager },
                    telegramRepositoryProvider = { app.telegramRepository },
                    telegramDownloadManagerProvider = { app.telegramDownloadManager }
                )
            )
            val audioViewModel: AudioPlayerViewModel = viewModel(
                factory = AudioPlayerViewModel.Factory(
                    playbackController = app.playbackController,
                    preferencesRepository = app.preferencesRepository,
                    lrcRepository = app.lrcRepository
                )
            )
            val videoViewModel: VideoPlayerViewModel = viewModel(
                factory = VideoPlayerViewModel.Factory(
                    appContext = app,
                    mediaRepository = app.mediaRepository,
                    preferencesRepository = app.preferencesRepository,
                    videoQueueManager = app.videoQueueManager,
                    localStreamProxyServer = app.localStreamProxyServer,
                    telegramDataSourceFactoryProvider = { app.telegramDataSourceFactory },
                    telegramDownloadManagerProvider = { app.telegramDownloadManager }
                )
            )

            val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
            val audioState by audioViewModel.playbackState.collectAsStateWithLifecycle()

            LaunchedEffect(inPipModeState.value) {
                videoViewModel.setInPipMode(inPipModeState.value)
            }

            LaunchedEffect(audioViewModel) {
                audioViewModel.closeAppEvents.collect {
                    finishAndRemoveTask()
                }
            }

            var isVideoRouteActive by remember { mutableStateOf(false) }

            LaunchedEffect(isVideoRouteActive) {
                if (!isVideoRouteActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        setPictureInPictureParams(
                            android.app.PictureInPictureParams.Builder()
                                .setAutoEnterEnabled(false)
                                .build()
                        )
                    }
                }
            }

            var splashTimedOut by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (externalUriState.value == null) {
                    audioViewModel.restoreLastSessionIfEnabled()
                }
                delay(450L)
                splashTimedOut = true
            }
            val isStartupReady = libraryState.hasLoadedCache || splashTimedOut
            LaunchedEffect(isStartupReady) {
                if (isStartupReady) {
                    keepSplashOnScreen = false
                }
            }

            val rootView = LocalView.current
            DisposableEffect(libraryViewModel, isStartupReady) {
                if (!isStartupReady) {
                    return@DisposableEffect onDispose { }
                }
                val targetView = window?.decorView ?: rootView
                val posted = Runnable {
                    val elapsedMs = app.recordFirstFrameRendered()
                    libraryViewModel.onFirstFrameRendered(elapsedMs)
                }
                targetView.post(posted)
                onDispose {
                    targetView.removeCallbacks(posted)
                }
            }

            PixashTheme(
                themeMode = libraryState.themeMode,
                activeMedia = if (isVideoRouteActive) null else audioState.currentItem
            ) {
                if (isStartupReady) {
                    PixashRoot(
                        libraryViewModel = libraryViewModel,
                        audioViewModel = audioViewModel,
                        videoViewModel = videoViewModel,
                        libraryState = libraryState,
                        audioState = audioState,
                        incomingExternalUri = externalUriState.value,
                        onConsumeExternalUri = { externalUriState.value = null },
                        openNowPlaying = openNowPlayingTrigger.value,
                        onConsumeOpenNowPlaying = { openNowPlayingTrigger.value = false },
                        openVideoPlayer = openVideoPlayerTrigger.value,
                        onConsumeOpenVideoPlayer = { openVideoPlayerTrigger.value = false },
                        openTelegram = openTelegramTrigger.value,
                        onConsumeOpenTelegram = { openTelegramTrigger.value = false },
                        onVideoRouteActiveChange = { isVideoRouteActive = it }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipModeState.value = isInPictureInPictureMode
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(PixashPlaybackService.EXTRA_OPEN_NOW_PLAYING, false)) {
            openNowPlayingTrigger.value = true
        }
        if (intent.getBooleanExtra(VideoBackgroundService.EXTRA_OPEN_VIDEO_PLAYER, false)) {
            openVideoPlayerTrigger.value = true
        }
        if (intent.getBooleanExtra(TelegramSyncWorker.EXTRA_OPEN_TELEGRAM, false)) {
            openTelegramTrigger.value = true
        }
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { externalUriState.value = it }
            }
            Intent.ACTION_SEND -> {
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    externalUriState.value = streamUri
                } else {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                    val urlMatch = Regex("(https?|rtsp|smb|ftp)://\\S+", RegexOption.IGNORE_CASE)
                        .find(sharedText)?.value
                    if (urlMatch != null) {
                        externalUriState.value = Uri.parse(urlMatch)
                    }
                }
            }
        }
    }
}

@Composable
private fun PixashRoot(
    libraryViewModel: LibraryViewModel,
    audioViewModel: AudioPlayerViewModel,
    videoViewModel: VideoPlayerViewModel,
    libraryState: LibraryUiState,
    audioState: AudioPlaybackState,
    incomingExternalUri: Uri?,
    onConsumeExternalUri: () -> Unit,
    openNowPlaying: Boolean,
    onConsumeOpenNowPlaying: () -> Unit,
    openVideoPlayer: Boolean,
    onConsumeOpenVideoPlayer: () -> Unit,
    openTelegram: Boolean,
    onConsumeOpenTelegram: () -> Unit,
    onVideoRouteActiveChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var isVideoRouteActive by remember { mutableStateOf(false) }
    var isNowPlayingRouteActive by remember { mutableStateOf(false) }
    var isAppForeground by remember { mutableStateOf(true) }
    var pendingCrashReport by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val app = context.applicationContext as? PixashApplication
        if (app != null) {
            val elapsed = SystemClock.elapsedRealtime() - app.appStartElapsedMs
            CrashLogManager.logEvent(context, "Timing", "First screen ready (+${elapsed}ms from Application.onCreate)")
        }
        libraryViewModel.ensureVolumeBoostMigrated()
        pendingCrashReport = CrashLogManager.getPendingCrashReport(context)
        if (incomingExternalUri == null) {
            audioViewModel.restoreLastSessionIfEnabled()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        isAppForeground = true
        audioViewModel.setUiVisible(true)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        isAppForeground = false
        audioViewModel.setUiVisible(false)
        audioViewModel.persistSessionNow()
        videoViewModel.persistProgressNow()
    }

    LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect { entry ->
            val route = entry.destination.route.orEmpty()
            val shortRoute = route.substringAfterLast('.')
            if (shortRoute.isNotBlank()) {
                CrashLogManager.logEvent(context, "Timing", "Screen route -> $shortRoute")
            }
            val videoActive = route.contains("VideoPlayerRoute")
            isVideoRouteActive = videoActive
            isNowPlayingRouteActive = route.contains("NowPlayingRoute")
            onVideoRouteActiveChange(videoActive)
        }
    }

    var showSortSheet by remember { mutableStateOf(false) }
    var showNetworkDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showVideoQueueSheet by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var optionsItem by remember { mutableStateOf<MediaItemModel?>(null) }
    var playlistTargetItem by remember { mutableStateOf<MediaItemModel?>(null) }
    var detailsItem by remember { mutableStateOf<MediaItemModel?>(null) }
    var detailsInfo by remember { mutableStateOf<MediaDetailsInfo?>(null) }
    var editInfoTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var renameTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var artworkTargetItem by remember { mutableStateOf<MediaItemModel?>(null) }
    var cropImageUri by remember { mutableStateOf<Uri?>(null) }
    var trimTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var deleteTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var activePendingAction by remember { mutableStateOf<PendingSystemAction?>(null) }
    var playlistOptionsTarget by remember { mutableStateOf<PlaylistSummary?>(null) }
    var renamePlaylistTarget by remember { mutableStateOf<PlaylistSummary?>(null) }
    var thumbnailSourceTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var framePickerTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var folderOptionsTarget by remember { mutableStateOf<FolderGroup?>(null) }
    var renameFolderTarget by remember { mutableStateOf<FolderGroup?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<FolderGroup?>(null) }
    var batchPlaylistItems by remember { mutableStateOf<List<MediaItemModel>?>(null) }
    var requestedOnLaunch by remember { mutableStateOf(false) }
    var showWifiOnlyBlockedDialog by remember { mutableStateOf(false) }
    var pendingCellularVideoConfirm by remember { mutableStateOf<Pair<MediaItemModel, List<MediaItemModel>>?>(null) }
    var pendingPlayedResolveError by remember {
        mutableStateOf<Triple<TelegramPlayedItemEntity, List<TelegramPlayedItemEntity>, TelegramClientManager.ResolvedTelegramMedia>?>(null)
    }
    var isResolvingTelegramItem by remember { mutableStateOf(false) }

    var hasRequestedNotificationOnPlayback by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        CrashLogManager.logEvent(
            context,
            "Notification",
            if (granted) "POST_NOTIFICATIONS granted by user" else "POST_NOTIFICATIONS denied by user"
        )
        if (!granted) {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Enable notifications so playback controls stay on your lock screen.",
                    actionLabel = "Settings",
                    withDismissAction = true,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    runCatching { context.startActivity(settingsIntent) }
                }
            }
        }
    }

    val ensureNotificationPermissionForPlayback = remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasRequestedNotificationOnPlayback) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    hasRequestedNotificationOnPlayback = true
                    CrashLogManager.logEvent(
                        context,
                        "Notification",
                        "Requesting POST_NOTIFICATIONS on first playback tap"
                    )
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    DisposableEffect(context, ensureNotificationPermissionForPlayback) {
        val app = context.applicationContext as? PixashApplication
        app?.playbackController?.setPlaybackNotificationCheckHandler(ensureNotificationPermissionForPlayback)
        onDispose {
            app?.playbackController?.setPlaybackNotificationCheckHandler(null)
        }
    }

    val evaluatePermissions = remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val audioGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val videoGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                val partialVisual = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED

                val state = when {
                    audioGranted && videoGranted -> PermissionState.GRANTED
                    partialVisual || audioGranted || videoGranted -> PermissionState.PARTIAL
                    else -> PermissionState.DENIED
                }
                PermissionAccess(
                    state = state,
                    hasAudioAccess = audioGranted,
                    hasVideoAccess = videoGranted,
                    isPartialVideoAccess = !videoGranted && partialVisual
                )
            } else {
                val storageGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                PermissionAccess(
                    state = if (storageGranted) PermissionState.GRANTED else PermissionState.DENIED,
                    hasAudioAccess = storageGranted,
                    hasVideoAccess = storageGranted,
                    isPartialVideoAccess = false
                )
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val evaluated = evaluatePermissions()
        libraryViewModel.onPermissionsUpdated(evaluated)
        if (evaluated.hasAudioAccess || evaluated.hasVideoAccess || evaluated.isPartialVideoAccess) {
            libraryViewModel.refreshLibrary()
        }
    }

    // Re-check permissions immediately when returning from System App Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val evaluated = evaluatePermissions()
        libraryViewModel.onPermissionsUpdated(evaluated)
    }

    LaunchedEffect(Unit) {
        val current = evaluatePermissions()
        libraryViewModel.onPermissionsUpdated(current, deferScanUntilFirstFrame = true)
        if (!requestedOnLaunch && current.state != PermissionState.GRANTED) {
            requestedOnLaunch = true
            permissionLauncher.launch(requiredPermissions)
        }
    }

    fun playVideoItem(item: MediaItemModel, queue: List<MediaItemModel> = listOf(item)) {
        scope.launch {
            if (!libraryViewModel.verifyReadable(item.uri)) return@launch
            ensureNotificationPermissionForPlayback()
            audioViewModel.pauseForVideo()
            val effectiveQueue = if (queue.any { it.uri == item.uri }) queue else listOf(item)
            val startIndex = effectiveQueue.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
            videoViewModel.loadVideoQueue(effectiveQueue, startIndex)
            navController.navigate(VideoPlayerRoute) {
                launchSingleTop = true
            }
        }
    }

    fun isRemoteTelegramStream(item: MediaItemModel): Boolean {
        if (!item.uri.startsWith("tg://", ignoreCase = true)) return false
        val path = item.filePath
        return path.isNullOrBlank() || !java.io.File(path).exists()
    }

    fun playVideoWithTelegramChecks(item: MediaItemModel, queue: List<MediaItemModel> = listOf(item)) {
        if (isRemoteTelegramStream(item)) {
            if (libraryState.streamTelegramWifiOnly && !libraryViewModel.isOnUnmeteredWifi()) {
                showWifiOnlyBlockedDialog = true
                return
            }
            if (libraryViewModel.isOnMobileOrMeteredNetwork()) {
                pendingCellularVideoConfirm = item to queue
                return
            }
        }
        playVideoItem(item, queue)
    }

    fun playAudioWithTelegramChecks(
        queue: List<MediaItemModel>,
        index: Int,
        sourceLabel: String = "Songs",
        navigateToNowPlaying: Boolean = true
    ) {
        val target = queue.getOrNull(index) ?: queue.firstOrNull()
        if (target != null && isRemoteTelegramStream(target) &&
            libraryState.streamTelegramWifiOnly && !libraryViewModel.isOnUnmeteredWifi()
        ) {
            showWifiOnlyBlockedDialog = true
            return
        }
        videoViewModel.stopBackgroundPlayIfActive()
        audioViewModel.playAudio(queue, index, sourceLabel = sourceLabel)
        if (navigateToNowPlaying) {
            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
        }
    }

    fun playFromTelegramPlayedItem(
        item: TelegramPlayedItemEntity,
        listItems: List<TelegramPlayedItemEntity>,
        shuffle: Boolean = false
    ) {
        val target = if (shuffle && listItems.isNotEmpty()) listItems.random() else item
        if (libraryState.streamTelegramWifiOnly && !libraryViewModel.isOnUnmeteredWifi()) {
            showWifiOnlyBlockedDialog = true
            return
        }
        scope.launch {
            isResolvingTelegramItem = true
            val res = try {
                libraryViewModel.resolveTelegramPlayedItem(target)
            } finally {
                isResolvingTelegramItem = false
            }
            when (res) {
                is TelegramClientManager.ResolvedTelegramMedia.Ready -> {
                    val freshModel = telegramMediaToModel(res.entity)
                    val baseQueue = listItems
                        .filter { it.isVideo == target.isVideo }
                        .map { played ->
                            if (played.messageKey == target.messageKey) freshModel
                            else telegramPlayedItemToModel(played)
                        }
                        .ifEmpty { listOf(freshModel) }
                    val orderedQueue = if (shuffle && baseQueue.size > 1) {
                        listOf(freshModel) + baseQueue.filter { it.uri != freshModel.uri }.shuffled()
                    } else {
                        baseQueue
                    }
                    if (freshModel.isVideo) {
                        playVideoWithTelegramChecks(freshModel, orderedQueue)
                    } else {
                        val idx = orderedQueue.indexOfFirst { it.uri == freshModel.uri }.coerceAtLeast(0)
                        playAudioWithTelegramChecks(orderedQueue, idx, sourceLabel = "Telegram")
                    }
                }
                is TelegramClientManager.ResolvedTelegramMedia.Unavailable,
                is TelegramClientManager.ResolvedTelegramMedia.LoggedOut,
                is TelegramClientManager.ResolvedTelegramMedia.NetworkError -> {
                    pendingPlayedResolveError = Triple(target, listItems, res)
                }
            }
        }
    }

    fun openAndSavePickedMedia(uri: Uri) {
        scope.launch {
            val scheme = uri.scheme?.lowercase().orEmpty()
            val isNetworkUri = scheme == "http" || scheme == "https" || scheme == "rtsp" ||
                scheme == "smb" || scheme == "ftp"
            if (!isNetworkUri) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val item = libraryViewModel.resolveAndSavePickedMedia(uri) ?: return@launch
            if (isNetworkUri) {
                libraryViewModel.addRecentNetworkStream(uri.toString())
            }
            if (item.isVideo) {
                playVideoItem(item)
            } else {
                videoViewModel.stopBackgroundPlayIfActive()
                audioViewModel.playAudio(listOf(item), 0)
                navController.navigate(NowPlayingRoute) {
                    launchSingleTop = true
                }
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) openAndSavePickedMedia(uri)
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            cropImageUri = uri
        } else {
            artworkTargetItem = null
        }
    }

    val intentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = activePendingAction
        activePendingAction = null
        if (action != null) {
            libraryViewModel.handleIntentSenderResult(
                action = action,
                approved = result.resultCode == Activity.RESULT_OK,
                onRemovedFromQueue = audioViewModel::removeTrackFromQueue
            )
        }
    }

    val writeSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val action = activePendingAction
        activePendingAction = null
        if (action != null) {
            val granted = Settings.System.canWrite(context)
            libraryViewModel.handleIntentSenderResult(action, approved = granted)
        }
    }

    LaunchedEffect(libraryState.pendingSystemAction) {
        val action = libraryState.pendingSystemAction ?: return@LaunchedEffect
        activePendingAction = action
        libraryViewModel.clearPendingSystemAction()
        when (action) {
            is PendingSystemAction.DeleteIntentSender -> {
                intentSenderLauncher.launch(IntentSenderRequest.Builder(action.intentSender).build())
            }
            is PendingSystemAction.BatchDeleteIntentSender -> {
                intentSenderLauncher.launch(IntentSenderRequest.Builder(action.intentSender).build())
            }
            is PendingSystemAction.RenameIntentSender -> {
                intentSenderLauncher.launch(IntentSenderRequest.Builder(action.intentSender).build())
            }
            is PendingSystemAction.WriteSettingsForRingtone -> {
                val intent = Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
                writeSettingsLauncher.launch(intent)
            }
        }
    }

    LaunchedEffect(detailsItem, editInfoTarget) {
        val target = detailsItem ?: editInfoTarget
        detailsInfo = if (target != null) {
            libraryViewModel.loadMediaDetails(target)
        } else null
    }

    LaunchedEffect(incomingExternalUri) {
        if (incomingExternalUri != null) {
            openAndSavePickedMedia(incomingExternalUri)
            onConsumeExternalUri()
        }
    }

    LaunchedEffect(openNowPlaying) {
        if (openNowPlaying && audioState.currentItem != null) {
            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
            onConsumeOpenNowPlaying()
        }
    }

    LaunchedEffect(openVideoPlayer) {
        if (openVideoPlayer && videoViewModel.uiState.value.mediaItem != null) {
            navController.navigate(VideoPlayerRoute) { launchSingleTop = true }
            onConsumeOpenVideoPlayer()
        }
    }

    LaunchedEffect(openTelegram) {
        if (openTelegram) {
            libraryViewModel.selectTab(MediaTab.TELEGRAM)
            navController.popBackStack(LibraryRoute, inclusive = false)
            onConsumeOpenTelegram()
        }
    }

    LaunchedEffect(libraryState.statusMessage) {
        val msg = libraryState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        libraryViewModel.clearStatus()
    }

    val lyricsError by remember(audioViewModel) {
        audioViewModel.lyricsState.map { it.errorMessage }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)
    val bgVideoError by remember(videoViewModel) {
        videoViewModel.uiState.map { it.errorMessage }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)

    val activeError = libraryState.errorMessage
        ?: audioState.errorMessage
        ?: lyricsError
        ?: if (!isVideoRouteActive) bgVideoError else null
    LaunchedEffect(activeError) {
        if (activeError != null) {
            snackbarHostState.showSnackbar(activeError)
            libraryViewModel.clearError()
            audioViewModel.clearError()
            audioViewModel.clearLyricsError()
            if (!isVideoRouteActive) {
                videoViewModel.clearError()
            }
        }
    }

    LiquidGlassBackground(
        animateAurora = isNowPlayingRouteActive && audioState.isPlaying && isAppForeground && !isVideoRouteActive,
        suppressBackgroundCanvas = isVideoRouteActive
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = LibraryRoute
            ) {
                composable<LibraryRoute> {
                    var activeTelegramVm by remember { mutableStateOf<TelegramViewModel?>(null) }
                    var tgSearchActive by remember { mutableStateOf(false) }
                    var tgSearchQuery by remember { mutableStateOf("") }

                    LibraryScreen(
                        uiState = libraryState,
                        audioState = audioState,
                        audioPositionMsFlow = audioViewModel.positionMs,
                        onSelectTab = libraryViewModel::selectTab,
                        onToggleSearch = libraryViewModel::setSearchActive,
                        onSearchQueryChange = libraryViewModel::setSearchQuery,
                        onOpenSort = { showSortSheet = true },
                        onToggleFolderView = libraryViewModel::toggleFolderView,
                        onSelectFolder = libraryViewModel::selectFolder,
                        onCycleTheme = libraryViewModel::cycleThemeMode,
                        onOpenSettings = {
                            navController.navigate(SettingsRoute) { launchSingleTop = true }
                        },
                        onRefresh = libraryViewModel::refreshLibrary,
                        onOpenExternalFile = {
                            openDocumentLauncher.launch(
                                arrayOf(
                                    "audio/*",
                                    "video/*",
                                    "application/ogg",
                                    "application/x-matroska"
                                )
                            )
                        },
                        onRequestPermissions = {
                            permissionLauncher.launch(requiredPermissions)
                        },
                        onOpenAppSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        },
                        onPlaySong = { list, index ->
                            videoViewModel.stopBackgroundPlayIfActive()
                            val sourceLabel = when {
                                libraryState.selectedFolderPath != null ->
                                    "Folder: ${list.getOrNull(index)?.folderName ?: "Folder"}"
                                else -> "Songs"
                            }
                            audioViewModel.playAudio(list, index, sourceLabel)
                        },
                        onPlayVideo = { video ->
                            val videoQueue = libraryState.videos
                            playVideoWithTelegramChecks(video, videoQueue.ifEmpty { listOf(video) })
                        },
                        onOpenRecent = { history ->
                            val found = libraryViewModel.findMediaByUri(history.mediaUri)
                                ?: MediaItemModel(
                                    id = history.mediaId,
                                    uri = history.mediaUri,
                                    title = history.title,
                                    artist = history.subtitle,
                                    album = "",
                                    albumArtUri = history.albumArtUri,
                                    durationMs = history.durationMs,
                                    sizeBytes = 0L,
                                    dateAddedSec = 0L,
                                    folderName = "",
                                    folderPath = "",
                                    mimeType = if (history.isVideo) "video/*" else "audio/*",
                                    isVideo = history.isVideo,
                                    formatLabel = if (history.isVideo) "VIDEO" else "AUDIO"
                                )
                            if (found.isVideo) {
                                playVideoWithTelegramChecks(found, libraryState.videos.ifEmpty { listOf(found) })
                            } else {
                                playAudioWithTelegramChecks(
                                    queue = listOf(found),
                                    index = 0,
                                    sourceLabel = if (found.uri.startsWith("tg://", ignoreCase = true)) "Telegram" else "Recent",
                                    navigateToNowPlaying = false
                                )
                            }
                        },
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onItemMoreClick = { optionsItem = it },
                        onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                        onOpenPlaylist = { playlistId ->
                            navController.navigate(PlaylistDetailRoute(playlistId))
                        },
                        onPlaylistMoreClick = { playlistOptionsTarget = it },
                        onOpenNowPlaying = {
                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                        },
                        onToggleAudioPlayPause = audioViewModel::togglePlayPause,
                        onNextAudio = audioViewModel::next,
                        onSelectVideoFilter = libraryViewModel::setVideoFilter,
                        onToggleVideoGridView = libraryViewModel::toggleVideoGridView,
                        onOpenNetworkStream = { showNetworkDialog = true },
                        onOpenHistory = { showHistoryDialog = true },
                        onOpenVideoQueue = { showVideoQueueSheet = true },
                        onOpenCast = { showCastDialog = true },
                        onFolderMoreClick = { folderOptionsTarget = it },
                        onBatchAddToPlaylist = { batchPlaylistItems = it },
                        onBatchShare = { items ->
                            val intent = libraryViewModel.buildMultiShareIntent(items)
                            if (intent != null) {
                                context.startActivity(intent)
                            } else {
                                libraryViewModel.showError("Unable to share selected files.")
                            }
                        },
                        onBatchDelete = { items ->
                            libraryViewModel.deleteMediaBatch(
                                items = items,
                                summaryLabel = "Deleted ${items.size} item(s)",
                                onRemovedFromQueue = audioViewModel::removeTrackFromQueue
                            )
                        },
                        onOpenCustomize = {
                            navController.navigate(CustomizeRoute) { launchSingleTop = true }
                        },
                        onSelectDecoderMode = libraryViewModel::setVideoDecoderMode,
                        onSelectDamagedVideoAction = libraryViewModel::setDamagedVideoAction,
                        onSetAutoPlayNext = libraryViewModel::setAutoPlayNextEnabled,
                        onSelectSeekStepSeconds = libraryViewModel::setSeekStepSeconds,
                        onSetAutoPip = libraryViewModel::setAutoPipEnabled,
                        onSelectDefaultAudioLanguage = libraryViewModel::setDefaultAudioLanguage,
                        onSelectDefaultSubtitleLanguage = libraryViewModel::setDefaultSubtitleLanguage,
                        onSetGestureSeek = libraryViewModel::setGestureSeekEnabled,
                        onSetGestureBrightness = libraryViewModel::setGestureBrightnessEnabled,
                        onSetGestureVolume = libraryViewModel::setGestureVolumeEnabled,
                        onSetGestureDoubleTap = libraryViewModel::setGestureDoubleTapEnabled,
                        onSetGesturePinchZoom = libraryViewModel::setGesturePinchZoomEnabled,
                        onSelectThemeMode = libraryViewModel::setThemeMode,
                        onSelectSubtitleSize = libraryViewModel::setSubtitleSize,
                        onSelectVolumeBoost = libraryViewModel::setVolumeBoostOption,
                        onSetFolderViewSongs = libraryViewModel::setFolderViewSongs,
                        onSetFolderViewVideos = libraryViewModel::setFolderViewVideos,
                        onSetRestoreLastSession = libraryViewModel::setRestoreLastSessionOnLaunch,
                        onUnhideFolder = libraryViewModel::unhideFolder,
                        onDismissBatteryHint = libraryViewModel::dismissBatteryHint,
                        onOpenTelegram = {
                            libraryViewModel.selectTab(MediaTab.TELEGRAM)
                        },
                        onSaveTelegramCredentials = libraryViewModel::saveTelegramCredentials,
                        onClearTelegramCredentials = libraryViewModel::clearTelegramCredentials,
                        onSelectTelegramSyncInterval = libraryViewModel::setTelegramSyncIntervalMinutes,
                        onSelectTelegramTempLimit = libraryViewModel::setTelegramTempStorageLimitMb,
                        onClearTelegramCache = libraryViewModel::clearTelegramCache,
                        onRefreshTelegramCacheUsage = libraryViewModel::refreshTelegramCacheUsage,
                        onSetAutoAddPlayedTelegram = libraryViewModel::setAutoAddPlayedTelegramToList,
                        onSetStreamTelegramWifiOnly = libraryViewModel::setStreamTelegramWifiOnly,
                        onResetTelegramMobileData = libraryViewModel::resetTelegramMobileDataBytes,
                        onLogOutTelegram = libraryViewModel::logOutTelegramFromSettings,
                        onPlayTelegramPlayedItem = { item, list ->
                            playFromTelegramPlayedItem(item, list, shuffle = false)
                        },
                        onPlayAllTelegramPlayed = { isVideo, shuffle ->
                            val list = if (isVideo) libraryState.telegramPlayedVideos else libraryState.telegramPlayedSongs
                            val first = list.firstOrNull()
                            if (first != null) {
                                playFromTelegramPlayedItem(first, list, shuffle = shuffle)
                            }
                        },
                        onToggleFavoriteTelegramPlayedItem = { item ->
                            libraryViewModel.toggleFavorite(telegramPlayedItemToModel(item))
                        },
                        onAddTelegramPlayedToPlaylist = { item ->
                            playlistTargetItem = telegramPlayedItemToModel(item)
                        },
                        onRemoveTelegramPlayedItem = libraryViewModel::removeTelegramPlayedItem,
                        onClearTelegramPlayedList = libraryViewModel::clearTelegramPlayedList,
                        onSelectTelegramPlayedSort = libraryViewModel::setTelegramPlayedSort,
                        onSelectTelegramPlayedChannel = libraryViewModel::setTelegramPlayedChannelFilter,
                        onSaveScrollPosition = libraryViewModel::saveScrollPosition,
                        isTelegramSearchActive = tgSearchActive,
                        telegramSearchQuery = tgSearchQuery,
                        onToggleTelegramSearch = { active ->
                            tgSearchActive = active
                            if (!active) tgSearchQuery = ""
                            activeTelegramVm?.setSearchActive(active)
                            if (!active) activeTelegramVm?.setSearchQuery("")
                        },
                        onTelegramSearchQueryChange = { q ->
                            tgSearchQuery = q
                            activeTelegramVm?.setSearchQuery(q)
                        },
                        onRefreshTelegram = {
                            activeTelegramVm?.refreshCurrent()
                        },
                        telegramContent = { bottomOverlayPadding ->
                            val app = context.applicationContext as PixashApplication
                            val telegramViewModel: TelegramViewModel = viewModel(
                                factory = TelegramViewModel.Factory(
                                    appContext = app,
                                    credentialsStore = app.telegramCredentialsStore,
                                    clientManager = app.telegramClientManager,
                                    repository = app.telegramRepository,
                                    downloadManager = app.telegramDownloadManager,
                                    mediaRepository = app.mediaRepository
                                )
                            )
                            val tgState by telegramViewModel.uiState.collectAsStateWithLifecycle()

                            DisposableEffect(telegramViewModel) {
                                activeTelegramVm = telegramViewModel
                                telegramViewModel.setSearchActive(tgSearchActive)
                                telegramViewModel.setSearchQuery(tgSearchQuery)
                                onDispose {
                                    if (activeTelegramVm === telegramViewModel) {
                                        activeTelegramVm = null
                                    }
                                    libraryViewModel.refreshTelegramSessionBadge()
                                }
                            }
                            LaunchedEffect(tgState.isSearchActive, tgState.searchQuery) {
                                tgSearchActive = tgState.isSearchActive
                                tgSearchQuery = tgState.searchQuery
                            }
                            LaunchedEffect(tgState.statusMessage) {
                                val msg = tgState.statusMessage ?: return@LaunchedEffect
                                snackbarHostState.showSnackbar(msg)
                                telegramViewModel.clearStatus()
                            }
                            LaunchedEffect(tgState.pendingShareLink) {
                                val link = tgState.pendingShareLink ?: return@LaunchedEffect
                                telegramViewModel.consumePendingShareLink()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, link)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Telegram link"))
                                }.onFailure {
                                    libraryViewModel.showError("No app available to share this link.")
                                }
                            }
                            LaunchedEffect(tgState.pendingOpenLink) {
                                val link = tgState.pendingOpenLink ?: return@LaunchedEffect
                                telegramViewModel.consumePendingOpenLink()
                                val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
                                runCatching {
                                    context.startActivity(viewIntent)
                                }.onFailure {
                                    libraryViewModel.showError("Unable to open link in Telegram or browser.")
                                }
                            }
                            LaunchedEffect(tgState.authState is TelegramAuthState.Ready) {
                                libraryViewModel.refreshTelegramSessionBadge()
                            }

                            TelegramScreen(
                                uiState = tgState,
                                onBack = { libraryViewModel.selectTab(MediaTab.SONGS) },
                                onOpenSettings = {
                                    navController.navigate(SettingsRoute) { launchSingleTop = true }
                                },
                                onRetryConnect = telegramViewModel::retryConnect,
                                onSubmitPhone = telegramViewModel::submitPhoneNumber,
                                onSubmitCode = telegramViewModel::submitAuthCode,
                                onSubmitPassword = telegramViewModel::submitPassword,
                                onLogOut = telegramViewModel::logOut,
                                onSelectChannel = telegramViewModel::selectChannel,
                                onTogglePinChannel = telegramViewModel::togglePinChannel,
                                onToggleFoldersView = telegramViewModel::toggleFoldersView,
                                onToggleSearch = telegramViewModel::setSearchActive,
                                onSearchQueryChange = telegramViewModel::setSearchQuery,
                                onSelectSort = telegramViewModel::setSort,
                                onRefresh = telegramViewModel::refreshCurrent,
                                onLoadMore = telegramViewModel::loadNextPage,
                                onPlayVideo = { video, queue ->
                                    playVideoWithTelegramChecks(video, queue)
                                },
                                onPlayAudio = { queue, index ->
                                    playAudioWithTelegramChecks(queue, index, sourceLabel = "Telegram")
                                },
                                onDismissError = telegramViewModel::clearError,
                                onToggleDownloadsView = telegramViewModel::toggleDownloadsView,
                                onToggleSelectItem = telegramViewModel::toggleItemSelection,
                                onSelectAll = telegramViewModel::selectAllVisible,
                                onClearSelection = telegramViewModel::clearSelection,
                                onDownloadItem = telegramViewModel::downloadMedia,
                                onDownloadSelected = telegramViewModel::downloadSelected,
                                onPauseDownload = telegramViewModel::pauseDownload,
                                onResumeDownload = telegramViewModel::resumeDownload,
                                onCancelDownload = telegramViewModel::cancelDownload,
                                onRemoveDownload = telegramViewModel::removeDownload,
                                onSaveToDevice = telegramViewModel::saveToDevice,
                                onPlayNext = { tgItem ->
                                    val model = tgItem.mediaModel
                                    if (model.isVideo) {
                                        libraryViewModel.playVideoNext(model)
                                    } else {
                                        audioViewModel.playNext(model)
                                        libraryViewModel.showStatus("Playing next: ${model.title}")
                                    }
                                },
                                onAddToQueue = { tgItem ->
                                    val model = tgItem.mediaModel
                                    if (model.isVideo) {
                                        libraryViewModel.addVideoToQueue(model)
                                    } else {
                                        audioViewModel.addToQueue(model)
                                        libraryViewModel.showStatus("Added to queue: ${model.title}")
                                    }
                                },
                                onAddToPlaylist = { tgItem ->
                                    playlistTargetItem = tgItem.mediaModel
                                },
                                onToggleFavorite = telegramViewModel::toggleFavorite,
                                onShareLink = { tgItem ->
                                    telegramViewModel.requestShareLink(tgItem.chatId, tgItem.messageId)
                                },
                                onShowDetails = telegramViewModel::showDetails,
                                onDismissDetails = telegramViewModel::dismissDetails,
                                onOpenInTelegram = { tgItem ->
                                    telegramViewModel.requestOpenInTelegram(tgItem.chatId, tgItem.messageId)
                                },
                                onPlayAll = {
                                    val plan = telegramViewModel.buildPlayQueueFor(item = null, shuffle = false)
                                    if (plan != null) {
                                        if (plan.isVideo) {
                                            playVideoWithTelegramChecks(plan.queue[plan.startIndex], plan.queue)
                                        } else {
                                            playAudioWithTelegramChecks(plan.queue, plan.startIndex, sourceLabel = plan.channelTitle)
                                        }
                                    }
                                },
                                onShuffleAll = {
                                    val plan = telegramViewModel.buildPlayQueueFor(item = null, shuffle = true)
                                    if (plan != null) {
                                        if (plan.isVideo) {
                                            playVideoWithTelegramChecks(plan.queue[plan.startIndex], plan.queue)
                                        } else {
                                            playAudioWithTelegramChecks(plan.queue, plan.startIndex, sourceLabel = plan.channelTitle)
                                        }
                                    }
                                },
                                embeddedInTab = true,
                                bottomContentPadding = bottomOverlayPadding,
                                channelsScrollPosition = libraryState.scrollPositions[ScrollTabKeys.TELEGRAM_CHANNELS] ?: TabScrollPosition(),
                                mediaScrollPosition = libraryState.scrollPositions[ScrollTabKeys.TELEGRAM_MEDIA] ?: TabScrollPosition(),
                                onSaveChannelsScroll = { idx, off ->
                                    libraryViewModel.saveScrollPosition(ScrollTabKeys.TELEGRAM_CHANNELS, idx, off)
                                },
                                onSaveMediaScroll = { idx, off ->
                                    libraryViewModel.saveScrollPosition(ScrollTabKeys.TELEGRAM_MEDIA, idx, off)
                                },
                                playedSongs = libraryState.telegramPlayedSongs,
                                playedVideos = libraryState.telegramPlayedVideos,
                                playedSongsTotalCount = libraryState.telegramPlayedSongsTotalCount,
                                playedVideosTotalCount = libraryState.telegramPlayedVideosTotalCount,
                                playedSongsSort = libraryState.telegramPlayedSongsSort,
                                playedVideosSort = libraryState.telegramPlayedVideosSort,
                                playedSongsChannelFilter = libraryState.telegramPlayedSongsChannelFilter,
                                playedVideosChannelFilter = libraryState.telegramPlayedVideosChannelFilter,
                                playedChannelsSongs = libraryState.telegramPlayedChannelsSongs,
                                playedChannelsVideos = libraryState.telegramPlayedChannelsVideos,
                                onOpenPlayedList = telegramViewModel::openPlayedList,
                                onPlayPlayedItem = { item, list ->
                                    playFromTelegramPlayedItem(item, list, shuffle = false)
                                },
                                onPlayAllPlayedList = { isVideo, shuffle ->
                                    val list = if (isVideo) libraryState.telegramPlayedVideos else libraryState.telegramPlayedSongs
                                    val first = list.firstOrNull()
                                    if (first != null) {
                                        playFromTelegramPlayedItem(first, list, shuffle = shuffle)
                                    }
                                },
                                onToggleFavoritePlayedItem = { item ->
                                    libraryViewModel.toggleFavorite(telegramPlayedItemToModel(item))
                                },
                                onAddPlayedItemToPlaylist = { item ->
                                    playlistTargetItem = telegramPlayedItemToModel(item)
                                },
                                onRemovePlayedItem = libraryViewModel::removeTelegramPlayedItem,
                                onClearPlayedList = libraryViewModel::clearTelegramPlayedList,
                                onSelectPlayedSort = libraryViewModel::setTelegramPlayedSort,
                                onSelectPlayedChannel = libraryViewModel::setTelegramPlayedChannelFilter
                            )
                        }
                    )
                }

                composable<NowPlayingRoute> {
                    val equalizerState by audioViewModel.equalizerState.collectAsStateWithLifecycle()
                    val visualizerState by audioViewModel.visualizerState.collectAsStateWithLifecycle()
                    val lyricsState by audioViewModel.lyricsState.collectAsStateWithLifecycle()
                    val currentItem = audioState.currentItem
                    val currentUri = currentItem?.uri
                    val matchingVideo = remember(currentUri, currentItem?.title, libraryState.videos) {
                        findMatchingVideoForAudio(currentItem, libraryState.videos)
                    }
                    val relatedTracks = remember(currentUri, currentItem?.artist, currentItem?.album, libraryState.songs) {
                        if (currentItem == null) emptyList()
                        else {
                            val sameArtist = libraryState.songs.filter {
                                it.uri != currentItem.uri &&
                                    (it.artist.equals(currentItem.artist, ignoreCase = true) ||
                                        (currentItem.album.isNotBlank() && it.album.equals(currentItem.album, ignoreCase = true)) ||
                                        it.folderPath == currentItem.folderPath)
                            }
                            val fallback = libraryState.songs.filter { it.uri != currentItem.uri && it !in sameArtist }
                            (sameArtist + fallback).take(15)
                        }
                    }
                    NowPlayingScreen(
                        audioState = audioState,
                        equalizerState = equalizerState,
                        visualizerState = visualizerState,
                        lyricsState = lyricsState,
                        isFavorite = currentUri != null && currentUri in libraryState.favoriteUris,
                        onBack = { navController.popBackStack() },
                        onTogglePlayPause = audioViewModel::togglePlayPause,
                        onNext = audioViewModel::next,
                        onPrevious = audioViewModel::previous,
                        onSeekTo = audioViewModel::seekTo,
                        onToggleShuffle = audioViewModel::toggleShuffle,
                        onCycleRepeat = audioViewModel::cycleRepeat,
                        onSetSpeed = audioViewModel::setPlaybackSpeed,
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onAddToPlaylist = { playlistTargetItem = it },
                        onSetEqualizerEnabled = audioViewModel::setEqualizerEnabled,
                        onSelectPreset = audioViewModel::selectEqualizerPreset,
                        onSetBandLevel = audioViewModel::setEqualizerBand,
                        onSetBassBoost = audioViewModel::setBassBoost,
                        onSetVirtualizer = audioViewModel::setVirtualizer,
                        onSetLoudnessGain = audioViewModel::setLoudnessGain,
                        onSetSleepTimer = audioViewModel::setSleepTimer,
                        onSetSleepTimerMinutes = audioViewModel::setSleepTimerMinutes,
                        onSkipToQueueIndex = audioViewModel::skipToIndex,
                        onStartVisualizer = audioViewModel::startVisualizer,
                        onStopVisualizer = audioViewModel::stopVisualizer,
                        onToggleVisualizerMode = audioViewModel::toggleVisualizerMode,
                        onLoadManualLrc = audioViewModel::loadManualLrcUri,
                        onLinkLyricsFolder = audioViewModel::linkLyricsFolderUri,
                        onRescanLyrics = audioViewModel::rescanLyricsForCurrentTrack,
                        onAdjustLyricSync = audioViewModel::adjustLyricSyncDelay,
                        onResetLyricSync = audioViewModel::resetLyricSyncDelay,
                        matchingVideoItem = matchingVideo,
                        onSwitchToVideo = { vid ->
                            playVideoItem(vid, libraryState.videos.ifEmpty { listOf(vid) })
                        },
                        onOpenCast = { showCastDialog = true },
                        onItemMoreClick = { optionsItem = it },
                        onMoveQueueItem = audioViewModel::moveQueueItem,
                        onRemoveQueueItemAt = audioViewModel::removeQueueItemAt,
                        relatedTracks = relatedTracks,
                        onSelectRelatedTrack = { track ->
                            val list = relatedTracks.ifEmpty { listOf(track) }
                            val idx = list.indexOfFirst { it.uri == track.uri }.coerceAtLeast(0)
                            videoViewModel.stopBackgroundPlayIfActive()
                            audioViewModel.playAudio(list, idx)
                        },
                        onLoadMediaDetails = libraryViewModel::loadMediaDetails,
                        customizeConfig = libraryState.playerCustomize,
                        onOpenCustomize = {
                            navController.navigate(CustomizeRoute) { launchSingleTop = true }
                        },
                        onRetryPlayback = audioViewModel::retryCurrent,
                        positionMsFlow = audioViewModel.positionMs
                    )
                }

                composable<VideoPlayerRoute> {
                    val videoState by videoViewModel.uiState.collectAsStateWithLifecycle()
                    VideoPlayerScreen(
                        viewModel = videoViewModel,
                        uiState = videoState,
                        onBack = { navController.popBackStack() },
                        onOpenCast = { showCastDialog = true },
                        onRescanLibrary = {
                            libraryViewModel.refreshLibrary()
                            libraryViewModel.showStatus("Rescanning media library...")
                        }
                    )
                }

                composable<SettingsRoute> {
                    SettingsScreen(
                        uiState = libraryState,
                        onBack = { navController.popBackStack() },
                        onOpenCustomize = {
                            navController.navigate(CustomizeRoute) { launchSingleTop = true }
                        },
                        onSelectDecoderMode = libraryViewModel::setVideoDecoderMode,
                        onSelectDamagedVideoAction = libraryViewModel::setDamagedVideoAction,
                        onSetAutoPlayNext = libraryViewModel::setAutoPlayNextEnabled,
                        onSelectSeekStepSeconds = libraryViewModel::setSeekStepSeconds,
                        onSetAutoPip = libraryViewModel::setAutoPipEnabled,
                        onSelectDefaultAudioLanguage = libraryViewModel::setDefaultAudioLanguage,
                        onSelectDefaultSubtitleLanguage = libraryViewModel::setDefaultSubtitleLanguage,
                        onSetGestureSeek = libraryViewModel::setGestureSeekEnabled,
                        onSetGestureBrightness = libraryViewModel::setGestureBrightnessEnabled,
                        onSetGestureVolume = libraryViewModel::setGestureVolumeEnabled,
                        onSetGestureDoubleTap = libraryViewModel::setGestureDoubleTapEnabled,
                        onSetGesturePinchZoom = libraryViewModel::setGesturePinchZoomEnabled,
                        onSelectThemeMode = libraryViewModel::setThemeMode,
                        onSelectSubtitleSize = libraryViewModel::setSubtitleSize,
                        onSelectVolumeBoost = libraryViewModel::setVolumeBoostOption,
                        onSetFolderViewSongs = libraryViewModel::setFolderViewSongs,
                        onSetFolderViewVideos = libraryViewModel::setFolderViewVideos,
                        onSetRestoreLastSession = libraryViewModel::setRestoreLastSessionOnLaunch,
                        onUnhideFolder = libraryViewModel::unhideFolder,
                        onDismissBatteryHint = libraryViewModel::dismissBatteryHint,
                        onSaveTelegramCredentials = libraryViewModel::saveTelegramCredentials,
                        onClearTelegramCredentials = libraryViewModel::clearTelegramCredentials,
                        onSelectTelegramSyncInterval = libraryViewModel::setTelegramSyncIntervalMinutes,
                        onSelectTelegramTempLimit = libraryViewModel::setTelegramTempStorageLimitMb,
                        onClearTelegramCache = libraryViewModel::clearTelegramCache,
                        onRefreshTelegramCacheUsage = libraryViewModel::refreshTelegramCacheUsage,
                        onSetAutoAddPlayedTelegram = libraryViewModel::setAutoAddPlayedTelegramToList,
                        onSetStreamTelegramWifiOnly = libraryViewModel::setStreamTelegramWifiOnly,
                        onResetTelegramMobileData = libraryViewModel::resetTelegramMobileDataBytes,
                        onOpenTelegram = {
                            libraryViewModel.selectTab(MediaTab.TELEGRAM)
                            navController.popBackStack(LibraryRoute, inclusive = false)
                        },
                        onLogOutTelegram = libraryViewModel::logOutTelegramFromSettings
                    )
                }

                composable<CustomizeRoute> {
                    CustomizeScreen(
                        config = libraryState.playerCustomize,
                        currentSongTitle = audioState.currentItem?.title,
                        currentSongArtist = audioState.currentItem?.artist,
                        onUpdateConfig = { updated -> libraryViewModel.updatePlayerCustomize { updated } },
                        onResetDefault = libraryViewModel::resetPlayerCustomize,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PlaylistDetailRoute> { backStackEntry ->
                    val route = backStackEntry.toRoute<PlaylistDetailRoute>()
                    val playlist by libraryViewModel.observePlaylist(route.playlistId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    val items by libraryViewModel.observePlaylistItems(route.playlistId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    PlaylistDetailScreen(
                        playlist = playlist,
                        items = items,
                        allLibraryMedia = libraryState.songs + libraryState.videos,
                        onBack = { navController.popBackStack() },
                        onPlayAudioList = { list, index ->
                            playAudioWithTelegramChecks(
                                queue = list,
                                index = index,
                                sourceLabel = "Playlist: ${playlist?.name ?: "Playlist"}"
                            )
                        },
                        onPlayVideo = { video ->
                            val playlistVideos = items.filter { it.isVideo }
                            playVideoWithTelegramChecks(video, playlistVideos.ifEmpty { listOf(video) })
                        },
                        onRenamePlaylist = { newName ->
                            libraryViewModel.renamePlaylist(route.playlistId, newName)
                        },
                        onDeletePlaylist = {
                            libraryViewModel.deletePlaylist(route.playlistId)
                        },
                        onAddItem = { item ->
                            libraryViewModel.addItemToPlaylist(route.playlistId, item)
                        },
                        onRemoveItem = { mediaUri ->
                            libraryViewModel.removeItemFromPlaylist(route.playlistId, mediaUri)
                        }
                    )
                }

            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                Snackbar(snackbarData = data)
            }
        }
    }

    if (showSortSheet) {
        SortBottomSheet(
            currentOption = libraryState.sortOption,
            currentOrder = libraryState.sortOrder,
            onSelect = libraryViewModel::setSort,
            onDismiss = { showSortSheet = false }
        )
    }

    if (showNetworkDialog) {
        NetworkStreamDialog(
            recentStreams = libraryState.recentNetworkStreams,
            savedSources = libraryState.networkSources,
            browsingSource = libraryState.browsingSource,
            browsingPath = libraryState.browsingPath,
            networkEntries = libraryState.networkEntries,
            isLoadingNetwork = libraryState.isLoadingNetwork,
            networkError = libraryState.networkError,
            discoveredLanHosts = libraryState.discoveredLanHosts,
            isDiscoveringLan = libraryState.isDiscoveringLan,
            onPlayStreamUrl = { url ->
                showNetworkDialog = false
                libraryViewModel.addRecentNetworkStream(url)
                val item = libraryViewModel.buildNetworkMediaItem(url)
                if (item.isVideo) {
                    playVideoItem(item)
                } else {
                    videoViewModel.stopBackgroundPlayIfActive()
                    audioViewModel.playAudio(listOf(item), 0)
                    navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                }
            },
            onRemoveRecentStream = libraryViewModel::removeRecentNetworkStream,
            onSaveAndBrowseSource = libraryViewModel::saveAndBrowseNetworkSource,
            onBrowseSource = libraryViewModel::browseNetworkSource,
            onCloseBrowser = libraryViewModel::closeNetworkSourceBrowser,
            onDeleteSource = libraryViewModel::deleteNetworkSource,
            onPlayNetworkEntry = { entry, source ->
                showNetworkDialog = false
                val item = libraryViewModel.buildPlayableItemForNetworkEntry(entry, source)
                if (item.isVideo) {
                    val siblingItems = libraryState.networkEntries
                        .filter { !it.isDirectory && it.isVideo }
                        .map { libraryViewModel.buildPlayableItemForNetworkEntry(it, source) }
                    playVideoItem(item, siblingItems.ifEmpty { listOf(item) })
                } else {
                    val siblingAudio = libraryState.networkEntries
                        .filter { !it.isDirectory && !it.isVideo }
                        .map { libraryViewModel.buildPlayableItemForNetworkEntry(it, source) }
                    val idx = siblingAudio.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                    videoViewModel.stopBackgroundPlayIfActive()
                    audioViewModel.playAudio(siblingAudio.ifEmpty { listOf(item) }, idx)
                    navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                }
            },
            onScanLan = libraryViewModel::scanLanHosts,
            onDismiss = { showNetworkDialog = false }
        )
    }

    if (showHistoryDialog) {
        HistoryDialog(
            history = libraryState.allHistory,
            onPlayHistoryItem = { entry ->
                val found = libraryViewModel.findMediaByUri(entry.mediaUri)
                    ?: MediaItemModel(
                        id = entry.mediaId,
                        uri = entry.mediaUri,
                        title = entry.title,
                        artist = entry.subtitle,
                        album = "",
                        albumArtUri = entry.albumArtUri,
                        durationMs = entry.durationMs,
                        sizeBytes = 0L,
                        dateAddedSec = 0L,
                        folderName = "",
                        folderPath = "",
                        mimeType = if (entry.isVideo) "video/*" else "audio/*",
                        isVideo = entry.isVideo,
                        formatLabel = if (entry.isVideo) "VIDEO" else "AUDIO"
                    )
                if (found.isVideo) {
                    playVideoWithTelegramChecks(found, libraryState.videos.ifEmpty { listOf(found) })
                } else {
                    playAudioWithTelegramChecks(listOf(found), 0, sourceLabel = "History")
                }
            },
            onClearHistory = libraryViewModel::clearAllHistory,
            onDismiss = { showHistoryDialog = false }
        )
    }

    if (showVideoQueueSheet) {
        VideoQueueBottomSheet(
            queue = libraryState.videoQueue,
            currentIndex = libraryState.videoQueueCurrentIndex,
            onJumpToIndex = { idx ->
                val target = libraryState.videoQueue.getOrNull(idx)
                showVideoQueueSheet = false
                if (target != null) {
                    playVideoItem(target, libraryState.videoQueue)
                }
            },
            onReorder = libraryViewModel::reorderVideoQueue,
            onRemoveAt = libraryViewModel::removeFromVideoQueue,
            onClearQueue = libraryViewModel::clearVideoQueue,
            onDismiss = { showVideoQueueSheet = false }
        )
    }

    if (showCastDialog) {
        val castMedia = videoViewModel.uiState.value.mediaItem ?: audioState.currentItem
        CastDeviceDialog(
            devices = libraryState.castDevices,
            isDiscovering = libraryState.isDiscoveringCast,
            activeDeviceName = libraryState.activeCastDeviceName,
            onRefresh = libraryViewModel::refreshCastDevices,
            onSelectDevice = { device ->
                libraryViewModel.castMediaToDevice(device, castMedia)
            },
            onDismiss = { showCastDialog = false }
        )
    }

    optionsItem?.let { item ->
        val isFav = item.uri in libraryState.favoriteUris
        MediaItemOptionsSheet(
            item = item,
            isFavorite = isFav,
            onPlayNext = {
                if (item.isVideo) {
                    libraryViewModel.playVideoNext(item)
                } else {
                    audioViewModel.playNext(item)
                    libraryViewModel.showStatus("Playing next: ${item.title}")
                }
            },
            onAddToQueue = {
                if (item.isVideo) {
                    libraryViewModel.addVideoToQueue(item)
                } else {
                    audioViewModel.addToQueue(item)
                    libraryViewModel.showStatus("Added to queue: ${item.title}")
                }
            },
            onToggleFavorite = {
                libraryViewModel.toggleFavorite(item)
                libraryViewModel.showStatus(
                    if (isFav) "Removed from favorites" else "Added to favorites"
                )
            },
            onAddToPlaylist = { playlistTargetItem = item },
            onEditInfo = { editInfoTarget = item },
            onRenameFile = { renameTarget = item },
            onChangeArtwork = {
                if (item.isVideo) {
                    thumbnailSourceTarget = item
                } else {
                    artworkTargetItem = item
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            },
            onTrimAudio = { trimTarget = item },
            onSetAsRingtone = { libraryViewModel.setAsRingtone(item) },
            onShare = {
                val shareIntent = libraryViewModel.buildShareIntent(item)
                if (shareIntent != null) {
                    context.startActivity(shareIntent)
                } else {
                    libraryViewModel.showError("Unable to share this file.")
                }
            },
            onShowDetails = { detailsItem = item },
            onDelete = { deleteTarget = item },
            onDismiss = { optionsItem = null }
        )
    }

    playlistTargetItem?.let { item ->
        AddToPlaylistSheet(
            playlists = libraryState.playlists,
            onSelectPlaylist = { playlistId ->
                libraryViewModel.addItemToPlaylist(playlistId, item)
                libraryViewModel.showStatus("Added \"${item.title}\" to playlist")
            },
            onCreateNewPlaylist = { showCreatePlaylistDialog = true },
            onDismiss = { playlistTargetItem = null }
        )
    }

    batchPlaylistItems?.let { selectedList ->
        AddToPlaylistSheet(
            playlists = libraryState.playlists,
            onSelectPlaylist = { playlistId ->
                selectedList.forEach { libraryViewModel.addItemToPlaylist(playlistId, it) }
                libraryViewModel.showStatus("Added ${selectedList.size} item(s) to playlist")
            },
            onCreateNewPlaylist = { showCreatePlaylistDialog = true },
            onDismiss = { batchPlaylistItems = null }
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.create_playlist),
            confirmLabel = stringResource(R.string.create),
            onConfirm = { name ->
                libraryViewModel.createPlaylist(name)
                libraryViewModel.showStatus("Created playlist \"$name\"")
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    playlistOptionsTarget?.let { pl ->
        PlaylistOptionsSheet(
            playlist = pl,
            onRename = { renamePlaylistTarget = pl },
            onDelete = {
                libraryViewModel.deletePlaylist(pl.id)
                libraryViewModel.showStatus("Deleted playlist \"${pl.name}\"")
            },
            onDismiss = { playlistOptionsTarget = null }
        )
    }

    renamePlaylistTarget?.let { pl ->
        PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            initialName = pl.name,
            confirmLabel = stringResource(R.string.save),
            onConfirm = { newName ->
                libraryViewModel.renamePlaylist(pl.id, newName)
                libraryViewModel.showStatus("Playlist renamed to \"$newName\"")
            },
            onDismiss = { renamePlaylistTarget = null }
        )
    }

    detailsItem?.let { item ->
        MediaDetailsDialog(
            item = item,
            details = detailsInfo,
            onDismiss = { detailsItem = null }
        )
    }

    editInfoTarget?.let { item ->
        EditTrackInfoDialog(
            item = item,
            details = detailsInfo,
            onSave = { title, artist, album, genre, year ->
                libraryViewModel.saveTrackMetadata(
                    item = item,
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year,
                    onUpdatedItem = audioViewModel::updateTrackInQueue
                )
            },
            onDismiss = { editInfoTarget = null }
        )
    }

    renameTarget?.let { item ->
        RenameFileDialog(
            item = item,
            onConfirm = { newName ->
                libraryViewModel.renameMedia(item, newName)
            },
            onDismiss = { renameTarget = null }
        )
    }

    val pickedArtUri = cropImageUri
    val artTarget = artworkTargetItem
    if (pickedArtUri != null && artTarget != null) {
        CropImageDialog(
            imageUri = pickedArtUri,
            aspectRatio = if (artTarget.isVideo) 16f / 9f else 1f,
            onApply = { zoom, ox, oy ->
                libraryViewModel.saveCustomArtwork(
                    item = artTarget,
                    sourceImageUri = pickedArtUri,
                    zoom = zoom,
                    offsetXFraction = ox,
                    offsetYFraction = oy,
                    onUpdatedItem = audioViewModel::updateTrackInQueue
                )
                cropImageUri = null
                artworkTargetItem = null
            },
            onDismiss = {
                cropImageUri = null
                artworkTargetItem = null
            }
        )
    }

    thumbnailSourceTarget?.let { target ->
        ThumbnailSourceDialog(
            onPickFromVideo = {
                framePickerTarget = target
                thumbnailSourceTarget = null
            },
            onPickFromGallery = {
                artworkTargetItem = target
                thumbnailSourceTarget = null
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { thumbnailSourceTarget = null }
        )
    }

    framePickerTarget?.let { target ->
        VideoFramePickerDialog(
            item = target,
            isProcessing = libraryState.isProcessingEdit,
            onExtractFrame = { posMs ->
                libraryViewModel.extractVideoFramePreview(target.uri, posMs)
            },
            onApplyFrame = { posMs ->
                libraryViewModel.saveVideoFrameThumbnail(
                    item = target,
                    positionMs = posMs,
                    onUpdatedItem = audioViewModel::updateTrackInQueue
                )
                framePickerTarget = null
            },
            onDismiss = { framePickerTarget = null }
        )
    }

    folderOptionsTarget?.let { folder ->
        FolderOptionsSheet(
            folder = folder,
            onRenameFolder = { renameFolderTarget = folder },
            onHideFolder = { libraryViewModel.hideFolder(folder) },
            onDeleteFolderWithMedia = { deleteFolderTarget = folder },
            onDismiss = { folderOptionsTarget = null }
        )
    }

    renameFolderTarget?.let { folder ->
        RenameFolderDialog(
            folder = folder,
            onConfirm = { newName -> libraryViewModel.renameFolderDisplayName(folder, newName) },
            onResetDefault = { libraryViewModel.renameFolderDisplayName(folder, "") },
            onDismiss = { renameFolderTarget = null }
        )
    }

    deleteFolderTarget?.let { folder ->
        DeleteFolderWarningDialog(
            folder = folder,
            isProcessing = libraryState.isProcessingEdit,
            onConfirmDelete = {
                libraryViewModel.deleteFolderWithAllMedia(
                    folder = folder,
                    onRemovedFromQueue = audioViewModel::removeTrackFromQueue
                )
                deleteFolderTarget = null
            },
            onDismiss = { deleteFolderTarget = null }
        )
    }

    trimTarget?.let { item ->
        TrimAudioDialog(
            item = item,
            isProcessing = libraryState.isProcessingEdit,
            onTrim = { startMs, endMs, outputName ->
                libraryViewModel.trimAudio(item, startMs, endMs, outputName)
                trimTarget = null
            },
            onDismiss = { trimTarget = null }
        )
    }

    deleteTarget?.let { item ->
        DeleteConfirmationDialog(
            item = item,
            onConfirm = {
                libraryViewModel.deleteMedia(
                    item = item,
                    onRemovedFromQueue = audioViewModel::removeTrackFromQueue
                )
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (isResolvingTelegramItem) {
        val glass = LocalPixashColors.current
        LiquidGlassDialog(onDismissRequest = {}) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = glass.folderTintIcon,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.4.dp
                )
                Text(
                    text = "Connecting to Telegram stream…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textPrimary
                )
            }
        }
    }

    if (showWifiOnlyBlockedDialog) {
        val glass = LocalPixashColors.current
        LiquidGlassDialog(onDismissRequest = { showWifiOnlyBlockedDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Wi-Fi Only Streaming",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = "Streaming Telegram files on mobile data is turned off in Settings > Telegram.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showWifiOnlyBlockedDialog = false }) {
                        Text("Close", color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            showWifiOnlyBlockedDialog = false
                            navController.navigate(SettingsRoute) { launchSingleTop = true }
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("wifi_only_open_settings_button")
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    pendingCellularVideoConfirm?.let { (video, queue) ->
        val glass = LocalPixashColors.current
        LiquidGlassDialog(onDismissRequest = { pendingCellularVideoConfirm = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Stream on mobile data?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                val sizeLabel = if (video.sizeBytes > 0L) formatFileSize(video.sizeBytes) else "Unknown size"
                Text(
                    text = "\"${video.title}\" ($sizeLabel) will stream over mobile data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { pendingCellularVideoConfirm = null }) {
                        Text("Cancel", color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            pendingCellularVideoConfirm = null
                            playVideoItem(video, queue)
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("confirm_cellular_stream_button")
                    ) {
                        Text(
                            text = "Stream Video",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    pendingPlayedResolveError?.let { (item, listItems, errResult) ->
        val glass = LocalPixashColors.current
        LiquidGlassDialog(onDismissRequest = { pendingPlayedResolveError = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val (title, body, actionLabel) = when (errResult) {
                    is TelegramClientManager.ResolvedTelegramMedia.Unavailable -> Triple(
                        "No longer available",
                        errResult.message,
                        "Remove"
                    )
                    is TelegramClientManager.ResolvedTelegramMedia.LoggedOut -> Triple(
                        "Sign in to Telegram",
                        errResult.message,
                        "Login"
                    )
                    is TelegramClientManager.ResolvedTelegramMedia.NetworkError -> Triple(
                        "Unable to reach Telegram",
                        errResult.message,
                        "Retry"
                    )
                    is TelegramClientManager.ResolvedTelegramMedia.Ready -> Triple("", "", "")
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { pendingPlayedResolveError = null }) {
                        Text("Close", color = glass.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPill(
                        selected = true,
                        onClick = {
                            pendingPlayedResolveError = null
                            when (errResult) {
                                is TelegramClientManager.ResolvedTelegramMedia.Unavailable -> {
                                    libraryViewModel.removeTelegramPlayedItem(item.messageKey)
                                }
                                is TelegramClientManager.ResolvedTelegramMedia.LoggedOut -> {
                                    libraryViewModel.selectTab(MediaTab.TELEGRAM)
                                    navController.popBackStack(LibraryRoute, inclusive = false)
                                }
                                is TelegramClientManager.ResolvedTelegramMedia.NetworkError -> {
                                    playFromTelegramPlayedItem(item, listItems, shuffle = false)
                                }
                                is TelegramClientManager.ResolvedTelegramMedia.Ready -> Unit
                            }
                        },
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("tg_played_resolve_action_button")
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    pendingCrashReport?.let { crashText ->
        CrashReportDialog(
            title = "Pixash Play closed unexpectedly",
            subtitle = "A diagnostic crash log was captured from the previous session.",
            reportText = crashText,
            onShare = {
                CrashLogManager.createShareDiagnosticLogIntent(context)?.let { shareIntent ->
                    context.startActivity(shareIntent)
                }
            },
            onDismiss = {
                CrashLogManager.clearPendingCrash(context)
                pendingCrashReport = null
            }
        )
    }
}
