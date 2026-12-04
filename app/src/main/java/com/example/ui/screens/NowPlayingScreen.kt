package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.PlayButtonStyle
import com.example.data.model.PlayerBackgroundStyle
import com.example.data.model.PlayerCustomizeConfig
import com.example.data.model.PlayerLayoutStyle
import com.example.data.model.formatDuration
import com.example.data.model.formatFileSize
import com.example.data.repository.MediaDetailsInfo
import com.example.playback.AudioPlaybackState
import com.example.playback.EqualizerUiState
import com.example.playback.SleepTimerOption
import com.example.playback.VisualizerUiState
import com.example.ui.components.AudioWaveformIndicator
import com.example.ui.components.LiquidGlassBottomSheet
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSlider
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MediaArtworkThumb
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SynchronizedLyricsPanel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.LocalPixashColors
import com.example.ui.viewmodel.LyricsUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class NowPlayingBottomTab {
    UP_NEXT,
    LYRICS,
    DETAILS
}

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
    customizeConfig: PlayerCustomizeConfig = PlayerCustomizeConfig(),
    onOpenCustomize: () -> Unit = {},
    onRetryPlayback: () -> Unit = {},
    positionMsFlow: StateFlow<Long>? = null
) {
    BackHandler(onBack = onBack)
    val item = audioState.currentItem
    if (item == null) {
        onBack()
        return
    }

    val context = LocalContext.current
    val glass = LocalPixashColors.current
    val scope = rememberCoroutineScope()

    val accentColor = resolveCustomizedAccentColor(customizeConfig, glass.accentGlow)
    val onAccentColor = if (accentColor.luminance() > 0.56f) Color(0xFF111113) else Color.White
    val artCornerRadius = customizeConfig.cornerRoundnessDp.coerceIn(4, 32).dp

    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var activeBottomSheet by remember { mutableStateOf<NowPlayingBottomTab?>(null) }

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
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onLinkLyricsFolder(treeUri)
        }
    }

    val duration = audioState.durationMs.coerceAtLeast(1L)

    val npFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { npFocusRequester.requestFocus() }
    }

    val npBackgroundModifier = when (customizeConfig.backgroundStyle) {
        PlayerBackgroundStyle.SOLID -> Modifier.background(glass.backgroundTop)
        PlayerBackgroundStyle.SOFT_GRADIENT,
        PlayerBackgroundStyle.BLURRED_ALBUM_ART -> Modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (glass.isDark) 0.22f else 0.12f),
                    glass.backgroundTop,
                    glass.backgroundTop
                )
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(npBackgroundModifier)
            .focusRequester(npFocusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val curPos = positionMsFlow?.value ?: audioState.positionMs
                when (ev.key) {
                    Key.Spacebar, Key.MediaPlayPause, Key.DirectionCenter -> {
                        onTogglePlayPause()
                        true
                    }
                    Key.MediaNext -> {
                        onNext()
                        true
                    }
                    Key.MediaPrevious -> {
                        onPrevious()
                        true
                    }
                    Key.DirectionLeft -> {
                        onSeekTo((curPos - 10_000L).coerceAtLeast(0L))
                        true
                    }
                    Key.DirectionRight -> {
                        onSeekTo((curPos + 10_000L).coerceAtMost(audioState.durationMs.coerceAtLeast(0L)))
                        true
                    }
                    else -> false
                }
            }
    ) {

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val viewportWidth = maxWidth
            val viewportHeight = maxHeight
            val isLandscapeSplit = viewportWidth > viewportHeight && viewportWidth >= 600.dp

            if (isLandscapeSplit) {
                val artSide = minOf(viewportHeight - 132.dp, viewportWidth * 0.40f).coerceIn(160.dp, 360.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NowPlayingTopRow(
                        matchingVideoItem = matchingVideoItem,
                        onBack = onBack,
                        onSwitchToVideo = onSwitchToVideo,
                        onOpenCast = onOpenCast,
                        onOpenCustomize = onOpenCustomize,
                        onMoreClick = { onItemMoreClick(item) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        Box(
                            modifier = Modifier.weight(0.45f),
                            contentAlignment = Alignment.Center
                        ) {
                            SwipeableAlbumArtwork(
                                item = item,
                                artSize = artSide,
                                cornerRadius = artCornerRadius,
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NowPlayingMetadataRow(
                                item = item,
                                isFavorite = isFavorite,
                                onToggleFavorite = { onToggleFavorite(item) },
                                onMoreClick = { onItemMoreClick(item) }
                            )

                            NowPlayingStreamStatusBanner(
                                audioState = audioState,
                                onRetry = onRetryPlayback
                            )

                            NowPlayingSeekBarSection(
                                positionMsFlow = positionMsFlow,
                                fallbackPositionMs = audioState.positionMs,
                                durationMs = duration,
                                accentColor = accentColor,
                                showTimeLabels = customizeConfig.showSeekBarTimeLabels,
                                onSeekTo = onSeekTo
                            )

                            NowPlayingTransportRow(
                                audioState = audioState,
                                playButtonSize = 68.dp,
                                playButtonStyle = customizeConfig.playButtonStyle,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                showShuffleRepeat = customizeConfig.showShuffleRepeatButtons,
                                onToggleShuffle = onToggleShuffle,
                                onPrevious = onPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onNext = onNext,
                                onCycleRepeat = onCycleRepeat
                            )

                            if (customizeConfig.layoutStyle != PlayerLayoutStyle.MINIMAL) {
                                NowPlayingUtilityChipsRow(
                                    audioState = audioState,
                                    equalizerEnabled = equalizerState.isEnabled,
                                    onOpenEqualizer = { showEqualizer = true },
                                    onOpenSpeed = { showSpeedSheet = true },
                                    onOpenSleepTimer = { showSleepTimer = true },
                                    onAddToPlaylist = { onAddToPlaylist(item) }
                                )
                            }
                        }
                    }

                    NowPlayingBottomTabBar(
                        activeTab = activeBottomSheet,
                        queueCount = audioState.queue.size,
                        hasLyrics = lyricsState.parsedLrc != null,
                        onSelectTab = { activeBottomSheet = it },
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            } else {
                val baseMaxWidth = (viewportWidth - 48.dp).coerceIn(180.dp, 460.dp)
                val maxPortraitArtByHeight = when (customizeConfig.layoutStyle) {
                    PlayerLayoutStyle.FULL_SCREEN_ART -> (viewportHeight - 336.dp).coerceIn(190.dp, 460.dp)
                    PlayerLayoutStyle.CARD -> (viewportHeight - 436.dp).coerceIn(150.dp, 380.dp)
                    else -> (viewportHeight - 404.dp).coerceIn(156.dp, 420.dp)
                }
                val artSize = minOf(baseMaxWidth, maxPortraitArtByHeight)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NowPlayingTopRow(
                        matchingVideoItem = matchingVideoItem,
                        onBack = onBack,
                        onSwitchToVideo = onSwitchToVideo,
                        onOpenCast = onOpenCast,
                        onOpenCustomize = onOpenCustomize,
                        onMoreClick = { onItemMoreClick(item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    if (customizeConfig.layoutStyle == PlayerLayoutStyle.CARD) {
                        LiquidGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(artCornerRadius.coerceAtLeast(16.dp)),
                            elevated = true
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SwipeableAlbumArtwork(
                                    item = item,
                                    artSize = artSize,
                                    cornerRadius = artCornerRadius,
                                    onSwipeNext = onNext,
                                    onSwipePrevious = onPrevious
                                )
                                NowPlayingMetadataRow(
                                    item = item,
                                    isFavorite = isFavorite,
                                    onToggleFavorite = { onToggleFavorite(item) },
                                    onMoreClick = { onItemMoreClick(item) }
                                )
                                NowPlayingStreamStatusBanner(
                                    audioState = audioState,
                                    onRetry = onRetryPlayback
                                )
                                NowPlayingSeekBarSection(
                                    positionMsFlow = positionMsFlow,
                                    fallbackPositionMs = audioState.positionMs,
                                    durationMs = duration,
                                    accentColor = accentColor,
                                    showTimeLabels = customizeConfig.showSeekBarTimeLabels,
                                    onSeekTo = onSeekTo
                                )
                                NowPlayingTransportRow(
                                    audioState = audioState,
                                    playButtonSize = if (viewportHeight < 660.dp) 62.dp else 70.dp,
                                    playButtonStyle = customizeConfig.playButtonStyle,
                                    accentColor = accentColor,
                                    onAccentColor = onAccentColor,
                                    showShuffleRepeat = customizeConfig.showShuffleRepeatButtons,
                                    onToggleShuffle = onToggleShuffle,
                                    onPrevious = onPrevious,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onNext = onNext,
                                    onCycleRepeat = onCycleRepeat
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NowPlayingUtilityChipsRow(
                                audioState = audioState,
                                equalizerEnabled = equalizerState.isEnabled,
                                onOpenEqualizer = { showEqualizer = true },
                                onOpenSpeed = { showSpeedSheet = true },
                                onOpenSleepTimer = { showSleepTimer = true },
                                onAddToPlaylist = { onAddToPlaylist(item) }
                            )
                            NowPlayingBottomTabBar(
                                activeTab = activeBottomSheet,
                                queueCount = audioState.queue.size,
                                hasLyrics = lyricsState.parsedLrc != null,
                                onSelectTab = { activeBottomSheet = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (customizeConfig.layoutStyle == PlayerLayoutStyle.FULL_SCREEN_ART) 12.dp else 24.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            SwipeableAlbumArtwork(
                                item = item,
                                artSize = artSize,
                                cornerRadius = artCornerRadius,
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NowPlayingMetadataRow(
                                item = item,
                                isFavorite = isFavorite,
                                onToggleFavorite = { onToggleFavorite(item) },
                                onMoreClick = { onItemMoreClick(item) }
                            )

                            NowPlayingStreamStatusBanner(
                                audioState = audioState,
                                onRetry = onRetryPlayback
                            )

                            NowPlayingSeekBarSection(
                                positionMsFlow = positionMsFlow,
                                fallbackPositionMs = audioState.positionMs,
                                durationMs = duration,
                                accentColor = accentColor,
                                showTimeLabels = customizeConfig.showSeekBarTimeLabels,
                                onSeekTo = onSeekTo
                            )

                            NowPlayingTransportRow(
                                audioState = audioState,
                                playButtonSize = if (viewportHeight < 660.dp) 66.dp else 74.dp,
                                playButtonStyle = customizeConfig.playButtonStyle,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                showShuffleRepeat = customizeConfig.showShuffleRepeatButtons,
                                onToggleShuffle = onToggleShuffle,
                                onPrevious = onPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onNext = onNext,
                                onCycleRepeat = onCycleRepeat
                            )

                            if (customizeConfig.layoutStyle != PlayerLayoutStyle.MINIMAL) {
                                NowPlayingUtilityChipsRow(
                                    audioState = audioState,
                                    equalizerEnabled = equalizerState.isEnabled,
                                    onOpenEqualizer = { showEqualizer = true },
                                    onOpenSpeed = { showSpeedSheet = true },
                                    onOpenSleepTimer = { showSleepTimer = true },
                                    onAddToPlaylist = { onAddToPlaylist(item) }
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            NowPlayingBottomTabBar(
                                activeTab = activeBottomSheet,
                                queueCount = audioState.queue.size,
                                hasLyrics = lyricsState.parsedLrc != null,
                                onSelectTab = { activeBottomSheet = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    // Utility & Bottom Tab Sheets
    if (showEqualizer) {
        EqualizerBottomSheet(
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
        PlaybackSpeedSheet(
            currentSpeed = audioState.playbackSpeed,
            onSelectSpeed = onSetSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    when (activeBottomSheet) {
        NowPlayingBottomTab.UP_NEXT -> {
            QueueBottomSheet(
                queue = audioState.queue,
                currentIndex = audioState.currentIndex,
                isPlaying = audioState.isPlaying,
                onSelectIndex = { idx ->
                    onSkipToQueueIndex(idx)
                },
                onMoveItem = onMoveQueueItem,
                onRemoveAt = onRemoveQueueItemAt,
                onDismiss = { activeBottomSheet = null }
            )
        }
        NowPlayingBottomTab.LYRICS -> {
            LyricsBottomSheet(
                lyricsState = lyricsState,
                onSeekToLine = { pos ->
                    onSeekTo(pos)
                },
                onPickLrcFile = { lrcPickerLauncher.launch(arrayOf("*/*")) },
                onLinkFolder = { folderPickerLauncher.launch(null) },
                onRescan = onRescanLyrics,
                onAdjustSync = onAdjustLyricSync,
                onResetSync = onResetLyricSync,
                onDismiss = { activeBottomSheet = null }
            )
        }
        NowPlayingBottomTab.DETAILS -> {
            TrackDetailsAndRelatedSheet(
                item = item,
                relatedTracks = relatedTracks,
                onLoadDetails = { onLoadMediaDetails(item) },
                onSelectRelated = { track ->
                    activeBottomSheet = null
                    onSelectRelatedTrack(track)
                },
                onOpenMoreOptions = {
                    activeBottomSheet = null
                    onItemMoreClick(item)
                },
                onDismiss = { activeBottomSheet = null }
            )
        }
        null -> Unit
    }
}

@Composable
private fun NowPlayingTopRow(
    matchingVideoItem: MediaItemModel?,
    onBack: () -> Unit,
    onSwitchToVideo: (MediaItemModel) -> Unit,
    onOpenCast: () -> Unit,
    onOpenCustomize: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    var showOverflowMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiquidGlassIconButton(
            onClick = onBack,
            size = 42.dp,
            modifier = Modifier.testTag("now_playing_back")
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize",
                tint = glass.textPrimary
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(50),
                elevated = false,
                modifier = Modifier.testTag("now_playing_mode_pill")
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(glass.selectedContainer)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Song",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = glass.onSelectedContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    if (matchingVideoItem != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSwitchToVideo(matchingVideoItem) }
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                                .testTag("now_playing_switch_video"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Movie,
                                    contentDescription = null,
                                    tint = glass.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Video",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        LiquidGlassIconButton(
            onClick = onOpenCast,
            size = 42.dp,
            modifier = Modifier.testTag("now_playing_cast")
        ) {
            Icon(
                imageVector = Icons.Rounded.Cast,
                contentDescription = stringResource(R.string.cast_to_tv),
                tint = glass.textPrimary,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Box {
            LiquidGlassIconButton(
                onClick = { showOverflowMenu = true },
                size = 42.dp,
                modifier = Modifier.testTag("now_playing_more_menu")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = glass.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { showOverflowMenu = false },
                containerColor = glass.cardColor
            ) {
                DropdownMenuItem(
                    text = { Text("Customize", color = glass.textPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = glass.textPrimary)
                    },
                    onClick = {
                        showOverflowMenu = false
                        onOpenCustomize()
                    },
                    modifier = Modifier.testTag("now_playing_menu_customize")
                )
                DropdownMenuItem(
                    text = { Text("Track options", color = glass.textPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = glass.textPrimary)
                    },
                    onClick = {
                        showOverflowMenu = false
                        onMoreClick()
                    },
                    modifier = Modifier.testTag("now_playing_menu_track_options")
                )
            }
        }
    }
}

@Composable
private fun SwipeableAlbumArtwork(
    item: MediaItemModel,
    artSize: Dp,
    cornerRadius: Dp,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
) {
    val glass = LocalPixashColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 88.dp.toPx() }
    val offsetX = remember(item.uri) { Animatable(0f) }
    val latestNext by rememberUpdatedState(onSwipeNext)
    val latestPrev by rememberUpdatedState(onSwipePrevious)

    AnimatedContent(
        targetState = item,
        transitionSpec = {
            fadeIn(tween(260)) togetherWith fadeOut(tween(200))
        },
        label = "now_playing_artwork_crossfade"
    ) { targetItem ->
        Box(
            modifier = Modifier
                .size(artSize)
                .pointerInput(targetItem.uri) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val current = offsetX.value
                                when {
                                    current <= -swipeThresholdPx -> {
                                        offsetX.animateTo(-size.width * 0.6f, tween(140))
                                        latestNext()
                                        offsetX.snapTo(0f)
                                    }
                                    current >= swipeThresholdPx -> {
                                        offsetX.animateTo(size.width * 0.6f, tween(140))
                                        latestPrev()
                                        offsetX.snapTo(0f)
                                    }
                                    else -> {
                                        offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                offsetX.snapTo((offsetX.value + dragAmount).coerceIn(-360f, 360f))
                            }
                        }
                    )
                }
                .graphicsLayer {
                    translationX = offsetX.value
                    rotationZ = (offsetX.value / 48f).coerceIn(-6f, 6f)
                    alpha = (1f - (abs(offsetX.value) / 560f)).coerceIn(0.45f, 1f)
                }
                .shadow(
                    elevation = if (glass.isDark) 10.dp else 14.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow
                )
                .clip(RoundedCornerShape(cornerRadius))
                .border(1.dp, glass.dividerColor, RoundedCornerShape(cornerRadius))
                .testTag("now_playing_artwork")
        ) {
            MediaArtworkThumb(
                uri = targetItem.albumArtUri,
                mediaId = targetItem.id,
                isVideo = false,
                contentDescription = targetItem.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = cornerRadius
            )
        }
    }
}

@Composable
private fun NowPlayingMetadataRow(
    item: MediaItemModel,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit
) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        LiquidGlassIconButton(
            onClick = onToggleFavorite,
            size = 42.dp,
            highlighted = isFavorite,
            modifier = Modifier.testTag("now_playing_favorite")
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) glass.onSelectedContainer else glass.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        LiquidGlassIconButton(
            onClick = onMoreClick,
            size = 42.dp,
            modifier = Modifier.testTag("now_playing_track_more")
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Track edit menu",
                tint = glass.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NowPlayingSeekBarSection(
    positionMsFlow: StateFlow<Long>?,
    fallbackPositionMs: Long,
    durationMs: Long,
    accentColor: Color,
    showTimeLabels: Boolean,
    onSeekTo: (Long) -> Unit
) {
    val glass = LocalPixashColors.current
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    val livePosMs = if (positionMsFlow != null) {
        val collected by positionMsFlow.collectAsStateWithLifecycle()
        collected
    } else {
        fallbackPositionMs
    }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderFraction = if (isScrubbing) {
        scrubValue
    } else {
        (livePosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSlider(
            value = sliderFraction,
            onValueChange = {
                isScrubbing = true
                scrubValue = it
            },
            onValueChangeFinished = {
                isScrubbing = false
                onSeekTo((scrubValue * safeDuration).toLong())
            },
            accentColor = accentColor
        )
        if (showTimeLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val displayedPos = if (isScrubbing) (scrubValue * safeDuration).toLong() else livePosMs
                Text(
                    text = formatDuration(displayedPos),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = formatDuration(durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun NowPlayingTransportRow(
    audioState: AudioPlaybackState,
    playButtonSize: Dp,
    playButtonStyle: PlayButtonStyle,
    accentColor: Color,
    onAccentColor: Color,
    showShuffleRepeat: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val glass = LocalPixashColors.current
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "np_play_scale"
    )
    val playShape = when (playButtonStyle) {
        PlayButtonStyle.CIRCLE -> CircleShape
        PlayButtonStyle.ROUNDED_SQUARE -> RoundedCornerShape(18.dp)
        PlayButtonStyle.PILL -> RoundedCornerShape(50)
    }
    val playWidth = if (playButtonStyle == PlayButtonStyle.PILL) playButtonSize * 1.42f else playButtonSize
    val playHeight = if (playButtonStyle == PlayButtonStyle.PILL) playButtonSize * 0.86f else playButtonSize

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (showShuffleRepeat) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showShuffleRepeat) {
            LiquidGlassIconButton(
                onClick = onToggleShuffle,
                size = 44.dp,
                highlighted = audioState.shuffleEnabled,
                modifier = Modifier.testTag("now_playing_shuffle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.shuffle),
                    tint = if (audioState.shuffleEnabled) glass.onSelectedContainer else glass.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LiquidGlassIconButton(
            onClick = onPrevious,
            size = 52.dp,
            modifier = Modifier.testTag("now_playing_previous")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = glass.textPrimary,
                modifier = Modifier.size(28.dp)
            )
        }

        Box(
            modifier = Modifier
                .width(playWidth)
                .height(playHeight)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .shadow(
                    elevation = 10.dp,
                    shape = playShape,
                    ambientColor = glass.glassShadow,
                    spotColor = glass.glassShadow
                )
                .clip(playShape)
                .background(accentColor)
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onTogglePlayPause
                )
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center
        ) {
            if (audioState.isBuffering && !audioState.isPlaying) {
                CircularProgressIndicator(
                    color = onAccentColor,
                    strokeWidth = 2.6.dp,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Icon(
                    imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (audioState.isPlaying) "Pause" else "Play",
                    tint = onAccentColor,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        LiquidGlassIconButton(
            onClick = onNext,
            size = 52.dp,
            modifier = Modifier.testTag("now_playing_next")
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = glass.textPrimary,
                modifier = Modifier.size(28.dp)
            )
        }

        if (showShuffleRepeat) {
            val repeatActive = audioState.repeatMode != Player.REPEAT_MODE_OFF
            LiquidGlassIconButton(
                onClick = onCycleRepeat,
                size = 44.dp,
                highlighted = repeatActive,
                modifier = Modifier.testTag("now_playing_repeat")
            ) {
                Icon(
                    imageVector = if (audioState.repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = stringResource(R.string.repeat),
                    tint = if (repeatActive) glass.onSelectedContainer else glass.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingStreamStatusBanner(
    audioState: AudioPlaybackState,
    onRetry: () -> Unit
) {
    val glass = LocalPixashColors.current
    val err = audioState.errorMessage
    val buf = audioState.telegramBufferState
    when {
        !err.isNullOrBlank() -> {
            LiquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("now_playing_error_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassPill(
                        selected = true,
                        onClick = onRetry,
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("now_playing_retry_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = glass.onSelectedContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.onSelectedContainer
                            )
                        }
                    }
                }
            }
        }
        audioState.isBuffering || (buf?.isBuffering == true) -> {
            val baseLabel = if (buf != null && !buf.isLocalPlayback && buf.totalBytes > 0L) {
                val pct = (buf.progress * 100f).toInt().coerceIn(0, 100)
                "Buffering $pct% • ${formatFileSize(buf.downloadedBytes)} / ${formatFileSize(buf.totalBytes)}"
            } else {
                "Buffering stream…"
            }
            val label = if (buf?.isLowStorageWarning == true && !buf.isLocalPlayback) {
                "$baseLabel • Low storage (100 MB cap)"
            } else {
                baseLabel
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    color = glass.folderTintIcon,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NowPlayingUtilityChipsRow(
    audioState: AudioPlaybackState,
    equalizerEnabled: Boolean,
    onOpenEqualizer: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val sleepLabel = when {
        audioState.sleepTimerOption == SleepTimerOption.END_OF_TRACK -> "Track end"
        audioState.sleepRemainingSeconds > 0 -> {
            val m = audioState.sleepRemainingSeconds / 60
            val s = audioState.sleepRemainingSeconds % 60
            String.format("%d:%02d", m, s)
        }
        else -> "Sleep"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompactGlassChip(
            icon = Icons.Rounded.Equalizer,
            label = "EQ",
            active = equalizerEnabled,
            onClick = onOpenEqualizer,
            testTag = "now_playing_equalizer"
        )
        CompactGlassChip(
            icon = Icons.Rounded.Speed,
            label = "${audioState.playbackSpeed}x",
            active = audioState.playbackSpeed != 1.0f,
            onClick = onOpenSpeed,
            testTag = "now_playing_speed"
        )
        CompactGlassChip(
            icon = Icons.Rounded.Bedtime,
            label = sleepLabel,
            active = audioState.sleepTimerOption != SleepTimerOption.OFF,
            onClick = onOpenSleepTimer,
            testTag = "now_playing_sleep_timer"
        )
        CompactGlassChip(
            icon = Icons.Rounded.PlaylistAdd,
            label = "Playlist",
            active = false,
            onClick = onAddToPlaylist,
            testTag = "now_playing_add_playlist"
        )
    }
}

@Composable
private fun CompactGlassChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalPixashColors.current
    LiquidGlassPill(
        selected = active,
        onClick = onClick,
        modifier = Modifier
            .height(34.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) glass.onSelectedContainer else glass.textPrimary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) glass.onSelectedContainer else glass.textPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun NowPlayingBottomTabBar(
    activeTab: NowPlayingBottomTab?,
    queueCount: Int,
    hasLyrics: Boolean,
    onSelectTab: (NowPlayingBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        opaque = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomSheetTabButton(
                label = if (queueCount > 0) "Up next ($queueCount)" else "Up next",
                icon = Icons.Rounded.QueueMusic,
                selected = activeTab == NowPlayingBottomTab.UP_NEXT,
                onClick = { onSelectTab(NowPlayingBottomTab.UP_NEXT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("now_playing_tab_up_next")
            )
            BottomSheetTabButton(
                label = "Lyrics",
                icon = Icons.Rounded.Lyrics,
                selected = activeTab == NowPlayingBottomTab.LYRICS,
                accentDot = hasLyrics,
                onClick = { onSelectTab(NowPlayingBottomTab.LYRICS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("now_playing_tab_lyrics")
            )
            BottomSheetTabButton(
                label = "Details",
                icon = Icons.Rounded.Info,
                selected = activeTab == NowPlayingBottomTab.DETAILS,
                onClick = { onSelectTab(NowPlayingBottomTab.DETAILS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("now_playing_tab_details")
            )
        }
    }
}

@Composable
private fun BottomSheetTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentDot: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalPixashColors.current
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) glass.selectedContainer else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    selected -> glass.onSelectedContainer
                    accentDot -> glass.folderTintIcon
                    else -> glass.textPrimary
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqualizerBottomSheet(
    state: EqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.equalizer),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = state.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = glass.accentGlow)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.equalizer_presets),
                style = MaterialTheme.typography.labelLarge,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(
                    items = state.presets,
                    key = { idx, name -> "${idx}_$name" },
                    contentType = { _, _ -> "eq_preset_pill" }
                ) { index, name ->
                    val selected = index == state.selectedPresetIndex
                    LiquidGlassPill(
                        selected = selected,
                        onClick = { onSelectPreset(index) },
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            state.bandLevelsMb.forEachIndexed { idx, level ->
                val freq = state.bandCenterFreqHz.getOrElse(idx) { 1000 }
                val freqLabel = if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = freqLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary,
                        modifier = Modifier.width(58.dp)
                    )
                    LiquidGlassSlider(
                        value = level.toFloat(),
                        onValueChange = { onBandChange(idx, it.toInt()) },
                        valueRange = state.minBandLevelMb.toFloat()..state.maxBandLevelMb.toFloat(),
                        enabled = state.isEnabled,
                        accentColor = glass.accentGlow,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${level / 100}dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.accentGlow,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(42.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.bass_boost),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(state.bassBoostStrength / 10)}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.secondaryAccentGlow
                )
            }
            LiquidGlassSlider(
                value = state.bassBoostStrength.toFloat(),
                onValueChange = { onBassBoostChange(it.toInt()) },
                valueRange = 0f..1000f,
                enabled = state.isEnabled,
                accentColor = glass.secondaryAccentGlow
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.audio_virtualizer),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(state.virtualizerStrength / 10)}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.accentGlow
                )
            }
            LiquidGlassSlider(
                value = state.virtualizerStrength.toFloat(),
                onValueChange = { onVirtualizerChange(it.toInt()) },
                valueRange = 0f..1000f,
                enabled = state.isEnabled,
                accentColor = glass.accentGlow
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.audio_loudness_enhancer),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "+${state.loudnessGainMb / 100}dB",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.auroraViolet
                )
            }
            LiquidGlassSlider(
                value = state.loudnessGainMb.toFloat(),
                onValueChange = { onLoudnessChange(it.toInt()) },
                valueRange = 0f..1500f,
                enabled = state.isEnabled,
                accentColor = glass.auroraViolet
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text(
                text = stringResource(R.string.playback_speed),
                style = MaterialTheme.typography.headlineSmall,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(
                    items = speeds,
                    key = { _, speed -> speed },
                    contentType = { _, _ -> "speed_pill" }
                ) { _, speed ->
                    val selected = abs(speed - currentSpeed) < 0.05f
                    LiquidGlassPill(
                        selected = selected,
                        onClick = {
                            onSelectSpeed(speed)
                            onDismiss()
                        },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(
                            text = "${speed}x",
                            color = if (selected) glass.onSelectedContainer else glass.textPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueBottomSheet(
    queue: List<MediaItemModel>,
    currentIndex: Int,
    isPlaying: Boolean,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 64.dp.toPx() }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }

    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.queue_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = glass.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${queue.size} tracks • Drag handle to reorder",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Queue is empty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 380.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { idx, track -> "${track.uri}_$idx" },
                        contentType = { _, _ -> "queue_track_row" }
                    ) { index, track ->
                        val active = index == currentIndex
                        val isDraggingThis = draggingIndex == index
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isDraggingThis -> glass.accentGlow.copy(alpha = 0.22f)
                                        active -> Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.36f)
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable { onSelectIndex(index) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder",
                                tint = if (isDraggingThis) glass.accentGlow else glass.textSecondary,
                                modifier = Modifier
                                    .size(28.dp)
                                    .padding(4.dp)
                                    .pointerInput(queue.size, index) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingIndex = index
                                                dragAccumulatedPx = 0f
                                            },
                                            onDragEnd = {
                                                draggingIndex = -1
                                                dragAccumulatedPx = 0f
                                            },
                                            onDragCancel = {
                                                draggingIndex = -1
                                                dragAccumulatedPx = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumulatedPx += dragAmount.y
                                                val steps = (dragAccumulatedPx / rowHeightPx).toInt()
                                                if (steps != 0 && draggingIndex in queue.indices) {
                                                    val target = (draggingIndex + steps).coerceIn(0, queue.lastIndex)
                                                    if (target != draggingIndex) {
                                                        onMoveItem(draggingIndex, target)
                                                        draggingIndex = target
                                                        dragAccumulatedPx -= steps * rowHeightPx
                                                    }
                                                }
                                            }
                                        )
                                    }
                            )

                            Spacer(Modifier.width(8.dp))

                            if (active) {
                                AudioWaveformIndicator(isPlaying = isPlaying)
                                Spacer(Modifier.width(8.dp))
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (active) glass.accentGlow else glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} • ${formatDuration(track.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (!active && queue.size > 1) {
                                IconButton(
                                    onClick = { onRemoveAt(index) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove from queue",
                                        tint = glass.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsBottomSheet(
    lyricsState: LyricsUiState,
    onSeekToLine: (Long) -> Unit,
    onPickLrcFile: () -> Unit,
    onLinkFolder: () -> Unit,
    onRescan: () -> Unit,
    onAdjustSync: (Long) -> Unit,
    onResetSync: () -> Unit,
    onDismiss: () -> Unit
) {
    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        SynchronizedLyricsPanel(
            lyricsState = lyricsState,
            onSeekToLine = onSeekToLine,
            onPickLrcFile = onPickLrcFile,
            onLinkFolder = onLinkFolder,
            onRescan = onRescan,
            onAdjustSync = onAdjustSync,
            onResetSync = onResetSync,
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackDetailsAndRelatedSheet(
    item: MediaItemModel,
    relatedTracks: List<MediaItemModel>,
    onLoadDetails: suspend () -> MediaDetailsInfo?,
    onSelectRelated: (MediaItemModel) -> Unit,
    onOpenMoreOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalPixashColors.current
    var details by remember(item.uri) { mutableStateOf<MediaDetailsInfo?>(null) }

    LaunchedEffect(item.uri) {
        details = onLoadDetails()
    }

    LiquidGlassBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 500.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header", contentType = "details_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Track Details",
                            style = MaterialTheme.typography.headlineSmall,
                            color = glass.textPrimary
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LiquidGlassPill(
                        selected = true,
                        onClick = onOpenMoreOptions,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "Edit Menu",
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.onSelectedContainer,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }

            item(key = "metadata_card", contentType = "details_metadata_card") {
                LiquidGlassSurface(shape = RoundedCornerShape(18.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val d = details
                        DetailSpecRow("Format", d?.format ?: item.formatLabel)
                        DetailSpecRow("Codec", d?.audioCodec?.takeIf { it.isNotBlank() } ?: item.mimeType)
                        if ((d?.bitrateKbps ?: 0) > 0) {
                            DetailSpecRow("Bitrate", "${d!!.bitrateKbps} kbps")
                        }
                        if ((d?.sampleRateHz ?: 0) > 0) {
                            DetailSpecRow("Sample Rate", "${d!!.sampleRateHz} Hz")
                        }
                        if ((d?.audioChannels ?: 0) > 0) {
                            DetailSpecRow("Channels", if (d!!.audioChannels == 1) "Mono" else "${d.audioChannels} ch")
                        }
                        DetailSpecRow("Size", formatFileSize(d?.sizeBytes ?: item.sizeBytes))
                        DetailSpecRow("Duration", formatDuration(d?.durationMs ?: item.durationMs))
                        if (item.album.isNotBlank()) {
                            DetailSpecRow("Album", item.album)
                        }
                        if (item.folderName.isNotBlank()) {
                            DetailSpecRow("Folder", item.folderName)
                        }
                    }
                }
            }

            if (relatedTracks.isNotEmpty()) {
                item(key = "related_header", contentType = "related_header") {
                    HorizontalDivider(color = glass.glassBorderEdge.copy(alpha = 0.35f))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Related Tracks",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary
                    )
                }

                items(
                    items = relatedTracks,
                    key = { "rel_${it.uri}" },
                    contentType = { "related_track_row" }
                ) { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectRelated(track) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaArtworkThumb(
                            uri = track.albumArtUri,
                            mediaId = track.id,
                            isVideo = false,
                            contentDescription = track.title,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatDuration(track.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                    }
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DetailSpecRow(label: String, value: String) {
    val glass = LocalPixashColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End
        )
    }
}
