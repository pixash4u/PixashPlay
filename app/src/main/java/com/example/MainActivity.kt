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
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.ui.vault.MakePrivateDialog
import com.example.ui.vault.PrivateMoveProgressDialog
import com.example.ui.vault.PrivateSettingsSection
import com.example.ui.vault.PrivateVaultScreen
import com.example.vault.MakePrivateResult
import com.example.vault.PrivateVaultBiometricKey
import com.example.vault.PrivateStorageMode
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.PlaylistSummary
import com.example.data.model.AppMode
import com.example.data.model.AudioLibraryChip
import com.example.data.model.AudioNavTab
import com.example.data.model.FolderGroup
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaTab
import com.example.data.model.ScrollTabKeys
import com.example.data.model.TabScrollPosition
import com.example.data.model.VideoMiniPlayerStyle
import com.example.data.repository.MediaDetailsInfo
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
import com.example.ui.components.SetVideoClassificationDialog
import com.example.ui.components.SortBottomSheet
import com.example.ui.components.SystemPipVideoOverlay
import com.example.ui.components.ThumbnailSourceDialog
import com.example.ui.components.TmdbFixMatchDialog
import com.example.ui.components.TrimAudioDialog
import com.example.ui.components.VideoFramePickerDialog
import com.example.ui.components.VideoMiniPlayer
import com.example.ui.components.VideoQueueBottomSheet
import com.example.ui.components.VideoTitleOverrideDialog
import com.example.ui.screens.CrashReportDialog
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.online.OnlineMediaType
import com.example.ui.online.OnlineCommunityScreen
import com.example.ui.online.OnlineViewModel
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.buildPipParams
import com.example.ui.screens.shouldAllowVideoPip
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashTheme
import com.example.ui.viewmodel.AudioPlayerViewModel
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.LyricsUiState
import com.example.ui.viewmodel.PendingSystemAction
import com.example.ui.viewmodel.PermissionAccess
import com.example.ui.viewmodel.PermissionState
import com.example.ui.viewmodel.SystemPipExitAction
import com.example.ui.viewmodel.VideoPlayerUiState
import com.example.ui.viewmodel.VideoPlayerViewModel
import com.example.ui.viewmodel.decideSystemPipExitAction
import com.example.ui.viewmodel.findMatchingVideoForAudio
import com.example.util.CrashLogManager
import kotlinx.coroutines.Job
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

@Serializable
object PrivateVaultRoute

@Serializable
object OnlineRoute

class MainActivity : FragmentActivity() {

