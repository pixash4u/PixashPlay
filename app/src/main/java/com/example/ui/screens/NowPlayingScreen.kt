package com.example.ui.screens

import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.LyricsTextSize
import com.example.data.model.MediaItemModel
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.formatDuration
import com.example.data.repository.MediaDetailsInfo
import com.example.online.OnlinePost
import com.example.playback.AudioPlaybackState
import com.example.playback.CastHelper
import com.example.playback.EqualizerUiState
import com.example.playback.SleepTimerOption
import com.example.playback.VisualizerUiState
import com.example.ui.components.SleepTimerDialog
import com.example.ui.viewmodel.LyricsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    audioState: AudioPlaybackState,
    equalizerState: EqualizerUiState,
    @Suppress("UNUSED_PARAMETER") visualizerState: VisualizerUiState = VisualizerUiState(),
    lyricsState: LyricsUiState,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onAddToPlaylist: (MediaItemModel) -> Unit,
    onSetEqualizerEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onSetBandLevel: (Int, Int) -> Unit,
    onSetBassBoost: (Int) -> Unit,
    onSetVirtualizer: (Int) -> Unit = {},
    onSetLoudnessGain: (Int) -> Unit = {},
    onSetSleepTimer: (SleepTimerOption) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onStartVisualizer: (Boolean) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onStopVisualizer: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onToggleVisualizerMode: () -> Unit = {},
    onLoadManualLrc: (Uri) -> Unit,
    onLinkLyricsFolder: (Uri) -> Unit,
    onRescanLyrics: () -> Unit,
    onAdjustLyricSync: (Long) -> Unit,
    onResetLyricSync: () -> Unit,
    matchingVideoItem: MediaItemModel? = null,
    onSwitchToVideo: (MediaItemModel) -> Unit = {},
    onOpenCast: () -> Unit = {},
    onItemMoreClick: (MediaItemModel) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueItemAt: (Int) -> Unit = {},
    relatedTracks: List<MediaItemModel> = emptyList(),
    onSelectRelatedTrack: (MediaItemModel) -> Unit = {},
    onLoadMediaDetails: suspend (MediaItemModel) -> MediaDetailsInfo? = { null },
    @Suppress("UNUSED_PARAMETER") customizeConfig: PlayerCustomizeConfig = PlayerCustomizeConfig(),
    @Suppress("UNUSED_PARAMETER") onOpenCustomize: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRetryPlayback: () -> Unit = {},
    positionMsFlow: StateFlow<Long>? = null,
    onNotInterested: (MediaItemModel) -> Unit = {},
    onAddToQueue: (MediaItemModel) -> Unit = {},
    onPlayNext: (MediaItemModel) -> Unit = {},
    onGoToAlbum: ((MediaItemModel) -> Unit)? = null,
    onGoToArtist: ((MediaItemModel) -> Unit)? = null,
    onEditTrackInfo: (MediaItemModel) -> Unit = onItemMoreClick,
    onChangeThumbnail: (MediaItemModel) -> Unit = onItemMoreClick,
    onShare: (MediaItemModel) -> Unit = onItemMoreClick,
    onMakePrivate: (MediaItemModel) -> Unit = onItemMoreClick,
    onDelete: (MediaItemModel) -> Unit = onItemMoreClick,
    onShuffleRemainingQueue: () -> Unit = onToggleShuffle,
    onClearQueue: () -> Unit = {},
    onSetLyricsTextSize: (LyricsTextSize) -> Unit = {},
    onlineTrackMeta: OnlineTrackMeta? = null,
    onSelectRelatedOnlinePost: (OnlinePost) -> Unit = {}
) {
    val item = audioState.currentItem
    LaunchedEffect(item == null) {
        if (item == null) onBack()
    }
    if (item == null) {
        Box(modifier = Modifier.fillMaxSize().background(DefaultNowPlayingBackdropColor))
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showLyricsFullScreen by remember { mutableStateOf(false) }
    var queueSheetOpen by remember { mutableStateOf(false) }
    var queueSheetTab by remember { mutableStateOf(NowPlayingSheetTab.UP_NEXT) }
    var detailsInfo by remember(item.uri) { mutableStateOf<MediaDetailsInfo?>(null) }

    BackHandler {
        when {
            showLyricsFullScreen -> showLyricsFullScreen = false
            queueSheetOpen -> queueSheetOpen = false
            else -> onBack()
        }
    }

    val lrcPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onLoadManualLrc(uri)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onLinkLyricsFolder(uri)
        }
    }

    // Keep status and navigation bar icons light over the dark-tinted Now Playing screen
    // even when the app is using Light theme.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = generateSequence(view.context) { ctx ->
            if (ctx is ContextWrapper) ctx.baseContext else null
        }.filterIsInstance<Activity>().firstOrNull()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    // Dominant color extracted from a tiny 96x96 scaled bitmap of the already-loaded Coil drawable
    var targetBackdropColor by remember { mutableStateOf(DefaultNowPlayingBackdropColor) }
    val backdropColor by animateColorAsState(
        targetValue = targetBackdropColor,
        animationSpec = tween(durationMillis = 320),
        label = "now_playing_backdrop_color"
    )
    // Pill selection tint: uses the dark artwork color so it blends with the cover palette
    val pillSelectedTint = remember(backdropColor) {
        Color(
            red = (backdropColor.red * 1.25f).coerceIn(0f, 1f),
            green = (backdropColor.green * 1.25f).coerceIn(0f, 1f),
            blue = (backdropColor.blue * 1.25f).coerceIn(0f, 1f),
            alpha = 0.92f
        )
    }

    // Track last swipe direction for crisp artwork-only slide transition
    var lastSlideDirection by remember { mutableIntStateOf(1) }

    // Like button short bounce animation
    val likeScale = remember { Animatable(1f) }
    LaunchedEffect(isFavorite) {
        if (isFavorite) {
            likeScale.snapTo(1f)
            likeScale.animateTo(1.24f, spring(stiffness = Spring.StiffnessHigh))
            likeScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    // Double-tap seek indicator feedback
    var doubleTapHint by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(doubleTapHint) {
        if (doubleTapHint != null) {
            delay(650L)
            doubleTapHint = null
        }
    }

    // Swipe-down collapse offset (anywhere except seek bar)
    var collapseDragY by remember { mutableFloatStateOf(0f) }

    val handleVideoSwitch: () -> Unit = {
        val onlineVideoUrl = onlineTrackMeta?.videoVersionUrl
        if (matchingVideoItem != null) {
            onSwitchToVideo(matchingVideoItem)
        } else if (!onlineVideoUrl.isNullOrBlank()) {
            onSwitchToVideo(item.copy(uri = onlineVideoUrl, isVideo = true))
        } else {
            Toast.makeText(context, "No video version found", Toast.LENGTH_SHORT).show()
        }
    }

    val handleCastClick: () -> Unit = {
        if (!CastHelper.openSystemOutputSwitcher(context)) {
            onOpenCast()
        }
    }

    val openDetails: () -> Unit = {
        showDetailsSheet = true
        scope.launch {
            detailsInfo = onLoadMediaDetails(item)
        }
    }

    val handleTitleClick: () -> Unit = {
        if (onGoToAlbum != null && item.album.isNotBlank() && !item.album.equals("Unknown Album", true)) {
            onGoToAlbum(item)
        } else {
            openDetails()
        }
    }

    val handleArtistClick: () -> Unit = {
        if (onGoToArtist != null && item.artist.isNotBlank() && !item.artist.equals("Unknown Artist", true)) {
            onGoToArtist(item)
        } else {
            openDetails()
        }
    }

    val handleLikeClick: () -> Unit = {
        onToggleFavorite(item)
    }

    val handleDislikeClick: () -> Unit = {
        onNotInterested(item)
        onNext()
    }

    val onArtworkLoaded: (android.graphics.drawable.Drawable) -> Unit = { drawable ->
        scope.launch(Dispatchers.Default) {
            val rgb = runCatching {
                val bmp = drawable.toBitmap(width = 96, height = 96, config = Bitmap.Config.ARGB_8888)
                val palette = Palette.from(bmp).maximumColorCount(12).generate()
                palette.darkVibrantSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                    ?: palette.vibrantSwatch?.rgb
                    ?: palette.darkMutedSwatch?.rgb
            }.getOrNull()
            if (rgb != null) {
                val darkened = darkenForNowPlayingBackdrop(rgb)
                withContext(Dispatchers.Main) {
                    targetBackdropColor = darkened
                }
            }
        }
    }

    val livePositionMs by (positionMsFlow?.collectAsStateWithLifecycle(initialValue = audioState.positionMs)
        ?: remember(audioState.positionMs) { mutableStateOf(audioState.positionMs) })

    val durationMs = audioState.durationMs.coerceAtLeast(item.durationMs).coerceAtLeast(0L)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, collapseDragY.roundToInt().coerceAtLeast(0)) }
            .background(backdropColor)
            .pointerInput(queueSheetOpen, showLyricsFullScreen) {
                if (queueSheetOpen || showLyricsFullScreen) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = {
                        when {
                            collapseDragY > 150f -> {
                                collapseDragY = 0f
                                onBack()
                            }
                            collapseDragY < -110f -> {
                                collapseDragY = 0f
                                queueSheetTab = NowPlayingSheetTab.UP_NEXT
                                queueSheetOpen = true
                            }
                            else -> collapseDragY = 0f
                        }
                    },
                    onDragCancel = { collapseDragY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f || collapseDragY > 0f) {
                            collapseDragY = (collapseDragY + dragAmount).coerceIn(0f, 360f)
                        }
                    }
                )
            }
            .testTag("now_playing_screen")
    ) {
        val isLandscape = maxWidth > maxHeight
        val isShortScreen = maxHeight < 700.dp
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val sideMargin = screenWidth * 0.05f
        val accentColor = MaterialTheme.colorScheme.primary

        if (isLandscape) {
            val pillWidth = (screenHeight * 0.25f).coerceIn(88.dp, 116.dp)
            val pillHeight = (screenHeight * 0.09f).coerceIn(34.dp, 40.dp)
            val chipHeight = (screenHeight * 0.093f).coerceIn(36.dp, 40.dp)
            val playCircleSize = (screenHeight * 0.19f).coerceIn(60.dp, 76.dp)
            // Landscape: square centered artwork on left half; title, chips, seek, controls on right half
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    ArtworkSwipeStage(
                        item = item,
                        slideDirection = lastSlideDirection,
                        doubleTapHint = doubleTapHint,
                        onNext = {
                            lastSlideDirection = 1
                            onNext()
                        },
                        onPrevious = {
                            lastSlideDirection = -1
                            onPrevious()
                        },
                        onDoubleTapSeek = { deltaMs ->
                            val target = (livePositionMs + deltaMs).coerceIn(0L, durationMs)
                            onSeekTo(target)
                            doubleTapHint = if (deltaMs < 0) -10 else 10
                        },
                        onArtworkLoaded = onArtworkLoaded,
                        modifier = Modifier
                            .fillMaxHeight(0.88f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    NowPlayingTopBar(
                        hasMatchingVideo = matchingVideoItem != null || !onlineTrackMeta?.videoVersionUrl.isNullOrBlank(),
                        pillWidth = pillWidth,
                        pillHeight = pillHeight,
                        selectedPillTint = pillSelectedTint,
                        onCollapse = onBack,
                        onSwitchVideo = handleVideoSwitch,
                        onCast = handleCastClick,
                        onAddToPlaylist = { onAddToPlaylist(item) },
                        onAddToQueue = { onAddToQueue(item) },
                        onPlayNext = { onPlayNext(item) },
                        onGoToAlbum = handleTitleClick,
                        onGoToArtist = handleArtistClick,
                        onEditTrackInfo = { onEditTrackInfo(item) },
                        onChangeThumbnail = { onChangeThumbnail(item) },
                        onOpenSleepTimer = { showSleepTimer = true },
                        onOpenEqualizer = { showEqualizer = true },
                        onOpenSpeed = { showSpeedSheet = true },
                        onShare = { onShare(item) },
                        onDetails = openDetails,
                        onMakePrivate = { onMakePrivate(item) },
                        onDelete = { onDelete(item) },
                        overlayOnArtwork = false
                    )

                    NowPlayingTitleBlock(
                        item = item,
                        titleFontSizeSp = (screenHeight.value * 0.068f).coerceIn(22f, 28f),
                        artistFontSizeSp = (screenHeight.value * 0.042f).coerceIn(15f, 18f),
                        onTitleClick = handleTitleClick,
                        onArtistClick = handleArtistClick
                    )

                    NowPlayingChipRow(
                        isFavorite = isFavorite,
                        likeScale = likeScale.value,
                        onlineMeta = onlineTrackMeta,
                        sleepTimerActive = audioState.sleepTimerOption != SleepTimerOption.OFF,
                        equalizerActive = equalizerState.isEnabled,
                        chipHeight = chipHeight,
                        startPadding = 0.dp,
                        onLike = handleLikeClick,
                        onDislike = handleDislikeClick,
                        onOpenLyrics = { showLyricsFullScreen = true },
                        onOpenComments = { showCommentsSheet = true },
                        onSave = { onAddToPlaylist(item) },
                        onShare = { onShare(item) },
                        onSleepTimer = { showSleepTimer = true },
                        onEqualizer = { showEqualizer = true }
                    )

                    NowPlayingSeekBar(
                        positionMs = livePositionMs,
                        durationMs = durationMs,
                        onSeekTo = onSeekTo
                    )

                    NowPlayingControlsRow(
                        isPlaying = audioState.isPlaying,
                        shuffleEnabled = audioState.shuffleEnabled,
                        repeatMode = audioState.repeatMode,
                        playButtonSize = playCircleSize,
                        accentColor = accentColor,
                        onToggleShuffle = onToggleShuffle,
                        onPrevious = {
                            lastSlideDirection = -1
                            onPrevious()
                        },
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = {
                            lastSlideDirection = 1
                            onNext()
                        },
                        onCycleRepeat = onCycleRepeat
                    )

                    NowPlayingBottomHandle(
                        sourceLabel = audioState.sourceLabel,
                        onOpenQueue = {
                            queueSheetTab = NowPlayingSheetTab.UP_NEXT
                            queueSheetOpen = true
                        }
                    )
                }
            }
        } else {
            // Portrait proportions relative to screen size
            val pillWidth = (screenWidth * 0.25f).coerceIn(88.dp, 120.dp)
            val pillHeight = (screenWidth * 0.09f).coerceIn(34.dp, 42.dp)
            val chipHeight = (screenWidth * 0.093f).coerceIn(36.dp, 42.dp)
            val playCircleSize = (screenWidth * 0.19f).coerceIn(62.dp, 82.dp)
            val titleFontSizeSp = (screenWidth.value * 0.075f).coerceIn(22f, 32f)
            val artistFontSizeSp = (screenWidth.value * 0.044f).coerceIn(15f, 18f)

            // Reserve enough lower space on short phones so nothing clips above the safe bottom margin.
            val minControlsArea = if (isShortScreen) 304.dp else 328.dp
            val artHeight = (screenHeight * 0.59f)
                .coerceAtMost((screenHeight - minControlsArea).coerceAtLeast(180.dp))
            val controlsContainerHeight = (screenHeight - artHeight).coerceAtLeast(minControlsArea)

            Box(modifier = Modifier.fillMaxSize()) {
                // Full-bleed edge-to-edge artwork behind status bar with seamless fade
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(artHeight)
                        .align(Alignment.TopCenter)
                ) {
                    ArtworkSwipeStage(
                        item = item,
                        slideDirection = lastSlideDirection,
                        doubleTapHint = doubleTapHint,
                        onNext = {
                            lastSlideDirection = 1
                            onNext()
                        },
                        onPrevious = {
                            lastSlideDirection = -1
                            onPrevious()
                        },
                        onDoubleTapSeek = { deltaMs ->
                            val target = (livePositionMs + deltaMs).coerceIn(0L, durationMs)
                            onSeekTo(target)
                            doubleTapHint = if (deltaMs < 0) -10 else 10
                        },
                        onArtworkLoaded = onArtworkLoaded,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Soft dark scrim over top 14% of screen for readable status bar & top controls
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(screenHeight * 0.14f)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.40f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Single seamless vertical gradient over bottom 30% of artwork fading into exact backdropColor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(artHeight * 0.30f)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.35f to backdropColor.copy(alpha = 0.22f),
                                        0.68f to backdropColor.copy(alpha = 0.65f),
                                        1.0f to backdropColor
                                    )
                                )
                            )
                    )

                    // Top controls row overlaid on artwork
                    NowPlayingTopBar(
                        hasMatchingVideo = matchingVideoItem != null || !onlineTrackMeta?.videoVersionUrl.isNullOrBlank(),
                        pillWidth = pillWidth,
                        pillHeight = pillHeight,
                        selectedPillTint = pillSelectedTint,
                        onCollapse = onBack,
                        onSwitchVideo = handleVideoSwitch,
                        onCast = handleCastClick,
                        onAddToPlaylist = { onAddToPlaylist(item) },
                        onAddToQueue = { onAddToQueue(item) },
                        onPlayNext = { onPlayNext(item) },
                        onGoToAlbum = handleTitleClick,
                        onGoToArtist = handleArtistClick,
                        onEditTrackInfo = { onEditTrackInfo(item) },
                        onChangeThumbnail = { onChangeThumbnail(item) },
                        onOpenSleepTimer = { showSleepTimer = true },
                        onOpenEqualizer = { showEqualizer = true },
                        onOpenSpeed = { showSpeedSheet = true },
                        onShare = { onShare(item) },
                        onDetails = openDetails,
                        onMakePrivate = { onMakePrivate(item) },
                        onDelete = { onDelete(item) },
                        overlayOnArtwork = true,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }

                // Lower controls sitting strictly on the solid backdropColor with zero visible seam
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(controlsContainerHeight)
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                ) {
                    NowPlayingTitleBlock(
                        item = item,
                        titleFontSizeSp = titleFontSizeSp,
                        artistFontSizeSp = artistFontSizeSp,
                        onTitleClick = handleTitleClick,
                        onArtistClick = handleArtistClick,
                        modifier = Modifier.padding(horizontal = sideMargin)
                    )

                    Spacer(modifier = Modifier.height(if (isShortScreen) 8.dp else 14.dp))

                    NowPlayingChipRow(
                        isFavorite = isFavorite,
                        likeScale = likeScale.value,
                        onlineMeta = onlineTrackMeta,
                        sleepTimerActive = audioState.sleepTimerOption != SleepTimerOption.OFF,
                        equalizerActive = equalizerState.isEnabled,
                        chipHeight = chipHeight,
                        startPadding = sideMargin,
                        onLike = handleLikeClick,
                        onDislike = handleDislikeClick,
                        onOpenLyrics = { showLyricsFullScreen = true },
                        onOpenComments = { showCommentsSheet = true },
                        onSave = { onAddToPlaylist(item) },
                        onShare = { onShare(item) },
                        onSleepTimer = { showSleepTimer = true },
                        onEqualizer = { showEqualizer = true }
                    )

                    Spacer(modifier = Modifier.height(if (isShortScreen) 6.dp else 12.dp))

                    NowPlayingSeekBar(
                        positionMs = livePositionMs,
                        durationMs = durationMs,
                        onSeekTo = onSeekTo,
                        modifier = Modifier.padding(horizontal = sideMargin)
                    )

                    // Center the controls row vertically between the seek bar labels and the bottom handle
                    Spacer(modifier = Modifier.weight(1f))

                    NowPlayingControlsRow(
                        isPlaying = audioState.isPlaying,
                        shuffleEnabled = audioState.shuffleEnabled,
                        repeatMode = audioState.repeatMode,
                        playButtonSize = playCircleSize,
                        accentColor = accentColor,
                        onToggleShuffle = onToggleShuffle,
                        onPrevious = {
                            lastSlideDirection = -1
                            onPrevious()
                        },
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = {
                            lastSlideDirection = 1
                            onNext()
                        },
                        onCycleRepeat = onCycleRepeat
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    NowPlayingBottomHandle(
                        sourceLabel = audioState.sourceLabel,
                        onOpenQueue = {
                            queueSheetTab = NowPlayingSheetTab.UP_NEXT
                            queueSheetOpen = true
                        }
                    )
                }
            }
        }

        // Full-height expandable Queue sheet (UP NEXT / LYRICS / RELATED)
        NowPlayingQueueOverlay(
            visible = queueSheetOpen,
            initialTab = queueSheetTab,
            currentItem = item,
            isPlaying = audioState.isPlaying,
            queue = audioState.queue,
            currentIndex = audioState.currentIndex,
            sourceLabel = audioState.sourceLabel,
            backdropColor = backdropColor,
            lyricsState = lyricsState,
            relatedTracks = relatedTracks,
            relatedOnlinePosts = onlineTrackMeta?.relatedPosts.orEmpty(),
            onDismiss = { queueSheetOpen = false },
            onTogglePlayPause = onTogglePlayPause,
            onSkipToQueueIndex = onSkipToQueueIndex,
            onMoveQueueItem = onMoveQueueItem,
            onRemoveQueueItemAt = onRemoveQueueItemAt,
            onShuffleQueue = onShuffleRemainingQueue,
            onClearQueue = onClearQueue,
            onSelectRelatedTrack = onSelectRelatedTrack,
            onSelectRelatedOnlinePost = onSelectRelatedOnlinePost,
            onSeekToLine = onSeekTo,
            onPickLyricsFile = {
                lrcPickerLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            },
            onLinkLyricsFolder = { folderPickerLauncher.launch(null) },
            onRescanLyrics = onRescanLyrics,
            onAdjustLyricSync = onAdjustLyricSync,
            onResetLyricSync = onResetLyricSync,
            onSetLyricsTextSize = onSetLyricsTextSize
        )

        // Full-height Lyrics overlay (from Lyrics chip)
        NowPlayingLyricsFullSheet(
            visible = showLyricsFullScreen,
            backdropColor = backdropColor,
            lyricsState = lyricsState,
            onDismiss = { showLyricsFullScreen = false },
            onSeekToLine = onSeekTo,
            onPickLyricsFile = {
                lrcPickerLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            },
            onLinkLyricsFolder = { folderPickerLauncher.launch(null) },
            onRescanLyrics = onRescanLyrics,
            onAdjustSync = onAdjustLyricSync,
            onResetSync = onResetLyricSync,
            onSetTextSize = onSetLyricsTextSize
        )
    }

    if (showEqualizer) {
        NowPlayingEqualizerSheet(
            state = equalizerState,
            onToggleEnabled = onSetEqualizerEnabled,
            onSelectPreset = onSelectPreset,
            onBandChange = onSetBandLevel,
            onBassBoostChange = onSetBassBoost,
            onVirtualizerChange = onSetVirtualizer,
            onLoudnessChange = onSetLoudnessGain,
            onDismiss = { showEqualizer = false }
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            current = audioState.sleepTimerOption,
            remainingSeconds = audioState.sleepRemainingSeconds,
            currentTotalMinutes = audioState.sleepTotalMinutes,
            onSelectMinutes = onSetSleepTimerMinutes,
            onSelectOption = onSetSleepTimer,
            onDismiss = { showSleepTimer = false }
        )
    }

    if (showSpeedSheet) {
        NowPlayingSpeedSheet(
            currentSpeed = audioState.playbackSpeed,
            onSelectSpeed = onSetSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showDetailsSheet) {
        NowPlayingDetailsSheet(
            item = item,
            details = detailsInfo,
            onDismiss = { showDetailsSheet = false }
        )
    }

    if (showCommentsSheet && onlineTrackMeta != null) {
        NowPlayingCommentsSheet(
            meta = onlineTrackMeta,
            onDismiss = { showCommentsSheet = false }
        )
    }
}

