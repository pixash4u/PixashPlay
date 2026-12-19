package com.example.ui.screens

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Rational
import android.view.LayoutInflater
import android.view.OrientationEventListener
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toAndroidRectF
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.graphics.toRect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.HOLD_TO_SPEED_STEPS
import com.example.data.model.MediaItemModel
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoStartMode
import com.example.data.model.formatDuration
import com.example.data.model.formatHoldSpeedLabel
import com.example.data.model.normalizeHoldSpeedStep
import com.example.ui.components.AudioWaveformIndicator
import com.example.ui.components.JumpToTimeDialog
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MediaArtworkThumb
import com.example.ui.components.MediaDetailsDialog
import com.example.ui.components.OnlineSubtitleSearchDialog
import com.example.ui.components.StyledSubtitleText
import com.example.ui.components.VideoAspectRatioSheet
import com.example.ui.components.VideoAudioSheet
import com.example.ui.components.VideoChaptersBookmarksSheet
import com.example.ui.components.VideoClearGlassIconButton
import com.example.ui.components.VideoClearGlassSurface
import com.example.ui.components.VideoCompactControlsOverlay
import com.example.ui.components.VideoEffectsSheet
import com.example.ui.components.VideoMoreMenuOverlay
import com.example.ui.components.VideoPortraitDetailSection
import com.example.ui.components.VideoQueueBottomSheet
import com.example.ui.components.VideoSleepTimerDialog
import com.example.ui.components.VideoSpeedSheet
import com.example.ui.components.VideoSubtitlesSheet
import com.example.ui.components.VideoToolsSheet
import com.example.ui.components.VideoTracksSheet
import com.example.ui.theme.LocalPixashColors
import com.example.ui.theme.PixashCyan
import com.example.ui.theme.VolumeBoostWarning
import com.example.ui.theme.videoDarkGlassColors
import com.example.ui.viewmodel.ExoPlayerSurfaceCoordinator
import com.example.ui.viewmodel.OrientationMode
import com.example.ui.viewmodel.VideoPlayerUiState
import com.example.ui.viewmodel.VideoPlayerViewModel
import com.example.ui.viewmodel.calculateSwipeSeekTarget
import com.example.ui.viewmodel.formatSeekTimestamp
import com.example.util.CrashLogManager
import com.example.util.VideoEffectsUtils
import com.example.util.VideoFramePreviewExtractor
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

const val VIDEO_CONTROLS_AUTO_HIDE_MS: Long = 3_000L