    private var externalUriState = mutableStateOf<Uri?>(null)
    private var openNowPlayingTrigger = mutableStateOf(false)
    private var openVideoPlayerTrigger = mutableStateOf(false)
    private var inPipModeState = mutableStateOf(false)
    private var screenOffReceiver: android.content.BroadcastReceiver? = null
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
                    videoTimelineThumbnailer = app.videoTimelineThumbnailer,
                    tmdbRepository = app.tmdbRepository,
                    videoTrackScanner = app.videoTrackScanner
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
                    localStreamProxyServer = app.localStreamProxyServer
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
                activeMedia = if (isVideoRouteActive) null else audioState.currentItem,
                customizeConfig = libraryState.playerCustomize
            ) {
                if (isStartupReady) {
                    PixashRoot(
                        libraryViewModel = libraryViewModel,
                        audioViewModel = audioViewModel,
                        videoViewModel = videoViewModel,
                        libraryState = libraryState,
                        audioState = audioState,
                        inPipMode = inPipModeState.value,
                        incomingExternalUri = externalUriState.value,
                        onConsumeExternalUri = { externalUriState.value = null },
                        openNowPlaying = openNowPlayingTrigger.value,
                        onConsumeOpenNowPlaying = { openNowPlayingTrigger.value = false },
                        openVideoPlayer = openVideoPlayerTrigger.value,
                        onConsumeOpenVideoPlayer = { openVideoPlayerTrigger.value = false },
                        onVideoRouteActiveChange = { isVideoRouteActive = it }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (screenOffReceiver == null) {
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(ctx: android.content.Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                        (application as? PixashApplication)?.privateVaultManager?.onScreenOff()
                    }
                }
            }
            screenOffReceiver = receiver
            runCatching {
                registerReceiver(receiver, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF))
            }
        }
    }

    override fun onDestroy() {
        screenOffReceiver?.let { r ->
            runCatching { unregisterReceiver(r) }
        }
        screenOffReceiver = null
        super.onDestroy()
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
    inPipMode: Boolean,
    incomingExternalUri: Uri?,
    onConsumeExternalUri: () -> Unit,
    openNowPlaying: Boolean,
    onConsumeOpenNowPlaying: () -> Unit,
    openVideoPlayer: Boolean,
    onConsumeOpenVideoPlayer: () -> Unit,
    onVideoRouteActiveChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context as? ComponentActivity }
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val videoState by videoViewModel.uiState.collectAsStateWithLifecycle()

    var isVideoRouteActive by remember { mutableStateOf(false) }
    var isLibraryRouteActive by remember { mutableStateOf(true) }
    var isNowPlayingRouteActive by remember { mutableStateOf(false) }
    var isAppForeground by remember { mutableStateOf(true) }
    var pendingCrashReport by remember { mutableStateOf<String?>(null) }
    var isPrivateRouteActive by remember { mutableStateOf(false) }

    val vaultManager = (context.applicationContext as PixashApplication).privateVaultManager
    val vaultMoveProgress by vaultManager.moveProgress.collectAsStateWithLifecycle()
    val vaultIsUnlocked by vaultManager.isUnlocked.collectAsStateWithLifecycle()
    var makePrivateTargetItems by remember { mutableStateOf<List<MediaItemModel>?>(null) }
    var makePrivateTargetFolder by remember { mutableStateOf<FolderGroup?>(null) }

    val vaultDeleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val approved = result.resultCode == Activity.RESULT_OK
        scope.launch {
            val msg = vaultManager.finalizePendingMoveDeletes(approved)
            libraryViewModel.showStatus(msg)
        }
    }

    val canUseBiometrics = remember(context) {
        val mgr = BiometricManager.from(context)
        mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    // Lock listener: immediately halt private playback and exit Private vault screen
    DisposableEffect(vaultManager, navController) {
        vaultManager.setOnLockListener {
            scope.launch {
                audioViewModel.stopAndClearIfPrivate()
                videoViewModel.stopAndClearIfPrivate()
                val curRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
                if (curRoute.contains("PrivateVaultRoute")) {
                    navController.popBackStack()
                }
            }
        }
        onDispose { }
    }

    // Auto-lock on background / foreground using user preference
    DisposableEffect(lifecycleOwner, libraryState.vaultAutoLock) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> vaultManager.onAppBackgrounded(libraryState.vaultAutoLock)
                Lifecycle.Event.ON_START -> vaultManager.onAppForegrounded(libraryState.vaultAutoLock)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // FLAG_SECURE on Private vault screens and while any private media is playing (unless user opts in)
    val shouldSecureWindow = !libraryState.allowScreenshotsInPrivate && (
        isPrivateRouteActive ||
            (isVideoRouteActive && videoState.isPrivateItem) ||
            (isNowPlayingRouteActive && audioState.isPrivate)
        )
    DisposableEffect(shouldSecureWindow, activity) {
        val window = activity?.window
        if (shouldSecureWindow) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (shouldSecureWindow) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val showVideoMiniPlayer = !isVideoRouteActive &&
        !videoState.isPrivateItem &&
        videoState.isMiniPlayerActive &&
        videoState.mediaItem != null &&
        !inPipMode
    val hasDockedVideoMiniPlayer = showVideoMiniPlayer &&
        videoState.videoMiniPlayerStyle == VideoMiniPlayerStyle.DOCKED

    // Playing any audio replaces the active video mini player with the audio mini player
    LaunchedEffect(audioState.isPlaying) {
        if (audioState.isPlaying && !isVideoRouteActive && videoViewModel.uiState.value.mediaItem != null) {
            videoViewModel.closeMiniPlayer()
        }
    }

    var wasInPipMode by remember { mutableStateOf(false) }
    var pendingPipExitCheck by remember { mutableStateOf(false) }
    var pipExitCheckJob by remember { mutableStateOf<Job?>(null) }

    fun handleSystemPipExpanded() {
        val currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
        if (!currentRoute.contains("VideoPlayerRoute") && videoViewModel.uiState.value.mediaItem != null) {
            videoViewModel.expandFromMiniPlayer()
            navController.navigate(VideoPlayerRoute) { launchSingleTop = true }
        }
    }

    LaunchedEffect(inPipMode) {
        if (inPipMode) {
            pipExitCheckJob?.cancel()
            pipExitCheckJob = null
            pendingPipExitCheck = false
            wasInPipMode = true
        } else if (wasInPipMode) {
            wasInPipMode = false
            pendingPipExitCheck = true
            pipExitCheckJob?.cancel()
            pipExitCheckJob = scope.launch {
                delay(180L)
                if (pendingPipExitCheck) {
                    pendingPipExitCheck = false
                    val isStarted = activity?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true
                    when (decideSystemPipExitAction(isStarted)) {
                        SystemPipExitAction.EXPANDED_TO_APP -> handleSystemPipExpanded()
                        SystemPipExitAction.DISMISSED_BY_USER -> videoViewModel.onSystemPipDismissed()
                    }
                }
            }
        }
    }

    // System Picture-in-Picture works only for non-private playing video, never audio or private vault media
    val allowSystemVideoPip = videoState.mediaItem != null &&
        !videoState.isPrivateItem &&
        (isVideoRouteActive || videoState.isMiniPlayerActive) &&
        shouldAllowVideoPip(
            autoPipEnabled = videoState.autoPipEnabled,
            isPlaying = videoState.isPlaying,
            backgroundAudioOnly = videoState.backgroundAudioOnly
        )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
        DisposableEffect(activity, allowSystemVideoPip, videoState.videoWidth, videoState.videoHeight) {
            runCatching {
                activity.setPictureInPictureParams(
                    buildPipParams(
                        videoWidth = videoState.videoWidth,
                        videoHeight = videoState.videoHeight,
                        sourceRect = null,
                        autoEnter = allowSystemVideoPip
                    )
                )
            }
            onDispose { }
        }
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && activity != null) {
        DisposableEffect(activity, allowSystemVideoPip, videoState.videoWidth, videoState.videoHeight) {
            val listener = Runnable {
                if (allowSystemVideoPip) {
                    val params = buildPipParams(
                        videoWidth = videoState.videoWidth,
                        videoHeight = videoState.videoHeight,
                        sourceRect = null,
                        autoEnter = false
                    )
                    runCatching { activity.enterPictureInPictureMode(params) }
                }
            }
            activity.addOnUserLeaveHintListener(listener)
            onDispose { activity.removeOnUserLeaveHintListener(listener) }
        }
    }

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
        if (pendingPipExitCheck) {
            pendingPipExitCheck = false
            pipExitCheckJob?.cancel()
            pipExitCheckJob = null
            handleSystemPipExpanded()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        isAppForeground = false
        audioViewModel.setUiVisible(false)
        audioViewModel.persistSessionNow()
        if (pendingPipExitCheck) {
            pendingPipExitCheck = false
            pipExitCheckJob?.cancel()
            pipExitCheckJob = null
            videoViewModel.onSystemPipDismissed()
        } else {
            val enteringPip = activity?.isInPictureInPictureMode == true
            videoViewModel.onAppBackgrounded(isEnteringSystemPip = enteringPip)
        }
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
            isLibraryRouteActive = route.contains("LibraryRoute")
            isNowPlayingRouteActive = route.contains("NowPlayingRoute")
            isPrivateRouteActive = route.contains("PrivateVaultRoute")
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
    var setVideoTypeTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var titleOverrideTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var fixMatchTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var folderOptionsTarget by remember { mutableStateOf<FolderGroup?>(null) }
    var renameFolderTarget by remember { mutableStateOf<FolderGroup?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<FolderGroup?>(null) }
    var batchPlaylistItems by remember { mutableStateOf<List<MediaItemModel>?>(null) }
    var requestedOnLaunch by remember { mutableStateOf(false) }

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

    fun playVideoItem(
        item: MediaItemModel,
        queue: List<MediaItemModel> = listOf(item),
        overrideStartPosMs: Long? = null
    ) {
        scope.launch {
            if (!libraryViewModel.verifyReadable(item.uri)) return@launch
            ensureNotificationPermissionForPlayback()
            audioViewModel.pauseAndClearForVideo()
            val effectiveQueue = if (queue.any { it.uri == item.uri }) queue else listOf(item)
            val startIndex = effectiveQueue.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
            videoViewModel.loadVideoQueue(
                effectiveQueue,
                startIndex,
                overrideStartPosMs = overrideStartPosMs
            )
            navController.navigate(VideoPlayerRoute) {
                launchSingleTop = true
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
            videoViewModel.expandFromMiniPlayer()
            navController.navigate(VideoPlayerRoute) { launchSingleTop = true }
            onConsumeOpenVideoPlayer()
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
        animateAurora = false,
        suppressBackgroundCanvas = isVideoRouteActive || isNowPlayingRouteActive || (inPipMode && videoState.mediaItem != null)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 700.dp
            NavHost(
                navController = navController,
                startDestination = LibraryRoute
            ) {
                composable<LibraryRoute> {
                    val hasExternalModalOpen = showSortSheet ||
                        showNetworkDialog ||
                        showHistoryDialog ||
                        showVideoQueueSheet ||
                        showCastDialog ||
                        showCreatePlaylistDialog ||
                        optionsItem != null ||
                        playlistTargetItem != null ||
                        detailsItem != null ||
                        editInfoTarget != null ||
                        renameTarget != null ||
                        (cropImageUri != null && artworkTargetItem != null) ||
                        trimTarget != null ||
                        deleteTarget != null ||
                        playlistOptionsTarget != null ||
                        renamePlaylistTarget != null ||
                        thumbnailSourceTarget != null ||
                        framePickerTarget != null ||
                        setVideoTypeTarget != null ||
                        titleOverrideTarget != null ||
                        fixMatchTarget != null ||
                        folderOptionsTarget != null ||
                        renameFolderTarget != null ||
                        deleteFolderTarget != null ||
                        batchPlaylistItems != null ||
                        pendingCrashReport != null
                    LibraryScreen(
                        uiState = libraryState,
                        audioState = audioState,
                        audioPositionMsFlow = audioViewModel.positionMs,
                        isVideoMiniPlayerActive = showVideoMiniPlayer,
                        hasDockedVideoMiniPlayer = hasDockedVideoMiniPlayer,
                        hasActiveVideoSession = videoState.mediaItem != null,
                        hasExternalModalOpen = hasExternalModalOpen,
                        onSelectAppMode = libraryViewModel::selectAppMode,
                        onSelectAudioNavTab = libraryViewModel::selectAudioNavTab,
                        onSelectAudioLibraryChip = libraryViewModel::selectAudioLibraryChip,
                        onSelectVideoNavTab = libraryViewModel::selectVideoNavTab,
                        onSelectTab = libraryViewModel::selectTab,
                        onToggleSearchForMode = libraryViewModel::setSearchActiveForMode,
                        onSearchQueryChangeForMode = libraryViewModel::setSearchQueryForMode,
                        onSubmitSearch = libraryViewModel::submitSearchQuery,
                        onSelectSearchHistory = libraryViewModel::selectSearchHistoryItem,
                        onRemoveSearchHistory = libraryViewModel::removeSearchHistoryItem,
                        onClearSearchHistory = libraryViewModel::clearSearchHistoryForMode,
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
                            playVideoItem(video, videoQueue.ifEmpty { listOf(video) })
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
                                playVideoItem(found, libraryState.videos.ifEmpty { listOf(found) })
                            } else {
                                videoViewModel.stopBackgroundPlayIfActive()
                                audioViewModel.playAudio(listOf(found), 0, sourceLabel = "Recent")
                            }
                        },
                        onToggleFavorite = libraryViewModel::toggleFavorite,
                        onToggleWatchLater = libraryViewModel::toggleWatchLater,
                        onItemMoreClick = { optionsItem = it },
                        onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                        onOpenPlaylist = { playlistId ->
                            navController.navigate(PlaylistDetailRoute(playlistId))
                        },
                        onPlaylistMoreClick = { playlistOptionsTarget = it },
                        onOpenNowPlaying = {
                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                        },
                        onToggleAudioPlayPause = {
                            if (!audioState.isPlaying) {
                                videoViewModel.closeMiniPlayer()
                            }
                            audioViewModel.togglePlayPause()
                        },
                        onNextAudio = audioViewModel::next,
                        onSelectVideoFilter = libraryViewModel::setVideoFilter,
                        onSelectVideoQualityFilter = libraryViewModel::setVideoQualityFilter,
                        onSelectVideoLanguageFilter = libraryViewModel::setVideoLanguageFilter,
                        onClearAllVideoFilters = libraryViewModel::clearAllVideoFilters,
                        onToggleVideoGridView = libraryViewModel::toggleVideoGridView,
                        onOpenOnline = {
                            navController.navigate(OnlineRoute) { launchSingleTop = true }
                        },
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
                        onBatchMakePrivate = { items ->
                            makePrivateTargetItems = items
                        },
                        onOpenPrivateVault = {
                            navController.navigate(PrivateVaultRoute) { launchSingleTop = true }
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
                        onSelectSongsChip = libraryViewModel::selectSongsChip,
                        onPlaySongCollection = { list, index, sourceLabel ->
                            videoViewModel.stopBackgroundPlayIfActive()
                            audioViewModel.playAudio(list, index, sourceLabel)
                        },
                        onShufflePlayAudio = { list, sourceLabel ->
                            videoViewModel.stopBackgroundPlayIfActive()
                            audioViewModel.playAudioShuffled(list, sourceLabel)
                            libraryViewModel.showStatus("Shuffling $sourceLabel")
                        },
                        onAddAllToAudioQueue = { list, sourceLabel ->
                            audioViewModel.addAllToQueue(list, sourceLabel)
                            libraryViewModel.showStatus("Added ${list.size} songs to queue")
                        },
                        onPlayNextAudio = { item ->
                            audioViewModel.playNext(item)
                            libraryViewModel.showStatus("Playing next: ${item.title}")
                        },
                        onSetListeningHistoryEnabled = libraryViewModel::setListeningHistoryEnabled,
                        onClearListeningHistory = libraryViewModel::clearListeningHistory,
                        onSelectTopTracksMinPlays = libraryViewModel::setTopTracksMinPlays,
                        onToggleSongsHomeRowVisibility = libraryViewModel::toggleSongsHomeRowVisibility,
                        onMoveSongsHomeRow = libraryViewModel::moveSongsHomeRow,
                        onRebuildCollections = libraryViewModel::rebuildCollections,
                        onSelectVideosChip = libraryViewModel::selectVideosChip,
                        onChangeVideoViewMode = libraryViewModel::setVideoViewMode,
                        onChangeVideoCardShape = libraryViewModel::setVideoCardShape,
                        onChangeVideoCardsPerRow = libraryViewModel::setVideoCardsPerRow,
                        onSelectVideoCardShapeAll = libraryViewModel::setVideoCardShapeForAllChips,
                        onSelectVideoCardsPerRowAll = libraryViewModel::setVideoCardsPerRowForAllChips,
                        onSelectVideoTitleDisplayMode = libraryViewModel::setVideoTitleDisplayMode,
                        onSelectSortOption = libraryViewModel::setSort,
                        onRemoveContinueWatching = libraryViewModel::removeFromContinueWatching,
                        onClearContinueWatching = libraryViewModel::clearContinueWatching,
                        onShareMedia = { item ->
                            val shareIntent = libraryViewModel.buildShareIntent(item)
                            if (shareIntent != null) {
                                context.startActivity(shareIntent)
                            } else {
                                libraryViewModel.showError("Unable to share this file.")
                            }
                        },
                        onRequestVisibleVideoTracks = libraryViewModel::requestVisibleVideoTracks,
                        onPlayVideoQueue = { item, queue -> playVideoItem(item, queue) },
                        onToggleUseVideoFrameOverride = libraryViewModel::toggleUseVideoFrameOverride,
                        onRequestVisibleVideoThumb = libraryViewModel::requestVisibleVideoThumbnail,
                        onSelectVideoThumbnailPosition = libraryViewModel::setVideoThumbnailPosition,
                        onRegenerateVideoThumbnails = libraryViewModel::regenerateVideoThumbnails,
                        onUpdateVideoClassificationThresholds = libraryViewModel::setVideoClassificationThresholds,
                        onSetFetchTmdbPosters = libraryViewModel::setFetchTmdbPosters,
                        onSetTmdbWifiOnly = libraryViewModel::setTmdbWifiOnly,
                        onSaveTmdbApiKey = libraryViewModel::setTmdbApiKey,
                        onSaveScrollPosition = libraryViewModel::saveScrollPosition
                    )
                }

                composable<NowPlayingRoute>(
                    enterTransition = {
                        slideInVertically(
                            initialOffsetY = { (it * 0.16f).toInt() },
                            animationSpec = tween(260)
                        ) + fadeIn(animationSpec = tween(220))
                    },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                    popExitTransition = {
                        slideOutVertically(
                            targetOffsetY = { (it * 0.22f).toInt() },
                            animationSpec = tween(220)
                        ) + fadeOut(animationSpec = tween(180))
                    }
                ) {
                    val equalizerState by audioViewModel.equalizerState.collectAsStateWithLifecycle()
                    val visualizerState by audioViewModel.visualizerState.collectAsStateWithLifecycle()
                    val lyricsState by audioViewModel.lyricsState.collectAsStateWithLifecycle()
                    val currentItem = audioState.currentItem
                    val currentUri = currentItem?.uri
                    val matchingVideo = remember(
                        currentUri,
                        currentItem?.title,
                        currentItem?.artist,
                        currentItem?.displayName,
                        currentItem?.durationMs,
                        libraryState.videos
                    ) {
                        findMatchingVideoForAudio(currentItem, libraryState.videos)
                    }
                    val relatedTracks = remember(
                        currentUri,
                        currentItem?.artist,
                        currentItem?.album,
                        currentItem?.genre,
                        libraryState.songs,
                        libraryState.notInterestedUris
                    ) {
                        if (currentItem == null) emptyList()
                        else {
                            val blocked = libraryState.notInterestedUris
                            val candidates = libraryState.songs.filter {
                                it.uri != currentItem.uri && it.uri !in blocked
                            }
                            val sameArtistOrAlbum = candidates.filter {
                                (currentItem.artist.isNotBlank() &&
                                    !currentItem.artist.equals("Unknown Artist", ignoreCase = true) &&
                                    it.artist.equals(currentItem.artist, ignoreCase = true)) ||
                                    (currentItem.album.isNotBlank() &&
                                        !currentItem.album.equals("Unknown Album", ignoreCase = true) &&
                                        it.album.equals(currentItem.album, ignoreCase = true))
                            }
                            val sameArtistOrAlbumUris = sameArtistOrAlbum.mapTo(HashSet()) { it.uri }
                            val sameGenre = candidates.filter {
                                it.uri !in sameArtistOrAlbumUris &&
                                    currentItem.genre.isNotBlank() &&
                                    it.genre.equals(currentItem.genre, ignoreCase = true)
                            }
                            val usedUris = (sameArtistOrAlbum + sameGenre).mapTo(HashSet()) { it.uri }
                            val fallback = candidates.filter { it.uri !in usedUris }
                            (sameArtistOrAlbum + sameGenre + fallback).take(20)
                        }
                    }
                    val hasAlbum = currentItem?.album?.isNotBlank() == true &&
                        !currentItem.album.equals("Unknown Album", ignoreCase = true)
                    val hasArtist = currentItem?.artist?.isNotBlank() == true &&
                        !currentItem.artist.equals("Unknown Artist", ignoreCase = true)
                    NowPlayingScreen(
                        audioState = audioState,
                        equalizerState = equalizerState,
                        visualizerState = visualizerState,
                        lyricsState = lyricsState,
                        isFavorite = currentUri != null && currentUri in libraryState.favoriteUris,
                        onBack = { navController.popBackStack() },
                        onTogglePlayPause = {
                            if (!audioState.isPlaying) {
                                videoViewModel.closeMiniPlayer()
                            }
                            audioViewModel.togglePlayPause()
                        },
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
                            val currentAudioPosMs = audioViewModel.positionMs.value.takeIf { it > 0L }
                            playVideoItem(
                                item = vid,
                                queue = libraryState.videos.ifEmpty { listOf(vid) },
                                overrideStartPosMs = currentAudioPosMs
                            )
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
                        positionMsFlow = audioViewModel.positionMs,
                        onNotInterested = { track ->
                            libraryViewModel.markNotInterested(track.uri)
                            if (audioState.queue.size > 1) {
                                audioViewModel.next()
                            }
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Marked as not interested",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    libraryViewModel.undoNotInterested(track.uri)
                                }
                            }
                        },
                        onAddToQueue = { track ->
                            audioViewModel.addToQueue(track)
                            libraryViewModel.showStatus("Added to queue: ${track.title}")
                        },
                        onPlayNext = { track ->
                            audioViewModel.playNext(track)
                            libraryViewModel.showStatus("Playing next: ${track.title}")
                        },
                        onGoToAlbum = if (hasAlbum) {
                            { track ->
                                libraryViewModel.selectAppMode(AppMode.AUDIO)
                                libraryViewModel.selectAudioNavTab(AudioNavTab.LIBRARY)
                                libraryViewModel.selectAudioLibraryChip(AudioLibraryChip.ALBUMS)
                                libraryViewModel.setSearchQueryForMode(AppMode.AUDIO, track.album)
                                navController.popBackStack()
                            }
                        } else null,
                        onGoToArtist = if (hasArtist) {
                            { track ->
                                libraryViewModel.selectAppMode(AppMode.AUDIO)
                                libraryViewModel.selectAudioNavTab(AudioNavTab.LIBRARY)
                                libraryViewModel.selectAudioLibraryChip(AudioLibraryChip.ARTISTS)
                                libraryViewModel.setSearchQueryForMode(AppMode.AUDIO, track.artist)
                                navController.popBackStack()
                            }
                        } else null,
                        onEditTrackInfo = { editInfoTarget = it },
                        onChangeThumbnail = { track ->
                            if (track.isVideo) {
                                thumbnailSourceTarget = track
                            } else {
                                artworkTargetItem = track
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        onShare = { track ->
                            val shareIntent = libraryViewModel.buildShareIntent(track)
                            if (shareIntent != null) {
                                context.startActivity(shareIntent)
                            } else {
                                libraryViewModel.showError("Unable to share this file.")
                            }
                        },
                        onMakePrivate = { makePrivateTargetItems = listOf(it) },
                        onDelete = { deleteTarget = it },
                        onShuffleRemainingQueue = audioViewModel::shuffleRemainingQueue,
                        onClearQueue = audioViewModel::clearQueueKeepingCurrent,
                        onSetLyricsTextSize = { size ->
                            libraryViewModel.setLyricsTextSize(size)
                            audioViewModel.setLyricsTextSize(size)
                        }
                    )
                }

                composable<VideoPlayerRoute> {
                    VideoPlayerScreen(
                        viewModel = videoViewModel,
                        uiState = videoState,
                        onBack = { navController.popBackStack() },
                        onOpenCast = { showCastDialog = true },
                        onRescanLibrary = {
                            libraryViewModel.refreshLibrary()
                            libraryViewModel.showStatus("Rescanning media library...")
                        },
                        onShareVideo = { item ->
                            val shareIntent = libraryViewModel.buildShareIntent(item)
                            if (shareIntent != null) {
                                context.startActivity(shareIntent)
                            } else {
                                libraryViewModel.showError("Unable to share this file.")
                            }
                        },
                        onDeleteVideo = { item -> deleteTarget = item },
                        onSetAsRingtone = libraryViewModel::setAsRingtone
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
                        onSelectVideoPlayerControlsMode = libraryViewModel::setVideoPlayerControlsMode,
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
                        onSetListeningHistoryEnabled = libraryViewModel::setListeningHistoryEnabled,
                        onClearListeningHistory = libraryViewModel::clearListeningHistory,
                        onSelectTopTracksMinPlays = libraryViewModel::setTopTracksMinPlays,
                        onToggleSongsHomeRowVisibility = libraryViewModel::toggleSongsHomeRowVisibility,
                        onMoveSongsHomeRow = libraryViewModel::moveSongsHomeRow,
                        onRebuildCollections = libraryViewModel::rebuildCollections,
                        onSelectVideoThumbnailPosition = libraryViewModel::setVideoThumbnailPosition,
                        onRegenerateVideoThumbnails = libraryViewModel::regenerateVideoThumbnails,
                        onSelectVideoTitleDisplayMode = libraryViewModel::setVideoTitleDisplayMode,
                        onSelectVideoCardShapeAll = libraryViewModel::setVideoCardShapeForAllChips,
                        onSelectVideoCardsPerRowAll = libraryViewModel::setVideoCardsPerRowForAllChips,
                        onUpdateVideoClassificationThresholds = libraryViewModel::setVideoClassificationThresholds,
                        onSetFetchTmdbPosters = libraryViewModel::setFetchTmdbPosters,
                        onSetTmdbWifiOnly = libraryViewModel::setTmdbWifiOnly,
                        onSaveTmdbApiKey = libraryViewModel::setTmdbApiKey,
                        onSelectDefaultVideoEffectsPreset = libraryViewModel::setDefaultVideoEffectsPreset,
                        onSetVideoEffectsApplyGlobally = libraryViewModel::setVideoEffectsApplyGlobally,
                        onResetGlobalVideoEffects = libraryViewModel::resetGlobalVideoEffects,
                        onSetGestureHoldSpeedEnabled = libraryViewModel::setGestureHoldSpeedEnabled,
                        onSelectHoldToSpeedValue = libraryViewModel::setHoldToSpeedValue,
                        onSetGestureHoldSlideSpeedEnabled = libraryViewModel::setGestureHoldSlideSpeedEnabled,
                        onSetHoldMuteAbove4x = libraryViewModel::setHoldMuteAbove4x,
                        onSelectVideoStartMode = libraryViewModel::setVideoStartMode,
                        onSetBackMinimizesVideo = libraryViewModel::setBackMinimizesVideoToMiniPlayer,
                        onSelectVideoMiniPlayerStyle = libraryViewModel::setVideoMiniPlayerStyle,
                        onSetPlayVideoAudioInBackground = libraryViewModel::setPlayVideoAudioInBackground,
                        onSetFetchLyricsOnline = libraryViewModel::setFetchLyricsOnline,
                        onSetLyricsTextSize = { size ->
                            libraryViewModel.setLyricsTextSize(size)
                            audioViewModel.setLyricsTextSize(size)
                        },
                        privateSectionContent = {
                            PrivateSettingsSection(
                                vaultManager = vaultManager,
                                hidePrivateFolder = libraryState.hidePrivateFolder,
                                allowScreenshotsInPrivate = libraryState.allowScreenshotsInPrivate,
                                vaultAutoLock = libraryState.vaultAutoLock,
                                canUseBiometrics = canUseBiometrics,
                                onOpenVault = {
                                    navController.navigate(PrivateVaultRoute) { launchSingleTop = true }
                                },
                                onHidePrivateFolderChange = libraryViewModel::setHidePrivateFolder,
                                onAllowScreenshotsChange = libraryViewModel::setAllowScreenshotsInPrivate,
                                onAutoLockChange = libraryViewModel::setVaultAutoLock,
                                onMessage = { libraryViewModel.showStatus(it) }
                            )
                        },
                        onOpenOnline = {
                            navController.navigate(OnlineRoute) { launchSingleTop = true }
                        }
                    )
                }

                composable<OnlineRoute> {
                    val app = context.applicationContext as PixashApplication
                    val onlineViewModel: OnlineViewModel = viewModel(
                        factory = OnlineViewModel.Factory(app.onlineRepository)
                    )
                    OnlineCommunityScreen(
                        viewModel = onlineViewModel,
                        onBack = { navController.popBackStack() },
                        onPlayOnlineMedia = { playUrl, type, title ->
                            val item = libraryViewModel.buildNetworkMediaItem(playUrl).copy(
                                title = title.ifBlank { "Online media" },
                                isVideo = type == OnlineMediaType.VIDEO
                            )
                            if (type == OnlineMediaType.VIDEO) {
                                playVideoItem(item)
                            } else {
                                videoViewModel.stopBackgroundPlayIfActive()
                                audioViewModel.playAudio(listOf(item), 0)
                                navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                            }
                        },
                        onOpenNetworkStream = { showNetworkDialog = true }
                    )
                }

                composable<PrivateVaultRoute> {
                    PrivateVaultScreen(
                        vaultManager = vaultManager,
                        canUseBiometrics = canUseBiometrics,
                        onBack = { navController.popBackStack() },
                        onRequestBiometricUnlock = { onSuccess, onError ->
                            val host = activity as? FragmentActivity
                            if (host == null) {
                                onError("Biometric prompt unavailable.")
                            } else {
                                showVaultBiometricPrompt(host, onSuccess, onError)
                            }
                        },
                        onRequestDeviceCredentialReset = { onSuccess, onError ->
                            val host = activity as? FragmentActivity
                            if (host == null) {
                                onError("Screen lock prompt unavailable.")
                            } else {
                                showDeviceCredentialResetPrompt(host, onSuccess, onError)
                            }
                        },
                        onPlayPrivateVideo = { items, startIndex, privateIds ->
                            audioViewModel.pauseForVideo()
                            videoViewModel.loadPrivateVideoQueue(items, startIndex, privateIds)
                            navController.navigate(VideoPlayerRoute) { launchSingleTop = true }
                        },
                        onPlayPrivateAudio = { items, startIndex, privateIds ->
                            videoViewModel.stopBackgroundPlayIfActive()
                            audioViewModel.playPrivateAudio(items, startIndex, privateIds)
                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                        }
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
                            videoViewModel.stopBackgroundPlayIfActive()
                            audioViewModel.playAudio(
                                list,
                                index,
                                sourceLabel = "Playlist: ${playlist?.name ?: "Playlist"}"
                            )
                            navController.navigate(NowPlayingRoute) { launchSingleTop = true }
                        },
                        onPlayVideo = { video ->
                            val playlistVideos = items.filter { it.isVideo }
                            playVideoItem(video, playlistVideos.ifEmpty { listOf(video) })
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

            val miniFallbackThumbUri = videoState.mediaItem?.uri?.let { uri ->
                val enriched = libraryState.videosCollections.enrichedByUri[uri]
                enriched?.landscapeThumbUri
                    ?: enriched?.backdropLocalPath
                    ?: enriched?.autoThumbPath
                    ?: enriched?.preferredCardArtUri
                    ?: enriched?.posterThumbUri
            }

            if (showVideoMiniPlayer) {
                VideoMiniPlayer(
                    uiState = videoState,
                    exoPlayer = videoViewModel.exoPlayer,
                    positionMsFlow = videoViewModel.positionMsFlow,
                    customizeConfig = libraryState.playerCustomize,
                    isLibraryRouteActive = isLibraryRouteActive,
                    isWideScreen = isWideScreen,
                    fallbackThumbUri = miniFallbackThumbUri,
                    onAttachCompatSurface = videoViewModel::attachCompatibilitySurface,
                    onUpdateCompatSurfaceSize = videoViewModel::updateCompatibilitySurfaceSize,
                    onDetachCompatSurface = videoViewModel::detachCompatibilitySurface,
                    onReportSurfaceError = videoViewModel::reportMiniSurfaceError,
                    onExpand = {
                        videoViewModel.expandFromMiniPlayer()
                        navController.navigate(VideoPlayerRoute) { launchSingleTop = true }
                    },
                    onTogglePlayPause = { videoViewModel.togglePlayPause() },
                    onClose = { videoViewModel.closeMiniPlayer() },
                    onGeometryChanged = videoViewModel::updateFloatingMiniGeometry
                )
            }

            if (inPipMode && !isVideoRouteActive && videoState.mediaItem != null) {
                SystemPipVideoOverlay(
                    uiState = videoState,
                    exoPlayer = videoViewModel.exoPlayer,
                    fallbackThumbUri = miniFallbackThumbUri,
                    onAttachCompatSurface = videoViewModel::attachCompatibilitySurface,
                    onUpdateCompatSurfaceSize = videoViewModel::updateCompatibilitySurfaceSize,
                    onDetachCompatSurface = videoViewModel::detachCompatibilitySurface,
                    onReportSurfaceError = videoViewModel::reportMiniSurfaceError
                )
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
                    playVideoItem(found, libraryState.videos.ifEmpty { listOf(found) })
                } else {
                    videoViewModel.stopBackgroundPlayIfActive()
                    audioViewModel.playAudio(listOf(found), 0, sourceLabel = "History")
                    navController.navigate(NowPlayingRoute) { launchSingleTop = true }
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
        val isWatchLater = item.uri in libraryState.watchLaterUris
        val enrichedItem = libraryState.videosCollections.enrichedByUri[item.uri]
        MediaItemOptionsSheet(
            item = item,
            isFavorite = isFav,
            isWatchLater = isWatchLater,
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
            onToggleWatchLater = {
                libraryViewModel.toggleWatchLater(item)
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
            dontFetchTmdb = enrichedItem?.dontFetchTmdb ?: false,
            displayTitleOverride = enrichedItem?.displayTitle,
            onSetVideoClassification = { setVideoTypeTarget = item },
            onEditVideoTitleOverride = { titleOverrideTarget = item },
            onFixTmdbMatch = { fixMatchTarget = item },
            onToggleDontFetchTmdb = { libraryViewModel.toggleDontFetchTmdb(item) },
            onMakePrivate = { makePrivateTargetItems = listOf(item) },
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

    setVideoTypeTarget?.let { target ->
        val enriched = libraryState.videosCollections.enrichedByUri[target.uri]
        SetVideoClassificationDialog(
            item = target,
            enriched = enriched,
            onSave = { classification, seriesName, season, episode ->
                libraryViewModel.setVideoClassification(target, classification)
                libraryViewModel.setVideoSeriesInfo(target, seriesName, season, episode)
            },
            onDismiss = { setVideoTypeTarget = null }
        )
    }

    titleOverrideTarget?.let { target ->
        val enriched = libraryState.videosCollections.enrichedByUri[target.uri]
        VideoTitleOverrideDialog(
            item = target,
            enriched = enriched,
            globalMode = libraryState.videoTitleDisplayMode,
            onSave = { overrideMode, custom ->
                libraryViewModel.setVideoTitleOverride(target, overrideMode, custom)
            },
            onDismiss = { titleOverrideTarget = null }
        )
    }

    fixMatchTarget?.let { target ->
        val enriched = libraryState.videosCollections.enrichedByUri[target.uri]
        TmdbFixMatchDialog(
            item = target,
            enriched = enriched,
            hasApiKey = libraryState.hasTmdbApiKey,
            isApplying = libraryState.isProcessingEdit,
            onSearch = { q, type ->
                libraryViewModel.searchTmdbInteractive(q, type)
            },
            onApplyMatch = { res, wholeSeries ->
                libraryViewModel.applyTmdbMatch(target, res, wholeSeries)
            },
            onOpenSettings = {
                navController.navigate(SettingsRoute) { launchSingleTop = true }
            },
            onDismiss = { fixMatchTarget = null }
        )
    }

    folderOptionsTarget?.let { folder ->
        FolderOptionsSheet(
            folder = folder,
            onRenameFolder = { renameFolderTarget = folder },
            onHideFolder = { libraryViewModel.hideFolder(folder) },
            onDeleteFolderWithMedia = { deleteFolderTarget = folder },
            onMakeFolderPrivate = { makePrivateTargetFolder = folder },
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
                if (videoViewModel.uiState.value.mediaItem?.uri == item.uri) {
                    videoViewModel.releasePlayer()
                    val currentRoute = navController.currentBackStackEntry?.destination?.route.orEmpty()
                    if (currentRoute.contains("VideoPlayerRoute")) {
                        navController.popBackStack()
                    }
                }
                libraryViewModel.deleteMedia(
                    item = item,
                    onRemovedFromQueue = audioViewModel::removeTrackFromQueue
                )
            },
            onDismiss = { deleteTarget = null }
        )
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

    makePrivateTargetItems?.let { targets ->
        val label = if (targets.size == 1) targets.first().title else "${targets.size} items"
        MakePrivateDialog(
            targetLabel = label,
            isFolder = false,
            onDismiss = { makePrivateTargetItems = null },
            onConfirm = { mode ->
                makePrivateTargetItems = null
                scope.launch {
                    if (!vaultManager.isConfigured.value) {
                        navController.navigate(PrivateVaultRoute) { launchSingleTop = true }
                        libraryViewModel.showStatus("Set up your Private vault first.")
                        return@launch
                    }
                    when (val result = vaultManager.makeItemsPrivate(targets, mode)) {
                        is MakePrivateResult.Completed -> {
                            val playlistNote = if (result.removedFromPlaylistsCount > 0) {
                                " Removed from ${result.removedFromPlaylistsCount} playlist(s)."
                            } else ""
                            libraryViewModel.showStatus(
                                (result.message ?: "Moved ${result.addedCount} item(s) to Private.") + playlistNote
                            )
                        }
                        is MakePrivateResult.NeedsDeleteConsent -> {
                            runCatching {
                                vaultDeleteConsentLauncher.launch(
                                    IntentSenderRequest.Builder(result.intentSender).build()
                                )
                            }.onFailure {
                                libraryViewModel.showError("Protected copy saved. Could not request gallery deletion.")
                            }
                        }
                        is MakePrivateResult.Failed -> {
                            libraryViewModel.showError(result.reason)
                        }
                    }
                }
            }
        )
    }

    makePrivateTargetFolder?.let { folder ->
        MakePrivateDialog(
            targetLabel = folder.name,
            isFolder = true,
            onDismiss = { makePrivateTargetFolder = null },
            onConfirm = { mode ->
                makePrivateTargetFolder = null
                scope.launch {
                    if (!vaultManager.isConfigured.value) {
                        navController.navigate(PrivateVaultRoute) { launchSingleTop = true }
                        libraryViewModel.showStatus("Set up your Private vault first.")
                        return@launch
                    }
                    val folderItems = libraryViewModel.getMediaItemsInFolder(folder.path, folder.isVideoFolder)
                    when (val result = vaultManager.makeFolderPrivate(folder.path, folder.name, mode, folderItems)) {
                        is MakePrivateResult.Completed -> {
                            val playlistNote = if (result.removedFromPlaylistsCount > 0) {
                                " Removed from ${result.removedFromPlaylistsCount} playlist(s)."
                            } else ""
                            libraryViewModel.showStatus(
                                (result.message ?: "Folder \"${folder.name}\" is now private.") + playlistNote
                            )
                        }
                        is MakePrivateResult.NeedsDeleteConsent -> {
                            runCatching {
                                vaultDeleteConsentLauncher.launch(
                                    IntentSenderRequest.Builder(result.intentSender).build()
                                )
                            }.onFailure {
                                libraryViewModel.showError("Protected copies saved. Could not request gallery deletion.")
                            }
                        }
                        is MakePrivateResult.Failed -> {
                            libraryViewModel.showError(result.reason)
                        }
                    }
                }
            }
        )
    }

    PrivateMoveProgressDialog(progress = vaultMoveProgress)
}

private fun showVaultBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
            ) {
                onError(errString.toString())
            }
        }

        override fun onAuthenticationFailed() {
            onError("Biometric not recognized. Try again.")
        }
    }
    val prompt = BiometricPrompt(activity, executor, callback)
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock Private Vault")
        .setSubtitle("Verify your fingerprint or face")
        .setNegativeButtonText("Use password")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    val cipher = PrivateVaultBiometricKey.createBiometricEncryptCipher()
    if (cipher != null) {
        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    } else {
        val fallbackInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Private Vault")
            .setSubtitle("Verify your fingerprint or face")
            .setNegativeButtonText("Use password")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()
        prompt.authenticate(fallbackInfo)
    }
}

private fun showDeviceCredentialResetPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED) {
                onError(errString.toString())
            }
        }
    }
    val prompt = BiometricPrompt(activity, executor, callback)
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Confirm screen lock")
        .setSubtitle("Reset Private lock for hidden-in-app items")
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.DEVICE_CREDENTIAL or BiometricManager.Authenticators.BIOMETRIC_STRONG
        )
        .build()
    runCatching {
        prompt.authenticate(info)
    }.onFailure {
        onError("Phone screen lock authentication is unavailable on this device.")
    }
}