@Composable
private fun ArtworkSwipeStage(
    item: MediaItemModel,
    slideDirection: Int,
    doubleTapHint: Int?,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onArtworkLoaded: (android.graphics.drawable.Drawable) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var dragAccumX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .pointerInput(item.uri) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccumX < -95f) onNext()
                        else if (dragAccumX > 95f) onPrevious()
                        dragAccumX = 0f
                    },
                    onDragCancel = { dragAccumX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumX += dragAmount
                    }
                )
            }
            .pointerInput(item.uri) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2f) {
                            onDoubleTapSeek(-10_000L)
                        } else {
                            onDoubleTapSeek(10_000L)
                        }
                    }
                )
            }
            .testTag("now_playing_artwork")
    ) {
        AnimatedContent(
            targetState = item,
            transitionSpec = {
                val enter = slideInHorizontally(tween(240)) { width ->
                    if (slideDirection >= 0) width / 3 else -width / 3
                } + fadeIn(tween(200))
                val exit = slideOutHorizontally(tween(200)) { width ->
                    if (slideDirection >= 0) -width / 3 else width / 3
                } + fadeOut(tween(180))
                enter togetherWith exit
            },
            label = "now_playing_artwork_slide",
            modifier = Modifier.fillMaxSize()
        ) { track ->
            val request = remember(track.albumArtUri, context) {
                ImageRequest.Builder(context)
                    .data(track.albumArtUri)
                    .crossfade(true)
                    .allowHardware(false)
                    .build()
            }
            if (!track.albumArtUri.isNullOrBlank()) {
                AsyncImage(
                    model = request,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state -> onArtworkLoaded(state.result.drawable) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF2B2420), Color(0xFF151214))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.size(96.dp)
                    )
                }
            }
        }

        // Subtle double-tap seek indicator
        AnimatedVisibility(
            visible = doubleTapHint != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(
                if ((doubleTapHint ?: 0) < 0) Alignment.CenterStart else Alignment.CenterEnd
            )
        ) {
            val sec = doubleTapHint ?: 0
            Row(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (sec < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (sec < 0) "${sec}s" else "+${sec}s",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun NowPlayingTopBar(
    hasMatchingVideo: Boolean,
    pillWidth: Dp,
    pillHeight: Dp,
    selectedPillTint: Color,
    onCollapse: () -> Unit,
    onSwitchVideo: () -> Unit,
    onCast: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onEditTrackInfo: () -> Unit,
    onChangeThumbnail: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSpeed: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onMakePrivate: () -> Unit,
    onDelete: () -> Unit,
    overlayOnArtwork: Boolean,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    // Box guarantees the Song | Video pill sits at the exact horizontal center of the screen
    // regardless of asymmetric left (1 icon) vs right (2 icons) action counts.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        IconButton(
            onClick = onCollapse,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .testTag("now_playing_collapse_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Collapse",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        // Song | Video pill switch (exact center)
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .width(pillWidth)
                .height(pillHeight)
                .clip(RoundedCornerShape(percent = 50))
                .background(if (overlayOnArtwork) Color.Black.copy(alpha = 0.28f) else Color.Transparent)
                .background(Color.White.copy(alpha = 0.14f))
                .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(percent = 50))
                .padding(3.dp)
                .testTag("now_playing_song_video_switch"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Song (selected) tinted with dark artwork color
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(selectedPillTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = "Song mode",
                    tint = Color.White,
                    modifier = Modifier.size((pillHeight * 0.50f).coerceIn(17.dp, 22.dp))
                )
            }
            // Video (unselected)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(percent = 50))
                    .clickable(onClick = onSwitchVideo)
                    .testTag("now_playing_switch_to_video"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasMatchingVideo) Icons.Rounded.SmartDisplay else Icons.Outlined.SmartDisplay,
                    contentDescription = "Switch to video",
                    tint = Color.White.copy(alpha = 0.70f),
                    modifier = Modifier.size((pillHeight * 0.50f).coerceIn(17.dp, 22.dp))
                )
            }
        }

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCast,
                modifier = Modifier.testTag("now_playing_cast_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cast,
                    contentDescription = "Cast / output device",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("now_playing_more_menu")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Color(0xFF202024),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    NpMenuItem("Add to playlist", Icons.AutoMirrored.Outlined.PlaylistAdd) { menuExpanded = false; onAddToPlaylist() }
                    NpMenuItem("Add to queue", Icons.AutoMirrored.Outlined.QueueMusic) { menuExpanded = false; onAddToQueue() }
                    NpMenuItem("Play next", Icons.AutoMirrored.Outlined.PlaylistPlay) { menuExpanded = false; onPlayNext() }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    NpMenuItem("Go to album", Icons.Outlined.Album) { menuExpanded = false; onGoToAlbum() }
                    NpMenuItem("Go to artist", Icons.Outlined.Person) { menuExpanded = false; onGoToArtist() }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    NpMenuItem("Edit track info", Icons.Outlined.Edit) { menuExpanded = false; onEditTrackInfo() }
                    NpMenuItem("Change thumbnail", Icons.Outlined.Image) { menuExpanded = false; onChangeThumbnail() }
                    NpMenuItem("Sleep timer", Icons.Outlined.Bedtime) { menuExpanded = false; onOpenSleepTimer() }
                    NpMenuItem("Equalizer", Icons.Outlined.Equalizer) { menuExpanded = false; onOpenEqualizer() }
                    NpMenuItem("Playback speed", Icons.Outlined.Speed) { menuExpanded = false; onOpenSpeed() }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    NpMenuItem("Share", Icons.Outlined.Share) { menuExpanded = false; onShare() }
                    NpMenuItem("Track details", Icons.Outlined.Info) { menuExpanded = false; onDetails() }
                    NpMenuItem("Make private", Icons.Outlined.Lock) { menuExpanded = false; onMakePrivate() }
                    NpMenuItem("Delete", Icons.Outlined.Delete, tint = Color(0xFFF87171)) { menuExpanded = false; onDelete() }
                }
            }
        }
    }
}