private enum class GestureHudType {
    BRIGHTNESS,
    VOLUME,
    SEEK,
    MINIMIZE
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    viewModel: VideoPlayerViewModel,
    uiState: VideoPlayerUiState,
    onBack: () -> Unit,
    onOpenCast: () -> Unit = {},
    onRescanLibrary: () -> Unit = {},
    onShareVideo: (MediaItemModel) -> Unit = {},
    onDeleteVideo: (MediaItemModel) -> Unit = {},
    onSetAsRingtone: ((MediaItemModel) -> Unit)? = null
) {
    val handleBack: () -> Unit = {
        when {
            uiState.isPlaying &&
                uiState.backMinimizesToMiniPlayer &&
                !uiState.backgroundAudioOnly &&
                !uiState.isInPipMode -> {
                viewModel.minimizeToMiniPlayer()
                onBack()
            }
            uiState.isFullscreen && uiState.videoStartMode == VideoStartMode.PORTRAIT -> {
                viewModel.exitFullscreen()
            }
            else -> {
                if (!uiState.backgroundAudioOnly) {
                    viewModel.releasePlayer(clearMediaItem = true)
                }
                onBack()
            }
        }
    }

    BackHandler(onBack = handleBack)

    val darkVideoColors = remember { videoDarkGlassColors() }
    CompositionLocalProvider(LocalPixashColors provides darkVideoColors) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val activity = remember(context) { context.findComponentActivity() }
    val glass = LocalPixashColors.current

    var controlsVisible by remember { mutableStateOf(true) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isSeekBarScrubbing by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showAspectRatioSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitlesSheet by remember { mutableStateOf(false) }
    var showOnlineSubtitleDialog by remember { mutableStateOf(false) }
    var showVideoEffectsSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showMediaInfoDialog by remember { mutableStateOf(false) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    val playerFocusRequester = remember { FocusRequester() }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.setForegroundVisible(true)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.setForegroundVisible(false)
    }

    LaunchedEffect(Unit) {
        runCatching { playerFocusRequester.requestFocus() }
    }

    // Pinch-to-zoom state (1x - 3x)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    // Gesture HUD & Toast state
    var activeHud by remember { mutableStateOf<GestureHudType?>(null) }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f }
                ?: readSystemBrightnessFraction(context)
        )
    }
    var volumeDragLevel by remember(uiState.volumePercent, uiState.volumeBoostOption) {
        val maxFrac = uiState.volumeBoostOption.maxPercent / 100f
        mutableFloatStateOf((uiState.volumePercent / 100f).coerceIn(0f, maxFrac))
    }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }
    var doubleTapSide by remember { mutableIntStateOf(0) }
    var doubleTapAccumulatedSec by remember { mutableIntStateOf(0) }
    var quickTooltipText by remember { mutableStateOf<String?>(null) }
    var bgFillBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(uiState.videoEffects.backgroundFillEnabled, uiState.mediaItem?.uri, uiState.isPlaying) {
        val uri = uiState.mediaItem?.uri
        if (!uiState.videoEffects.backgroundFillEnabled || uiState.backgroundAudioOnly || uri.isNullOrBlank()) {
            bgFillBitmap = null
            return@LaunchedEffect
        }
        val initialPos = viewModel.positionMsFlow.value.coerceAtLeast(1_000L)
        bgFillBitmap = VideoFramePreviewExtractor.extractThumbnail(
            context = context,
            mediaUri = uri,
            positionMs = initialPos
        )
        while (uiState.isPlaying && uiState.videoEffects.backgroundFillEnabled && !uiState.backgroundAudioOnly) {
            delay(3_500L)
            val pos = viewModel.positionMsFlow.value.coerceAtLeast(1_000L)
            bgFillBitmap = VideoFramePreviewExtractor.extractThumbnail(
                context = context,
                mediaUri = uri,
                positionMs = pos
            )
        }
    }

    LaunchedEffect(quickTooltipText) {
        if (quickTooltipText != null) {
            delay(1000L)
            quickTooltipText = null
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = resolveFileName(context, uri)
            viewModel.loadExternalSubtitle(uri, name)
        }
    }

    // Keep screen on only while video visuals are playing
    DisposableEffect(uiState.isPlaying, uiState.backgroundAudioOnly, view) {
        view.keepScreenOn = uiState.isPlaying && !uiState.backgroundAudioOnly
        onDispose { view.keepScreenOn = false }
    }

    // Apply Night Mode hardware brightness cap when toggled
    LaunchedEffect(uiState.isNightModeEnabled, brightnessLevel, activity) {
        activity?.window?.let { win ->
            val attrs = win.attributes
            attrs.screenBrightness = if (uiState.isNightModeEnabled) {
                minOf(brightnessLevel, 0.16f)
            } else {
                brightnessLevel
            }
            win.attributes = attrs
        }
    }

    val isPortraitLayout = !uiState.isFullscreen && !uiState.isInPipMode

    // System bars: visible in Portrait layout, hidden in Fullscreen landscape / PiP
    LaunchedEffect(uiState.isFullscreen, uiState.isInPipMode, activity, view) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (uiState.isFullscreen || uiState.isInPipMode) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(activity, view) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.attributes = window?.attributes?.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    // Orientation lock matching active Portrait vs Fullscreen Landscape layout
    DisposableEffect(uiState.isFullscreen, uiState.orientationMode, uiState.isInPipMode, activity) {
        activity?.requestedOrientation = when {
            uiState.isInPipMode -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            uiState.isFullscreen -> when (uiState.orientationMode) {
                OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                OrientationMode.AUTO, OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // YouTube-style physical rotation listener when system auto-rotate is enabled
    var pendingSensorLandscape by remember { mutableStateOf<Boolean?>(null) }
    var lastCommittedSensorLandscape by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(context, uiState.isInPipMode, uiState.errorMessage) {
        if (uiState.isInPipMode || uiState.errorMessage != null) {
            return@DisposableEffect onDispose {}
        }
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val autoRotateOn = runCatching {
                    Settings.System.getInt(
                        context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        0
                    ) == 1
                }.getOrDefault(false)
                if (!autoRotateOn) {
                    pendingSensorLandscape = null
                    return
                }
                val sensorLandscape: Boolean? = when (orientation) {
                    in 65..115, in 245..295 -> true
                    in 0..25, in 335..360, in 155..205 -> false
                    else -> null
                }
                if (sensorLandscape != null) {
                    pendingSensorLandscape = sensorLandscape
                }
            }
        }
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose {
            listener.disable()
        }
    }
    LaunchedEffect(pendingSensorLandscape) {
        val target = pendingSensorLandscape ?: return@LaunchedEffect
        delay(220L)
        val previous = lastCommittedSensorLandscape
        lastCommittedSensorLandscape = target
        if (previous != null && previous != target) {
            viewModel.syncLayoutWithAutoRotate(target)
        }
    }

    val currentIsLocked by rememberUpdatedState(uiState.isLocked)
    val currentIsPlaying by rememberUpdatedState(uiState.isPlaying)
    val currentIsPortraitLayout by rememberUpdatedState(isPortraitLayout)
    val currentMiniPlayerActive by rememberUpdatedState(uiState.isMiniPlayerActive)
    val currentInPipMode by rememberUpdatedState(uiState.isInPipMode)
    val currentBgAudioOnly by rememberUpdatedState(uiState.backgroundAudioOnly)
    val currentMediaItem by rememberUpdatedState(uiState.mediaItem)
    val currentPositionMsProvider by rememberUpdatedState { viewModel.positionMsFlow.value }
    val resolvedDurationMs = maxOf(
        uiState.durationMs.takeIf { it > 0L } ?: 0L,
        uiState.mediaItem?.durationMs?.takeIf { it > 0L } ?: 0L
    )
    val currentDurationMs by rememberUpdatedState(resolvedDurationMs)
    val currentNightMode by rememberUpdatedState(uiState.isNightModeEnabled)
    val gestureSeekOn by rememberUpdatedState(uiState.gestureSeekEnabled)
    val gestureBrightnessOn by rememberUpdatedState(uiState.gestureBrightnessEnabled)
    val gestureVolumeOn by rememberUpdatedState(uiState.gestureVolumeEnabled)
    val gestureDoubleTapOn by rememberUpdatedState(uiState.gestureDoubleTapEnabled)
    val gesturePinchZoomOn by rememberUpdatedState(uiState.gesturePinchZoomEnabled)
    val currentSeekStepSeconds by rememberUpdatedState(uiState.seekStepSeconds)
    val currentVolumeBoostOption by rememberUpdatedState(uiState.volumeBoostOption)
    val currentGestureHoldSpeedOn by rememberUpdatedState(uiState.gestureHoldSpeedEnabled)
    val currentDefaultHoldSpeed by rememberUpdatedState(uiState.defaultHoldSpeedValue)
    val currentGestureHoldSlideSpeedOn by rememberUpdatedState(uiState.gestureHoldSlideSpeedEnabled)

    DisposableEffect(viewModel) {
        viewModel.syncVolumeFromSystem()
        onDispose {
            viewModel.setPositionUpdatesPaused(false)
            VideoFramePreviewExtractor.release()
        }
    }

    val pauseAutoHide = shouldPauseVideoControlsAutoHide(
        isLocked = uiState.isLocked,
        isPlaying = uiState.isPlaying,
        backgroundAudioOnly = uiState.backgroundAudioOnly,
        hasActiveGestureHud = activeHud != null || uiState.isHoldSpeedActive,
        isSeekBarScrubbing = isSeekBarScrubbing,
        hasOpenMenuOrSheetOrDialog = showMoreMenu ||
            showTracksSheet ||
            showAspectRatioSheet ||
            showAudioSheet ||
            showSubtitlesSheet ||
            showOnlineSubtitleDialog ||
            showVideoEffectsSheet ||
            showSpeedSheet ||
            showToolsSheet ||
            showChaptersSheet ||
            showQueueSheet ||
            showMediaInfoDialog ||
            showJumpDialog ||
            showSleepDialog,
        hasError = uiState.errorMessage != null
    )

    // Auto-hide controls after 3 seconds of inactivity while playing, unlocked, and no menu/sheet/dialog/slider is active
    LaunchedEffect(controlsVisible, pauseAutoHide, controlsInteractionTick) {
        if (controlsVisible && !pauseAutoHide) {
            delay(VIDEO_CONTROLS_AUTO_HIDE_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(doubleTapFeedback, doubleTapSide, doubleTapAccumulatedSec) {
        if (doubleTapFeedback != null) {
            delay(900L)
            doubleTapFeedback = null
            doubleTapSide = 0
            doubleTapAccumulatedSec = 0
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isPortraitLayout) MaterialTheme.colorScheme.background else Color.Black)
            .focusRequester(playerFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                controlsInteractionTick += 1
                when (keyEvent.key) {
                    Key.Spacebar, Key.MediaPlayPause -> {
                        viewModel.togglePlayPause()
                        controlsVisible = true
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            viewModel.togglePlayPause()
                            true
                        }
                    }
                    Key.DirectionLeft -> {
                        viewModel.seekStep(forward = false)
                        doubleTapFeedback = "-${uiState.seekStepSeconds}s"
                        true
                    }
                    Key.DirectionRight -> {
                        viewModel.seekStep(forward = true)
                        doubleTapFeedback = "+${uiState.seekStepSeconds}s"
                        true
                    }
                    Key.DirectionUp -> {
                        val nextVol = (uiState.volumePercent + 10).coerceAtMost(uiState.volumeBoostOption.maxPercent)
                        viewModel.setVolumePercent(nextVol)
                        doubleTapFeedback = "Vol $nextVol%"
                        true
                    }
                    Key.DirectionDown -> {
                        val nextVol = (uiState.volumePercent - 10).coerceAtLeast(0)
                        viewModel.setVolumePercent(nextVol)
                        doubleTapFeedback = "Vol $nextVol%"
                        true
                    }
                    Key.M -> {
                        viewModel.toggleMute()
                        true
                    }
                    Key.MediaNext -> {
                        viewModel.playNextVideo(autoAdvance = false)
                        true
                    }
                    Key.MediaPrevious -> {
                        viewModel.playPreviousVideo(forcePrevious = true)
                        true
                    }
                    else -> false
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val stageBoxModifier = if (isPortraitLayout) {
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .aspectRatio(16f / 9f)
                    .testTag("video_portrait_stage")
            } else {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("video_fullscreen_stage")
            }
            Box(modifier = stageBoxModifier) {
                // Video Stage
                Box(modifier = Modifier.fillMaxSize()) {
            if (!uiState.backgroundAudioOnly) {

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                ) {
                    val maxWValue = maxWidth.value.coerceAtLeast(1f)
                    val maxHValue = maxHeight.value.coerceAtLeast(1f)
                    val origWidthDp = with(density) { uiState.videoWidth.coerceAtLeast(1).toDp().value }
                    val origHeightDp = with(density) { uiState.videoHeight.coerceAtLeast(1).toDp().value }

                    val (targetW, targetH) = computeVideoTargetBoxSizeDp(
                        maxW = maxWValue,
                        maxH = maxHValue,
                        videoWidth = uiState.videoWidth,
                        videoHeight = uiState.videoHeight,
                        mode = uiState.aspectRatioMode,
                        origWidthDp = origWidthDp,
                        origHeightDp = origHeightDp
                    )

                    val bgBmp = bgFillBitmap
                    if (uiState.videoEffects.backgroundFillEnabled &&
                        bgBmp != null &&
                        !bgBmp.isRecycled &&
                        (targetW < maxWValue - 2f || targetH < maxHValue - 2f)
                    ) {
                        val bgMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.fillMaxSize().blur(26.dp)
                        } else {
                            Modifier.fillMaxSize()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("video_background_fill_layer")
                        ) {
                            Image(
                                bitmap = bgBmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = bgMod
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.44f))
                            )
                        }
                    }

                    val animW by animateDpAsState(targetW.dp, animationSpec = tween(220), label = "aspect_w")
                    val animH by animateDpAsState(targetH.dp, animationSpec = tween(220), label = "aspect_h")

                    val rotFitScale = VideoEffectsUtils.computeRotationFitScale(
                        maxWValue,
                        maxHValue,
                        uiState.videoEffects.rotationDegrees
                    )

                    Box(
                        modifier = Modifier
                            .size(animW, animH)
                            .align(Alignment.Center)
                            .onGloballyPositioned { coords ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
                                    val rect = coords.boundsInWindow().toAndroidRectF().toRect()
                                    val autoEnter = shouldAllowVideoPip(
                                        autoPipEnabled = uiState.autoPipEnabled,
                                        isPlaying = uiState.isPlaying,
                                        backgroundAudioOnly = uiState.backgroundAudioOnly
                                    )
                                    val params = buildPipParams(
                                        uiState.videoWidth,
                                        uiState.videoHeight,
                                        rect,
                                        autoEnter = autoEnter
                                    )
                                    runCatching { activity.setPictureInPictureParams(params) }
                                }
                            }
                            .graphicsLayer {
                                rotationZ = uiState.videoEffects.rotationDegrees.toFloat()
                                scaleX = zoomScale * rotFitScale * (if (uiState.videoEffects.flipHorizontal) -1f else 1f)
                                scaleY = zoomScale * rotFitScale * (if (uiState.videoEffects.flipVertical) -1f else 1f)
                                translationX = panX
                                translationY = panY
                            }
                    ) {
                        val player = viewModel.exoPlayer
                        if (uiState.isUsingCompatibilityEngine) {
                            AndroidView(
                                factory = { ctx ->
                                    TextureView(ctx).apply {
                                        isOpaque = false
                                        addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                                            if (v.width > 0 && v.height > 0) {
                                                viewModel.updateCompatibilitySurfaceSize(v.width, v.height)
                                            }
                                        }
                                        textureViewRef = this
                                        viewModel.attachCompatibilitySurface(this)
                                    }
                                },
                                update = { tv ->
                                    textureViewRef = tv
                                    viewModel.attachCompatibilitySurface(tv)
                                    if (tv.width > 0 && tv.height > 0) {
                                        viewModel.updateCompatibilitySurfaceSize(tv.width, tv.height)
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        tv.setRenderEffect(null)
                                    }
                                },
                                onRelease = { tv ->
                                    viewModel.detachCompatibilitySurface(tv)
                                    if (textureViewRef === tv) {
                                        textureViewRef = null
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (player != null) {
                            val currentExoPlayer by rememberUpdatedState(player)
                            AndroidView(
                                factory = { ctx ->
                                    (LayoutInflater.from(ctx).inflate(
                                        R.layout.pixash_video_player_view,
                                        null,
                                        false
                                    ) as PlayerView).apply {
                                        useController = false
                                        useArtwork = false
                                        setKeepContentOnPlayerReset(true)
                                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                        subtitleView?.visibility = View.GONE
                                        ExoPlayerSurfaceCoordinator.attach(
                                            player = player,
                                            view = this,
                                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        )
                                        textureViewRef = videoSurfaceView as? TextureView
                                    }
                                },
                                update = { pv ->
                                    pv.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    pv.setKeepContentOnPlayerReset(true)
                                    ExoPlayerSurfaceCoordinator.attach(
                                        player = player,
                                        view = pv,
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    )
                                    textureViewRef = pv.videoSurfaceView as? TextureView
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        pv.setRenderEffect(null)
                                    }
                                },
                                onRelease = { pv ->
                                    val forceClear = !currentMiniPlayerActive &&
                                        !currentInPipMode &&
                                        (currentBgAudioOnly || currentMediaItem == null)
                                    ExoPlayerSurfaceCoordinator.detach(
                                        view = pv,
                                        player = currentExoPlayer,
                                        forceClearSurface = forceClear
                                    )
                                    textureViewRef = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            } else {
                // Audio-Only Background Mode Dark Cover
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0E0E10)),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(28.dp),
                        elevated = true,
                        opaque = true,
                        glowAccent = true,
                        modifier = Modifier
                            .padding(28.dp)
                            .testTag("video_audio_only_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MediaArtworkThumb(
                                uri = uiState.mediaItem?.uri,
                                mediaId = uiState.mediaItem?.id ?: 0L,
                                isVideo = true,
                                contentDescription = uiState.mediaItem?.title ?: "Video",
                                modifier = Modifier.size(116.dp),
                                cornerRadius = 22.dp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AudioWaveformIndicator(isPlaying = uiState.isPlaying)
                                Text(
                                    text = "Background Audio Mode",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = PixashCyan
                                )
                            }
                            Text(
                                text = uiState.mediaItem?.title ?: "Video",
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LiquidGlassPill(
                                selected = true,
                                onClick = { viewModel.setBackgroundAudioOnly(false) },
                                modifier = Modifier
                                    .height(42.dp)
                                    .testTag("switch_back_to_video_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.switch_to_video), color = glass.onSelectedContainer)
                                }
                            }
                        }
                    }
                }
            }

            // Thermal / shader fallback note: Media3 GL shader handles brightness across all API levels

            // Night Mode Warm Dimmer Overlay
            if (uiState.isNightModeEnabled && !uiState.backgroundAudioOnly) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A0402).copy(alpha = uiState.nightDimAlpha))
                        .testTag("video_night_mode_filter")
                )
            }
        } // end Video Stage

        // ONE Unified Gesture Detector (Hold-to-Speed + Vertical Slide, Horizontal Seek, Left Brightness, Right Volume/200%, Portrait Swipe-Down Minimize, Pinch 1x-3x, Single/Accumulating Double Tap)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("video_gesture_surface")
                .pointerInput(Unit) {
                    val horizontalEdgeGuardPx = 22.dp.toPx()
                    val verticalEdgeGuardPx = 10.dp.toPx()
                    val holdSlideStepPx = 54.dp.toPx()
                    val minimizeDragThresholdPx = 58.dp.toPx()
                    coroutineScope {
                        var pendingSingleTapJob: Job? = null
                        var lastTapUpTimeMs = 0L
                        var lastTapUpPos = Offset.Zero
                        var lastDoubleTapFeedbackAtMs = 0L

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downTimeMs = System.currentTimeMillis()
                            val initWidth = size.width.toFloat().coerceAtLeast(1f)
                            val initHeight = size.height.toFloat().coerceAtLeast(1f)
                            val startedAtEdge = down.position.x < horizontalEdgeGuardPx ||
                                down.position.x > (initWidth - horizontalEdgeGuardPx) ||
                                down.position.y < verticalEdgeGuardPx ||
                                down.position.y > (initHeight - verticalEdgeGuardPx)
                            if (startedAtEdge) return@awaitEachGesture

                            val touchSlop = viewConfiguration.touchSlop
                            var dragMode: GestureHudType? = null
                            var isPinching = false
                            var movedBeyondSlop = false
                            var isHoldSpeedTriggered = false
                            var holdStartY = down.position.y
                            var holdBaseStepIdx = HOLD_TO_SPEED_STEPS.indexOf(normalizeHoldSpeedStep(currentDefaultHoldSpeed)).coerceAtLeast(0)
                            var totalDx = 0f
                            var totalDy = 0f
                            var startPosMs = currentPositionMsProvider()
                            var activePointerId: PointerId? = down.id
                            val startX = down.position.x
                            var lastUpPos = down.position

                            val holdTimerJob = launch {
                                delay(400L)
                                if (!movedBeyondSlop &&
                                    !isPinching &&
                                    !currentIsLocked &&
                                    currentGestureHoldSpeedOn &&
                                    currentIsPlaying
                                ) {
                                    isHoldSpeedTriggered = true
                                    holdStartY = lastUpPos.y
                                    holdBaseStepIdx = HOLD_TO_SPEED_STEPS.indexOf(
                                        normalizeHoldSpeedStep(currentDefaultHoldSpeed)
                                    ).coerceAtLeast(0)
                                    pendingSingleTapJob?.cancel()
                                    viewModel.beginHoldSpeed()
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val liveWidth = size.width.toFloat().coerceAtLeast(1f)
                                    val liveHeight = size.height.toFloat().coerceAtLeast(1f)
                                    val pressedChanges = event.changes.filter { it.pressed }

                                    event.changes.lastOrNull()?.let { ch ->
                                        lastUpPos = ch.position
                                    }

                                    if (pressedChanges.isEmpty()) {
                                        holdTimerJob.cancel()
                                        if (isHoldSpeedTriggered) {
                                            isHoldSpeedTriggered = false
                                            viewModel.endHoldSpeed()
                                        } else if (dragMode == GestureHudType.MINIMIZE && !isPinching) {
                                            if (totalDy >= minimizeDragThresholdPx) {
                                                viewModel.minimizeToMiniPlayer()
                                                onBack()
                                            }
                                        } else if (dragMode == GestureHudType.SEEK && !isPinching) {
                                            viewModel.seekTo(seekPreviewMs)
                                        } else if (!movedBeyondSlop && !isPinching && dragMode == null) {
                                            val now = System.currentTimeMillis()
                                            val heldDuration = now - downTimeMs
                                            if (heldDuration <= viewConfiguration.longPressTimeoutMillis) {
                                                val withinDoubleTapWindow = pendingSingleTapJob?.isActive == true &&
                                                    (now - lastTapUpTimeMs) <= viewConfiguration.doubleTapTimeoutMillis &&
                                                    (lastUpPos - lastTapUpPos).getDistance() <= (touchSlop * 5f)
                                                val withinComboTapWindow = !currentIsLocked &&
                                                    gestureDoubleTapOn &&
                                                    doubleTapSide != 0 &&
                                                    (now - lastDoubleTapFeedbackAtMs) <= 1_150L &&
                                                    ((doubleTapSide == -1 && lastUpPos.x / liveWidth < 0.35f) ||
                                                        (doubleTapSide == 1 && lastUpPos.x / liveWidth > 0.65f))

                                                if (withinDoubleTapWindow || withinComboTapWindow) {
                                                    pendingSingleTapJob?.cancel()
                                                    pendingSingleTapJob = null
                                                    lastTapUpTimeMs = 0L

                                                    if (!currentIsLocked && gestureDoubleTapOn) {
                                                        val stepSec = currentSeekStepSeconds.coerceIn(1, 120)
                                                        val stepMs = stepSec * 1000L
                                                        val xRatio = lastUpPos.x / liveWidth
                                                        when {
                                                            xRatio < 0.35f -> {
                                                                val accum = if (doubleTapSide == -1 && (now - lastDoubleTapFeedbackAtMs) <= 1_250L) {
                                                                    doubleTapAccumulatedSec + stepSec
                                                                } else stepSec
                                                                doubleTapSide = -1
                                                                doubleTapAccumulatedSec = accum
                                                                lastDoubleTapFeedbackAtMs = now
                                                                viewModel.seekBy(-stepMs)
                                                                doubleTapFeedback = "-${accum}s"
                                                            }
                                                            xRatio > 0.65f -> {
                                                                val accum = if (doubleTapSide == 1 && (now - lastDoubleTapFeedbackAtMs) <= 1_250L) {
                                                                    doubleTapAccumulatedSec + stepSec
                                                                } else stepSec
                                                                doubleTapSide = 1
                                                                doubleTapAccumulatedSec = accum
                                                                lastDoubleTapFeedbackAtMs = now
                                                                viewModel.seekBy(stepMs)
                                                                doubleTapFeedback = "+${accum}s"
                                                            }
                                                            else -> {
                                                                doubleTapSide = 0
                                                                doubleTapAccumulatedSec = 0
                                                                viewModel.togglePlayPause()
                                                                doubleTapFeedback = if (currentIsPlaying) "Pause" else "Play"
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    lastTapUpTimeMs = now
                                                    lastTapUpPos = lastUpPos
                                                    pendingSingleTapJob?.cancel()
                                                    if (!currentIsLocked && gestureDoubleTapOn) {
                                                        pendingSingleTapJob = launch {
                                                            delay(viewConfiguration.doubleTapTimeoutMillis.coerceAtMost(240L))
                                                            controlsVisible = !controlsVisible
                                                            if (controlsVisible) controlsInteractionTick += 1
                                                        }
                                                    } else {
                                                        controlsVisible = !controlsVisible
                                                        if (controlsVisible) controlsInteractionTick += 1
                                                    }
                                                }
                                            }
                                        }
                                        break
                                    }

                                    if (pressedChanges.size >= 2) {
                                        holdTimerJob.cancel()
                                        if (isHoldSpeedTriggered) {
                                            isHoldSpeedTriggered = false
                                            viewModel.endHoldSpeed()
                                        }
                                        if (currentIsLocked || !gesturePinchZoomOn) {
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }
                                        pendingSingleTapJob?.cancel()
                                        if (dragMode == GestureHudType.SEEK) {
                                            viewModel.setPositionUpdatesPaused(false)
                                        }
                                        dragMode = null
                                        activeHud = null
                                        isPinching = true
                                        movedBeyondSlop = true

                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            val nextScale = (zoomScale * zoomChange).coerceIn(1f, 3f)
                                            zoomScale = nextScale
                                            if (nextScale > 1.02f) {
                                                val maxPanX = (liveWidth * (nextScale - 1f)) / 2f
                                                val maxPanY = (liveHeight * (nextScale - 1f)) / 2f
                                                panX = (panX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                                panY = (panY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                            } else {
                                                panX = 0f
                                                panY = 0f
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else if (pressedChanges.size == 1 && !isPinching && !currentIsLocked) {
                                        val change = pressedChanges.first()
                                        if (isHoldSpeedTriggered) {
                                            if (currentGestureHoldSlideSpeedOn) {
                                                val stepDelta = ((holdStartY - change.position.y) / holdSlideStepPx).roundToInt()
                                                val targetIdx = (holdBaseStepIdx + stepDelta).coerceIn(0, HOLD_TO_SPEED_STEPS.lastIndex)
                                                viewModel.stepHoldSpeed(HOLD_TO_SPEED_STEPS[targetIdx])
                                            }
                                            change.consume()
                                            continue
                                        }
                                        val stepDelta = if (activePointerId == null || activePointerId == change.id) {
                                            change.position - change.previousPosition
                                        } else {
                                            Offset.Zero
                                        }
                                        activePointerId = change.id
                                        totalDx += stepDelta.x
                                        totalDy += stepDelta.y

                                        if (!movedBeyondSlop && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
                                            holdTimerJob.cancel()
                                            movedBeyondSlop = true
                                            pendingSingleTapJob?.cancel()
                                            if (abs(totalDx) > abs(totalDy)) {
                                                if (gestureSeekOn) {
                                                    dragMode = GestureHudType.SEEK
                                                    startPosMs = currentPositionMsProvider()
                                                    viewModel.setPositionUpdatesPaused(true)
                                                    val preview = calculateSwipeSeekTarget(
                                                        startPosMs = startPosMs,
                                                        durationMs = currentDurationMs,
                                                        dragDxPx = totalDx,
                                                        containerWidthPx = liveWidth
                                                    )
                                                    seekPreviewMs = preview.targetPositionMs
                                                    seekDeltaMs = preview.deltaMs
                                                }
                                            } else {
                                                val xFrac = (startX / liveWidth).coerceIn(0f, 1f)
                                                dragMode = when {
                                                    currentIsPortraitLayout && totalDy > 0f && xFrac in 0.25f..0.75f ->
                                                        GestureHudType.MINIMIZE
                                                    currentIsPortraitLayout -> when {
                                                        xFrac < 0.25f && gestureBrightnessOn -> GestureHudType.BRIGHTNESS
                                                        xFrac > 0.75f && gestureVolumeOn -> GestureHudType.VOLUME
                                                        totalDy > 0f -> GestureHudType.MINIMIZE
                                                        else -> null
                                                    }
                                                    else -> if (startX < liveWidth / 2f) {
                                                        if (gestureBrightnessOn) GestureHudType.BRIGHTNESS else null
                                                    } else {
                                                        if (gestureVolumeOn) GestureHudType.VOLUME else null
                                                    }
                                                }
                                            }
                                            activeHud = dragMode
                                        }

                                        when (dragMode) {
                                            GestureHudType.MINIMIZE -> {
                                                change.consume()
                                            }
                                            GestureHudType.BRIGHTNESS -> {
                                                val delta = -stepDelta.y / (liveHeight * 0.7f)
                                                brightnessLevel = (brightnessLevel + delta).coerceIn(0.02f, 1f)
                                                activity?.window?.let { win ->
                                                    val attrs = win.attributes
                                                    attrs.screenBrightness = if (currentNightMode) {
                                                        minOf(brightnessLevel, 0.16f)
                                                    } else {
                                                        brightnessLevel
                                                    }
                                                    win.attributes = attrs
                                                }
                                                change.consume()
                                            }
                                            GestureHudType.VOLUME -> {
                                                val maxVolFrac = currentVolumeBoostOption.maxPercent / 100f
                                                val delta = (-stepDelta.y / (liveHeight * 0.55f)) * maxVolFrac
                                                volumeDragLevel = (volumeDragLevel + delta).coerceIn(0f, maxVolFrac)
                                                viewModel.setVolumePercent((volumeDragLevel * 100f).roundToInt())
                                                change.consume()
                                            }
                                            GestureHudType.SEEK -> {
                                                val preview = calculateSwipeSeekTarget(
                                                    startPosMs = startPosMs,
                                                    durationMs = currentDurationMs,
                                                    dragDxPx = totalDx,
                                                    containerWidthPx = liveWidth
                                                )
                                                seekPreviewMs = preview.targetPositionMs
                                                seekDeltaMs = preview.deltaMs
                                                change.consume()
                                            }
                                            null -> Unit
                                        }
                                    }
                                }
                            } finally {
                                holdTimerJob.cancel()
                                if (isHoldSpeedTriggered) {
                                    viewModel.endHoldSpeed()
                                }
                                viewModel.setPositionUpdatesPaused(false)
                                activeHud = null
                            }
                        }
                    }
                }
        )

        // Active Styled Subtitle Cue Overlay
        val subtitleText = uiState.activeSubtitleText
        if (!subtitleText.isNullOrBlank() && !uiState.backgroundAudioOnly) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val baseBottom = maxHeight * uiState.subtitleStyle.bottomMarginFraction.coerceIn(0.04f, 0.82f)
                val bottomPadding = if (controlsVisible && !uiState.isInPipMode) {
                    maxOf(baseBottom, 112.dp).coerceAtMost(maxHeight - 52.dp)
                } else {
                    baseBottom.coerceAtMost(maxHeight - 40.dp)
                }
                StyledSubtitleText(
                    text = subtitleText,
                    style = uiState.subtitleStyle,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 24.dp, end = 24.dp, bottom = bottomPadding)
                        .testTag("video_active_subtitle_overlay")
                )
            }
        }

        // Gesture HUDs + Compact Controls + Toasts
        if (!uiState.isInPipMode) {
            when (activeHud) {
                GestureHudType.BRIGHTNESS -> VerticalGestureHud(
                    icon = Icons.Rounded.BrightnessHigh,
                    label = "${(brightnessLevel * 100).toInt()}%",
                    fraction = brightnessLevel,
                    isBoosted = false,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 32.dp)
                )
                GestureHudType.VOLUME -> {
                    val maxVol = uiState.volumeBoostOption.maxPercent.coerceAtLeast(100)
                    VerticalGestureHud(
                        icon = Icons.Rounded.VolumeUp,
                        label = if (uiState.volumePercent > 100) {
                            "${uiState.volumePercent}%\nBOOST"
                        } else {
                            "${uiState.volumePercent}%"
                        },
                        fraction = (uiState.volumePercent / maxVol.toFloat()).coerceIn(0f, 1f),
                        isBoosted = uiState.volumePercent > 100,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 32.dp)
                    )
                }
                    GestureHudType.SEEK -> VideoClearGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("video_seek_hud")
                    ) {
                        val sign = if (seekDeltaMs >= 0L) "+" else "-"
                        val targetLabel = formatSeekTimestamp(seekPreviewMs)
                        val deltaLabel = "[$sign${formatSeekTimestamp(abs(seekDeltaMs))}]"
                        Text(
                            text = buildAnnotatedString {
                                append(targetLabel)
                                append(" ")
                                withStyle(SpanStyle(color = glass.accentGlow)) {
                                    append(deltaLabel)
                                }
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                    GestureHudType.MINIMIZE -> VideoClearGlassSurface(
                        shape = RoundedCornerShape(50),
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("video_minimize_hud")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = glass.accentGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.minimize_to_mini_player),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                    null -> Unit
                }

                if (doubleTapFeedback != null) {
                    if (doubleTapSide == -1 || doubleTapSide == 1) {
                        val isLeft = doubleTapSide == -1
                        Box(
                            modifier = Modifier
                                .align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd)
                                .fillMaxHeight(0.68f)
                                .fillMaxWidth(0.38f)
                                .clip(
                                    if (isLeft) {
                                        RoundedCornerShape(topEnd = 160.dp, bottomEnd = 160.dp)
                                    } else {
                                        RoundedCornerShape(topStart = 160.dp, bottomStart = 160.dp)
                                    }
                                )
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("video_double_tap_ripple"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLeft) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = doubleTapFeedback!!,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        VideoClearGlassSurface(
                            shape = RoundedCornerShape(50),
                            highlighted = true,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = doubleTapFeedback!!,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                // Press-and-hold speed top-center glass pill (e.g. "2x >>")
                if (uiState.isHoldSpeedActive) {
                    VideoClearGlassSurface(
                        shape = RoundedCornerShape(50),
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .then(if (!isPortraitLayout) Modifier.statusBarsPadding() else Modifier)
                            .padding(top = if (isPortraitLayout) 44.dp else 56.dp)
                            .testTag("video_hold_speed_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${formatHoldSpeedLabel(uiState.holdSpeedCurrent)} >>",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = glass.accentGlow
                            )
                            if (uiState.holdMuteAbove4x && uiState.holdSpeedCurrent > 4.0f) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeOff,
                                    contentDescription = "Audio muted above 4x",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Top-Center 1-Second Clear-Glass Toast (Aspect ratio changes, tooltips, status messages)
                val topToastText = quickTooltipText ?: uiState.statusBannerText
                if (topToastText != null && activeHud == null && doubleTapFeedback == null && !uiState.isHoldSpeedActive) {
                    VideoClearGlassSurface(
                        shape = RoundedCornerShape(50),
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .then(if (!isPortraitLayout) Modifier.statusBarsPadding() else Modifier)
                            .padding(top = if (isPortraitLayout) 44.dp else 56.dp)
                            .testTag("video_top_glass_toast")
                    ) {
                        Text(
                            text = topToastText,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                // Resume Banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.showResumeBanner && !uiState.isLocked && topToastText == null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .then(if (!isPortraitLayout) Modifier.statusBarsPadding() else Modifier)
                        .padding(top = if (isPortraitLayout) 44.dp else 56.dp)
                ) {
                    VideoClearGlassSurface(shape = RoundedCornerShape(50), highlighted = true) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.resumed_from, formatDuration(uiState.resumedFromMs)),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            TextButton(onClick = { viewModel.startOver() }) {
                                Text(stringResource(R.string.start_over), color = glass.accentGlow)
                            }
                        }
                    }
                }

                // Reset Zoom pill when pinched zoomed > 1.05x
                if (zoomScale > 1.05f && !uiState.isLocked && !uiState.backgroundAudioOnly) {
                    VideoClearGlassSurface(
                        shape = RoundedCornerShape(50),
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .then(if (!isPortraitLayout) Modifier.statusBarsPadding() else Modifier)
                            .padding(top = if (isPortraitLayout) 44.dp else 56.dp, end = 14.dp)
                            .height(32.dp)
                            .testTag("reset_pinch_zoom_pill")
                    ) {
                        TextButton(
                            onClick = {
                                zoomScale = 1f
                                panX = 0f
                                panY = 0f
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Rounded.ZoomOutMap, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${String.format(Locale.US, "%.1f", zoomScale)}x", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }

                // Locked State Floating Unlock Button
                if (uiState.isLocked && controlsVisible) {
                    VideoClearGlassIconButton(
                        onClick = { viewModel.toggleLock() },
                        size = 46.dp,
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 18.dp)
                            .testTag("video_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.unlock_screen),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Compact Dark Control Overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = (controlsVisible || uiState.backgroundAudioOnly) && !uiState.isLocked,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    VideoCompactControlsOverlay(
                        uiState = uiState,
                        positionMsFlow = viewModel.positionMsFlow,
                        isSeekingFromGesture = activeHud == GestureHudType.SEEK,
                        gestureSeekPreviewMs = seekPreviewMs,
                        moreMenuOpen = showMoreMenu,
                        onOpenMoreMenu = { showMoreMenu = true },
                        onScrubbingChanged = { scrubbing -> isSeekBarScrubbing = scrubbing },
                        onBack = handleBack,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSeekBy = { viewModel.seekBy(it) },
                        onSeekTo = { viewModel.seekTo(it) },
                        onSetPositionUpdatesPaused = { viewModel.setPositionUpdatesPaused(it) },
                        onPreviousVideo = { viewModel.playPreviousVideo(forcePrevious = true) },
                        onNextVideo = { viewModel.playNextVideo(autoAdvance = false) },
                        onStepFrame = { viewModel.stepFrame(it) },
                        onToggleLock = { viewModel.toggleLock() },
                        onCycleAspectRatio = { viewModel.cycleAspectRatio() },
                        onResetAspectRatio = { viewModel.setAspectRatio(AspectRatioMode.FIT) },
                        onCycleAbRepeat = { viewModel.cycleAbRepeat() },
                        onCycleOrientation = { viewModel.cycleOrientation() },
                        onOpenSpeedSheet = { showSpeedSheet = true },
                        onOpenTracksSheet = { showTracksSheet = true },
                        onOpenSleepDialog = { showSleepDialog = true },
                        onOpenAudioSheet = { showAudioSheet = true },
                        onOpenSubtitlesSheet = { showSubtitlesSheet = true },
                        onOpenEffectsSheet = { showVideoEffectsSheet = true },
                        onOpenToolsSheet = { showToolsSheet = true },
                        onOpenJumpDialog = { showJumpDialog = true },
                        onEnterPip = {
                            triggerSystemPip(
                                activity = activity,
                                videoWidth = uiState.videoWidth,
                                videoHeight = uiState.videoHeight,
                                backgroundAudioOnly = uiState.backgroundAudioOnly,
                                onExitAudioOnly = { viewModel.setBackgroundAudioOnly(false) }
                            )
                        },
                        isPortraitCompact = isPortraitLayout,
                        isFullscreen = uiState.isFullscreen,
                        onToggleFullscreen = { viewModel.toggleFullscreen() },
                        onMinimizeToMiniPlayer = {
                            viewModel.minimizeToMiniPlayer()
                            onBack()
                        },
                        onShowTooltip = { tip -> quickTooltipText = tip },
                        onInteraction = { controlsInteractionTick += 1 }
                    )
                }

                // Lightweight unobtrusive spinner while buffering/recovering
                if ((uiState.isRecoveringPlayback || uiState.isBuffering) &&
                    uiState.errorMessage == null &&
                    !uiState.isInPipMode
                ) {
                    VideoClearGlassSurface(
                        shape = RoundedCornerShape(50),
                        highlighted = false,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("video_recovery_spinner")
                    ) {
                        Box(
                            modifier = Modifier.padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = Color.White,
                                strokeWidth = 2.6.dp
                            )
                        }
                    }
                }

                // Liquid Glass Error Recovery Overlay (shown only after retries exhaust or file is inaccessible)
                val errMsg = uiState.errorMessage
                if (errMsg != null) {
                    var showErrorDetails by remember(errMsg, uiState.errorDetails) { mutableStateOf(false) }
                    VideoClearGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        highlighted = true,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp)
                            .testTag("video_playback_error_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = glass.secondaryAccentGlow,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Playback interrupted",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = errMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                            val diagDetails = uiState.errorDetails
                            if (!diagDetails.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showErrorDetails = !showErrorDetails }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("video_error_details_toggle"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (showErrorDetails) "Hide Details" else "Details",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.accentGlow
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (showErrorDetails) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = glass.accentGlow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                AnimatedVisibility(visible = showErrorDetails) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 120.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .border(
                                                1.dp,
                                                Color.White.copy(alpha = 0.14f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .verticalScroll(rememberScrollState())
                                            .padding(10.dp)
                                            .testTag("video_error_details_text")
                                    ) {
                                        Text(
                                            text = diagDetails,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp
                                            ),
                                            color = Color.White.copy(alpha = 0.82f)
                                        )
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (uiState.isMissingOrUnreadableError) {
                                    LiquidGlassPill(
                                        selected = true,
                                        onClick = onRescanLibrary,
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("video_error_rescan_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Rescan Library", color = glass.onSelectedContainer, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    LiquidGlassPill(
                                        selected = false,
                                        onClick = { viewModel.retryPlayback() },
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("video_error_retry_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Retry", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                } else {
                                    LiquidGlassPill(
                                        selected = true,
                                        onClick = { viewModel.retryPlayback() },
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("video_error_retry_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Retry", color = glass.onSelectedContainer, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    LiquidGlassPill(
                                        selected = false,
                                        onClick = { viewModel.switchToSoftwareDecoderAndRetry() },
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("video_error_software_decoder_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Software Decoder", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                            if (!uiState.isMissingOrUnreadableError) {
                                LiquidGlassPill(
                                    selected = false,
                                    onClick = { viewModel.skipAheadFromError(10_000L) },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("video_error_skip_ahead_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Skip ahead 10 seconds",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                LiquidGlassPill(
                                    selected = true,
                                    onClick = {
                                        if (uiState.isUsingCompatibilityEngine) {
                                            viewModel.switchToStandardExoPlayer()
                                        } else {
                                            viewModel.switchToCompatibilityEngine(rememberForVideo = true)
                                        }
                                    },
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("video_error_compat_engine_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = glass.onSelectedContainer, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (uiState.isUsingCompatibilityEngine) {
                                                "Use Standard Engine"
                                            } else {
                                                "Play with compatibility engine"
                                            },
                                            color = glass.onSelectedContainer,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = handleBack,
                                    modifier = Modifier.testTag("video_error_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Go Back", color = Color.White.copy(alpha = 0.85f))
                                }
                                TextButton(
                                    onClick = {
                                        CrashLogManager.createShareDiagnosticLogIntent(context)?.let { intent ->
                                            context.startActivity(intent)
                                        }
                                    },
                                    modifier = Modifier.testTag("video_error_share_log_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Share Log", color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                }
        } // end !isInPipMode
            } // end stageBoxModifier Box

            if (isPortraitLayout) {
                VideoPortraitDetailSection(
                    uiState = uiState,
                    resolvedDurationMs = resolvedDurationMs,
                    onOpenTracks = { showTracksSheet = true },
                    onOpenSpeed = { showSpeedSheet = true },
                    onOpenEffects = { showVideoEffectsSheet = true },
                    onOpenSleepTimer = { showSleepDialog = true },
                    onOpenMore = { showMoreMenu = true },
                    onOpenMediaInfo = { showMediaInfoDialog = true },
                    onSelectUpNext = { nextVideo -> viewModel.playUpNextVideo(nextVideo) },
                    modifier = Modifier.weight(1f)
                )
            }
        } // end outer Column

        // Overlay Panels Layer (above video & controls overlay so menus never hide behind controls)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(60f)
        ) {
            if (showMoreMenu) {
                VideoMoreMenuOverlay(
                    uiState = uiState,
                    zoomScale = zoomScale,
                    onResetPinchZoom = {
                        zoomScale = 1f
                        panX = 0f
                        panY = 0f
                    },
                    onToggleLock = { viewModel.toggleLock() },
                    onTakeScreenshot = { viewModel.saveVideoScreenshot(textureViewRef) },
                    onCycleOrientation = { viewModel.cycleOrientation() },
                    onOpenEffectsSheet = { showVideoEffectsSheet = true },
                    onApplyFilterPreset = viewModel::applyVideoFilterPreset,
                    onToggleFlipH = viewModel::toggleFlipHorizontal,
                    onToggleFlipV = viewModel::toggleFlipVertical,
                    onRotateVideo90 = viewModel::rotateVideo90,
                    onOpenAspectRatioSheet = { showAspectRatioSheet = true },
                    onToggleNightMode = { viewModel.toggleNightMode() },
                    onNightDimChange = viewModel::setNightDimAlpha,
                    onToggleBackgroundAudio = { viewModel.toggleBackgroundAudioOnly() },
                    onOpenCast = onOpenCast,
                    onToggleDecoderMode = {
                        val nextMode = if (uiState.decoderMode == VideoDecoderMode.HARDWARE) {
                            VideoDecoderMode.SOFTWARE
                        } else {
                            VideoDecoderMode.HARDWARE
                        }
                        viewModel.setDecoderMode(nextMode)
                    },
                    onToggleAutoPip = { viewModel.setAutoPipEnabled(!uiState.autoPipEnabled) },
                    onPopOutPip = {
                        triggerSystemPip(
                            activity = activity,
                            videoWidth = uiState.videoWidth,
                            videoHeight = uiState.videoHeight,
                            backgroundAudioOnly = uiState.backgroundAudioOnly,
                            onExitAudioOnly = { viewModel.setBackgroundAudioOnly(false) }
                        )
                    },
                    onToggleCompatibilityEngine = {
                        if (uiState.isUsingCompatibilityEngine) {
                            viewModel.switchToStandardExoPlayer()
                        } else {
                            viewModel.switchToCompatibilityEngine(rememberForVideo = true)
                        }
                    },
                    onOpenAudioSheet = { showAudioSheet = true },
                    onVolumePercentChange = viewModel::setVolumePercent,
                    onOpenSubtitlesSheet = { showSubtitlesSheet = true },
                    onLoadExternalSubtitle = { subtitlePicker.launch(arrayOf("*/*")) },
                    onOpenOnlineSubtitleSearch = { showOnlineSubtitleDialog = true },
                    onOpenChaptersSheet = { showChaptersSheet = true },
                    onOpenQueueSheet = { showQueueSheet = true },
                    onOpenJumpDialog = { showJumpDialog = true },
                    onOpenSleepDialog = { showSleepDialog = true },
                    onCycleRepeat = { viewModel.cycleRepeatMode() },
                    onSetAbPointA = { viewModel.setAbPointA() },
                    onSetAbPointB = { viewModel.setAbPointB() },
                    onClearAbRepeat = { viewModel.clearAbRepeat() },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onToggleStopAfterVideo = { viewModel.toggleStopAfterThisVideo() },
                    onToggleBackgroundFill = { viewModel.setBackgroundFillEnabled(!uiState.videoEffects.backgroundFillEnabled) },
                    onStepFrameBack = { viewModel.stepFrame(forward = false) },
                    onStepFrameForward = { viewModel.stepFrame(forward = true) },
                    onOpenMediaInfoDialog = { showMediaInfoDialog = true },
                    onShareVideo = { uiState.mediaItem?.let(onShareVideo) },
                    onDeleteVideo = { uiState.mediaItem?.let(onDeleteVideo) },
                    onSetAsRingtone = if (onSetAsRingtone != null && uiState.mediaItem?.isVideo == false) {
                        { uiState.mediaItem?.let(onSetAsRingtone) }
                    } else null,
                    onOpenToolsSheet = { showToolsSheet = true },
                    onDismiss = { showMoreMenu = false }
                )
            }

            if (showTracksSheet) {
                VideoTracksSheet(
                    audioTracks = uiState.audioTracks,
                    audioDelayMs = uiState.audioEffects.audioDelayMs,
                    embeddedSubtitleTracks = uiState.embeddedSubtitleTracks,
                    externalSubtitlesEnabled = uiState.externalSubtitlesEnabled,
                    externalSubtitleName = uiState.externalSubtitleName,
                    subtitleDelayMs = uiState.subtitleDelayMs,
                    onSelectAudioTrack = viewModel::selectAudioTrack,
                    onOpenAudioEqSync = { showAudioSheet = true },
                    onSelectEmbeddedSubtitle = viewModel::selectEmbeddedSubtitleTrack,
                    onLoadExternalSubtitle = { subtitlePicker.launch(arrayOf("*/*")) },
                    onOpenOnlineSubtitleSearch = { showOnlineSubtitleDialog = true },
                    onOpenSubtitleDelayStyle = { showSubtitlesSheet = true },
                    onDismiss = { showTracksSheet = false }
                )
            }

            if (showAspectRatioSheet) {
                VideoAspectRatioSheet(
                    currentMode = uiState.aspectRatioMode,
                    zoomScale = zoomScale,
                    onSelectMode = viewModel::setAspectRatio,
                    onResetZoom = {
                        zoomScale = 1f
                        panX = 0f
                        panY = 0f
                    },
                    onDismiss = { showAspectRatioSheet = false }
                )
            }

            if (showAudioSheet) {
                VideoAudioSheet(
                    audioTracks = uiState.audioTracks,
                    audioEffects = uiState.audioEffects,
                    onSelectAudioTrack = viewModel::selectAudioTrack,
                    onSetAudioDelayMs = viewModel::setAudioDelayMs,
                    onAdjustAudioDelayMs = viewModel::adjustAudioDelayMs,
                    onSetMonoEnabled = viewModel::setMonoAudioEnabled,
                    onSetEqEnabled = viewModel::setVideoEqEnabled,
                    onSelectEqPreset = viewModel::selectVideoEqPreset,
                    onSetEqBand = viewModel::setVideoEqBandLevel,
                    onSetBassBoost = viewModel::setVideoBassBoost,
                    onSetVirtualizer = viewModel::setVideoVirtualizer,
                    onSetLoudnessEnhancer = viewModel::setVideoLoudnessEnhancer,
                    onResetAudioEffects = viewModel::resetVideoAudioEffects,
                    onDismiss = { showAudioSheet = false }
                )
            }

            if (showSubtitlesSheet) {
                VideoSubtitlesSheet(
                    embeddedTracks = uiState.embeddedSubtitleTracks,
                    externalEnabled = uiState.externalSubtitlesEnabled,
                    externalName = uiState.externalSubtitleName,
                    subtitleDelayMs = uiState.subtitleDelayMs,
                    subtitleStyle = uiState.subtitleStyle,
                    onSelectEmbedded = viewModel::selectEmbeddedSubtitleTrack,
                    onLoadExternalFile = { subtitlePicker.launch(arrayOf("*/*")) },
                    onOpenOnlineSearch = { showOnlineSubtitleDialog = true },
                    onAdjustDelay = viewModel::adjustSubtitleDelay,
                    onResetDelay = viewModel::resetSubtitleDelay,
                    onSelectSizePreset = viewModel::setSubtitleSize,
                    onUpdateStyle = viewModel::updateSubtitleStyle,
                    onDismiss = { showSubtitlesSheet = false }
                )
            }

            if (showVideoEffectsSheet) {
                VideoEffectsSheet(
                    effects = uiState.videoEffects,
                    aspectRatioMode = uiState.aspectRatioMode,
                    mediaUri = uiState.mediaItem?.uri,
                    positionMs = viewModel.positionMsFlow.value,
                    applyGlobally = uiState.applyEffectsGlobally,
                    thermalEffectsDisabled = uiState.thermalEffectsDisabled,
                    thermalDisableReason = uiState.thermalDisableReason,
                    onUpdateEffects = viewModel::updateVideoEffects,
                    onApplyPreset = viewModel::applyVideoFilterPreset,
                    onRotate90 = viewModel::rotateVideo90,
                    onSetRotation = viewModel::setVideoRotation,
                    onToggleFlipH = viewModel::toggleFlipHorizontal,
                    onToggleFlipV = viewModel::toggleFlipVertical,
                    onToggleZoomToFill = viewModel::toggleZoomToFill,
                    onSetBackgroundFill = viewModel::setBackgroundFillEnabled,
                    onSetApplyGlobally = viewModel::setApplyEffectsGlobally,
                    onTakeScreenshot = { viewModel.saveVideoScreenshot(textureViewRef) },
                    onReset = viewModel::resetVideoEffects,
                    onDismiss = { showVideoEffectsSheet = false }
                )
            }

            if (showSpeedSheet) {
                VideoSpeedSheet(
                    currentSpeed = uiState.playbackSpeed,
                    onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
                    onDismiss = { showSpeedSheet = false }
                )
            }

            if (showToolsSheet) {
                VideoToolsSheet(
                    uiState = uiState,
                    onSetAbPointA = { viewModel.setAbPointA() },
                    onSetAbPointB = { viewModel.setAbPointB() },
                    onClearAbRepeat = { viewModel.clearAbRepeat() },
                    onCycleRepeatMode = { viewModel.cycleRepeatMode() },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onToggleStopAfterVideo = { viewModel.toggleStopAfterThisVideo() },
                    onStepFrameBack = { viewModel.stepFrame(forward = false) },
                    onStepFrameForward = { viewModel.stepFrame(forward = true) },
                    onOpenJumpToTime = { showJumpDialog = true },
                    onOpenSleepTimer = { showSleepDialog = true },
                    onToggleBackgroundAudio = { viewModel.toggleBackgroundAudioOnly() },
                    onToggleNightMode = { viewModel.toggleNightMode() },
                    onNightDimChange = { viewModel.setNightDimAlpha(it) },
                    onVolumePercentChange = { viewModel.setVolumePercent(it) },
                    onAutoPipChange = { viewModel.setAutoPipEnabled(it) },
                    onDecoderModeChange = { viewModel.setDecoderMode(it) },
                    onToggleCompatibilityEngine = {
                        if (uiState.isUsingCompatibilityEngine) {
                            viewModel.switchToStandardExoPlayer()
                        } else {
                            viewModel.switchToCompatibilityEngine(rememberForVideo = true)
                        }
                    },
                    onOpenChaptersBookmarks = { showChaptersSheet = true },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenCast = onOpenCast,
                    onOpenMediaInfo = { showMediaInfoDialog = true },
                    onDismiss = { showToolsSheet = false }
                )
            }

            if (showChaptersSheet) {
                val sheetPosMs by viewModel.positionMsFlow.collectAsStateWithLifecycle()
                VideoChaptersBookmarksSheet(
                    chapters = uiState.chapters,
                    bookmarks = uiState.bookmarks,
                    currentPositionMs = sheetPosMs,
                    onJumpToMs = viewModel::seekTo,
                    onAddBookmark = viewModel::addBookmarkAtCurrentPosition,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onDismiss = { showChaptersSheet = false }
                )
            }

            if (showQueueSheet) {
                VideoQueueBottomSheet(
                    queue = uiState.playlist,
                    currentIndex = uiState.currentIndex,
                    onJumpToIndex = { idx ->
                        viewModel.jumpToQueueIndex(idx)
                        showQueueSheet = false
                    },
                    onReorder = viewModel::reorderQueue,
                    onRemoveAt = viewModel::removeFromQueue,
                    onClearQueue = {
                        for (i in uiState.playlist.indices.reversed()) {
                            if (i != uiState.currentIndex) viewModel.removeFromQueue(i)
                        }
                    },
                    onDismiss = { showQueueSheet = false },
                    useVideoOverlayPanel = true
                )
            }
        }
    } // end root gesture/key Box

    if (showOnlineSubtitleDialog) {
        OnlineSubtitleSearchDialog(
            videoTitle = uiState.mediaItem?.title ?: "",
            isSearching = uiState.isSearchingSubtitles,
            isDownloading = uiState.isDownloadingSubtitle,
            results = uiState.onlineSubtitleResults,
            errorMessage = uiState.onlineSubtitleError,
            onSearch = viewModel::searchOnlineSubtitles,
            onSelectResult = viewModel::downloadAndApplyOnlineSubtitle,
            onDismiss = { showOnlineSubtitleDialog = false }
        )
    }

    if (showMediaInfoDialog) {
        uiState.mediaItem?.let { item ->
            MediaDetailsDialog(
                item = item,
                details = uiState.liveMediaDetails,
                decoderLabel = uiState.decoderDetailLabel,
                aspectRatioLabel = uiState.activeAspectRatioLabel,
                audioTracksSummary = uiState.audioTrackSummary,
                subtitleTracksSummary = uiState.subtitleTrackSummary,
                queuePositionLabel = uiState.queuePositionLabel,
                onDismiss = { showMediaInfoDialog = false }
            )
        }
    }

    if (showJumpDialog) {
        val dialogPosMs by viewModel.positionMsFlow.collectAsStateWithLifecycle()
        JumpToTimeDialog(
            currentPositionMs = dialogPosMs,
            durationMs = uiState.durationMs,
            onJumpToTime = { input -> viewModel.jumpToTimeInput(input) },
            onJumpOffsetMs = { offset -> viewModel.seekBy(offset) },
            onDismiss = { showJumpDialog = false }
        )
    }

    if (showSleepDialog) {
        VideoSleepTimerDialog(
            current = uiState.sleepTimerOption,
            remainingSeconds = uiState.sleepRemainingSeconds,
            stopAfterThisVideo = uiState.stopAfterThisVideo,
            onSelectOption = { viewModel.setSleepTimer(it) },
            onSelectMinutes = { viewModel.setSleepTimerMinutes(it) },
            onToggleStopAfterVideo = { viewModel.toggleStopAfterThisVideo() },
            onDismiss = { showSleepDialog = false }
        )
    }
    } // end CompositionLocalProvider(videoDarkGlassColors)
}

fun shouldPauseVideoControlsAutoHide(
    isLocked: Boolean,
    isPlaying: Boolean,
    backgroundAudioOnly: Boolean,
    hasActiveGestureHud: Boolean,
    isSeekBarScrubbing: Boolean,
    hasOpenMenuOrSheetOrDialog: Boolean,
    hasError: Boolean
): Boolean = isLocked ||
    !isPlaying ||
    backgroundAudioOnly ||
    hasActiveGestureHud ||
    isSeekBarScrubbing ||
    hasOpenMenuOrSheetOrDialog ||
    hasError

fun computeVideoTargetBoxSizeDp(
    maxW: Float,
    maxH: Float,
    videoWidth: Int,
    videoHeight: Int,
    mode: AspectRatioMode,
    origWidthDp: Float,
    origHeightDp: Float
): Pair<Float, Float> {
    val safeW = maxW.coerceAtLeast(1f)
    val safeH = maxH.coerceAtLeast(1f)
    val natRatio = (videoWidth.coerceAtLeast(1).toFloat() / videoHeight.coerceAtLeast(1).toFloat())
        .coerceIn(0.2f, 5f)
    val containerRatio = safeW / safeH

    fun fitRatio(ratio: Float): Pair<Float, Float> = if (containerRatio > ratio) {
        (safeH * ratio).coerceAtMost(safeW) to safeH
    } else {
        safeW to (safeW / ratio).coerceAtMost(safeH)
    }

    return when (mode) {
        AspectRatioMode.FIT -> fitRatio(natRatio)
        AspectRatioMode.FILL -> if (containerRatio > natRatio) {
            safeW to (safeW / natRatio)
        } else {
            (safeH * natRatio) to safeH
        }
        AspectRatioMode.STRETCH -> safeW to safeH
        AspectRatioMode.RATIO_16_9 -> fitRatio(16f / 9f)
        AspectRatioMode.RATIO_4_3 -> fitRatio(4f / 3f)
        AspectRatioMode.RATIO_21_9 -> fitRatio(21f / 9f)
        AspectRatioMode.ORIGINAL -> {
            if (origWidthDp <= safeW && origHeightDp <= safeH) {
                origWidthDp.coerceAtLeast(1f) to origHeightDp.coerceAtLeast(1f)
            } else {
                fitRatio(natRatio)
            }
        }
    }
}

@Composable
private fun VerticalGestureHud(
    icon: ImageVector,
    label: String,
    fraction: Float,
    isBoosted: Boolean,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    val highlight = if (isBoosted) VolumeBoostWarning else glass.accentGlow
    VideoClearGlassSurface(
        shape = RoundedCornerShape(18.dp),
        highlighted = isBoosted,
        modifier = modifier.width(56.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (isBoosted) highlight else Color.White,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.verticalGradient(
                                if (isBoosted) listOf(VolumeBoostWarning, glass.accentGlow)
                                else listOf(glass.accentGlow, Color.White.copy(alpha = 0.85f))
                            )
                        )
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isBoosted) highlight else Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

fun shouldAllowVideoPip(
    autoPipEnabled: Boolean,
    isPlaying: Boolean,
    backgroundAudioOnly: Boolean,
    isVideoScreenOpen: Boolean = true
): Boolean = isVideoScreenOpen && autoPipEnabled && isPlaying && !backgroundAudioOnly

fun triggerSystemPip(
    activity: ComponentActivity?,
    videoWidth: Int,
    videoHeight: Int,
    backgroundAudioOnly: Boolean = false,
    onExitAudioOnly: (() -> Unit)? = null
) {
    if (activity == null) return
    if (backgroundAudioOnly) {
        onExitAudioOnly?.invoke()
    }
    val params = buildPipParams(videoWidth, videoHeight, null, false)
    runCatching { activity.enterPictureInPictureMode(params) }
}

fun buildPipParams(
    videoWidth: Int,
    videoHeight: Int,
    sourceRect: android.graphics.Rect?,
    autoEnter: Boolean
): PictureInPictureParams {
    val w = videoWidth.coerceAtLeast(1)
    val h = videoHeight.coerceAtLeast(1)
    val ratio = (w.toFloat() / h.toFloat()).coerceIn(1f / 2.39f, 2.39f)
    val rational = Rational((ratio * 1000).toInt(), 1000)

    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(rational)
    if (sourceRect != null) {
        builder.setSourceRectHint(sourceRect)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnter)
    }
    return builder.build()
}

private fun readSystemBrightnessFraction(context: Context): Float = runCatching {
    val valInt = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    (valInt / 255f).coerceIn(0.05f, 1f)
}.getOrDefault(0.5f)

private fun Context.findComponentActivity(): ComponentActivity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun resolveFileName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx) ?: "Subtitle"
        }
    }
    return uri.lastPathSegment ?: "Subtitle"
}