@Composable
private fun NpMenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, color = tint, maxLines = 1) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
        onClick = onClick
    )
}

@Composable
private fun NowPlayingTitleBlock(
    item: MediaItemModel,
    titleFontSizeSp: Float,
    artistFontSizeSp: Float,
    onTitleClick: () -> Unit,
    onArtistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onTitleClick)
                .testTag("now_playing_title_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = titleFontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = (titleFontSizeSp * 1.18f).sp
                ),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.02f to Color.Black,
                                0.96f to Color.Black,
                                1.0f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1600,
                        velocity = 28.dp
                    )
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Go to album or details",
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size((titleFontSizeSp * 0.92f).dp.coerceIn(22.dp, 28.dp))
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.artist.ifBlank { "Unknown Artist" },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = artistFontSizeSp.sp,
                fontWeight = FontWeight.Normal
            ),
            color = Color.White.copy(alpha = 0.70f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onArtistClick)
                .padding(vertical = 2.dp)
                .testTag("now_playing_artist_text")
        )
    }
}

@Composable
private fun NowPlayingChipRow(
    isFavorite: Boolean,
    likeScale: Float,
    onlineMeta: OnlineTrackMeta?,
    sleepTimerActive: Boolean,
    equalizerActive: Boolean,
    chipHeight: Dp,
    startPadding: Dp,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenComments: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onSleepTimer: () -> Unit,
    onEqualizer: () -> Unit
) {
    val chipBg = Color.White.copy(alpha = 0.12f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = startPadding, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Joined Like / Dislike chip (visual ~38dp pill inside 48dp min touch height)
        Box(
            modifier = Modifier.heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .height(chipHeight)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(chipBg)
                    .testTag("now_playing_like_dislike_chip"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable(onClick = onLike)
                        .padding(start = 16.dp, end = 14.dp)
                        .testTag("now_playing_like_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUp,
                        contentDescription = if (isFavorite) "Unlike" else "Like",
                        tint = if (isFavorite) Color.White else Color.White.copy(alpha = 0.90f),
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = likeScale
                                scaleY = likeScale
                            }
                    )
                    if (onlineMeta != null && onlineMeta.likeCount > 0) {
                        Text(
                            text = onlineMeta.likeCount.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(chipHeight * 0.50f)
                        .background(Color.White.copy(alpha = 0.24f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clickable(onClick = onDislike)
                        .padding(start = 14.dp, end = 16.dp)
                        .testTag("now_playing_dislike_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbDown,
                        contentDescription = "Not interested",
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 2. Lyrics
        ActionChip(
            icon = Icons.Rounded.Lyrics,
            label = "Lyrics",
            chipHeight = chipHeight,
            onClick = onOpenLyrics,
            testTag = "now_playing_lyrics_chip"
        )

        // 3. Save
        ActionChip(
            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
            label = "Save",
            chipHeight = chipHeight,
            onClick = onSave,
            testTag = "now_playing_save_chip"
        )

        // 4. Share
        ActionChip(
            icon = Icons.Rounded.Share,
            label = "Share",
            chipHeight = chipHeight,
            onClick = onShare,
            testTag = "now_playing_share_chip"
        )

        // 5. Comments (online items only)
        if (onlineMeta != null) {
            ActionChip(
                icon = Icons.Rounded.ChatBubble,
                label = onlineMeta.commentCount.toString(),
                chipHeight = chipHeight,
                onClick = onOpenComments,
                testTag = "now_playing_comments_chip"
            )
        }

        // 6. Sleep timer
        ActionChip(
            icon = Icons.Rounded.Bedtime,
            label = if (sleepTimerActive) "Timer on" else "Sleep timer",
            highlighted = sleepTimerActive,
            chipHeight = chipHeight,
            onClick = onSleepTimer,
            testTag = "now_playing_sleep_chip"
        )

        // 7. Equalizer
        ActionChip(
            icon = Icons.Rounded.Equalizer,
            label = "Equalizer",
            highlighted = equalizerActive,
            chipHeight = chipHeight,
            onClick = onEqualizer,
            testTag = "now_playing_eq_chip"
        )
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    chipHeight: Dp,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier.heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(chipHeight)
                .clip(RoundedCornerShape(percent = 50))
                .background(if (highlighted) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NowPlayingSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var isTouching by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val progressFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val activeFraction = if (isDragging) dragFraction else progressFraction
    val displayPosMs = if (isDragging) (dragFraction * durationMs).toLong() else positionMs
    val showThumb = isTouching || isDragging
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (showThumb) 7.dp else 0.dp,
        animationSpec = tween(120),
        label = "seek_thumb_radius"
    )
    val density = LocalDensity.current
    val trackHeightPx = with(density) { 4.dp.toPx() }
    val thumbRadiusPx = with(density) { thumbRadiusDp.toPx() }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(durationMs) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isTouching = true
                        waitForUpOrCancellation()
                        isTouching = false
                    }
                }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L && size.width > 0) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekTo((frac * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (durationMs > 0L && size.width > 0) {
                                isDragging = true
                                dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onDragEnd = {
                            if (isDragging && durationMs > 0L) {
                                onSeekTo((dragFraction * durationMs).toLong())
                            }
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            if (size.width > 0) {
                                dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                    )
                }
                .testTag("now_playing_seek_bar"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height / 2f
                val trackTop = centerY - trackHeightPx / 2f
                // Remaining translucent white track (30%)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
                )
                // Played solid white track
                val activeW = (size.width * activeFraction).coerceIn(0f, size.width)
                if (activeW > 0f) {
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(0f, trackTop),
                        size = Size(activeW, trackHeightPx),
                        cornerRadius = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
                    )
                }
                // Round white thumb (14dp diameter) visible only while touching or dragging
                if (thumbRadiusPx > 0.5f) {
                    drawCircle(
                        color = Color.White,
                        radius = thumbRadiusPx,
                        center = Offset(
                            activeW.coerceIn(thumbRadiusPx, (size.width - thumbRadiusPx).coerceAtLeast(thumbRadiusPx)),
                            centerY
                        )
                    )
                }
            }
        }

        // Keep the time labels visually ~8dp below the 4dp track line.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-4).dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(displayPosMs),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.70f)
            )
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.70f)
            )
        }
    }
}

@Composable
private fun NowPlayingControlsRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    playButtonSize: Dp,
    accentColor: Color,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Positions relative to full width:
    // Shuffle at 8% (-42% from center), Previous at 23% (-27%), Play at 50%,
    // Next at 77% (+27%), Repeat at 92% (+42%).
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(playButtonSize.coerceAtLeast(56.dp))
    ) {
        val prevNextOffset = maxWidth * 0.27f
        val edgeOffset = maxWidth * 0.42f

        // Shuffle (8% of width)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = -edgeOffset)
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_shuffle_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) accentColor else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    if (shuffleEnabled) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }
            }
        }

        // Previous (-27% from center)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = -prevNextOffset)
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_previous_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Play / Pause circle (center, ~19% of screen width, icon ~40% of circle)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(playButtonSize)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color(0xFF111113),
                modifier = Modifier.size(playButtonSize * 0.40f)
            )
        }

        // Next (+27% from center)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = prevNextOffset)
        ) {
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Repeat (92% of width)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = edgeOffset)
        ) {
            val isRepeatOne = repeatMode == Player.REPEAT_MODE_ONE
            val isRepeatOn = repeatMode != Player.REPEAT_MODE_OFF
            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("now_playing_repeat_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isRepeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> "Repeat one"
                            Player.REPEAT_MODE_ALL -> "Repeat all"
                            else -> "Repeat off"
                        },
                        tint = if (isRepeatOn) accentColor else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                    if (isRepeatOn) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingBottomHandle(
    sourceLabel: String,
    onOpenQueue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenQueue)
            .pointerInput(Unit) {
                var dragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onDragEnd = {
                        if (dragY < -50f) onOpenQueue()
                        dragY = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        dragY += dragAmount
                    }
                )
            }
            .padding(top = 6.dp, bottom = 4.dp)
            .testTag("now_playing_bottom_queue_handle"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.50f))
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = sourceLabel.ifBlank { "Up Next" },
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
