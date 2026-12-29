package com.example.ui.viewmodel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.TextureView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import com.example.data.local.DamagedVideoRangeEntity
import com.example.data.local.PlaybackHistoryEntity
import com.example.data.local.TmdbCacheEntity
import com.example.data.local.TrackMetadataEntity
import com.example.data.local.VideoMetadataEntity
import com.example.data.local.VideoPreferencesEntity
import com.example.data.model.AspectRatioMode
import com.example.data.model.DamagedVideoAction
import com.example.data.model.MediaItemModel
import com.example.data.model.SubtitleCue
import com.example.data.model.SubtitleSizeOption
import com.example.data.model.SubtitleStyleConfig
import com.example.data.model.TrackOption
import com.example.data.model.VideoBookmark
import com.example.data.model.VideoChapter
import com.example.data.model.VideoClassificationThresholds
import com.example.data.model.VideoDecoderMode
import com.example.data.model.VideoEffectsConfig
import com.example.data.model.VideoFilterPreset
import com.example.data.model.VideoMiniPlayerStyle
import com.example.data.model.VideoPlayerControlsMode
import com.example.data.model.VideoRepeatMode
import com.example.data.model.VideoStartMode
import com.example.data.model.VideoTitleDisplayMode
import com.example.data.model.VolumeBoostOption
import com.example.data.model.formatHoldSpeedLabel
import com.example.data.model.normalizeHoldSpeedStep
import com.example.data.video.VideoCollectionsBuilder
import com.example.data.network.LocalStreamProxyServer
import com.example.data.network.StreamType
import com.example.data.network.classifyStreamType
import com.example.data.repository.MediaDetailsInfo
import com.example.data.repository.MediaEditHelper
import com.example.data.repository.MediaReadStatus
import com.example.data.repository.MediaRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.subtitle.OnlineSubtitleResult
import com.example.data.subtitle.SubtitleParser
import com.example.data.subtitle.SubtitleSearchRepository
import com.example.playback.CompatVlcPlayerController
import com.example.playback.PixashMedia3VideoEffect
import com.example.playback.PixashVideoSessionBridge
import com.example.playback.PlaybackContentionGuard
import com.example.playback.SleepTimerOption
import com.example.playback.VideoAudioDspProcessor
import com.example.playback.VideoAudioEffectsState
import com.example.playback.VideoBackgroundService
import com.example.playback.VideoQueueManager
import com.example.playback.VideoSessionEffectsController
import com.example.util.ChapterParser
import com.example.util.CrashLogManager
import com.example.util.VideoEffectsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.media3.ui.PlayerView
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.lang.ref.WeakReference
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class OrientationMode(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
}

enum class VideoRecoveryAction {
    RETRY_SAME_DECODER,
    SWITCH_TO_SOFTWARE,
    SHOW_ERROR_UI
}

enum class PlaybackErrorCategory {
    MISSING_OR_NO_ACCESS,
    IO_TRANSIENT,
    DECODER_OR_FORMAT
}

val IO_RETRY_DELAYS_MS: LongArray = longArrayOf(500L, 1000L, 2000L)

fun nextIoRetryDelayMs(attemptIndex: Int): Long? =
    if (attemptIndex in IO_RETRY_DELAYS_MS.indices) IO_RETRY_DELAYS_MS[attemptIndex] else null

fun classifyPlaybackError(errorCode: Int, throwable: Throwable?): PlaybackErrorCategory {
    if (errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
        errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION
    ) {
        return PlaybackErrorCategory.MISSING_OR_NO_ACCESS
    }
    var cur: Throwable? = throwable
    var depth = 0
    val seen = HashSet<Throwable>()
    var sawIoException = false
    while (cur != null && depth < 6 && seen.add(cur)) {
        when (cur) {
            is FileNotFoundException, is SecurityException -> return PlaybackErrorCategory.MISSING_OR_NO_ACCESS
            is IOException -> sawIoException = true
        }
        val msg = cur.message.orEmpty()
        if (msg.contains("ENOENT", ignoreCase = true) ||
            msg.contains("EACCES", ignoreCase = true) ||
            msg.contains("Permission denied", ignoreCase = true)
        ) {
            return PlaybackErrorCategory.MISSING_OR_NO_ACCESS
        }
        cur = cur.cause
        depth++
    }
    if (errorCode in 2000..2999 || sawIoException) {
        return PlaybackErrorCategory.IO_TRANSIENT
    }
    return PlaybackErrorCategory.DECODER_OR_FORMAT
}

enum class SmartRetryAction {
    REPREPARE_AT_POSITION,
    SWITCH_TO_COMPAT_ENGINE
}

data class SmartRetryPlan(
    val action: SmartRetryAction,
    val targetPositionMs: Long,
    val delayMs: Long,
    val description: String,
    val enableTolerantExtractors: Boolean = false,
    val markSeekBroken: Boolean = false
)

fun clampSeekTargetMs(targetMs: Long, durationMs: Long): Long {
    if (targetMs == C.TIME_UNSET || targetMs <= 0L) return 0L
    return if (durationMs > 0L && durationMs != C.TIME_UNSET) {
        targetMs.coerceIn(0L, durationMs)
    } else {
        targetMs.coerceAtLeast(0L)
    }
}

fun shouldFallbackToCompatAfterSeek(
    targetMs: Long,
    actualPosMs: Long,
    durationMs: Long,
    isReadyOrPlaying: Boolean,
    isEnded: Boolean,
    hasError: Boolean
): Boolean {
    if (hasError || isEnded || !isReadyOrPlaying) return false
    if (targetMs <= 3_000L) return false
    if (durationMs > 0L && durationMs != C.TIME_UNSET && targetMs >= durationMs - 3_000L) return false
    return abs(actualPosMs - targetMs) > 10_000L
}

fun buildVideoExtractorsFactory(useTolerantExtractors: Boolean): DefaultExtractorsFactory {
    val factory = DefaultExtractorsFactory()
    if (useTolerantExtractors) {
        factory
            .setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
    }
    return factory
}

fun isContainerOrParseError(errorCode: Int, throwable: Throwable?): Boolean {
    if (errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
        errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
        errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
        errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
        errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
    ) {
        return true
    }
    var cur: Throwable? = throwable
    var depth = 0
    val seen = HashSet<Throwable>()
    while (cur != null && depth < 6 && seen.add(cur)) {
        val cls = cur::class.java.simpleName
        val msg = cur.message.orEmpty()
        if (cls.contains("UnexpectedLoaderException") ||
            cls.contains("ParserException") ||
            cls.contains("UnrecognizedInputFormatException") ||
            msg.contains("No valid varint length mask", ignoreCase = true)
        ) {
            return true
        }
        cur = cur.cause
        depth++
    }
    return false
}

fun isAudioDecoderFailure(errorCode: Int, throwable: Throwable?): Boolean {
    if (errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
        errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED
    ) {
        return true
    }
    if (errorCode != PlaybackException.ERROR_CODE_DECODING_FAILED &&
        errorCode != PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED &&
        errorCode != PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
    ) {
        return false
    }
    var cur: Throwable? = throwable
    var depth = 0
    val seen = HashSet<Throwable>()
    while (cur != null && depth < 6 && seen.add(cur)) {
        val cls = cur::class.java.name
        val msg = cur.message.orEmpty()
        if (cls.contains("Audio", ignoreCase = true) ||
            msg.contains("MediaCodecAudioRenderer", ignoreCase = true) ||
            msg.contains("audio/", ignoreCase = true) ||
            msg.contains("mp4a", ignoreCase = true) ||
            msg.contains("aac", ignoreCase = true) ||
            msg.contains("ac3", ignoreCase = true) ||
            msg.contains("eac3", ignoreCase = true) ||
            msg.contains("dts", ignoreCase = true)
        ) {
            return true
        }
        cur = cur.cause
        depth++
    }
    return false
}

val DAMAGED_FORWARD_SKIP_OFFSETS_MS: LongArray = longArrayOf(2_000L, 5_000L, 10_000L, 30_000L, 60_000L)

fun findNextSafePosition(
    posMs: Long,
    ranges: List<DamagedVideoRangeEntity>,
    durationMs: Long = 0L
): Long? {
    if (ranges.isEmpty()) return null
    val safePos = posMs.coerceAtLeast(0L)
    val sorted = ranges.sortedBy { it.startMs }
    var candidate = safePos
    var jumped = false
    for (range in sorted) {
        val windowStart = (range.startMs - 500L).coerceAtLeast(0L)
        val windowEnd = (range.endMs - 200L).coerceAtLeast(range.startMs)
        if (candidate in windowStart..windowEnd) {
            val skipEnd = range.endMs.coerceAtLeast(candidate + 500L)
            candidate = if (durationMs > 0L && durationMs != C.TIME_UNSET) {
                skipEnd.coerceAtMost((durationMs - 500L).coerceAtLeast(candidate))
            } else {
                skipEnd
            }
            jumped = true
        }
    }
    return if (jumped && candidate > safePos) candidate else null
}

fun computeSmartRetryPlan(
    attemptNumber: Int,
    currentPositionMs: Long,
    errorCode: Int,
    isParseError: Boolean,
    justResumedOrSeeked: Boolean = false,
    alreadyTriedFromStart: Boolean = false,
    usingTolerantExtractors: Boolean = false,
    damagedVideoAction: DamagedVideoAction = DamagedVideoAction.SKIP_AUTO,
    damagedAnchorMs: Long = currentPositionMs,
    durationMs: Long = 0L
): SmartRetryPlan {
    val anchor = damagedAnchorMs.coerceAtLeast(0L)
    if (errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        damagedVideoAction == DamagedVideoAction.USE_COMPAT_ENGINE
    ) {
        val vlcTarget = clampSeekTargetMs(anchor, durationMs)
        return SmartRetryPlan(
            action = SmartRetryAction.SWITCH_TO_COMPAT_ENGINE,
            targetPositionMs = vlcTarget,
            delayMs = 200L,
            description = "Switched to compatibility engine (libVLC) at ${formatSeekTimestamp(vlcTarget)}"
        )
    }

    val idx = attemptNumber - 1
    if (idx in DAMAGED_FORWARD_SKIP_OFFSETS_MS.indices) {
        val offsetMs = DAMAGED_FORWARD_SKIP_OFFSETS_MS[idx]
        val rawTarget = maxOf(anchor + offsetMs, currentPositionMs.coerceAtLeast(0L) + 1_000L)
        if (durationMs > 0L && durationMs != C.TIME_UNSET && rawTarget >= durationMs - 1_000L) {
            val vlcTarget = clampSeekTargetMs(anchor + 1_000L, durationMs)
            return SmartRetryPlan(
                action = SmartRetryAction.SWITCH_TO_COMPAT_ENGINE,
                targetPositionMs = vlcTarget,
                delayMs = 250L,
                description = "Forward skip #$attemptNumber (+${offsetMs / 1000L}s) neared end; switched to libVLC at ${formatSeekTimestamp(vlcTarget)}"
            )
        }
        val target = clampSeekTargetMs(rawTarget, durationMs)
        return SmartRetryPlan(
            action = SmartRetryAction.REPREPARE_AT_POSITION,
            targetPositionMs = target,
            delayMs = if (attemptNumber == 1) 180L else 280L,
            description = "Forward skip #$attemptNumber: re-prepared at ${formatSeekTimestamp(target)} (+${offsetMs / 1000L}s from ${formatSeekTimestamp(anchor)})",
            enableTolerantExtractors = false,
            markSeekBroken = false
        )
    }

    val vlcTarget = clampSeekTargetMs(anchor, durationMs)
    return SmartRetryPlan(
        action = SmartRetryAction.SWITCH_TO_COMPAT_ENGINE,
        targetPositionMs = vlcTarget,
        delayMs = 250L,
        description = "Retry #$attemptNumber: ExoPlayer forward skips exhausted; switched to libVLC at ${formatSeekTimestamp(vlcTarget)}"
    )
}

fun <T> nextUntriedAudioTrack(
    tracks: List<T>,
    isSelected: (T) -> Boolean,
    trackKey: (T) -> String,
    triedKeys: Set<String>
): T? = tracks.firstOrNull { !isSelected(it) && trackKey(it) !in triedKeys }

fun isLocalMediaUri(rawUri: String): Boolean {
    val trimmed = rawUri.trim()
    if (trimmed.isEmpty()) return false
    val lower = trimmed.lowercase(Locale.US)
    return lower.startsWith("content://") ||
        lower.startsWith("file://") ||
        (!trimmed.contains("://") && trimmed.startsWith("/"))
}

fun resolvePreferredLocalUri(item: MediaItemModel): String {
    val uri = item.uri.trim()
    if (uri.startsWith("content://", ignoreCase = true) || uri.startsWith("file://", ignoreCase = true)) {
        return uri
    }
    if (item.filePath.startsWith("/")) {
        return item.filePath
    }
    return uri
}

data class VideoLoadControlConfig(
    val minBufferMs: Int = 15_000,
    val maxBufferMs: Int = 50_000,
    val bufferForPlaybackMs: Int = 2_500,
    val bufferForPlaybackAfterRebufferMs: Int = 5_000,
    val targetBufferBytes: Int = 32 * 1024 * 1024,
    val prioritizeTimeOverSizeThresholds: Boolean = true
)

fun computeVideoLoadControlConfig(
    width: Int,
    height: Int,
    bitrateKbps: Int
): VideoLoadControlConfig {
    val maxDim = maxOf(width, height)
    val minDim = minOf(width, height)
    val targetBytes = when {
        maxDim >= 3840 || minDim >= 2160 || bitrateKbps >= 18_000 -> 64 * 1024 * 1024
        maxDim >= 1920 || minDim >= 1080 || bitrateKbps >= 8_000 -> 48 * 1024 * 1024
        else -> 32 * 1024 * 1024
    }
    return VideoLoadControlConfig(
        minBufferMs = 15_000,
        maxBufferMs = 50_000,
        bufferForPlaybackMs = 2_500,
        bufferForPlaybackAfterRebufferMs = 5_000,
        targetBufferBytes = targetBytes,
        prioritizeTimeOverSizeThresholds = true
    )
}

fun decideVideoRecoveryAction(
    retryStage: Int,
    currentDecoderMode: VideoDecoderMode
): VideoRecoveryAction = when {
    retryStage <= 0 -> VideoRecoveryAction.RETRY_SAME_DECODER
    retryStage == 1 && currentDecoderMode != VideoDecoderMode.SOFTWARE -> VideoRecoveryAction.SWITCH_TO_SOFTWARE
    else -> VideoRecoveryAction.SHOW_ERROR_UI
}

fun <T> prioritizeDecoderInfos(
    all: List<T>,
    decoderMode: VideoDecoderMode,
    isSoftwareCodec: (T) -> Boolean
): List<T> {
    if (all.size <= 1) return all
    val (preferred, fallback) = when (decoderMode) {
        VideoDecoderMode.SOFTWARE -> all.partition(isSoftwareCodec)
        VideoDecoderMode.HARDWARE -> all.partition { !isSoftwareCodec(it) }
    }
    return if (preferred.isEmpty()) all else preferred + fallback
}

data class SwipeSeekPreview(
    val targetPositionMs: Long,
    val deltaMs: Long
)

fun calculateSwipeSeekTarget(
    startPosMs: Long,
    durationMs: Long,
    dragDxPx: Float,
    containerWidthPx: Float,
    fullSwipeSeekMs: Long = 90_000L
): SwipeSeekPreview {
    val safeStart = startPosMs.coerceAtLeast(0L)
    val validDuration = if (durationMs > 0L && durationMs != C.TIME_UNSET) durationMs else 0L
    val safeWidth = containerWidthPx.coerceAtLeast(1f)
    val rawDeltaMs = ((dragDxPx / safeWidth) * fullSwipeSeekMs).roundToLong()
    val unclampedTarget = safeStart + rawDeltaMs
    val targetMs = clampSeekTargetMs(unclampedTarget, validDuration)
    return SwipeSeekPreview(
        targetPositionMs = targetMs,
        deltaMs = targetMs - safeStart
    )
}

fun formatSeekTimestamp(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatSeekOverlayText(targetMs: Long, deltaMs: Long): String {
    val sign = if (deltaMs >= 0L) "+" else "-"
    return "${formatSeekTimestamp(targetMs)} [$sign${formatSeekTimestamp(abs(deltaMs))}]"
}

fun parseJumpTimestampToMs(rawInput: String, maxDurationMs: Long = Long.MAX_VALUE): Long? {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return null
    val parts = trimmed.split(":")
    if (parts.any { it.isEmpty() || !it.all(Char::isDigit) }) return null

    val totalSeconds = when (parts.size) {
        1 -> parts[0].toLongOrNull() ?: return null
        2 -> {
            val mins = parts[0].toLongOrNull() ?: return null
            val secs = parts[1].toLongOrNull() ?: return null
            if (secs >= 60L) return null
            mins * 60L + secs
        }
        3 -> {
            val hrs = parts[0].toLongOrNull() ?: return null
            val mins = parts[1].toLongOrNull() ?: return null
            val secs = parts[2].toLongOrNull() ?: return null
            if (mins >= 60L || secs >= 60L) return null
            hrs * 3600L + mins * 60L + secs
        }
        else -> return null
    }

    val ms = totalSeconds * 1000L
    return if (maxDurationMs > 0L && maxDurationMs != Long.MAX_VALUE) {
        ms.coerceIn(0L, maxDurationMs)
    } else {
        ms.coerceAtLeast(0L)
    }
}

@Immutable
data class VideoPlayerUiState(
    val mediaItem: MediaItemModel? = null,
    val playlist: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = 0,
    val hasPreviousVideo: Boolean = false,
    val hasNextVideo: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val videoWidth: Int = 16,
    val videoHeight: Int = 9,
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val isLocked: Boolean = false,
    val isInPipMode: Boolean = false,
    val resumedFromMs: Long = 0L,
    val showResumeBanner: Boolean = false,
    val audioTracks: List<TrackOption> = emptyList(),
    val embeddedSubtitleTracks: List<TrackOption> = emptyList(),
    val externalSubtitlesEnabled: Boolean = false,
    val externalSubtitleName: String? = null,
    val externalSubtitleCues: List<SubtitleCue> = emptyList(),
    val activeSubtitleText: String? = null,
    val subtitleDelayMs: Long = 0L,
    val subtitleSize: SubtitleSizeOption = SubtitleSizeOption.MEDIUM,
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
    val isSearchingSubtitles: Boolean = false,
    val isDownloadingSubtitle: Boolean = false,
    val onlineSubtitleResults: List<OnlineSubtitleResult> = emptyList(),
    val onlineSubtitleError: String? = null,
    val audioEffects: VideoAudioEffectsState = VideoAudioEffectsState(),
    val videoEffects: VideoEffectsConfig = VideoEffectsConfig(),
    val repeatMode: VideoRepeatMode = VideoRepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val stopAfterThisVideo: Boolean = false,
    val abRepeatAMs: Long? = null,
    val abRepeatBMs: Long? = null,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSeconds: Int = 0,
    val sleepTotalMinutes: Int = 0,
    val volumePercent: Int = 100,
    val isNightModeEnabled: Boolean = false,
    val nightDimAlpha: Float = 0.45f,
    val backgroundAudioOnly: Boolean = false,
    val autoPipEnabled: Boolean = true,
    val decoderMode: VideoDecoderMode = VideoDecoderMode.HARDWARE,
    val detectedFrameDurationMs: Long = 33L,
    val chapters: List<VideoChapter> = emptyList(),
    val bookmarks: List<VideoBookmark> = emptyList(),
    val seekStepSeconds: Int = 10,
    val autoPlayNextEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureDoubleTapEnabled: Boolean = true,
    val gesturePinchZoomEnabled: Boolean = true,
    val volumeBoostOption: VolumeBoostOption = VolumeBoostOption.OFF,
    val damagedVideoAction: DamagedVideoAction = DamagedVideoAction.SKIP_AUTO,
    val defaultAudioLanguage: String = "auto",
    val defaultSubtitleLanguage: String = "auto",
    val isMuted: Boolean = false,
    val liveMediaDetails: MediaDetailsInfo? = null,
    val statusBannerText: String? = null,
    val isRecoveringPlayback: Boolean = false,
    val recoveryAttempt: Int = 0,
    val isUsingCompatibilityEngine: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
    val errorDetails: String? = null,
    val isMissingOrUnreadableError: Boolean = false,
    val playerControlsMode: VideoPlayerControlsMode = VideoPlayerControlsMode.MINIMAL,
    val applyEffectsGlobally: Boolean = false,
    val thermalEffectsDisabled: Boolean = false,
    val thermalDisableReason: String? = null,
    val isHoldSpeedActive: Boolean = false,
    val holdSpeedCurrent: Float = 2.0f,
    val gestureHoldSpeedEnabled: Boolean = true,
    val defaultHoldSpeedValue: Float = 2.0f,
    val gestureHoldSlideSpeedEnabled: Boolean = true,
    val holdMuteAbove4x: Boolean = true,
    val audioTrackSummary: String = "",
    val subtitleTrackSummary: String = "",
    val decoderDetailLabel: String = "HW",
    val activeAspectRatioLabel: String = "",
    val queuePositionLabel: String = "",
    val videoStartMode: VideoStartMode = VideoStartMode.PORTRAIT,
    val backMinimizesToMiniPlayer: Boolean = true,
    val videoMiniPlayerStyle: VideoMiniPlayerStyle = VideoMiniPlayerStyle.FLOATING,
    val playVideoAudioInBackground: Boolean = false,
    val floatingMiniAlignEnd: Boolean = true,
    val floatingMiniAlignBottom: Boolean = true,
    val floatingMiniWidthFraction: Float = 0.45f,
    val isFullscreen: Boolean = false,
    val isMiniPlayerActive: Boolean = false,
    val hasRenderedFirstFrame: Boolean = false,
    val videoSurfaceError: String? = null,
    val upNextVideos: List<UpNextVideoItem> = emptyList(),
    val isPrivateItem: Boolean = false,
    val privateItemId: String? = null
)

enum class VideoBackgroundDecision {
    NONE,
    SWITCH_TO_AUDIO_ONLY_BACKGROUND,
    PAUSE_PLAYBACK
}

fun decideVideoBackgroundAction(
    isEnteringSystemPip: Boolean,
    isPlaying: Boolean,
    backgroundAudioOnly: Boolean,
    playVideoAudioInBackground: Boolean
): VideoBackgroundDecision {
    if (isEnteringSystemPip || backgroundAudioOnly || !isPlaying) {
        return VideoBackgroundDecision.NONE
    }
    return if (playVideoAudioInBackground) {
        VideoBackgroundDecision.SWITCH_TO_AUDIO_ONLY_BACKGROUND
    } else {
        VideoBackgroundDecision.PAUSE_PLAYBACK
    }
}

enum class SystemPipExitAction {
    EXPANDED_TO_APP,
    DISMISSED_BY_USER
}

fun decideSystemPipExitAction(
    isActivityStartedOrResumed: Boolean
): SystemPipExitAction = if (isActivityStartedOrResumed) {
    SystemPipExitAction.EXPANDED_TO_APP
} else {
    SystemPipExitAction.DISMISSED_BY_USER
}

@OptIn(UnstableApi::class)
object ExoPlayerSurfaceCoordinator {
    private var activePlayerRef: WeakReference<ExoPlayer> = WeakReference(null)
    private var activeViewRef: WeakReference<PlayerView> = WeakReference(null)

    fun attach(player: ExoPlayer?, view: PlayerView, resizeMode: Int) {
        view.resizeMode = resizeMode
        if (player == null) return
        val oldView = activeViewRef.get()
        val prevPlayer = activePlayerRef.get()
        if (oldView === view && prevPlayer === player && view.player === player) {
            return
        }
        if (oldView != null && oldView !== view && prevPlayer === player) {
            PlayerView.switchTargetView(player, oldView, view)
        } else {
            view.player = player
        }
        activePlayerRef = WeakReference(player)
        activeViewRef = WeakReference(view)
    }

    fun detach(view: PlayerView, player: ExoPlayer?, forceClearSurface: Boolean) {
        val curView = activeViewRef.get()
        if (curView === view) {
            if (forceClearSurface) {
                view.player = null
                activeViewRef = WeakReference(null)
            }
        } else if (player != null && view.player === player && activePlayerRef.get() !== player) {
            view.player = null
        }
    }

    fun clearAll() {
        runCatching { activeViewRef.get()?.player = null }
        activeViewRef = WeakReference(null)
        activePlayerRef = WeakReference(null)
    }
}

@Immutable
data class UpNextVideoItem(
    val mediaItem: MediaItemModel,
    val displayTitle: String,
    val subtitle: String,
    val badge: String,
    val thumbnailUri: String?,
    val durationMs: Long,
    val lastPositionMs: Long
)

fun buildUpNextCandidates(
    currentItem: MediaItemModel,
    allVideos: List<MediaItemModel>,
    playlist: List<MediaItemModel>,
    videoMetaMap: Map<String, VideoMetadataEntity> = emptyMap(),
    tmdbCacheMap: Map<String, TmdbCacheEntity> = emptyMap(),
    trackMetaMap: Map<String, TrackMetadataEntity> = emptyMap(),
    historyList: List<PlaybackHistoryEntity> = emptyList(),
    thresholds: VideoClassificationThresholds = VideoClassificationThresholds(),
    titleDisplayMode: VideoTitleDisplayMode = VideoTitleDisplayMode.FILE_NAME,
    maxItems: Int = 20
): List<UpNextVideoItem> {
    val combinedVideos = (allVideos + playlist).distinctBy { it.uri }
    if (combinedVideos.size <= 1) return emptyList()

    val collections = VideoCollectionsBuilder.build(
        videos = combinedVideos,
        trackMetaMap = trackMetaMap,
        videoMetaMap = videoMetaMap,
        tmdbCacheMap = tmdbCacheMap,
        historyList = historyList.filter { it.isVideo },
        folderPrefsMap = emptyMap(),
        thresholds = thresholds,
        sortOption = com.example.data.model.SortOption.NAME,
        sortOrder = com.example.data.model.SortOrder.ASC,
        titleDisplayMode = titleDisplayMode
    )

    val historyByUri = historyList.filter { it.isVideo }.associateBy { it.mediaUri }
    val matchingSeries = collections.series.firstOrNull { series ->
        series.allEpisodesOrdered.any { it.mediaItem.uri == currentItem.uri }
    }

    val orderedItems: List<MediaItemModel> = when {
        matchingSeries != null && matchingSeries.allEpisodesOrdered.size > 1 -> {
            val eps = matchingSeries.allEpisodesOrdered.map { it.mediaItem }
            val idx = eps.indexOfFirst { it.uri == currentItem.uri }
            if (idx >= 0) eps.drop(idx + 1) + eps.take(idx) else eps.filter { it.uri != currentItem.uri }
        }
        currentItem.folderPath.isNotBlank() -> {
            val sameFolder = combinedVideos.filter {
                it.uri != currentItem.uri && it.folderPath == currentItem.folderPath
            }
            if (sameFolder.isNotEmpty()) {
                val curIdxInFolder = combinedVideos
                    .filter { it.folderPath == currentItem.folderPath }
                    .indexOfFirst { it.uri == currentItem.uri }
                val fullFolder = combinedVideos.filter { it.folderPath == currentItem.folderPath }
                if (curIdxInFolder >= 0 && fullFolder.size > 1) {
                    fullFolder.drop(curIdxInFolder + 1) + fullFolder.take(curIdxInFolder)
                } else {
                    sameFolder
                }
            } else {
                val curIdx = playlist.indexOfFirst { it.uri == currentItem.uri }
                if (curIdx >= 0) {
                    (playlist.drop(curIdx + 1) + playlist.take(curIdx)).filter { it.uri != currentItem.uri }
                } else {
                    playlist.filter { it.uri != currentItem.uri }
                }
            }
        }
        else -> {
            val curIdx = playlist.indexOfFirst { it.uri == currentItem.uri }
            if (curIdx >= 0) {
                (playlist.drop(curIdx + 1) + playlist.take(curIdx)).filter { it.uri != currentItem.uri }
            } else {
                playlist.filter { it.uri != currentItem.uri }
            }
        }
    }

    return orderedItems
        .distinctBy { it.uri }
        .take(maxItems)
        .map { candidate ->
            val enriched = collections.enrichedByUri[candidate.uri]
            val title = enriched?.displayTitle?.takeIf { it.isNotBlank() } ?: candidate.title
            val badge = when {
                enriched?.seasonNumber != null && enriched.episodeNumber != null ->
                    "S%02dE%02d".format(enriched.seasonNumber, enriched.episodeNumber)
                enriched != null -> enriched.classification.shortBadge
                else -> candidate.formatLabel
            }
            val sub = listOfNotNull(
                enriched?.qualityBadge?.takeIf { it.isNotBlank() },
                candidate.folderName.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            val thumb = enriched?.landscapeThumbUri
                ?: enriched?.posterThumbUri
                ?: candidate.albumArtUri
            val lastPos = historyByUri[candidate.uri]?.lastPositionMs ?: 0L
            UpNextVideoItem(
                mediaItem = candidate,
                displayTitle = title,
                subtitle = sub,
                badge = badge,
                thumbnailUri = thumb,
                durationMs = candidate.durationMs,
                lastPositionMs = lastPos
            )
        }
}

@OptIn(UnstableApi::class)
class VideoPlayerViewModel(
    private val appContext: Context,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val videoQueueManager: VideoQueueManager,
    private val localStreamProxyServer: LocalStreamProxyServer
) : ViewModel() {

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    private val _uiState = MutableStateFlow(
        VideoPlayerUiState(volumePercent = currentDeviceVolumePercent())
    )
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMsFlow: StateFlow<Long> = _positionMs.asStateFlow()

    private var _exoPlayer: ExoPlayer? = null
    val exoPlayer: ExoPlayer? get() = _exoPlayer
    private var activePlayerListener: Player.Listener? = null
    private var compatController: CompatVlcPlayerController? = null
    private var compatTextureView: TextureView? = null
    private val media3VideoEffect = PixashMedia3VideoEffect { _uiState.value.videoEffects }
    private var exoShaderEffectAttached: Boolean = false
    private var compatEffectsSyncJob: Job? = null
    private var defaultVideoEffectsPreset: VideoFilterPreset = VideoFilterPreset.NORMAL
    private var globalVideoEffectsJson: String = ""
    private var preHoldPlaybackSpeed: Float? = null
    private var holdAudioMutedByHighSpeed: Boolean = false
    private var powerSaveReceiver: BroadcastReceiver? = null
    private var thermalStatusListener: Any? = null

    private val audioDspProcessor = VideoAudioDspProcessor()
    private val audioEffectsController = VideoSessionEffectsController(audioDspProcessor)
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var statusClearJob: Job? = null
    private var bookmarkJob: Job? = null
    private var recoveryJob: Job? = null
    private var metadataJob: Job? = null
    private var resumeBannerJob: Job? = null
    private var upNextJob: Job? = null
    private var userManualFullscreenOverride: Boolean? = null
    private var lastSavedAtMs: Long = 0L
    private var lastKnownPositionMs: Long = 0L
    private var playbackStartedAtMs: Long = 0L
    private var lastSeekOrResumeAtMs: Long = 0L
    private var preFailureResumePosMs: Long = 0L
    private var triedFromStartOnParseError: Boolean = false
    private var volumeBeforeMute: Int = 100
    private var embeddedCueText: String? = null
    private val embeddedCueHistory = ArrayDeque<Pair<Long, String?>>()
    private var pendingTrackRestore: VideoPreferencesEntity? = null
    private var shuffleOrder: List<Int> = emptyList()
    private var errorRetryStage: Int = 0
    private var ioRetryAttempt: Int = 0
    private var audioFailureStage: Int = 0
    private val triedAudioTrackKeys = mutableSetOf<String>()
    private var lastRecoveryStepUsed: String? = null
    private var lastExoErrorCauseSummary: String? = null
    private var currentPlayerBufferBytes: Int = 0
    private var currentPlayerTolerantExtractors: Boolean = false
    private var sessionUseTolerantExtractors: Boolean = false
    private var sessionDecoderOverride: VideoDecoderMode? = null

    private var activeDamagedRanges: List<DamagedVideoRangeEntity> = emptyList()
    private var damagedSpotBaseMs: Long = 0L
    private var damagedRecoveryAttempt: Int = 0
    private var pendingDamagedRangeStartMs: Long? = null
    private var pendingDamagedRangeEndMs: Long? = null
    private var lastDamagedSkipAtMs: Long = 0L
    private var lastDamagedSkipToastAtMs: Long = 0L
    private var lastProactiveSkipTargetMs: Long = -1L
    private var lastProactiveSkipAtMs: Long = 0L
    private var compatForwardSkipAttempt: Int = 0
    private var confirmDamagedRecoveryJob: Job? = null
    private var seekVerifyJob: Job? = null

    @Volatile
    private var isPositionUpdatesPaused: Boolean = false

    @Volatile
    private var isForegroundVisible: Boolean = true

    private val bridgeCallbacks = object : PixashVideoSessionBridge.Callbacks {
        override fun onNotificationPlayPause() = togglePlayPause()
        override fun onNotificationPrevious() = playPreviousVideo(forcePrevious = true)
        override fun onNotificationNext() = playNextVideo(autoAdvance = false)
        override fun onNotificationStopBackgroundPlay() {
            setBackgroundAudioOnly(false)
            pauseActiveEngine()
            _uiState.update { it.copy(isMiniPlayerActive = false) }
        }
    }

    init {
        registerPowerAndThermalMonitors()
        evaluatePowerAndThermalEffects(showNotice = false)
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                val prevDecoder = _uiState.value.decoderMode
                val maxVol = prefs.volumeBoostOption.maxPercent
                val currentVol = _uiState.value.volumePercent
                val clampedVol = currentVol.coerceIn(0, maxVol)
                volumeBeforeMute = volumeBeforeMute.coerceIn(0, maxVol)
                defaultVideoEffectsPreset = prefs.defaultVideoEffectsPreset
                globalVideoEffectsJson = prefs.globalVideoEffectsJson
                val normalizedHoldSpeed = normalizeHoldSpeedStep(prefs.holdToSpeedValue)
                _uiState.update {
                    it.copy(
                        subtitleSize = prefs.subtitleSize,
                        subtitleStyle = prefs.subtitleStyle,
                        autoPipEnabled = prefs.autoPipEnabled,
                        decoderMode = prefs.videoDecoderMode,
                        seekStepSeconds = prefs.seekStepSeconds,
                        autoPlayNextEnabled = prefs.autoPlayNextEnabled,
                        gestureSeekEnabled = prefs.gestureSeekEnabled,
                        gestureBrightnessEnabled = prefs.gestureBrightnessEnabled,
                        gestureVolumeEnabled = prefs.gestureVolumeEnabled,
                        gestureDoubleTapEnabled = prefs.gestureDoubleTapEnabled,
                        gesturePinchZoomEnabled = prefs.gesturePinchZoomEnabled,
                        volumeBoostOption = prefs.volumeBoostOption,
                        damagedVideoAction = prefs.damagedVideoAction,
                        volumePercent = clampedVol,
                        defaultAudioLanguage = prefs.defaultAudioLanguage,
                        defaultSubtitleLanguage = prefs.defaultSubtitleLanguage,
                        playerControlsMode = prefs.videoPlayerControlsMode,
                        applyEffectsGlobally = prefs.videoEffectsApplyGlobally,
                        gestureHoldSpeedEnabled = prefs.gestureHoldSpeedEnabled,
                        defaultHoldSpeedValue = normalizedHoldSpeed,
                        holdSpeedCurrent = if (it.isHoldSpeedActive) it.holdSpeedCurrent else normalizedHoldSpeed,
                        gestureHoldSlideSpeedEnabled = prefs.gestureHoldSlideSpeedEnabled,
                        holdMuteAbove4x = prefs.holdMuteAbove4x,
                        videoStartMode = prefs.videoStartMode,
                        backMinimizesToMiniPlayer = prefs.backMinimizesVideoToMiniPlayer,
                        videoMiniPlayerStyle = prefs.videoMiniPlayerStyle,
                        playVideoAudioInBackground = prefs.playVideoAudioInBackground,
                        floatingMiniAlignEnd = prefs.floatingMiniAlignEnd,
                        floatingMiniAlignBottom = prefs.floatingMiniAlignBottom,
                        floatingMiniWidthFraction = prefs.floatingMiniWidthFraction.coerceIn(0.35f, 0.65f),
                        decoderDetailLabel = computeDecoderDetailLabel(
                            isCompat = it.isUsingCompatibilityEngine,
                            mode = sessionDecoderOverride ?: prefs.videoDecoderMode
                        )
                    )
                }
                if (clampedVol != currentVol) {
                    applyVolumeBoost(clampedVol)
                }
                if (_exoPlayer != null && prevDecoder != prefs.videoDecoderMode && sessionDecoderOverride == null) {
                    rebuildPlayerKeepingPosition()
                }
            }
        }

        viewModelScope.launch {
            videoQueueManager.state.collect { qState ->
                if (qState.queue.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            playlist = qState.queue,
                            currentIndex = qState.currentIndex.coerceIn(0, qState.queue.lastIndex)
                        )
                    }
                    updateQueueNavFlags()
                }
            }
        }
    }

    private fun currentDeviceVolumePercent(): Int {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((curVol.toFloat() / maxVol.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun syncVolumeFromSystem() {
        val cur = _uiState.value.volumePercent
        if (cur <= 100) {
            _uiState.update { it.copy(volumePercent = currentDeviceVolumePercent()) }
        }
    }

    private var privateItemIdsByUri: Map<String, String> = emptyMap()

    fun loadVideo(item: MediaItemModel) {
        loadVideoQueue(listOf(item), 0)
    }

    fun loadPrivateVideoQueue(
        items: List<MediaItemModel>,
        startIndex: Int,
        privateIds: Map<String, String>
    ) {
        if (items.isEmpty()) return
        privateItemIdsByUri = privateIds
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        val firstId = privateIds[items[safeIndex].uri]
        _uiState.update { it.copy(isPrivateItem = true, privateItemId = firstId) }
        loadVideoQueueInternal(items, safeIndex, preserveLayout = false, isPrivate = true)
    }

    fun loadVideoQueue(
        items: List<MediaItemModel>,
        startIndex: Int,
        preserveLayout: Boolean = false,
        overrideStartPosMs: Long? = null
    ) {
        if (items.isEmpty()) return
        privateItemIdsByUri = emptyMap()
        _uiState.update { it.copy(isPrivateItem = false, privateItemId = null) }
        loadVideoQueueInternal(
            items,
            startIndex,
            preserveLayout = preserveLayout,
            isPrivate = false,
            overrideStartPosMs = overrideStartPosMs
        )
    }

    private fun loadVideoQueueInternal(
        items: List<MediaItemModel>,
        startIndex: Int,
        preserveLayout: Boolean,
        isPrivate: Boolean,
        overrideStartPosMs: Long? = null
    ) {
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        shuffleOrder = buildShuffleOrder(items.size, safeIndex)
        videoQueueManager.setQueue(items, safeIndex)
        if (!preserveLayout) {
            userManualFullscreenOverride = null
        }
        val startFullscreen = if (preserveLayout) {
            _uiState.value.isFullscreen
        } else {
            _uiState.value.videoStartMode == VideoStartMode.FULLSCREEN_LANDSCAPE
        }
        val startOrientation = when {
            preserveLayout -> _uiState.value.orientationMode
            startFullscreen -> OrientationMode.LANDSCAPE
            else -> OrientationMode.AUTO
        }
        _uiState.update {
            it.copy(
                playlist = items,
                currentIndex = safeIndex,
                isMiniPlayerActive = false,
                isFullscreen = startFullscreen,
                orientationMode = startOrientation,
                isPrivateItem = isPrivate,
                privateItemId = if (isPrivate) privateItemIdsByUri[items[safeIndex].uri] else null
            )
        }
        updateQueueNavFlags()
        loadVideoAtIndex(
            safeIndex,
            overrideStartPosMs = overrideStartPosMs,
            preserveLayout = preserveLayout
        )
    }

    fun stopAndClearIfPrivate() {
        if (!_uiState.value.isPrivateItem) return
        privateItemIdsByUri = emptyMap()
        releasePlayer(clearMediaItem = true)
        _uiState.update { it.copy(isPrivateItem = false, privateItemId = null) }
    }

    fun playUpNextVideo(item: MediaItemModel) {
        val playlist = _uiState.value.playlist
        val existingIdx = playlist.indexOfFirst { it.uri == item.uri }
        if (existingIdx >= 0) {
            loadVideoAtIndex(existingIdx, overrideStartPosMs = null, preserveLayout = true)
        } else {
            val newQueue = listOf(item) + _uiState.value.upNextVideos
                .map { it.mediaItem }
                .filter { it.uri != item.uri }
            loadVideoQueue(newQueue, 0, preserveLayout = true)
        }
    }

    fun enterFullscreen() {
        userManualFullscreenOverride = true
        _uiState.update {
            it.copy(
                isFullscreen = true,
                orientationMode = OrientationMode.LANDSCAPE
            )
        }
    }

    fun exitFullscreen() {
        userManualFullscreenOverride = false
        _uiState.update {
            it.copy(
                isFullscreen = false,
                orientationMode = OrientationMode.PORTRAIT
            )
        }
    }

    fun toggleFullscreen() {
        if (_uiState.value.isFullscreen) exitFullscreen() else enterFullscreen()
    }

    fun syncLayoutWithAutoRotate(isDeviceLandscape: Boolean) {
        val override = userManualFullscreenOverride
        if (override != null) {
            if ((override && isDeviceLandscape) || (!override && !isDeviceLandscape)) {
                userManualFullscreenOverride = null
                _uiState.update {
                    it.copy(
                        isFullscreen = isDeviceLandscape,
                        orientationMode = OrientationMode.AUTO
                    )
                }
            }
            return
        }
        val state = _uiState.value
        if (state.isFullscreen != isDeviceLandscape || state.orientationMode != OrientationMode.AUTO) {
            _uiState.update {
                it.copy(
                    isFullscreen = isDeviceLandscape,
                    orientationMode = OrientationMode.AUTO
                )
            }
        }
    }

    fun minimizeToMiniPlayer() {
        if (_uiState.value.mediaItem == null) return
        _uiState.update {
            it.copy(
                isMiniPlayerActive = true,
                isFullscreen = false,
                backgroundAudioOnly = false
            )
        }
        if (_exoPlayer?.isPlaying == true) {
            startTicker()
        }
    }

    fun expandFromMiniPlayer() {
        val startFullscreen = _uiState.value.videoStartMode == VideoStartMode.FULLSCREEN_LANDSCAPE
        _uiState.update {
            it.copy(
                isMiniPlayerActive = false,
                isFullscreen = if (startFullscreen) true else it.isFullscreen
            )
        }
    }

    fun closeMiniPlayer() {
        releasePlayer(clearMediaItem = true)
    }

    fun onSystemPipDismissed() {
        releasePlayer(clearMediaItem = true)
    }

    fun onAppBackgrounded(isEnteringSystemPip: Boolean) {
        val state = _uiState.value
        if (state.mediaItem == null) return
        when (
            decideVideoBackgroundAction(
                isEnteringSystemPip = isEnteringSystemPip,
                isPlaying = state.isPlaying,
                backgroundAudioOnly = state.backgroundAudioOnly,
                playVideoAudioInBackground = state.playVideoAudioInBackground
            )
        ) {
            VideoBackgroundDecision.SWITCH_TO_AUDIO_ONLY_BACKGROUND -> {
                persistProgressNow()
                setBackgroundAudioOnly(true)
            }
            VideoBackgroundDecision.PAUSE_PLAYBACK -> {
                pauseActiveEngine()
                persistProgressNow()
            }
            VideoBackgroundDecision.NONE -> {
                if (!isEnteringSystemPip) {
                    persistProgressNow()
                }
            }
        }
    }

    fun updateFloatingMiniGeometry(
        alignEnd: Boolean,
        alignBottom: Boolean,
        widthFraction: Float
    ) {
        val clampedFrac = widthFraction.coerceIn(0.35f, 0.65f)
        _uiState.update {
            it.copy(
                floatingMiniAlignEnd = alignEnd,
                floatingMiniAlignBottom = alignBottom,
                floatingMiniWidthFraction = clampedFrac
            )
        }
        viewModelScope.launch {
            preferencesRepository.saveFloatingMiniGeometry(
                alignEnd = alignEnd,
                alignBottom = alignBottom,
                widthFraction = clampedFrac
            )
        }
    }

    private fun acquirePlaybackWakeLock(reason: String) {
        val lock = wakeLock ?: powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "PixashPlay:VideoPlayback"
        ).apply {
            setReferenceCounted(false)
            wakeLock = this
        }
        if (!lock.isHeld) {
            runCatching {
                lock.acquire(4L * 60L * 60L * 1000L)
                CrashLogManager.logEvent(appContext, "WakeLock", "Acquired ($reason)")
            }.onFailure { err ->
                CrashLogManager.logError(appContext, "WakeLock", "Failed to acquire ($reason)", err)
            }
        }
    }

    private fun releasePlaybackWakeLock(reason: String) {
        val lock = wakeLock ?: return
        if (lock.isHeld) {
            runCatching {
                lock.release()
                CrashLogManager.logEvent(appContext, "WakeLock", "Released ($reason)")
            }.onFailure { err ->
                CrashLogManager.logError(appContext, "WakeLock", "Failed to release ($reason)", err)
            }
        }
    }

    private fun cancelTrackedJob(job: Job?, name: String) {
        if (job != null && job.isActive) {
            job.cancel()
            CrashLogManager.logEvent(appContext, "VideoScope", "Cancelled $name")
        }
    }

    private fun resolvePlaybackUri(rawUri: String, forCompatEngine: Boolean = false): Uri {
        val trimmed = rawUri.trim()
        if (isLocalMediaUri(trimmed)) {
            return if (!trimmed.contains("://") && trimmed.startsWith("/")) {
                Uri.fromFile(File(trimmed))
            } else {
                Uri.parse(trimmed)
            }
        }
        return when (classifyStreamType(trimmed)) {
            StreamType.HLS -> Uri.parse(localStreamProxyServer.buildHlsProxyUrl(trimmed))
            StreamType.FTP -> Uri.parse(localStreamProxyServer.buildFtpProxyUrl(trimmed))
            StreamType.SMB -> Uri.parse(localStreamProxyServer.buildSmbProxyUrl(trimmed))
            else -> Uri.parse(trimmed)
        }
    }

    private fun buildFreshMediaItem(item: MediaItemModel): MediaItem {
        val preferredUri = resolvePreferredLocalUri(item)
        val playbackUri = resolvePlaybackUri(preferredUri)
        return MediaItem.Builder()
            .setMediaId(item.uri)
            .setUri(playbackUri)
            .apply {
                if (item.mimeType.isNotBlank() && item.mimeType != "video/*") {
                    setMimeType(item.mimeType)
                }
            }
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun loadVideoAtIndex(
        index: Int,
        overrideStartPosMs: Long? = null,
        preserveLayout: Boolean = false
    ) {
        val list = _uiState.value.playlist
        val item = list.getOrNull(index) ?: return
        videoQueueManager.setCurrentIndex(index)
        refreshUpNextVideos(item, list)

        cancelTrackedJob(recoveryJob, "recoveryJob")
        recoveryJob = null
        cancelTrackedJob(seekVerifyJob, "seekVerifyJob")
        seekVerifyJob = null
        cancelTrackedJob(metadataJob, "metadataJob")
        metadataJob = null
        cancelTrackedJob(resumeBannerJob, "resumeBannerJob")
        resumeBannerJob = null
        bookmarkJob?.cancel()
        bookmarkJob = viewModelScope.launch {
            mediaRepository.observeBookmarksForMedia(item.uri).collect { bms ->
                _uiState.update { it.copy(bookmarks = bms) }
            }
        }

        viewModelScope.launch {
            val readStatus = mediaRepository.inspectReadStatus(item.uri)
            if (readStatus != MediaReadStatus.READABLE) {
                val statusLabel = if (readStatus == MediaReadStatus.NO_ACCESS) "NO_ACCESS" else "NOT_FOUND"
                val details = CrashLogManager.buildPlaybackErrorDetails(
                    errorCodeName = statusLabel,
                    errorCode = -1,
                    throwable = null,
                    mediaUri = item.uri,
                    positionFormatted = "00:00",
                    durationFormatted = formatSeekTimestamp(item.durationMs),
                    elapsedPlaybackSeconds = 0L,
                    decoderLabel = _uiState.value.decoderMode.label,
                    attemptCount = 0
                )
                if (_uiState.value.isPrivateItem) {
                    val opaqueId = privateItemIdsByUri[item.uri] ?: _uiState.value.privateItemId ?: "item"
                    CrashLogManager.logPrivateEvent(appContext, opaqueId, "precheck_$statusLabel")
                } else {
                    CrashLogManager.logError(appContext, "VideoPlayer", "Pre-check failed ($statusLabel) uri=${item.uri}")
                }
                PlaybackContentionGuard.setVideoPlaybackActive(false)
                releasePlaybackWakeLock("file_unreadable")
                _uiState.update {
                    it.copy(
                        mediaItem = item,
                        currentIndex = index,
                        isPlaying = false,
                        isRecoveringPlayback = false,
                        recoveryAttempt = 0,
                        isMissingOrUnreadableError = true,
                        errorMessage = "File not found or no access",
                        errorDetails = details
                    )
                }
                refreshBackgroundServiceNotification()
                return@launch
            }

            val prefs = preferencesRepository.preferencesFlow.first()
            defaultVideoEffectsPreset = prefs.defaultVideoEffectsPreset
            globalVideoEffectsJson = prefs.globalVideoEffectsJson
            val savedPrefs = mediaRepository.getVideoPreferences(item.uri)
            activeDamagedRanges = mediaRepository.getDamagedRanges(item.uri)
            val savedAspect = savedPrefs?.aspectRatioMode?.let {
                runCatching { AspectRatioMode.valueOf(it) }.getOrNull()
            } ?: AspectRatioMode.FIT
            val savedSpeed = savedPrefs?.playbackSpeed?.coerceIn(0.25f, 4.0f) ?: 1.0f
            val resolvedEffects = resolveEffectsForLoadedVideo(prefs, savedPrefs)

            val savedPosition = overrideStartPosMs ?: mediaRepository.getLastPosition(item.uri)
            val shouldResume = overrideStartPosMs == null &&
                savedPosition > 5000L &&
                (item.durationMs <= 0L || savedPosition < item.durationMs - 4000L)

            endHoldSpeedInternal(restorePlayback = false)
            pendingTrackRestore = savedPrefs
            embeddedCueText = null
            embeddedCueHistory.clear()
            errorRetryStage = 0
            ioRetryAttempt = 0
            audioFailureStage = 0
            triedAudioTrackKeys.clear()
            lastRecoveryStepUsed = null
            lastExoErrorCauseSummary = null
            triedFromStartOnParseError = false
            sessionDecoderOverride = null
            damagedSpotBaseMs = 0L
            damagedRecoveryAttempt = 0
            pendingDamagedRangeStartMs = null
            pendingDamagedRangeEndMs = null
            lastDamagedSkipAtMs = 0L
            lastProactiveSkipTargetMs = -1L
            lastProactiveSkipAtMs = 0L
            compatForwardSkipAttempt = 0
            cancelTrackedJob(confirmDamagedRecoveryJob, "confirmDamagedRecoveryJob")
            confirmDamagedRecoveryJob = null
            playbackStartedAtMs = System.currentTimeMillis()
            // Never load tolerant/non-cue extractors as a permanent mode; seeking must stay enabled.
            val tolerantForVideo = false
            sessionUseTolerantExtractors = false

            val rawStartPos = if (overrideStartPosMs != null) {
                overrideStartPosMs
            } else if (shouldResume) {
                savedPosition
            } else {
                0L
            }
            val clampedInitialPos = clampSeekTargetMs(rawStartPos, item.durationMs)
            val proactiveSkipTarget = findNextSafePosition(clampedInitialPos, activeDamagedRanges, item.durationMs)
            val startPos = proactiveSkipTarget ?: clampedInitialPos
            if (proactiveSkipTarget != null) {
                if (_uiState.value.isPrivateItem) {
                    val opaqueId = privateItemIdsByUri[item.uri] ?: _uiState.value.privateItemId ?: "item"
                    CrashLogManager.logPrivateEvent(appContext, opaqueId, "proactive_skip")
                } else {
                    CrashLogManager.logEvent(
                        appContext,
                        "VideoRecovery",
                        "Proactive skip on load past remembered damaged range: ${formatSeekTimestamp(clampedInitialPos)} -> ${formatSeekTimestamp(proactiveSkipTarget)} uri=${item.uri}"
                    )
                }
                showDamagedSkipNotification()
            }
            lastKnownPositionMs = startPos
            preFailureResumePosMs = startPos
            lastSeekOrResumeAtMs = if (startPos > 0L) System.currentTimeMillis() else 0L

            val useCompatForVideo = savedPrefs?.useCompatibilityEngine == true
            val aspectLabel = computeAspectRatioString(item.width, item.height)

            val startFullscreenResolved = if (preserveLayout) {
                _uiState.value.isFullscreen
            } else {
                prefs.videoStartMode == VideoStartMode.FULLSCREEN_LANDSCAPE
            }
            val startOrientationResolved = when {
                preserveLayout -> _uiState.value.orientationMode
                startFullscreenResolved -> OrientationMode.LANDSCAPE
                else -> OrientationMode.AUTO
            }

            _positionMs.value = startPos
            _uiState.update {
                it.copy(
                    mediaItem = item,
                    currentIndex = index,
                    positionMs = startPos,
                    durationMs = item.durationMs,
                    playbackSpeed = savedSpeed,
                    aspectRatioMode = savedAspect,
                    videoEffects = resolvedEffects,
                    resumedFromMs = if (shouldResume) savedPosition else 0L,
                    showResumeBanner = shouldResume && proactiveSkipTarget == null,
                    externalSubtitlesEnabled = false,
                    externalSubtitleName = null,
                    externalSubtitleCues = emptyList(),
                    activeSubtitleText = null,
                    subtitleDelayMs = 0L,
                    abRepeatAMs = null,
                    abRepeatBMs = null,
                    chapters = emptyList(),
                    liveMediaDetails = null,
                    audioTrackSummary = "",
                    subtitleTrackSummary = "",
                    decoderDetailLabel = computeDecoderDetailLabel(useCompatForVideo, prefs.videoDecoderMode),
                    activeAspectRatioLabel = aspectLabel,
                    isRecoveringPlayback = false,
                    recoveryAttempt = 0,
                    isUsingCompatibilityEngine = useCompatForVideo,
                    isBuffering = false,
                    errorMessage = null,
                    errorDetails = null,
                    isMissingOrUnreadableError = false,
                    isFullscreen = startFullscreenResolved,
                    orientationMode = startOrientationResolved,
                    hasRenderedFirstFrame = false,
                    videoSurfaceError = null
                )
            }
            updateQueueNavFlags()
            evaluatePowerAndThermalEffects(showNotice = resolvedEffects.hasColorShaderEffects)

            if (useCompatForVideo) {
                lastRecoveryStepUsed = "Started directly with remembered compatibility engine (libVLC) at ${formatSeekTimestamp(startPos)}"
                CrashLogManager.logEvent(appContext, "VideoRecovery", "${lastRecoveryStepUsed} uri=${item.uri}")
                startCompatPlaybackInternal(
                    item = item,
                    startPosMs = startPos,
                    decoderMode = prefs.videoDecoderMode,
                    recoveryNote = lastRecoveryStepUsed
                )
            } else {
                releaseCompatEngineOnly("load_exoplayer")
                val loadConfig = computeVideoLoadControlConfig(
                    width = item.width,
                    height = item.height,
                    bitrateKbps = item.bitrateKbps
                )
                if (_exoPlayer != null &&
                    (currentPlayerBufferBytes != loadConfig.targetBufferBytes ||
                        currentPlayerTolerantExtractors != tolerantForVideo)
                ) {
                    releaseInternalPlayerOnly("reconfigure_player")
                }

                val player = ensurePlayer(
                    decoderMode = prefs.videoDecoderMode,
                    loadConfig = loadConfig,
                    useTolerantExtractors = tolerantForVideo
                )
                player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                player.setPlaybackParameters(PlaybackParameters(savedSpeed, 1.0f))
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, _uiState.value.backgroundAudioOnly)
                    .build()
                applyExoVideoEffectsList(player, forceApply = true)

                val mediaItem = buildFreshMediaItem(item)
                CrashLogManager.logEvent(
                    appContext,
                    "VideoPlayer",
                    "Preparing uri=${mediaItem.localConfiguration?.uri} local=${isLocalMediaUri(item.uri)} startPos=${startPos}ms tolerant=$tolerantForVideo bufMB=${loadConfig.targetBufferBytes / (1024 * 1024)}"
                )

                PlaybackContentionGuard.setVideoPlaybackActive(true)
                acquirePlaybackWakeLock("prepare_video")
                player.setMediaItem(mediaItem, startPos)
                player.prepare()
                player.play()
                if (isForegroundVisible || _uiState.value.backgroundAudioOnly || _uiState.value.isMiniPlayerActive) {
                    startTicker()
                }
                applyVolumeBoost(_uiState.value.volumePercent)
                refreshBackgroundServiceNotification()
            }

            if (shouldResume) {
                resumeBannerJob = viewModelScope.launch {
                    delay(4500L)
                    _uiState.update { it.copy(showResumeBanner = false) }
                }
            }
        }
    }

    private fun refreshUpNextVideos(currentItem: MediaItemModel, playlist: List<MediaItemModel>) {
        upNextJob?.cancel()
        upNextJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val prefs = preferencesRepository.preferencesFlow.first()
                val cachedVideos = mediaRepository.getCachedVideoLibrary()
                val videoMetaMap = mediaRepository.observeAllVideoMetadata().first()
                val tmdbCacheMap = mediaRepository.observeAllTmdbCache().first()
                val trackMetaMap = mediaRepository.observeAllTrackMetadata().first()
                val historyList = mediaRepository.observeAllHistory().first()
                val candidates = buildUpNextCandidates(
                    currentItem = currentItem,
                    allVideos = cachedVideos,
                    playlist = playlist,
                    videoMetaMap = videoMetaMap,
                    tmdbCacheMap = tmdbCacheMap,
                    trackMetaMap = trackMetaMap,
                    historyList = historyList,
                    thresholds = prefs.videoClassificationThresholds,
                    titleDisplayMode = prefs.videoTitleDisplayMode
                )
                if (_uiState.value.mediaItem?.uri == currentItem.uri || _uiState.value.playlist.getOrNull(_uiState.value.currentIndex)?.uri == currentItem.uri) {
                    _uiState.update { it.copy(upNextVideos = candidates) }
                }
            }
        }
    }

    private fun scheduleDeferredMetadataExtraction(item: MediaItemModel) {
        if (metadataJob?.isActive == true) return
        val existingState = _uiState.value
        if (existingState.chapters.isNotEmpty() && existingState.liveMediaDetails != null) return
        metadataJob = viewModelScope.launch {
            delay(350L)
            if (_uiState.value.mediaItem?.uri != item.uri) return@launch
            val baseDetails = withContext(Dispatchers.IO) {
                mediaRepository.extractDetails(item)
            }
            if (_uiState.value.mediaItem?.uri != item.uri) return@launch
            val preferredUri = resolvePreferredLocalUri(item)
            val parsedChapters = ChapterParser.parseFromUri(appContext, Uri.parse(preferredUri))
            _uiState.update { state ->
                if (state.mediaItem?.uri == item.uri) {
                    state.copy(
                        chapters = parsedChapters,
                        liveMediaDetails = state.liveMediaDetails ?: baseDetails
                    )
                } else state
            }
        }
    }

    private fun ensureCompatController(): CompatVlcPlayerController {
        compatController?.let { return it }
        val ctrl = CompatVlcPlayerController(
            appContext = appContext,
            callbacks = object : CompatVlcPlayerController.Callbacks {
                override fun onPlayingChanged(isPlaying: Boolean) {
                    val curPos = compatController?.currentPositionMs() ?: lastKnownPositionMs
                    CrashLogManager.logEvent(
                        appContext,
                        "CompatEngine",
                        "onPlayingChanged isPlaying=$isPlaying pos=$curPos"
                    )
                    _uiState.update {
                        it.copy(
                            isPlaying = isPlaying,
                            isRecoveringPlayback = false,
                            recoveryAttempt = 0,
                            errorMessage = null,
                            errorDetails = null,
                            isMissingOrUnreadableError = false
                        )
                    }
                    val activePlayback = isPlaying || _uiState.value.backgroundAudioOnly
                    PlaybackContentionGuard.setVideoPlaybackActive(activePlayback)
                    if (isPlaying) {
                        acquirePlaybackWakeLock("compat_playing")
                        _uiState.value.mediaItem?.let { scheduleDeferredMetadataExtraction(it) }
                        scheduleDamagedRecoveryConfirmation()
                    } else {
                        confirmDamagedRecoveryJob?.cancel()
                        confirmDamagedRecoveryJob = null
                        persistProgressNow()
                        releasePlaybackWakeLock("compat_not_playing")
                    }
                    refreshBackgroundServiceNotification()
                }

                override fun onPositionChanged(positionMs: Long, durationMs: Long) {
                    if (!isPositionUpdatesPaused) {
                        lastKnownPositionMs = positionMs
                        val state = _uiState.value
                        val resolvedDur = if (durationMs > 0L) durationMs else state.durationMs
                        val now = System.currentTimeMillis()
                        val proactiveTarget = if (activeDamagedRanges.isNotEmpty()) {
                            findNextSafePosition(positionMs, activeDamagedRanges, resolvedDur)
                        } else null
                        if (proactiveTarget != null &&
                            (now - lastProactiveSkipAtMs > 1_500L) &&
                            proactiveTarget != lastProactiveSkipTargetMs
                        ) {
                            lastProactiveSkipAtMs = now
                            lastProactiveSkipTargetMs = proactiveTarget
                            compatController?.seekTo(proactiveTarget)
                            lastKnownPositionMs = proactiveTarget
                            _positionMs.value = proactiveTarget
                            if (resolvedDur != state.durationMs) {
                                _uiState.update { it.copy(durationMs = resolvedDur) }
                            }
                            updateActiveSubtitle(proactiveTarget)
                            showDamagedSkipNotification()
                            CrashLogManager.logEvent(
                                appContext,
                                "VideoRecovery",
                                "Proactive libVLC skip past damaged range: ${formatSeekTimestamp(positionMs)} -> ${formatSeekTimestamp(proactiveTarget)} uri=${state.mediaItem?.uri}"
                            )
                        } else {
                            val abA = state.abRepeatAMs
                            val abB = state.abRepeatBMs
                            if (abA != null && abB != null && abB > abA + 300L && positionMs >= abB) {
                                compatController?.seekTo(abA)
                                _positionMs.value = abA
                                if (resolvedDur != state.durationMs) {
                                    _uiState.update { it.copy(durationMs = resolvedDur) }
                                }
                                updateActiveSubtitle(abA)
                            } else {
                                _positionMs.value = positionMs
                                if (resolvedDur != state.durationMs) {
                                    _uiState.update { it.copy(durationMs = resolvedDur) }
                                }
                                updateActiveSubtitle(positionMs)
                            }
                        }
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastSavedAtMs > 4000L) {
                        lastSavedAtMs = now
                        persistProgressNow()
                    }
                }

                override fun onTracksUpdated(audioTracks: List<TrackOption>, subtitleTracks: List<TrackOption>) {
                    _uiState.update {
                        it.copy(
                            audioTracks = audioTracks,
                            embeddedSubtitleTracks = subtitleTracks,
                            audioTrackSummary = formatAudioTrackSummary(audioTracks),
                            subtitleTrackSummary = formatSubtitleTrackSummary(subtitleTracks, it.externalSubtitleName)
                        )
                    }
                }

                override fun onVideoSizeChanged(width: Int, height: Int) {
                    if (width > 0 && height > 0) {
                        _uiState.update {
                            it.copy(
                                videoWidth = width,
                                videoHeight = height,
                                activeAspectRatioLabel = computeAspectRatioString(width, height)
                            )
                        }
                    }
                }

                override fun onEndReached() {
                    PlaybackContentionGuard.setVideoPlaybackActive(false)
                    releasePlaybackWakeLock("compat_ended")
                    persistProgressNow(forceZero = true)
                    handleVideoEnded()
                    refreshBackgroundServiceNotification()
                }

                override fun onError(message: String) {
                    confirmDamagedRecoveryJob?.cancel()
                    confirmDamagedRecoveryJob = null
                    val item = _uiState.value.mediaItem
                    val curPos = (compatController?.currentPositionMs() ?: lastKnownPositionMs)
                        .coerceAtLeast(maxOf(_positionMs.value, _uiState.value.positionMs))
                        .coerceAtLeast(0L)
                    lastKnownPositionMs = curPos
                    val durMs = (compatController?.durationMs()?.takeIf { it > 0L } ?: _uiState.value.durationMs).coerceAtLeast(0L)

                    if (_uiState.value.damagedVideoAction == DamagedVideoAction.SKIP_AUTO &&
                        item != null &&
                        compatForwardSkipAttempt < 3
                    ) {
                        val nextAttempt = compatForwardSkipAttempt + 1
                        compatForwardSkipAttempt = nextAttempt
                        val offsetMs = when (nextAttempt) {
                            1 -> 5_000L
                            2 -> 15_000L
                            else -> 30_000L
                        }
                        if (damagedSpotBaseMs <= 0L || curPos > damagedSpotBaseMs + 8_000L && nextAttempt == 1) {
                            damagedSpotBaseMs = curPos
                        }
                        val base = if (damagedSpotBaseMs > 0L) damagedSpotBaseMs else curPos
                        val targetPos = clampSeekTargetMs(base + offsetMs, durMs)
                        if (targetPos > base) {
                            pendingDamagedRangeStartMs = base
                            pendingDamagedRangeEndMs = targetPos
                            lastDamagedSkipAtMs = System.currentTimeMillis()
                            lastRecoveryStepUsed = "libVLC forward skip #$nextAttempt at ${formatSeekTimestamp(base)} -> ${formatSeekTimestamp(targetPos)}"
                            CrashLogManager.logEvent(
                                appContext,
                                "VideoRecovery",
                                "${lastRecoveryStepUsed} uri=${item.uri}"
                            )
                            showDamagedSkipNotification()
                            startCompatPlaybackInternal(
                                item = item,
                                startPosMs = targetPos,
                                decoderMode = sessionDecoderOverride ?: _uiState.value.decoderMode,
                                recoveryNote = null
                            )
                            return
                        }
                    }

                    val elapsedSec = if (playbackStartedAtMs > 0L) {
                        ((System.currentTimeMillis() - playbackStartedAtMs) / 1000L).coerceAtLeast(0L)
                    } else 0L
                    val step = listOfNotNull(
                        lastRecoveryStepUsed,
                        lastExoErrorCauseSummary?.let { "Prior ExoPlayer cause: $it" }
                    ).joinToString(" | ").ifBlank { "Compatibility engine (libVLC)" }
                    val details = CrashLogManager.buildPlaybackErrorDetails(
                        errorCodeName = "LIBVLC_ERROR",
                        errorCode = -1,
                        throwable = IllegalStateException(message),
                        mediaUri = item?.uri.orEmpty(),
                        positionFormatted = formatSeekTimestamp(curPos),
                        durationFormatted = formatSeekTimestamp(durMs),
                        elapsedPlaybackSeconds = elapsedSec,
                        decoderLabel = "Compatibility (libVLC)",
                        attemptCount = ioRetryAttempt + errorRetryStage + damagedRecoveryAttempt + compatForwardSkipAttempt,
                        recoveryStep = step
                    )
                    CrashLogManager.logError(appContext, "CompatEngine", details.replace("\n", " | "))
                    PlaybackContentionGuard.setVideoPlaybackActive(false)
                    releasePlaybackWakeLock("compat_error")
                    _positionMs.value = curPos
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            positionMs = curPos,
                            isRecoveringPlayback = false,
                            recoveryAttempt = 0,
                            errorMessage = message,
                            errorDetails = details,
                            isMissingOrUnreadableError = false
                        )
                    }
                    refreshBackgroundServiceNotification()
                }

                override fun onFirstFrameRendered() {
                    _uiState.update {
                        it.copy(
                            hasRenderedFirstFrame = true,
                            videoSurfaceError = null
                        )
                    }
                }

                override fun onSurfaceError(reason: String) {
                    _uiState.update {
                        it.copy(videoSurfaceError = reason)
                    }
                }
            }
        )
        compatController = ctrl
        compatTextureView?.let { ctrl.attachTextureView(it) }
        return ctrl
    }

    fun attachCompatibilitySurface(textureView: TextureView) {
        compatTextureView = textureView
        compatController?.attachTextureView(textureView)
    }

    fun updateCompatibilitySurfaceSize(width: Int, height: Int) {
        compatController?.updateWindowSize(width, height)
    }

    fun detachCompatibilitySurface(textureView: TextureView) {
        compatController?.detachTextureView(textureView)
        if (compatTextureView === textureView) {
            compatTextureView = null
        }
    }

    fun reportMiniSurfaceError(reason: String) {
        val currentItem = _uiState.value.mediaItem
        val msg = "$reason (uri=${currentItem?.uri.orEmpty()})"
        CrashLogManager.logError(appContext, "MiniPlayerSurface", msg)
        _uiState.update { it.copy(videoSurfaceError = reason) }
    }

    private fun releaseCompatEngineOnly(reason: String) {
        compatController?.release()
        compatController = null
        CrashLogManager.logEvent(appContext, "CompatEngine", "Released compatibility engine ($reason)")
    }

    private fun startCompatPlaybackInternal(
        item: MediaItemModel,
        startPosMs: Long,
        decoderMode: VideoDecoderMode,
        recoveryNote: String?
    ) {
        releaseInternalPlayerOnly("switch_to_compat")
        val preferred = resolvePreferredLocalUri(item)
        val targetUri = if (isLocalMediaUri(preferred)) {
            preferred
        } else {
            resolvePlaybackUri(preferred, forCompatEngine = true).toString()
        }
        val state = _uiState.value
        val ctrl = ensureCompatController()
        PlaybackContentionGuard.setVideoPlaybackActive(true)
        acquirePlaybackWakeLock("compat_prepare")
        _uiState.update {
            it.copy(
                isUsingCompatibilityEngine = true,
                decoderDetailLabel = "libVLC",
                isRecoveringPlayback = true,
                errorMessage = null,
                errorDetails = null,
                isMissingOrUnreadableError = false
            )
        }
        runCatching {
            val effectiveCompatEffects = if (state.thermalEffectsDisabled) {
                VideoEffectsConfig(
                    rotationDegrees = state.videoEffects.rotationDegrees,
                    flipHorizontal = state.videoEffects.flipHorizontal,
                    flipVertical = state.videoEffects.flipVertical,
                    backgroundFillEnabled = state.videoEffects.backgroundFillEnabled
                )
            } else {
                state.videoEffects
            }
            ctrl.prepareAndPlay(
                rawUri = targetUri,
                startPositionMs = startPosMs.coerceAtLeast(0L),
                decoderMode = decoderMode,
                speed = if (state.isHoldSpeedActive) state.holdSpeedCurrent else state.playbackSpeed,
                volumePercent = if (holdAudioMutedByHighSpeed) 0 else state.volumePercent,
                audioDelayMs = state.audioEffects.audioDelayMs,
                subtitleDelayMs = state.subtitleDelayMs,
                audioOnlyMode = state.backgroundAudioOnly,
                videoEffects = effectiveCompatEffects
            )
            applyCompatAspectRatio(state.aspectRatioMode)
            refreshBackgroundServiceNotification()
            if (!recoveryNote.isNullOrBlank()) {
                showStatusBanner("Playing with compatibility engine", durationMs = 2000L)
            }
        }.onFailure { err ->
            CrashLogManager.logError(appContext, "CompatEngine", "Failed starting libVLC", err)
            PlaybackContentionGuard.setVideoPlaybackActive(false)
            releasePlaybackWakeLock("compat_prepare_failed")
            val details = CrashLogManager.buildPlaybackErrorDetails(
                errorCodeName = "LIBVLC_INIT_FAILED",
                errorCode = -1,
                throwable = err,
                mediaUri = item.uri,
                positionFormatted = formatSeekTimestamp(startPosMs),
                durationFormatted = formatSeekTimestamp(item.durationMs),
                elapsedPlaybackSeconds = 0L,
                decoderLabel = "Compatibility (libVLC)",
                attemptCount = ioRetryAttempt + errorRetryStage,
                recoveryStep = recoveryNote
            )
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isRecoveringPlayback = false,
                    errorMessage = "Compatibility engine failed to open video",
                    errorDetails = details
                )
            }
        }
    }

    fun switchToCompatibilityEngine(
        rememberForVideo: Boolean = true,
        overridePosMs: Long? = null,
        recoveryNote: String? = null
    ) {
        val item = _uiState.value.mediaItem ?: return
        val resumeAt = (overridePosMs ?: currentPlayerPositionMs()).coerceAtLeast(0L)
        cancelTrackedJob(recoveryJob, "switch_to_compat")
        recoveryJob = null
        cancelTrackedJob(seekVerifyJob, "switch_to_compat")
        seekVerifyJob = null
        val step = recoveryNote ?: "Switched manually to compatibility engine (libVLC)"
        lastRecoveryStepUsed = step
        if (rememberForVideo) {
            persistCompatibilityEnginePreference(item.uri, enabled = true)
        }
        val effectiveDecoder = sessionDecoderOverride ?: _uiState.value.decoderMode
        startCompatPlaybackInternal(
            item = item,
            startPosMs = resumeAt,
            decoderMode = effectiveDecoder,
            recoveryNote = step
        )
    }

    fun switchToStandardExoPlayer() {
        val item = _uiState.value.mediaItem ?: return
        val resumeAt = currentPlayerPositionMs().coerceAtLeast(0L)
        persistCompatibilityEnginePreference(item.uri, enabled = false)
        releaseCompatEngineOnly("switch_to_exoplayer")
        lastRecoveryStepUsed = "Switched manually to ExoPlayer"
        _uiState.update { it.copy(isUsingCompatibilityEngine = false) }
        loadVideoAtIndex(_uiState.value.currentIndex, overrideStartPosMs = resumeAt)
        showStatusBanner("Switched to standard engine")
    }

    private fun persistCompatibilityEnginePreference(mediaUri: String, enabled: Boolean) {
        viewModelScope.launch {
            val existing = mediaRepository.getVideoPreferences(mediaUri)
            val entity = (existing ?: VideoPreferencesEntity(mediaUri = mediaUri)).copy(
                useCompatibilityEngine = enabled,
                updatedAt = System.currentTimeMillis()
            )
            mediaRepository.saveVideoPreferences(entity)
        }
    }

    private fun currentPlayerPositionMs(): Long {
        return if (_uiState.value.isUsingCompatibilityEngine) {
            (compatController?.currentPositionMs() ?: maxOf(lastKnownPositionMs, _positionMs.value)).coerceAtLeast(0L)
        } else {
            val rawPos = _exoPlayer?.currentPosition
            if (rawPos != null && rawPos != C.TIME_UNSET && rawPos >= 0L) {
                rawPos
            } else {
                maxOf(lastKnownPositionMs, _positionMs.value).coerceAtLeast(0L)
            }
        }
    }

    private fun pauseActiveEngine() {
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.pause()
        } else {
            _exoPlayer?.pause()
        }
    }

    private fun releaseInternalPlayerOnly(reason: String) {
        val currentPlayer = _exoPlayer ?: return
        cancelTrackedJob(tickerJob, "tickerJob($reason)")
        tickerJob = null
        releaseLoudnessEnhancer()
        activePlayerListener?.let { currentPlayer.removeListener(it) }
        activePlayerListener = null
        ExoPlayerSurfaceCoordinator.clearAll()
        runCatching { currentPlayer.clearVideoSurface() }
        currentPlayer.release()
        _exoPlayer = null
        exoShaderEffectAttached = false
        currentPlayerBufferBytes = 0
        currentPlayerTolerantExtractors = false
        CrashLogManager.logEvent(appContext, "VideoPlayer", "Released ExoPlayer ($reason)")
    }

    @OptIn(UnstableApi::class)
    private fun rebuildPlayerKeepingPosition(
        decoderOverride: VideoDecoderMode? = null,
        resumePosMs: Long? = null,
        forcePlay: Boolean? = null,
        useTolerantExtractorsOverride: Boolean? = null
    ) {
        val currentPlayer = _exoPlayer ?: return
        val currentItem = _uiState.value.mediaItem ?: return
        val currentPos = clampSeekTargetMs(
            resumePosMs ?: currentPlayer.currentPosition,
            currentItem.durationMs
        )
        val wasPlaying = forcePlay ?: currentPlayer.playWhenReady
        val useTolerant = useTolerantExtractorsOverride ?: sessionUseTolerantExtractors

        releaseInternalPlayerOnly("rebuild_player")

        viewModelScope.launch {
            val mode = decoderOverride ?: sessionDecoderOverride ?: _uiState.value.decoderMode
            val loadConfig = computeVideoLoadControlConfig(
                width = currentItem.width,
                height = currentItem.height,
                bitrateKbps = currentItem.bitrateKbps
            )
            val newPlayer = ensurePlayer(
                decoderMode = mode,
                loadConfig = loadConfig,
                useTolerantExtractors = useTolerant
            )
            val curState = _uiState.value
            val targetSpeed = if (curState.isHoldSpeedActive) curState.holdSpeedCurrent else curState.playbackSpeed
            newPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            newPlayer.setPlaybackParameters(PlaybackParameters(targetSpeed, 1.0f))
            newPlayer.trackSelectionParameters = newPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, curState.backgroundAudioOnly)
                .build()
            applyExoVideoEffectsList(newPlayer, forceApply = true)
            _uiState.update {
                it.copy(
                    decoderDetailLabel = computeDecoderDetailLabel(
                        isCompat = false,
                        mode = mode
                    )
                )
            }
            pendingTrackRestore = mediaRepository.getVideoPreferences(currentItem.uri)
            val freshItem = buildFreshMediaItem(currentItem)
            PlaybackContentionGuard.setVideoPlaybackActive(true)
            acquirePlaybackWakeLock("rebuild_player")
            newPlayer.setMediaItem(freshItem, currentPos)
            newPlayer.prepare()
            newPlayer.playWhenReady = wasPlaying
            if (isForegroundVisible || _uiState.value.backgroundAudioOnly || _uiState.value.isMiniPlayerActive) {
                startTicker()
            }
            if (holdAudioMutedByHighSpeed) {
                runCatching { newPlayer.volume = 0f }
            } else {
                applyVolumeBoost(_uiState.value.volumePercent)
            }
            refreshBackgroundServiceNotification()
            showStatusBanner("${mode.label} decoder active")
        }
    }

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(
        decoderMode: VideoDecoderMode,
        loadConfig: VideoLoadControlConfig = VideoLoadControlConfig(),
        useTolerantExtractors: Boolean = false
    ): ExoPlayer {
        _exoPlayer?.let { return it }

        val codecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            prioritizeDecoderInfos(all, decoderMode) { info ->
                val name = info.name.lowercase(Locale.US)
                info.softwareOnly || name.startsWith("omx.google.") || name.startsWith("c2.android.")
            }
        }

        val extMode = if (decoderMode == VideoDecoderMode.SOFTWARE) {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        } else {
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }

        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioDspProcessor))
                    .build()
            }

            override fun buildAudioRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                audioSink: AudioSink,
                eventHandler: Handler,
                eventListener: AudioRendererEventListener,
                out: ArrayList<Renderer>
            ) {
                val renderer = object : MediaCodecAudioRenderer(
                    context,
                    codecAdapterFactory,
                    mediaCodecSelector,
                    enableDecoderFallback,
                    eventHandler,
                    eventListener,
                    audioSink
                ) {
                    override fun getPositionUs(): Long {
                        val base = super.getPositionUs()
                        val delayUs = _uiState.value.audioEffects.audioDelayMs * 1000L
                        return (base + delayUs).coerceAtLeast(0L)
                    }
                }
                out.add(renderer)
            }
        }
            .setExtensionRendererMode(extMode)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(codecSelector)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("PixashPlay/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        val dataSourceFactory = DefaultDataSource.Factory(appContext, httpFactory)

        currentPlayerBufferBytes = loadConfig.targetBufferBytes
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                loadConfig.minBufferMs,
                loadConfig.maxBufferMs,
                loadConfig.bufferForPlaybackMs,
                loadConfig.bufferForPlaybackAfterRebufferMs
            )
            .setTargetBufferBytes(loadConfig.targetBufferBytes)
            .setPrioritizeTimeOverSizeThresholds(loadConfig.prioritizeTimeOverSizeThresholds)
            .setBackBuffer(10_000, true)
            .build()

        val trackSelector = DefaultTrackSelector(appContext).apply {
            setParameters(
                buildUponParameters()
                    .setTunnelingEnabled(false)
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowVideoNonSeamlessAdaptiveness(true)
                    .setExceedVideoConstraintsIfNecessary(true)
            )
        }

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val curPos = _exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: lastKnownPositionMs
                CrashLogManager.logEvent(
                    appContext,
                    "VideoPlayer",
                    "onIsPlayingChanged isPlaying=$isPlaying pos=$curPos"
                )
                _uiState.update { it.copy(isPlaying = isPlaying) }
                val activePlayback = isPlaying || _uiState.value.isRecoveringPlayback || _uiState.value.backgroundAudioOnly
                PlaybackContentionGuard.setVideoPlaybackActive(activePlayback)
                if (isPlaying) {
                    errorRetryStage = 0
                    ioRetryAttempt = 0
                    acquirePlaybackWakeLock("is_playing")
                    runCatching { _exoPlayer?.setSeekParameters(SeekParameters.CLOSEST_SYNC) }
                    scheduleDamagedRecoveryConfirmation()
                    if (isForegroundVisible || _uiState.value.backgroundAudioOnly || _uiState.value.isMiniPlayerActive) {
                        startTicker()
                    }
                } else {
                    confirmDamagedRecoveryJob?.cancel()
                    confirmDamagedRecoveryJob = null
                    tickerJob?.cancel()
                    tickerJob = null
                    persistProgressNow()
                    if (!_uiState.value.isRecoveringPlayback) {
                        releasePlaybackWakeLock("not_playing")
                    }
                }
                refreshBackgroundServiceNotification()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                CrashLogManager.logEvent(
                    appContext,
                    "AudioFocus/Play",
                    "onPlayWhenReadyChanged playWhenReady=$playWhenReady reason=$reason"
                )
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                CrashLogManager.logEvent(
                    appContext,
                    "AudioFocus/Suppress",
                    "onPlaybackSuppressionReasonChanged reason=$playbackSuppressionReason"
                )
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                CrashLogManager.logEvent(
                    appContext,
                    "VideoPlayer",
                    "onAudioSessionIdChanged sessionId=$audioSessionId"
                )
                attachAudioEffects(audioSessionId)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    _uiState.update {
                        it.copy(
                            videoWidth = videoSize.width,
                            videoHeight = videoSize.height
                        )
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                if (!_uiState.value.hasRenderedFirstFrame) {
                    CrashLogManager.logEvent(appContext, "VideoPlayer", "ExoPlayer rendered first video frame")
                }
                _uiState.update {
                    it.copy(
                        hasRenderedFirstFrame = true,
                        videoSurfaceError = null
                    )
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractTracks(tracks)
                maybeApplySavedOrDefaultTracks(tracks)
                _exoPlayer?.let { updateLiveMediaDetailsFromPlayer(it) }
            }

            override fun onCues(cueGroup: CueGroup) {
                val player = _exoPlayer ?: return
                val text = cueGroup.cues.mapNotNull { it.text?.toString()?.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                    .ifEmpty { null }
                embeddedCueText = text
                val playerPos = player.currentPosition.coerceAtLeast(0L)
                embeddedCueHistory.addLast(playerPos to text)
                while (embeddedCueHistory.size > 600) {
                    embeddedCueHistory.removeFirst()
                }
                if (!_uiState.value.externalSubtitlesEnabled) {
                    updateActiveSubtitle(playerPos)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val stateLabel = when (playbackState) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> playbackState.toString()
                }
                CrashLogManager.logEvent(
                    appContext,
                    "VideoPlayer",
                    "onPlaybackStateChanged state=$stateLabel pos=${_exoPlayer?.currentPosition ?: lastKnownPositionMs}"
                )
                val player = _exoPlayer ?: return
                if (playbackState == Player.STATE_BUFFERING) {
                    _uiState.update { it.copy(isBuffering = true) }
                } else if (playbackState == Player.STATE_READY) {
                    if (player.isPlaying) {
                        errorRetryStage = 0
                        ioRetryAttempt = 0
                    }
                    val fps = player.videoFormat?.frameRate?.takeIf { it in 1f..240f } ?: 30f
                    val frameMs = (1000f / fps).roundToLong().coerceIn(8L, 67L)
                    _uiState.update {
                        it.copy(
                            durationMs = player.duration.coerceAtLeast(it.durationMs),
                            detectedFrameDurationMs = frameMs,
                            isBuffering = false,
                            isRecoveringPlayback = false,
                            recoveryAttempt = 0,
                            errorMessage = null,
                            errorDetails = null,
                            isMissingOrUnreadableError = false
                        )
                    }
                    updateLiveMediaDetailsFromPlayer(player)
                    if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                        attachAudioEffects(player.audioSessionId)
                    }
                    _uiState.value.mediaItem?.let { currentItem ->
                        scheduleDeferredMetadataExtraction(currentItem)
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    tickerJob?.cancel()
                    tickerJob = null
                    PlaybackContentionGuard.setVideoPlaybackActive(false)
                    releasePlaybackWakeLock("state_ended")
                    _uiState.update { it.copy(isBuffering = false) }
                    persistProgressNow(forceZero = true)
                    handleVideoEnded()
                    refreshBackgroundServiceNotification()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val player = _exoPlayer
                tickerJob?.cancel()
                tickerJob = null
                confirmDamagedRecoveryJob?.cancel()
                confirmDamagedRecoveryJob = null
                cancelTrackedJob(recoveryJob, "previous_recoveryJob")
                recoveryJob = null

                val item = _uiState.value.mediaItem
                val itemUri = item?.uri.orEmpty()
                val resumePos = (player?.currentPosition ?: lastKnownPositionMs)
                    .coerceAtLeast(maxOf(_positionMs.value, _uiState.value.positionMs))
                    .coerceAtLeast(0L)
                lastKnownPositionMs = resumePos
                persistProgressNow()

                val durationMs = (player?.duration?.takeIf { it > 0 } ?: _uiState.value.durationMs).coerceAtLeast(0L)
                val elapsedSec = if (playbackStartedAtMs > 0L) {
                    ((System.currentTimeMillis() - playbackStartedAtMs) / 1000L).coerceAtLeast(0L)
                } else 0L
                val effectiveDecoder = sessionDecoderOverride ?: _uiState.value.decoderMode
                val rootCause = error.cause ?: error
                lastExoErrorCauseSummary = CrashLogManager.formatExceptionCauseChain(rootCause)

                val details = CrashLogManager.buildPlaybackErrorDetails(
                    errorCodeName = error.errorCodeName,
                    errorCode = error.errorCode,
                    throwable = rootCause,
                    mediaUri = itemUri,
                    positionFormatted = formatSeekTimestamp(resumePos),
                    durationFormatted = formatSeekTimestamp(durationMs),
                    elapsedPlaybackSeconds = elapsedSec,
                    decoderLabel = effectiveDecoder.label,
                    attemptCount = ioRetryAttempt + errorRetryStage + audioFailureStage + damagedRecoveryAttempt,
                    recoveryStep = lastRecoveryStepUsed
                )

                CrashLogManager.logError(
                    appContext,
                    "VideoPlayer",
                    details.replace("\n", " | "),
                    error
                )

                val errCategory = classifyPlaybackError(error.errorCode, error)
                if (errCategory == PlaybackErrorCategory.MISSING_OR_NO_ACCESS) {
                    PlaybackContentionGuard.setVideoPlaybackActive(false)
                    releasePlaybackWakeLock("error_missing_file")
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isRecoveringPlayback = false,
                            recoveryAttempt = 0,
                            isMissingOrUnreadableError = true,
                            errorMessage = "File not found or no access",
                            errorDetails = details
                        )
                    }
                    refreshBackgroundServiceNotification()
                    return
                }

                // Respect user setting: ASK_ME pauses at current position and shows recovery/skip/engine choices
                val damagedAction = _uiState.value.damagedVideoAction
                if (damagedAction == DamagedVideoAction.ASK_ME) {
                    lastRecoveryStepUsed = "Paused at ${formatSeekTimestamp(resumePos)} (When video is damaged = Ask me)"
                    CrashLogManager.logEvent(appContext, "VideoRecovery", "${lastRecoveryStepUsed} uri=$itemUri")
                    PlaybackContentionGuard.setVideoPlaybackActive(false)
                    releasePlaybackWakeLock("damaged_ask_me")
                    _positionMs.value = resumePos
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            positionMs = resumePos,
                            isRecoveringPlayback = false,
                            recoveryAttempt = 0,
                            isMissingOrUnreadableError = false,
                            errorMessage = "Damaged video data at ${formatSeekTimestamp(resumePos)}",
                            errorDetails = details
                        )
                    }
                    refreshBackgroundServiceNotification()
                    return
                }

                // Audio decoder / renderer failure escalation (preserves current position, never resets to 0)
                if (isAudioDecoderFailure(error.errorCode, error) && item != null) {
                    val currentAudio = _uiState.value.audioTracks.firstOrNull { it.isSelected }
                    if (currentAudio != null) {
                        triedAudioTrackKeys.add("${currentAudio.groupIndex}:${currentAudio.trackIndex}")
                    }
                    when (audioFailureStage) {
                        0 -> {
                            audioFailureStage = 1
                            lastRecoveryStepUsed = "Audio retry #1 at ${formatSeekTimestamp(resumePos)}: decoder fallback (SW audio priority)"
                            sessionDecoderOverride = VideoDecoderMode.SOFTWARE
                            _uiState.update {
                                it.copy(
                                    isRecoveringPlayback = true,
                                    recoveryAttempt = 1,
                                    errorMessage = null,
                                    errorDetails = null
                                )
                            }
                            CrashLogManager.logEvent(appContext, "AudioRecovery", lastRecoveryStepUsed!!)
                            rebuildPlayerKeepingPosition(
                                decoderOverride = VideoDecoderMode.SOFTWARE,
                                resumePosMs = resumePos,
                                forcePlay = true
                            )
                            return
                        }
                        1 -> {
                            val nextTrack = nextUntriedAudioTrack(
                                tracks = _uiState.value.audioTracks,
                                isSelected = { it.isSelected },
                                trackKey = { "${it.groupIndex}:${it.trackIndex}" },
                                triedKeys = triedAudioTrackKeys
                            )
                            if (nextTrack != null && player != null) {
                                audioFailureStage = 2
                                triedAudioTrackKeys.add("${nextTrack.groupIndex}:${nextTrack.trackIndex}")
                                lastRecoveryStepUsed = "Audio retry #2 at ${formatSeekTimestamp(resumePos)}: switched audio track to '${nextTrack.label}'"
                                CrashLogManager.logEvent(appContext, "AudioRecovery", lastRecoveryStepUsed!!)
                                _uiState.update {
                                    it.copy(
                                        isRecoveringPlayback = true,
                                        recoveryAttempt = 2,
                                        errorMessage = null,
                                        errorDetails = null
                                    )
                                }
                                recoveryJob = viewModelScope.launch {
                                    delay(250L)
                                    selectAudioTrack(nextTrack)
                                    val fresh = buildFreshMediaItem(item)
                                    player.stop()
                                    player.setMediaItem(fresh, resumePos)
                                    player.prepare()
                                    player.play()
                                    showStatusBanner("Audio track failed, switched to another track", durationMs = 2200L)
                                }
                                return
                            } else {
                                audioFailureStage = 2
                            }
                        }
                    }
                    lastRecoveryStepUsed = "Audio retry #3 at ${formatSeekTimestamp(resumePos)}: auto-switched to compatibility engine (libVLC)"
                    CrashLogManager.logEvent(appContext, "AudioRecovery", lastRecoveryStepUsed!!)
                    switchToCompatibilityEngine(
                        rememberForVideo = true,
                        overridePosMs = resumePos,
                        recoveryNote = lastRecoveryStepUsed
                    )
                    return
                }

                // USE_COMPAT_ENGINE hands over immediately to libVLC at the same position
                if (damagedAction == DamagedVideoAction.USE_COMPAT_ENGINE && item != null) {
                    val step = "Handed over to compatibility engine (libVLC) at ${formatSeekTimestamp(resumePos)}"
                    lastRecoveryStepUsed = step
                    CrashLogManager.logEvent(appContext, "VideoRecovery", "$step uri=$itemUri")
                    switchToCompatibilityEngine(
                        rememberForVideo = true,
                        overridePosMs = resumePos,
                        recoveryNote = step
                    )
                    return
                }

                // SKIP_AUTO (default): progressive forward-skip recovery P+2s, +5s, +10s, +30s, +60s -> libVLC
                if (item != null) {
                    val now = System.currentTimeMillis()
                    val isNewDamagedSpot = damagedRecoveryAttempt == 0 ||
                        (resumePos > damagedSpotBaseMs + 8_000L && (now - lastDamagedSkipAtMs) > 6_000L)
                    if (isNewDamagedSpot) {
                        damagedSpotBaseMs = resumePos
                        damagedRecoveryAttempt = 0
                    }
                    val nextAttempt = damagedRecoveryAttempt + 1
                    damagedRecoveryAttempt = nextAttempt
                    ioRetryAttempt = nextAttempt

                    val isParseOrSourceErr = isContainerOrParseError(error.errorCode, error)
                    val plan = computeSmartRetryPlan(
                        attemptNumber = nextAttempt,
                        currentPositionMs = resumePos,
                        errorCode = error.errorCode,
                        isParseError = isParseOrSourceErr,
                        justResumedOrSeeked = (lastSeekOrResumeAtMs > 0L && (now - lastSeekOrResumeAtMs) <= 6_000L) || elapsedSec <= 6L,
                        alreadyTriedFromStart = triedFromStartOnParseError,
                        usingTolerantExtractors = false,
                        damagedVideoAction = damagedAction,
                        damagedAnchorMs = damagedSpotBaseMs,
                        durationMs = durationMs
                    )
                    lastRecoveryStepUsed = plan.description
                    CrashLogManager.logEvent(
                        appContext,
                        "VideoRecovery",
                        "Error=${error.errorCodeName} pos=${formatSeekTimestamp(resumePos)} anchor=${formatSeekTimestamp(damagedSpotBaseMs)} -> ${plan.description} uri=$itemUri"
                    )

                    if (plan.action == SmartRetryAction.SWITCH_TO_COMPAT_ENGINE) {
                        switchToCompatibilityEngine(
                            rememberForVideo = true,
                            overridePosMs = plan.targetPositionMs,
                            recoveryNote = plan.description
                        )
                        return
                    }

                    pendingDamagedRangeStartMs = damagedSpotBaseMs
                    pendingDamagedRangeEndMs = plan.targetPositionMs
                    lastDamagedSkipAtMs = System.currentTimeMillis()

                    PlaybackContentionGuard.setVideoPlaybackActive(true)
                    acquirePlaybackWakeLock("damaged_skip_$nextAttempt")
                    _positionMs.value = plan.targetPositionMs
                    _uiState.update {
                        it.copy(
                            positionMs = plan.targetPositionMs,
                            isRecoveringPlayback = true,
                            recoveryAttempt = nextAttempt,
                            errorMessage = null,
                            errorDetails = null,
                            isMissingOrUnreadableError = false
                        )
                    }
                    showDamagedSkipNotification()
                    refreshBackgroundServiceNotification()

                    val shouldSwitchToSwCodec = nextAttempt == 1 &&
                        (error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED) &&
                        effectiveDecoder != VideoDecoderMode.SOFTWARE
                    if (shouldSwitchToSwCodec) {
                        sessionDecoderOverride = VideoDecoderMode.SOFTWARE
                    }

                    recoveryJob = viewModelScope.launch {
                        delay(plan.delayMs)
                        val readStatus = mediaRepository.inspectReadStatus(item.uri)
                        if (readStatus != MediaReadStatus.READABLE) {
                            PlaybackContentionGuard.setVideoPlaybackActive(false)
                            releasePlaybackWakeLock("retry_missing_file")
                            _uiState.update {
                                it.copy(
                                    isPlaying = false,
                                    isRecoveringPlayback = false,
                                    recoveryAttempt = 0,
                                    isMissingOrUnreadableError = true,
                                    errorMessage = "File not found or no access",
                                    errorDetails = details
                                )
                            }
                            refreshBackgroundServiceNotification()
                            return@launch
                        }

                        if (shouldSwitchToSwCodec || _exoPlayer == null || currentPlayerTolerantExtractors) {
                            rebuildPlayerKeepingPosition(
                                decoderOverride = if (shouldSwitchToSwCodec) VideoDecoderMode.SOFTWARE else null,
                                resumePosMs = plan.targetPositionMs,
                                forcePlay = true,
                                useTolerantExtractorsOverride = false
                            )
                            return@launch
                        }

                        val p = _exoPlayer!!
                        runCatching {
                            val freshMedia = buildFreshMediaItem(item)
                            lastSeekOrResumeAtMs = System.currentTimeMillis()
                            p.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                            p.stop()
                            p.setMediaItem(freshMedia, plan.targetPositionMs)
                            p.prepare()
                            p.play()
                            CrashLogManager.logEvent(
                                appContext,
                                "VideoRecovery",
                                "Executed ${plan.description} targetPos=${plan.targetPositionMs}ms"
                            )
                        }.onFailure { retryErr ->
                            CrashLogManager.logError(
                                appContext,
                                "VideoRecovery",
                                "Forward skip #$nextAttempt threw at ${plan.targetPositionMs}ms",
                                retryErr
                            )
                            loadVideoAtIndex(_uiState.value.currentIndex, overrideStartPosMs = plan.targetPositionMs)
                        }
                    }
                    return
                }

                PlaybackContentionGuard.setVideoPlaybackActive(false)
                releasePlaybackWakeLock("error_terminal")
                _positionMs.value = resumePos
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        positionMs = resumePos,
                        isRecoveringPlayback = false,
                        recoveryAttempt = 0,
                        isMissingOrUnreadableError = false,
                        errorMessage = "Playback failed (${error.errorCodeName})",
                        errorDetails = details
                    )
                }
                refreshBackgroundServiceNotification()
            }
        }

        val extractorsFactory = buildVideoExtractorsFactory(useTolerantExtractors)
        currentPlayerTolerantExtractors = useTolerantExtractors

        return ExoPlayer.Builder(appContext, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .also { player ->
                player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                activePlayerListener = listener
                player.addListener(listener)
                _exoPlayer = player
                CrashLogManager.logEvent(
                    appContext,
                    "VideoPlayer",
                    "Created ExoPlayer decoder=${decoderMode.label} tolerant=$useTolerantExtractors targetBufMB=${loadConfig.targetBufferBytes / (1024 * 1024)}"
                )
            }
    }

    private fun updateLiveMediaDetailsFromPlayer(player: ExoPlayer) {
        val state = _uiState.value
        val item = state.mediaItem ?: return
        val vFmt = player.videoFormat
        val aFmt = player.audioFormat
        val cur = state.liveMediaDetails
        val bitrateBps = ((vFmt?.bitrate?.takeIf { it > 0 } ?: 0) + (aFmt?.bitrate?.takeIf { it > 0 } ?: 0))
        val bitrateKbps = if (bitrateBps > 0) bitrateBps / 1000 else (cur?.bitrateKbps ?: item.bitrateKbps)
        val resolvedW = vFmt?.width?.takeIf { it > 0 } ?: cur?.width ?: item.width
        val resolvedH = vFmt?.height?.takeIf { it > 0 } ?: cur?.height ?: item.height
        val merged = MediaDetailsInfo(
            format = cur?.format?.ifBlank { item.formatLabel } ?: item.formatLabel,
            mimeType = vFmt?.containerMimeType ?: vFmt?.sampleMimeType ?: cur?.mimeType ?: item.mimeType,
            bitrateKbps = bitrateKbps,
            sampleRateHz = aFmt?.sampleRate?.takeIf { it > 0 } ?: cur?.sampleRateHz ?: 0,
            sizeBytes = cur?.sizeBytes ?: item.sizeBytes,
            filePath = cur?.filePath ?: item.filePath.ifBlank { item.uri },
            durationMs = player.duration.takeIf { it > 0 } ?: cur?.durationMs ?: item.durationMs,
            artist = item.artist,
            album = item.album,
            genre = cur?.genre ?: item.genre,
            year = cur?.year ?: item.year,
            width = resolvedW,
            height = resolvedH,
            videoCodec = MediaEditHelper.friendlyCodecLabel(vFmt?.sampleMimeType).ifBlank { cur?.videoCodec.orEmpty() },
            frameRate = vFmt?.frameRate?.takeIf { it > 0f } ?: cur?.frameRate ?: 0f,
            audioCodec = MediaEditHelper.friendlyCodecLabel(aFmt?.sampleMimeType).ifBlank { cur?.audioCodec.orEmpty() },
            audioChannels = aFmt?.channelCount?.takeIf { it > 0 } ?: cur?.audioChannels ?: 0,
            audioLanguage = aFmt?.language?.uppercase(Locale.US)?.takeIf { it.isNotBlank() } ?: cur?.audioLanguage.orEmpty()
        )
        _uiState.update {
            it.copy(
                liveMediaDetails = merged,
                activeAspectRatioLabel = computeAspectRatioString(resolvedW, resolvedH),
                decoderDetailLabel = computeDecoderDetailLabel(
                    isCompat = it.isUsingCompatibilityEngine,
                    mode = sessionDecoderOverride ?: it.decoderMode
                )
            )
        }
    }

    private fun handleVideoEnded() {
        val state = _uiState.value
        if (state.sleepTimerOption == SleepTimerOption.END_OF_TRACK) {
            onSleepTimerExpired("Stopped at end of video")
            return
        }
        if (state.stopAfterThisVideo) {
            _uiState.update { it.copy(stopAfterThisVideo = false, isPlaying = false) }
            showStatusBanner("Stopped after video")
            return
        }
        if (state.repeatMode == VideoRepeatMode.ONE) {
            seekTo(0L)
            if (_uiState.value.isUsingCompatibilityEngine) {
                compatController?.play()
            } else {
                _exoPlayer?.play()
            }
            return
        }
        if (!state.autoPlayNextEnabled) {
            _uiState.update { it.copy(isPlaying = false) }
            showStatusBanner("Playback finished")
            return
        }
        playNextVideo(autoAdvance = true)
    }

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        val s = _uiState.value
        audioEffectsController.attachToSession(sessionId, s.audioEffects, s.volumePercent)
    }

    private fun releaseLoudnessEnhancer() {
        audioEffectsController.release()
    }

    private fun extractTracks(tracks: Tracks) {
        val audioList = mutableListOf<TrackOption>()
        val textList = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val lang = format.language?.uppercase(Locale.US)
                        val label = listOfNotNull(
                            format.label?.takeIf { it.isNotBlank() },
                            lang,
                            if (format.channelCount > 0) "${format.channelCount}ch" else null
                        ).joinToString(" • ").ifBlank { "Audio Track ${audioList.size + 1}" }
                        audioList.add(
                            TrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                language = lang,
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val lang = format.language?.uppercase(Locale.US)
                        val label = listOfNotNull(
                            format.label?.takeIf { it.isNotBlank() },
                            lang
                        ).joinToString(" • ").ifBlank { "Subtitle ${textList.size + 1}" }
                        textList.add(
                            TrackOption(
                                groupIndex = groupIdx,
                                trackIndex = i,
                                label = label,
                                language = lang,
                                isSelected = group.isTrackSelected(i)
                            )
                        )
                    }
                }
            }
        }
        _uiState.update {
            it.copy(
                audioTracks = audioList,
                embeddedSubtitleTracks = textList,
                audioTrackSummary = formatAudioTrackSummary(audioList),
                subtitleTrackSummary = formatSubtitleTrackSummary(textList, it.externalSubtitleName)
            )
        }
    }

    private fun maybeApplySavedOrDefaultTracks(tracks: Tracks) {
        val saved = pendingTrackRestore
        pendingTrackRestore = null
        val player = _exoPlayer ?: return
        val audioTracks = _uiState.value.audioTracks
        val subTracks = _uiState.value.embeddedSubtitleTracks
        val builder = player.trackSelectionParameters.buildUpon()
        var modified = false

        if (saved != null) {
            val audioMatch = audioTracks.firstOrNull {
                saved.preferredAudioGroupIndex >= 0 &&
                    it.groupIndex == saved.preferredAudioGroupIndex &&
                    it.trackIndex == saved.preferredAudioTrackIndex
            } ?: audioTracks.firstOrNull {
                saved.preferredAudioLabel != null && it.label == saved.preferredAudioLabel
            } ?: audioTracks.firstOrNull {
                saved.preferredAudioLanguage != null && it.language == saved.preferredAudioLanguage
            }
            if (audioMatch != null) {
                tracks.groups.getOrNull(audioMatch.groupIndex)?.let { grp ->
                    builder.setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, listOf(audioMatch.trackIndex)))
                    modified = true
                }
            }

            if (saved.subtitlesDisabled) {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                modified = true
            } else {
                val subMatch = subTracks.firstOrNull {
                    saved.preferredSubtitleGroupIndex >= 0 &&
                        it.groupIndex == saved.preferredSubtitleGroupIndex &&
                        it.trackIndex == saved.preferredSubtitleTrackIndex
                } ?: subTracks.firstOrNull {
                    saved.preferredSubtitleLabel != null && it.label == saved.preferredSubtitleLabel
                } ?: subTracks.firstOrNull {
                    saved.preferredSubtitleLanguage != null && it.language == saved.preferredSubtitleLanguage
                }
                if (subMatch != null) {
                    tracks.groups.getOrNull(subMatch.groupIndex)?.let { grp ->
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        builder.setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, listOf(subMatch.trackIndex)))
                        modified = true
                    }
                }
            }
        } else {
            val defAudio = _uiState.value.defaultAudioLanguage.lowercase(Locale.US)
            if (defAudio != "auto" && defAudio.isNotBlank()) {
                val match = audioTracks.firstOrNull { it.language?.lowercase(Locale.US)?.startsWith(defAudio) == true }
                if (match != null) {
                    tracks.groups.getOrNull(match.groupIndex)?.let { grp ->
                        builder.setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, listOf(match.trackIndex)))
                        modified = true
                    }
                }
            }

            val defSub = _uiState.value.defaultSubtitleLanguage.lowercase(Locale.US)
            if (defSub == "off") {
                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                modified = true
            } else if (defSub != "auto" && defSub.isNotBlank()) {
                val match = subTracks.firstOrNull { it.language?.lowercase(Locale.US)?.startsWith(defSub) == true }
                if (match != null) {
                    tracks.groups.getOrNull(match.groupIndex)?.let { grp ->
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        builder.setOverrideForType(TrackSelectionOverride(grp.mediaTrackGroup, listOf(match.trackIndex)))
                        modified = true
                    }
                }
            }
        }

        if (modified) {
            player.trackSelectionParameters = builder.build()
        }
    }

    fun selectAudioTrack(option: TrackOption) {
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.selectAudioTrack(option.groupIndex)
            persistCurrentVideoPreferences(audioOverride = option)
            return
        }
        val player = _exoPlayer ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(override)
            .build()
        persistCurrentVideoPreferences(audioOverride = option)
    }

    fun selectEmbeddedSubtitleTrack(option: TrackOption?) {
        _uiState.update {
            it.copy(
                externalSubtitlesEnabled = false,
                activeSubtitleText = null,
                subtitleTrackSummary = formatSubtitleTrackSummary(it.embeddedSubtitleTracks, null)
            )
        }
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.selectSubtitleTrack(option?.groupIndex)
            if (option == null) {
                persistCurrentVideoPreferences(subtitleDisabledOverride = true)
            } else {
                persistCurrentVideoPreferences(subtitleOverride = option, subtitleDisabledOverride = false)
            }
            return
        }
        val player = _exoPlayer ?: return
        if (option == null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            persistCurrentVideoPreferences(subtitleDisabledOverride = true)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(override)
                .build()
            persistCurrentVideoPreferences(subtitleOverride = option, subtitleDisabledOverride = false)
        }
    }

    fun loadExternalSubtitle(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val parsed = SubtitleParser.parseFromUri(appContext, uri)
            parsed.onSuccess { cues ->
                if (_uiState.value.isUsingCompatibilityEngine) {
                    compatController?.selectSubtitleTrack(null)
                } else {
                    _exoPlayer?.let { player ->
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                    }
                }
                _uiState.update {
                    it.copy(
                        externalSubtitlesEnabled = true,
                        externalSubtitleName = displayName,
                        externalSubtitleCues = cues,
                        subtitleTrackSummary = formatSubtitleTrackSummary(it.embeddedSubtitleTracks, displayName),
                        errorMessage = null
                    )
                }
                updateActiveSubtitle(currentPlayerPositionMs())
            }.onFailure {
                _uiState.update {
                    it.copy(errorMessage = "Could not parse subtitle file. Choose a valid .srt, .vtt, .ass, or .ssa file.")
                }
            }
        }
    }

    fun adjustSubtitleDelay(deltaMs: Long) {
        _uiState.update {
            val next = (it.subtitleDelayMs + deltaMs).coerceIn(-10_000L, 10_000L)
            it.copy(subtitleDelayMs = next)
        }
        compatController?.setSubtitleDelayMs(_uiState.value.subtitleDelayMs)
        updateActiveSubtitle(currentPlayerPositionMs())
    }

    fun resetSubtitleDelay() {
        _uiState.update { it.copy(subtitleDelayMs = 0L) }
        compatController?.setSubtitleDelayMs(0L)
        updateActiveSubtitle(currentPlayerPositionMs())
    }

    fun setSubtitleSize(size: SubtitleSizeOption) {
        val updatedStyle = _uiState.value.subtitleStyle.copy(fontSizeSp = size.fontSizeSp)
        _uiState.update { it.copy(subtitleSize = size, subtitleStyle = updatedStyle) }
        viewModelScope.launch {
            preferencesRepository.setSubtitleSize(size)
            preferencesRepository.setSubtitleStyle(updatedStyle)
        }
    }

    fun updateSubtitleStyle(transform: (SubtitleStyleConfig) -> SubtitleStyleConfig) {
        val next = transform(_uiState.value.subtitleStyle)
        _uiState.update { it.copy(subtitleStyle = next) }
        viewModelScope.launch { preferencesRepository.setSubtitleStyle(next) }
    }

    fun searchOnlineSubtitles(query: String, languageCode: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingSubtitles = true,
                    onlineSubtitleError = null,
                    onlineSubtitleResults = emptyList()
                )
            }
            val result = SubtitleSearchRepository.searchSubtitles(query, languageCode)
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        isSearchingSubtitles = false,
                        onlineSubtitleResults = list,
                        onlineSubtitleError = if (list.isEmpty()) "No subtitles found for \"$query\". Try editing the title." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingSubtitles = false,
                        onlineSubtitleError = "Search failed: ${err.message ?: "Check internet connection"}"
                    )
                }
            }
        }
    }

    fun downloadAndApplyOnlineSubtitle(item: OnlineSubtitleResult) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingSubtitle = true, onlineSubtitleError = null) }
            val dl = SubtitleSearchRepository.downloadSubtitleToCache(appContext, item)
            dl.onSuccess { (uri, fileName) ->
                val parsed = SubtitleParser.parseFromUri(appContext, uri)
                parsed.onSuccess { cues ->
                    _exoPlayer?.let { player ->
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                    }
                    _uiState.update {
                        it.copy(
                            isDownloadingSubtitle = false,
                            externalSubtitlesEnabled = true,
                            externalSubtitleName = fileName,
                            externalSubtitleCues = cues
                        )
                    }
                    updateActiveSubtitle(_exoPlayer?.currentPosition ?: 0L)
                    showStatusBanner("Loaded subtitle: ${item.title}")
                }.onFailure {
                    _uiState.update {
                        it.copy(
                            isDownloadingSubtitle = false,
                            onlineSubtitleError = "Downloaded file could not be parsed as .srt/.vtt/.ass"
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloadingSubtitle = false,
                        onlineSubtitleError = "Download failed: ${err.message ?: "Network error"}"
                    )
                }
            }
        }
    }

    // Video Audio DSP & Hardware Effects (10-Band EQ, Bass, Virtualizer, Loudness, Mono, Delay)
    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-3000L, 3000L)
        compatController?.setAudioDelayMs(clamped)
        updateAudioEffects { it.copy(audioDelayMs = clamped) }
    }

    fun adjustAudioDelayMs(deltaMs: Long) {
        val next = (_uiState.value.audioEffects.audioDelayMs + deltaMs).coerceIn(-3000L, 3000L)
        setAudioDelayMs(next)
    }

    fun setMonoAudioEnabled(enabled: Boolean) {
        updateAudioEffects { it.copy(monoEnabled = enabled) }
        showStatusBanner(if (enabled) "Mono audio active" else "Stereo audio active")
    }

    fun setVideoEqEnabled(enabled: Boolean) {
        updateAudioEffects { it.copy(eqEnabled = enabled) }
    }

    fun selectVideoEqPreset(presetIndex: Int) {
        val presets = _uiState.value.audioEffects.presets
        val preset = presets.getOrNull(presetIndex) ?: return
        updateAudioEffects {
            it.copy(
                eqEnabled = true,
                selectedPresetIndex = presetIndex,
                bandLevelsMb = preset.bandLevelsMb
            )
        }
    }

    fun setVideoEqBandLevel(bandIndex: Int, levelMb: Int) {
        val clamped = levelMb.coerceIn(-1500, 1500)
        updateAudioEffects { current ->
            val updatedBands = current.bandLevelsMb.toMutableList()
            if (bandIndex in updatedBands.indices) {
                updatedBands[bandIndex] = clamped
            }
            val customIdx = (current.presets.size - 1).coerceAtLeast(0)
            current.copy(
                eqEnabled = true,
                bandLevelsMb = updatedBands,
                selectedPresetIndex = customIdx
            )
        }
    }

    fun setVideoBassBoost(strength: Int) {
        updateAudioEffects { it.copy(bassBoostStrength = strength.coerceIn(0, 1000)) }
    }

    fun setVideoVirtualizer(strength: Int) {
        updateAudioEffects { it.copy(virtualizerStrength = strength.coerceIn(0, 1000)) }
    }

    fun setVideoLoudnessEnhancer(gainMb: Int) {
        updateAudioEffects { it.copy(loudnessEnhancerGainMb = gainMb.coerceIn(0, 1500)) }
    }

    fun resetVideoAudioEffects() {
        updateAudioEffects { VideoAudioEffectsState() }
        showStatusBanner("Video audio settings reset")
    }

    private fun updateAudioEffects(transform: (VideoAudioEffectsState) -> VideoAudioEffectsState) {
        val next = transform(_uiState.value.audioEffects)
        _uiState.update { it.copy(audioEffects = next) }
        audioEffectsController.applyAll(next, _uiState.value.volumePercent)
    }

    // Video Visual Effects & Screenshot
    fun updateVideoEffects(transform: (VideoEffectsConfig) -> VideoEffectsConfig) {
        _uiState.update { state ->
            val next = transform(state.videoEffects)
            state.copy(videoEffects = next)
        }
        syncVideoEffectsToEngine(immediateCompat = false)
        saveCurrentVideoEffects()
    }

    fun applyVideoFilterPreset(preset: VideoFilterPreset) {
        _uiState.update {
            it.copy(videoEffects = VideoEffectsConfig.fromPreset(preset, it.videoEffects))
        }
        syncVideoEffectsToEngine(immediateCompat = true)
        saveCurrentVideoEffects()
        showStatusBanner("Filter: ${preset.label}")
    }

    fun rotateVideo90() {
        _uiState.update { state ->
            val nextRot = (state.videoEffects.rotationDegrees + 90) % 360
            state.copy(videoEffects = state.videoEffects.copy(rotationDegrees = nextRot))
        }
        saveCurrentVideoEffects()
        showStatusBanner("Rotated ${_uiState.value.videoEffects.rotationDegrees}°")
    }

    fun setVideoRotation(degrees: Int) {
        val normalized = ((degrees % 360) + 360) % 360
        _uiState.update { state ->
            state.copy(videoEffects = state.videoEffects.copy(rotationDegrees = normalized))
        }
        saveCurrentVideoEffects()
        showStatusBanner("Rotated ${normalized}°")
    }

    fun toggleFlipHorizontal() {
        _uiState.update {
            val next = !it.videoEffects.flipHorizontal
            it.copy(videoEffects = it.videoEffects.copy(flipHorizontal = next))
        }
        saveCurrentVideoEffects()
    }

    fun toggleFlipVertical() {
        _uiState.update {
            val next = !it.videoEffects.flipVertical
            it.copy(videoEffects = it.videoEffects.copy(flipVertical = next))
        }
        saveCurrentVideoEffects()
    }

    fun setBackgroundFillEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(videoEffects = it.videoEffects.copy(backgroundFillEnabled = enabled))
        }
        saveCurrentVideoEffects()
        showStatusBanner(if (enabled) "Background fill on" else "Background fill off")
    }

    fun toggleZoomToFill() {
        val next = if (_uiState.value.aspectRatioMode == AspectRatioMode.FILL) {
            AspectRatioMode.FIT
        } else {
            AspectRatioMode.FILL
        }
        setAspectRatio(next)
    }

    fun setApplyEffectsGlobally(enabled: Boolean) {
        _uiState.update { it.copy(applyEffectsGlobally = enabled) }
        val encoded = VideoEffectsConfig.encodeToJson(_uiState.value.videoEffects)
        globalVideoEffectsJson = encoded
        viewModelScope.launch {
            preferencesRepository.setVideoEffectsApplyGlobally(enabled)
            if (enabled) {
                preferencesRepository.setGlobalVideoEffectsJson(encoded)
            }
        }
        showStatusBanner(
            if (enabled) "Applying effects to all videos" else "Effects saved per video"
        )
    }

    fun resetVideoEffects() {
        _uiState.update { it.copy(videoEffects = VideoEffectsConfig()) }
        syncVideoEffectsToEngine(immediateCompat = true)
        saveCurrentVideoEffects()
        showStatusBanner("Video effects reset")
    }

    private fun resolveEffectsForLoadedVideo(
        prefs: com.example.data.repository.UserPreferences,
        savedPrefs: VideoPreferencesEntity?
    ): VideoEffectsConfig {
        val rawJson = if (prefs.videoEffectsApplyGlobally) {
            prefs.globalVideoEffectsJson
        } else {
            savedPrefs?.videoEffectsJson.orEmpty()
        }
        return VideoEffectsConfig.decodeFromJson(rawJson)
            ?: VideoEffectsConfig.fromPreset(prefs.defaultVideoEffectsPreset)
    }

    private fun saveCurrentVideoEffects() {
        val state = _uiState.value
        val encoded = VideoEffectsConfig.encodeToJson(state.videoEffects)
        if (state.applyEffectsGlobally) {
            globalVideoEffectsJson = encoded
            viewModelScope.launch {
                preferencesRepository.setGlobalVideoEffectsJson(encoded)
            }
            return
        }
        val uri = state.mediaItem?.uri ?: return
        viewModelScope.launch {
            val existing = mediaRepository.getVideoPreferences(uri)
            val entity = (existing ?: VideoPreferencesEntity(mediaUri = uri)).copy(
                videoEffectsJson = encoded,
                updatedAt = System.currentTimeMillis()
            )
            mediaRepository.saveVideoPreferences(entity)
        }
    }

    private fun applyExoVideoEffectsList(player: ExoPlayer?, forceApply: Boolean = false) {
        val p = player ?: return
        val state = _uiState.value
        val shouldAttach = !state.thermalEffectsDisabled && state.videoEffects.hasColorShaderEffects
        if (!forceApply && shouldAttach == exoShaderEffectAttached) return
        exoShaderEffectAttached = shouldAttach
        val effectsList = PixashMedia3VideoEffect.buildEffectsList(
            config = state.videoEffects,
            thermalOrBatteryDisabled = state.thermalEffectsDisabled,
            effectInstance = media3VideoEffect
        )
        runCatching { p.setVideoEffects(effectsList) }
            .onFailure { err ->
                CrashLogManager.logError(appContext, "VideoEffects", "setVideoEffects failed", err)
            }
    }

    private fun syncVideoEffectsToEngine(immediateCompat: Boolean) {
        val state = _uiState.value
        if (state.isUsingCompatibilityEngine) {
            compatEffectsSyncJob?.cancel()
            val delayMs = if (immediateCompat) 0L else 280L
            compatEffectsSyncJob = viewModelScope.launch {
                if (delayMs > 0L) delay(delayMs)
                val latest = _uiState.value
                if (!latest.isUsingCompatibilityEngine) return@launch
                val cfg = if (latest.thermalEffectsDisabled) {
                    VideoEffectsConfig(
                        rotationDegrees = latest.videoEffects.rotationDegrees,
                        flipHorizontal = latest.videoEffects.flipHorizontal,
                        flipVertical = latest.videoEffects.flipVertical,
                        backgroundFillEnabled = latest.videoEffects.backgroundFillEnabled
                    )
                } else {
                    latest.videoEffects
                }
                compatController?.updateVideoEffects(cfg)
            }
        } else {
            applyExoVideoEffectsList(_exoPlayer, forceApply = false)
        }
    }

    private fun registerPowerAndThermalMonitors() {
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                evaluatePowerAndThermalEffects(showNotice = true)
            }
        }
        powerSaveReceiver = receiver
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = PowerManager.OnThermalStatusChangedListener { _ ->
                Handler(Looper.getMainLooper()).post {
                    evaluatePowerAndThermalEffects(showNotice = true)
                }
            }
            thermalStatusListener = listener
            runCatching { powerManager.addThermalStatusListener(listener) }
        }
    }

    private fun unregisterPowerAndThermalMonitors() {
        powerSaveReceiver?.let { receiver ->
            runCatching { appContext.unregisterReceiver(receiver) }
        }
        powerSaveReceiver = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (thermalStatusListener as? PowerManager.OnThermalStatusChangedListener)?.let { listener ->
                runCatching { powerManager.removeThermalStatusListener(listener) }
            }
        }
        thermalStatusListener = null
    }

    private fun evaluatePowerAndThermalEffects(showNotice: Boolean) {
        val isPowerSave = runCatching { powerManager.isPowerSaveMode }.getOrDefault(false)
        val isThermalThrottled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE }
                .getOrDefault(false)
        } else {
            false
        }
        val shouldDisable = isPowerSave || isThermalThrottled
        val reason = when {
            isThermalThrottled -> "Device is warm — video shader effects paused"
            isPowerSave -> "Battery Saver active — video shader effects paused"
            else -> null
        }
        val prevState = _uiState.value
        val wasDisabled = prevState.thermalEffectsDisabled
        _uiState.update {
            it.copy(
                thermalEffectsDisabled = shouldDisable,
                thermalDisableReason = reason
            )
        }
        if (shouldDisable != wasDisabled) {
            syncVideoEffectsToEngine(immediateCompat = true)
            if (shouldDisable && showNotice && prevState.videoEffects.hasColorShaderEffects && reason != null) {
                showStatusBanner(reason, durationMs = 3000L)
                Handler(Looper.getMainLooper()).post {
                    runCatching { Toast.makeText(appContext, reason, Toast.LENGTH_SHORT).show() }
                }
            } else if (!shouldDisable && wasDisabled && prevState.videoEffects.hasColorShaderEffects) {
                showStatusBanner("Video effects restored", durationMs = 1800L)
            }
        }
    }

    fun beginHoldSpeed() {
        val state = _uiState.value
        if (!state.gestureHoldSpeedEnabled || state.isLocked || !state.isPlaying) return
        if (state.isHoldSpeedActive) return
        preHoldPlaybackSpeed = state.playbackSpeed
        val targetSpeed = normalizeHoldSpeedStep(state.defaultHoldSpeedValue)
        _uiState.update {
            it.copy(
                isHoldSpeedActive = true,
                holdSpeedCurrent = targetSpeed
            )
        }
        applyTemporaryHoldSpeed(targetSpeed)
    }

    fun stepHoldSpeed(stepDirectionOrTarget: Float, isAbsoluteSpeed: Boolean = true) {
        val state = _uiState.value
        if (!state.isHoldSpeedActive || !state.gestureHoldSlideSpeedEnabled) return
        val nextSpeed = normalizeHoldSpeedStep(stepDirectionOrTarget)
        if (abs(nextSpeed - state.holdSpeedCurrent) < 0.05f && isAbsoluteSpeed) return
        _uiState.update { it.copy(holdSpeedCurrent = nextSpeed) }
        applyTemporaryHoldSpeed(nextSpeed)
    }

    fun endHoldSpeed() {
        endHoldSpeedInternal(restorePlayback = true)
    }

    private fun endHoldSpeedInternal(restorePlayback: Boolean) {
        val wasActive = _uiState.value.isHoldSpeedActive
        val restoreSpeed = (preHoldPlaybackSpeed ?: _uiState.value.playbackSpeed).coerceIn(0.25f, 4.0f)
        preHoldPlaybackSpeed = null
        val hadMutedForHighSpeed = holdAudioMutedByHighSpeed
        holdAudioMutedByHighSpeed = false

        if (wasActive) {
            _uiState.update {
                it.copy(
                    isHoldSpeedActive = false,
                    holdSpeedCurrent = it.defaultHoldSpeedValue
                )
            }
        }
        if (!restorePlayback) return
        if (wasActive) {
            if (_uiState.value.isUsingCompatibilityEngine) {
                compatController?.setRate(restoreSpeed)
            } else {
                _exoPlayer?.setPlaybackParameters(PlaybackParameters(restoreSpeed, 1.0f))
            }
        }
        if (hadMutedForHighSpeed) {
            val volPercent = _uiState.value.volumePercent
            if (_uiState.value.isUsingCompatibilityEngine) {
                compatController?.setVolumePercent(volPercent)
            } else {
                _exoPlayer?.volume = 1.0f
                applyVolumeBoost(volPercent)
            }
        }
    }

    private fun applyTemporaryHoldSpeed(speed: Float) {
        val safeSpeed = normalizeHoldSpeedStep(speed)
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.setRate(safeSpeed)
        } else {
            _exoPlayer?.setPlaybackParameters(PlaybackParameters(safeSpeed, 1.0f))
        }
        val shouldMuteAudio = _uiState.value.holdMuteAbove4x && safeSpeed > 4.0f
        if (shouldMuteAudio != holdAudioMutedByHighSpeed) {
            holdAudioMutedByHighSpeed = shouldMuteAudio
            if (_uiState.value.isUsingCompatibilityEngine) {
                compatController?.setVolumePercent(if (shouldMuteAudio) 0 else _uiState.value.volumePercent)
            } else {
                _exoPlayer?.volume = if (shouldMuteAudio) 0f else 1.0f
                if (!shouldMuteAudio) {
                    applyVolumeBoost(_uiState.value.volumePercent)
                }
            }
        }
    }

    private fun computeDecoderDetailLabel(isCompat: Boolean, mode: VideoDecoderMode): String {
        return when {
            isCompat -> "libVLC"
            mode == VideoDecoderMode.SOFTWARE -> "SW"
            else -> "HW"
        }
    }

    private fun computeAspectRatioString(width: Int, height: Int): String {
        if (width <= 0 || height <= 0) return ""
        val gcd = gcdInt(width, height).coerceAtLeast(1)
        val rw = width / gcd
        val rh = height / gcd
        if (rw <= 32 && rh <= 32) return "$rw:$rh"
        val ratio = width.toFloat() / height.toFloat()
        return when {
            abs(ratio - (16f / 9f)) < 0.05f -> "16:9"
            abs(ratio - (4f / 3f)) < 0.05f -> "4:3"
            abs(ratio - (21f / 9f)) < 0.08f -> "21:9"
            else -> String.format(Locale.US, "%.2f:1", ratio)
        }
    }

    private fun gcdInt(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x
    }

    private fun formatAudioTrackSummary(tracks: List<TrackOption>): String {
        if (tracks.isEmpty()) return "None"
        val selected = tracks.firstOrNull { it.isSelected }?.label
        return if (tracks.size == 1) {
            tracks.first().label
        } else {
            val head = selected ?: tracks.first().label
            "$head (+${tracks.size - 1} more)"
        }
    }

    private fun formatSubtitleTrackSummary(
        embedded: List<TrackOption>,
        externalName: String?
    ): String {
        val parts = mutableListOf<String>()
        if (!externalName.isNullOrBlank()) {
            parts.add("Ext: $externalName")
        }
        if (embedded.isNotEmpty()) {
            val sel = embedded.firstOrNull { it.isSelected }?.label ?: embedded.first().label
            parts.add(if (embedded.size == 1) sel else "$sel (${embedded.size} embedded)")
        }
        return if (parts.isEmpty()) "None" else parts.joinToString(" • ")
    }

    fun saveVideoScreenshot(textureView: TextureView?) {
        if (textureView == null) {
            showStatusBanner("Video surface not ready for screenshot")
            return
        }
        val title = _uiState.value.mediaItem?.title ?: "Pixash_Video"
        val effects = _uiState.value.videoEffects
        viewModelScope.launch {
            val result = VideoEffectsUtils.captureAndSaveScreenshot(
                context = appContext,
                textureView = textureView,
                effects = effects,
                videoTitle = title
            )
            result.onSuccess { savedPath ->
                showStatusBanner("Saved: $savedPath")
            }.onFailure { err ->
                showStatusBanner("Screenshot failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.isHoldSpeedActive) {
            endHoldSpeedInternal(restorePlayback = true)
        }
        if (_uiState.value.isUsingCompatibilityEngine) {
            val ctrl = compatController ?: return
            if (ctrl.isPlaying()) ctrl.pause() else ctrl.play()
            return
        }
        val player = _exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun setPositionUpdatesPaused(paused: Boolean) {
        isPositionUpdatesPaused = paused
    }

    fun seekTo(positionMs: Long, useExactSeek: Boolean = false) {
        lastSeekOrResumeAtMs = System.currentTimeMillis()
        // Manual seek establishes a fresh anchor if an error later occurs
        damagedRecoveryAttempt = 0
        damagedSpotBaseMs = 0L
        pendingDamagedRangeStartMs = null
        pendingDamagedRangeEndMs = null
        compatForwardSkipAttempt = 0
        confirmDamagedRecoveryJob?.cancel()
        confirmDamagedRecoveryJob = null
        seekVerifyJob?.cancel()
        seekVerifyJob = null

        val fallbackItemDur = _uiState.value.mediaItem?.durationMs?.takeIf { it > 0L } ?: 0L

        if (_uiState.value.isUsingCompatibilityEngine) {
            val ctrl = compatController ?: return
            val maxDur = ctrl.durationMs().takeIf { it > 0L && it != C.TIME_UNSET }
                ?: _uiState.value.durationMs.takeIf { it > 0L && it != C.TIME_UNSET }
                ?: fallbackItemDur
            val clamped = clampSeekTargetMs(positionMs, maxDur)
            CrashLogManager.logEvent(
                appContext,
                "Seek",
                "target=${clamped}ms (${formatSeekTimestamp(clamped)}) dur=${maxDur}ms engine=libVLC uri=${_uiState.value.mediaItem?.uri}"
            )
            ctrl.seekTo(clamped)
            lastKnownPositionMs = clamped
            _positionMs.value = clamped
            _uiState.update {
                it.copy(
                    positionMs = clamped,
                    durationMs = if (maxDur > 0L) maxDur else it.durationMs
                )
            }
            updateActiveSubtitle(clamped)
            seekVerifyJob = viewModelScope.launch {
                delay(750L)
                if (!_uiState.value.isUsingCompatibilityEngine) return@launch
                val resulting = ctrl.currentPositionMs()
                CrashLogManager.logEvent(
                    appContext,
                    "Seek",
                    "verified target=${clamped}ms resulting=${resulting}ms engine=libVLC"
                )
            }
            return
        }
        val player = _exoPlayer ?: return
        val maxDur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            ?: _uiState.value.durationMs.takeIf { it > 0L && it != C.TIME_UNSET }
            ?: fallbackItemDur
        val clamped = clampSeekTargetMs(positionMs, maxDur)
        if (currentPlayerTolerantExtractors) {
            sessionUseTolerantExtractors = false
            rebuildPlayerKeepingPosition(
                resumePosMs = clamped,
                forcePlay = player.playWhenReady,
                useTolerantExtractorsOverride = false
            )
            return
        }
        CrashLogManager.logEvent(
            appContext,
            "Seek",
            "target=${clamped}ms (${formatSeekTimestamp(clamped)}) dur=${maxDur}ms engine=ExoPlayer uri=${_uiState.value.mediaItem?.uri}"
        )
        embeddedCueHistory.clear()
        player.setSeekParameters(if (useExactSeek) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC)
        player.seekTo(clamped)
        lastKnownPositionMs = clamped
        _positionMs.value = clamped
        _uiState.update {
            it.copy(
                positionMs = clamped,
                durationMs = if (maxDur > 0L) maxDur else it.durationMs
            )
        }
        updateActiveSubtitle(clamped)

        val seekUri = _uiState.value.mediaItem?.uri
        val maxWaitChecks = 10
        seekVerifyJob = viewModelScope.launch {
            var checks = 0
            while (checks < maxWaitChecks) {
                delay(200L)
                checks++
                val activePlayer = _exoPlayer ?: return@launch
                if (_uiState.value.isUsingCompatibilityEngine) return@launch
                if (_uiState.value.mediaItem?.uri != seekUri) return@launch
                if (activePlayer.playbackState != Player.STATE_BUFFERING &&
                    activePlayer.playbackState != Player.STATE_IDLE
                ) {
                    if (checks >= 2) break
                }
            }
            val activePlayer = _exoPlayer ?: return@launch
            if (_uiState.value.isUsingCompatibilityEngine) return@launch
            if (_uiState.value.mediaItem?.uri != seekUri) return@launch
            val actualPos = activePlayer.currentPosition.coerceAtLeast(0L)
            val resolvedDur = activePlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: maxDur
            val readyOrPlaying = activePlayer.playbackState == Player.STATE_READY || activePlayer.isPlaying
            val isEnded = activePlayer.playbackState == Player.STATE_ENDED
            val hasError = _uiState.value.errorMessage != null
            val needsCompat = shouldFallbackToCompatAfterSeek(
                targetMs = clamped,
                actualPosMs = actualPos,
                durationMs = resolvedDur,
                isReadyOrPlaying = readyOrPlaying,
                isEnded = isEnded,
                hasError = hasError
            )
            CrashLogManager.logEvent(
                appContext,
                "Seek",
                "verified target=${clamped}ms resulting=${actualPos}ms dur=${resolvedDur}ms state=${activePlayer.playbackState} engine=ExoPlayer result=${if (needsCompat) "STUCK_SWITCH_VLC" else "OK"}"
            )
            if (needsCompat) {
                val note = "Switched to libVLC after ExoPlayer seek stalled at ${formatSeekTimestamp(actualPos)} for target ${formatSeekTimestamp(clamped)}"
                switchToCompatibilityEngine(
                    rememberForVideo = true,
                    overridePosMs = clamped,
                    recoveryNote = note
                )
                showStatusBanner("Switched to compatibility engine for MKV seeking")
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        val current = currentPlayerPositionMs()
        seekTo(current + deltaMs)
    }

    fun seekStep(forward: Boolean) {
        val stepMs = _uiState.value.seekStepSeconds.coerceIn(1, 120) * 1000L
        seekBy(if (forward) stepMs else -stepMs)
    }

    fun toggleMute() {
        val cur = _uiState.value.volumePercent
        if (_uiState.value.isMuted || cur == 0) {
            val target = volumeBeforeMute.coerceIn(10, 200)
            _uiState.update { it.copy(isMuted = false) }
            setVolumePercent(target)
            showStatusBanner("Unmuted ($target%)")
        } else {
            volumeBeforeMute = cur
            _uiState.update { it.copy(isMuted = true) }
            setVolumePercent(0)
            showStatusBanner("Muted")
        }
    }

    // Chapters & Bookmarks
    fun addBookmarkAtCurrentPosition(label: String) {
        val uri = _uiState.value.mediaItem?.uri ?: return
        val pos = (_exoPlayer?.currentPosition ?: maxOf(_positionMs.value, _uiState.value.positionMs)).coerceAtLeast(0L)
        viewModelScope.launch {
            val finalLabel = label.trim().ifBlank { "Bookmark ${formatSeekTimestamp(pos)}" }
            mediaRepository.addBookmark(uri, finalLabel, pos)
            showStatusBanner("Bookmarked ${formatSeekTimestamp(pos)}")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            mediaRepository.deleteBookmark(id)
            showStatusBanner("Bookmark removed")
        }
    }

    fun jumpToChapter(chapter: VideoChapter) {
        seekTo(chapter.startMs)
        showStatusBanner("Chapter: ${chapter.title}")
    }

    // Queue Management
    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        videoQueueManager.reorder(fromIndex, toIndex)
    }

    fun removeFromQueue(index: Int) {
        val wasCurrent = index == _uiState.value.currentIndex
        videoQueueManager.removeAt(index)
        if (wasCurrent && _uiState.value.playlist.isNotEmpty()) {
            loadVideoAtIndex(_uiState.value.currentIndex.coerceAtMost(_uiState.value.playlist.lastIndex), 0L)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        if (index in _uiState.value.playlist.indices) {
            loadVideoAtIndex(index, overrideStartPosMs = 0L)
        }
    }

    fun playNextInQueue(item: MediaItemModel) {
        videoQueueManager.playNext(item)
        showStatusBanner("Playing next: ${item.title}")
    }

    fun addToQueue(item: MediaItemModel) {
        videoQueueManager.addToQueue(item)
        showStatusBanner("Added to queue: ${item.title}")
    }

    @OptIn(UnstableApi::class)
    fun stepFrame(forward: Boolean) {
        val stepMs = _uiState.value.detectedFrameDurationMs.coerceAtLeast(16L)
        if (_uiState.value.isUsingCompatibilityEngine) {
            val ctrl = compatController ?: return
            if (ctrl.isPlaying()) ctrl.pause()
            seekTo(ctrl.currentPositionMs() + if (forward) stepMs else -stepMs, useExactSeek = true)
            showStatusBanner(if (forward) "+1 Frame" else "-1 Frame")
            return
        }
        val player = _exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        }
        val cur = currentPlayerPositionMs()
        val target = cur + if (forward) stepMs else -stepMs
        seekTo(target, useExactSeek = true)
        showStatusBanner(if (forward) "+1 Frame" else "-1 Frame")
    }

    fun jumpToTimeInput(rawInput: String): Boolean {
        val maxDur = _uiState.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val targetMs = parseJumpTimestampToMs(rawInput, maxDur) ?: return false
        seekTo(targetMs)
        showStatusBanner("Jumped to ${formatSeekTimestamp(targetMs)}")
        return true
    }

    fun startOver() {
        seekTo(0L)
        _uiState.update { it.copy(showResumeBanner = false) }
    }

    // Playlist & Queue Controls
    fun playPreviousVideo(forcePrevious: Boolean = false) {
        val state = _uiState.value
        val playerPos = currentPlayerPositionMs()
        if (!forcePrevious && playerPos > 4_000L) {
            seekTo(0L)
            return
        }
        val prevIdx = resolveAdjacentIndex(forward = false) ?: run {
            seekTo(0L)
            return
        }
        loadVideoAtIndex(prevIdx, overrideStartPosMs = 0L)
    }

    fun playNextVideo(autoAdvance: Boolean = false) {
        val nextIdx = resolveAdjacentIndex(forward = true)
        if (nextIdx != null) {
            loadVideoAtIndex(nextIdx, overrideStartPosMs = 0L)
        } else if (!autoAdvance) {
            showStatusBanner("End of video list")
        }
    }

    private fun resolveAdjacentIndex(forward: Boolean): Int? {
        val state = _uiState.value
        val size = state.playlist.size
        if (size <= 1) {
            return if (state.repeatMode == VideoRepeatMode.ALL && size == 1) 0 else null
        }

        return if (state.shuffleEnabled && shuffleOrder.size == size) {
            val posInShuffle = shuffleOrder.indexOf(state.currentIndex).coerceAtLeast(0)
            val nextShufflePos = if (forward) posInShuffle + 1 else posInShuffle - 1
            when {
                nextShufflePos in shuffleOrder.indices -> shuffleOrder[nextShufflePos]
                state.repeatMode == VideoRepeatMode.ALL -> {
                    if (forward) shuffleOrder.first() else shuffleOrder.last()
                }
                else -> null
            }
        } else {
            val candidate = if (forward) state.currentIndex + 1 else state.currentIndex - 1
            when {
                candidate in state.playlist.indices -> candidate
                state.repeatMode == VideoRepeatMode.ALL -> {
                    if (forward) 0 else state.playlist.lastIndex
                }
                else -> null
            }
        }
    }

    private fun buildShuffleOrder(size: Int, anchorIndex: Int): List<Int> {
        if (size <= 0) return emptyList()
        val others = (0 until size).filter { it != anchorIndex }.shuffled()
        return listOf(anchorIndex.coerceIn(0, size - 1)) + others
    }

    fun toggleShuffle() {
        val state = _uiState.value
        val nextShuffle = !state.shuffleEnabled
        if (nextShuffle) {
            shuffleOrder = buildShuffleOrder(state.playlist.size, state.currentIndex)
        }
        _uiState.update { it.copy(shuffleEnabled = nextShuffle) }
        updateQueueNavFlags()
        showStatusBanner(if (nextShuffle) "Shuffle On" else "Shuffle Off")
    }

    fun cycleRepeatMode() {
        val modes = VideoRepeatMode.entries
        val next = modes[(modes.indexOf(_uiState.value.repeatMode) + 1) % modes.size]
        _uiState.update { it.copy(repeatMode = next) }
        updateQueueNavFlags()
        showStatusBanner(next.label)
    }

    fun toggleStopAfterThisVideo() {
        val next = !_uiState.value.stopAfterThisVideo
        _uiState.update { it.copy(stopAfterThisVideo = next) }
        showStatusBanner(if (next) "Will stop after this video" else "Stop-after-video off")
    }

    private fun updateQueueNavFlags() {
        val state = _uiState.value
        val size = state.playlist.size
        val hasPrev = size > 1 && (state.repeatMode == VideoRepeatMode.ALL || state.shuffleEnabled || state.currentIndex > 0)
        val hasNext = size > 1 && (state.repeatMode == VideoRepeatMode.ALL || state.shuffleEnabled || state.currentIndex < size - 1)
        val queueLabel = if (size > 0) "${(state.currentIndex + 1).coerceIn(1, size)} / $size" else ""
        _uiState.update {
            it.copy(
                hasPreviousVideo = hasPrev,
                hasNextVideo = hasNext,
                queuePositionLabel = queueLabel
            )
        }
    }

    // A-B Repeat Loop
    fun setAbPointA() {
        val pos = (_exoPlayer?.currentPosition ?: maxOf(_positionMs.value, _uiState.value.positionMs)).coerceAtLeast(0L)
        _uiState.update { state ->
            val currentB = state.abRepeatBMs
            state.copy(
                abRepeatAMs = pos,
                abRepeatBMs = if (currentB != null && currentB <= pos + 300L) null else currentB
            )
        }
        showStatusBanner("Point A: ${formatSeekTimestamp(pos)}")
    }

    fun setAbPointB() {
        val currentA = _uiState.value.abRepeatAMs
        if (currentA == null) {
            setAbPointA()
            return
        }
        val pos = (_exoPlayer?.currentPosition ?: maxOf(_positionMs.value, _uiState.value.positionMs)).coerceAtLeast(0L)
        if (pos <= currentA + 300L) {
            showStatusBanner("Move past Point A to set Point B")
            return
        }
        _uiState.update { it.copy(abRepeatBMs = pos) }
        showStatusBanner("A-B Loop: ${formatSeekTimestamp(currentA)} → ${formatSeekTimestamp(pos)}")
    }

    fun clearAbRepeat() {
        _uiState.update { it.copy(abRepeatAMs = null, abRepeatBMs = null) }
        showStatusBanner("A-B Loop Cleared")
    }

    fun cycleAbRepeat() {
        val state = _uiState.value
        when {
            state.abRepeatAMs == null -> setAbPointA()
            state.abRepeatBMs == null -> setAbPointB()
            else -> clearAbRepeat()
        }
    }

    // Playback Speed 0.25x..4.0x preserving audio pitch
    fun setPlaybackSpeed(speed: Float) {
        if (_uiState.value.isHoldSpeedActive) {
            endHoldSpeedInternal(restorePlayback = false)
        }
        val clamped = ((speed * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.setRate(clamped)
        } else {
            _exoPlayer?.setPlaybackParameters(PlaybackParameters(clamped, 1.0f))
        }
        _uiState.update { it.copy(playbackSpeed = clamped) }
        persistCurrentVideoPreferences()
    }

    // Aspect Ratio
    fun cycleAspectRatio() {
        val modes = AspectRatioMode.entries
        val nextIdx = (modes.indexOf(_uiState.value.aspectRatioMode) + 1) % modes.size
        setAspectRatio(modes[nextIdx])
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _uiState.update { it.copy(aspectRatioMode = mode) }
        applyCompatAspectRatio(mode)
        persistCurrentVideoPreferences()
        showStatusBanner(mode.label, durationMs = 1000L)
    }

    private fun applyCompatAspectRatio(mode: AspectRatioMode) {
        val ratioTag = when (mode) {
            AspectRatioMode.RATIO_16_9 -> "16:9"
            AspectRatioMode.RATIO_4_3 -> "4:3"
            AspectRatioMode.RATIO_21_9 -> "21:9"
            else -> null
        }
        compatController?.setAspectRatioTag(ratioTag)
    }

    fun cycleOrientation() {
        _uiState.update {
            val modes = OrientationMode.entries
            val nextIdx = (modes.indexOf(it.orientationMode) + 1) % modes.size
            it.copy(orientationMode = modes[nextIdx])
        }
    }

    fun toggleLock() {
        _uiState.update { it.copy(isLocked = !it.isLocked) }
    }

    fun toggleNightMode() {
        val next = !_uiState.value.isNightModeEnabled
        _uiState.update { it.copy(isNightModeEnabled = next) }
        showStatusBanner(if (next) "Night Mode On" else "Night Mode Off")
    }

    fun setNightDimAlpha(alpha: Float) {
        _uiState.update { it.copy(nightDimAlpha = alpha.coerceIn(0.15f, 0.80f)) }
    }

    // Volume + Optional Boost (0..100% by default, up to configured maxPercent when enabled)
    fun setVolumePercent(percent: Int) {
        val maxVolPercent = _uiState.value.volumeBoostOption.maxPercent
        val clamped = percent.coerceIn(0, maxVolPercent)
        if (clamped > 0) volumeBeforeMute = clamped
        _uiState.update { it.copy(volumePercent = clamped, isMuted = clamped == 0) }
        applyVolumeBoost(clamped)
    }

    private fun applyVolumeBoost(percent: Int) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val streamFraction = (percent.coerceIn(0, 100) / 100f)
        val targetStreamVol = (streamFraction * maxVol).roundToInt().coerceIn(0, maxVol)
        if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) != targetStreamVol) {
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStreamVol, 0)
            }
        }
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.setVolumePercent(percent)
        } else {
            audioEffectsController.applyAll(_uiState.value.audioEffects, percent)
        }
    }

    // Sleep Timer
    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null

        when (option) {
            SleepTimerOption.OFF -> {
                _uiState.update {
                    it.copy(
                        sleepTimerOption = SleepTimerOption.OFF,
                        sleepRemainingSeconds = 0,
                        sleepTotalMinutes = 0
                    )
                }
            }
            SleepTimerOption.END_OF_TRACK -> {
                _uiState.update {
                    it.copy(
                        sleepTimerOption = SleepTimerOption.END_OF_TRACK,
                        sleepRemainingSeconds = 0,
                        sleepTotalMinutes = 0
                    )
                }
                showStatusBanner("Sleep timer: End of video")
            }
            SleepTimerOption.CUSTOM -> Unit
            else -> startSleepCountdown(option.minutes, option)
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 240)
        val matched = SleepTimerOption.entries.firstOrNull { it.minutes == clamped } ?: SleepTimerOption.CUSTOM
        startSleepCountdown(clamped, matched)
    }

    private fun startSleepCountdown(minutes: Int, option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        val totalSeconds = minutes * 60
        _uiState.update {
            it.copy(
                sleepTimerOption = option,
                sleepRemainingSeconds = totalSeconds,
                sleepTotalMinutes = minutes
            )
        }
        showStatusBanner("Sleep timer: ${minutes}m")

        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _uiState.update { it.copy(sleepRemainingSeconds = remaining) }
            }
            if (isActive && remaining <= 0) {
                onSleepTimerExpired("Sleep timer finished — playback paused")
            }
        }
    }

    private fun onSleepTimerExpired(message: String) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        pauseActiveEngine()
        persistProgressNow()
        _uiState.update {
            it.copy(
                sleepTimerOption = SleepTimerOption.OFF,
                sleepRemainingSeconds = 0,
                sleepTotalMinutes = 0
            )
        }
        showStatusBanner(message)
    }

    // Background Audio-Only Mode & Auto-PiP & Decoder Settings
    fun toggleBackgroundAudioOnly() {
        setBackgroundAudioOnly(!_uiState.value.backgroundAudioOnly)
    }

    fun setBackgroundAudioOnly(enabled: Boolean) {
        if (_uiState.value.isUsingCompatibilityEngine) {
            compatController?.setVideoOutputDisabled(enabled)
        } else {
            val player = _exoPlayer
            if (player != null) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, enabled)
                    .build()
            }
        }
        _uiState.update { it.copy(backgroundAudioOnly = enabled) }
        refreshBackgroundServiceNotification()
        if (enabled) {
            showStatusBanner("Audio-only background mode on")
        } else {
            showStatusBanner("Video display restored")
        }
    }

    fun stopBackgroundPlayIfActive() {
        val state = _uiState.value
        if (state.isMiniPlayerActive ||
            state.mediaItem != null ||
            state.backgroundAudioOnly ||
            _exoPlayer?.isPlaying == true ||
            compatController?.isPlaying() == true
        ) {
            closeMiniPlayer()
        }
    }

    private fun refreshBackgroundServiceNotification() {
        val state = _uiState.value
        val item = state.mediaItem
        val hasActiveEngine = _exoPlayer != null || compatController != null
        val shouldKeepService = hasActiveEngine &&
            item != null &&
            (state.backgroundAudioOnly || (state.isInPipMode && state.isPlaying))
        if (shouldKeepService && item != null) {
            PixashVideoSessionBridge.callbacks = bridgeCallbacks
            VideoBackgroundService.startOrUpdate(
                context = appContext,
                title = if (state.isPrivateItem) "Private media" else item.title,
                subtitle = if (state.isPrivateItem) "" else item.folderName.ifBlank { item.formatLabel },
                isPlaying = state.isPlaying,
                audioOnlyMode = state.backgroundAudioOnly,
                inPipMode = state.isInPipMode,
                isPrivate = state.isPrivateItem
            )
        } else {
            if (PixashVideoSessionBridge.callbacks === bridgeCallbacks && !state.backgroundAudioOnly) {
                PixashVideoSessionBridge.callbacks = null
            }
            VideoBackgroundService.stop(appContext)
        }
    }

    fun setAutoPipEnabled(enabled: Boolean) {
        _uiState.update { it.copy(autoPipEnabled = enabled) }
        viewModelScope.launch { preferencesRepository.setAutoPipEnabled(enabled) }
    }

    fun setDecoderMode(mode: VideoDecoderMode) {
        _uiState.update { it.copy(decoderMode = mode) }
        viewModelScope.launch { preferencesRepository.setVideoDecoderMode(mode) }
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update { it.copy(isInPipMode = inPip) }
        refreshBackgroundServiceNotification()
    }

    fun setForegroundVisible(visible: Boolean) {
        isForegroundVisible = visible
        if (_uiState.value.isUsingCompatibilityEngine) {
            val pos = compatController?.currentPositionMs() ?: lastKnownPositionMs
            lastKnownPositionMs = pos
            _positionMs.value = pos
            val dur = compatController?.durationMs()?.takeIf { it > 0L } ?: _uiState.value.durationMs
            _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
            return
        }
        val player = _exoPlayer
        if (!visible && !_uiState.value.backgroundAudioOnly && !_uiState.value.isMiniPlayerActive) {
            tickerJob?.cancel()
            tickerJob = null
        } else if (player != null) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            lastKnownPositionMs = pos
            _positionMs.value = pos
            val dur = player.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
            _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
            if (player.isPlaying) {
                startTicker()
            }
        }
    }

    fun retryPlayback() {
        val item = _uiState.value.mediaItem
        val index = _uiState.value.currentIndex
        val pos = currentPlayerPositionMs()
            .coerceAtLeast(maxOf(_positionMs.value, _uiState.value.positionMs))
            .coerceAtLeast(0L)
        cancelTrackedJob(recoveryJob, "manual_retry")
        recoveryJob = null
        errorRetryStage = 0
        ioRetryAttempt = 0
        audioFailureStage = 0
        triedFromStartOnParseError = false
        _uiState.update {
            it.copy(
                errorMessage = null,
                errorDetails = null,
                isMissingOrUnreadableError = false,
                isRecoveringPlayback = false,
                recoveryAttempt = 0
            )
        }
        if (_uiState.value.isUsingCompatibilityEngine && item != null) {
            switchToCompatibilityEngine(rememberForVideo = true, overridePosMs = pos, recoveryNote = "Manual retry (libVLC)")
            return
        }
        val player = _exoPlayer
        if (player != null && item != null) {
            viewModelScope.launch {
                val status = mediaRepository.inspectReadStatus(item.uri)
                if (status != MediaReadStatus.READABLE) {
                    PlaybackContentionGuard.setVideoPlaybackActive(false)
                    releasePlaybackWakeLock("manual_retry_missing")
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isMissingOrUnreadableError = true,
                            errorMessage = "File not found or no access"
                        )
                    }
                    refreshBackgroundServiceNotification()
                    return@launch
                }
                runCatching {
                    PlaybackContentionGuard.setVideoPlaybackActive(true)
                    acquirePlaybackWakeLock("manual_retry")
                    player.stop()
                    player.setMediaItem(buildFreshMediaItem(item), pos)
                    player.prepare()
                    player.play()
                }.onFailure {
                    loadVideoAtIndex(index, overrideStartPosMs = pos)
                }
            }
        } else {
            loadVideoAtIndex(index, overrideStartPosMs = pos)
        }
    }

    fun switchToSoftwareDecoderAndRetry() {
        errorRetryStage = 2
        ioRetryAttempt = 0
        sessionDecoderOverride = VideoDecoderMode.SOFTWARE
        lastRecoveryStepUsed = "Manual switch to Software Decoder"
        _uiState.update {
            it.copy(
                errorMessage = null,
                errorDetails = null,
                isMissingOrUnreadableError = false,
                isRecoveringPlayback = false,
                recoveryAttempt = 0
            )
        }
        val pos = currentPlayerPositionMs()
            .coerceAtLeast(maxOf(_positionMs.value, _uiState.value.positionMs))
            .coerceAtLeast(0L)
        if (_uiState.value.isUsingCompatibilityEngine) {
            switchToCompatibilityEngine(
                rememberForVideo = true,
                overridePosMs = pos,
                recoveryNote = "Manual retry with libVLC SW decoder"
            )
        } else if (_exoPlayer != null) {
            rebuildPlayerKeepingPosition(
                decoderOverride = VideoDecoderMode.SOFTWARE,
                resumePosMs = pos,
                forcePlay = true
            )
        } else {
            loadVideoAtIndex(_uiState.value.currentIndex, overrideStartPosMs = pos)
        }
    }

    fun skipAheadFromError(offsetMs: Long = 10_000L) {
        val item = _uiState.value.mediaItem ?: return
        val basePos = currentPlayerPositionMs()
            .coerceAtLeast(maxOf(_positionMs.value, _uiState.value.positionMs))
            .coerceAtLeast(0L)
        val dur = _uiState.value.durationMs.coerceAtLeast(item.durationMs)
        val targetPos = clampSeekTargetMs(basePos + offsetMs.coerceAtLeast(1_000L), dur)
        cancelTrackedJob(recoveryJob, "manual_skip_ahead")
        recoveryJob = null
        pendingDamagedRangeStartMs = basePos
        pendingDamagedRangeEndMs = targetPos
        damagedSpotBaseMs = basePos
        damagedRecoveryAttempt = 1
        lastDamagedSkipAtMs = System.currentTimeMillis()
        lastRecoveryStepUsed = "Manual skip ahead +${offsetMs / 1000L}s from ${formatSeekTimestamp(basePos)} -> ${formatSeekTimestamp(targetPos)}"
        CrashLogManager.logEvent(appContext, "VideoRecovery", "${lastRecoveryStepUsed} uri=${item.uri}")
        _positionMs.value = targetPos
        _uiState.update {
            it.copy(
                positionMs = targetPos,
                errorMessage = null,
                errorDetails = null,
                isMissingOrUnreadableError = false,
                isRecoveringPlayback = true
            )
        }
        showDamagedSkipNotification()
        if (_uiState.value.isUsingCompatibilityEngine) {
            startCompatPlaybackInternal(
                item = item,
                startPosMs = targetPos,
                decoderMode = sessionDecoderOverride ?: _uiState.value.decoderMode,
                recoveryNote = null
            )
        } else {
            val player = _exoPlayer
            if (player != null) {
                viewModelScope.launch {
                    runCatching {
                        PlaybackContentionGuard.setVideoPlaybackActive(true)
                        acquirePlaybackWakeLock("manual_skip_ahead")
                        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        player.stop()
                        player.setMediaItem(buildFreshMediaItem(item), targetPos)
                        player.prepare()
                        player.play()
                    }.onFailure {
                        loadVideoAtIndex(_uiState.value.currentIndex, overrideStartPosMs = targetPos)
                    }
                }
            } else {
                loadVideoAtIndex(_uiState.value.currentIndex, overrideStartPosMs = targetPos)
            }
        }
    }

    fun clearError() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                errorDetails = null,
                isMissingOrUnreadableError = false
            )
        }
    }

    private fun showDamagedSkipNotification() {
        showStatusBanner("Skipped a damaged part", durationMs = 2200L)
        val now = System.currentTimeMillis()
        if (now - lastDamagedSkipToastAtMs > 2500L) {
            lastDamagedSkipToastAtMs = now
            runCatching {
                Handler(Looper.getMainLooper()).post {
                    runCatching {
                        Toast.makeText(appContext, "Skipped a damaged part", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun scheduleDamagedRecoveryConfirmation() {
        val pendingStart = pendingDamagedRangeStartMs ?: return
        val pendingEnd = pendingDamagedRangeEndMs ?: return
        val itemUri = _uiState.value.mediaItem?.uri ?: return
        if (confirmDamagedRecoveryJob?.isActive == true) return
        confirmDamagedRecoveryJob = viewModelScope.launch {
            delay(2_000L)
            val stillHealthy = _uiState.value.errorMessage == null &&
                (_exoPlayer?.isPlaying == true || compatController?.isPlaying() == true)
            if (!stillHealthy || _uiState.value.mediaItem?.uri != itemUri) return@launch
            if (pendingEnd > pendingStart) {
                mediaRepository.recordDamagedRange(itemUri, pendingStart, pendingEnd)
                activeDamagedRanges = mediaRepository.getDamagedRanges(itemUri)
                CrashLogManager.logEvent(
                    appContext,
                    "VideoRecovery",
                    "Recorded damaged range [${formatSeekTimestamp(pendingStart)}..${formatSeekTimestamp(pendingEnd)}] uri=$itemUri"
                )
            }
            pendingDamagedRangeStartMs = null
            pendingDamagedRangeEndMs = null
            damagedRecoveryAttempt = 0
            damagedSpotBaseMs = 0L
            compatForwardSkipAttempt = 0
            if (currentPlayerTolerantExtractors) {
                sessionUseTolerantExtractors = false
                rebuildPlayerKeepingPosition(
                    resumePosMs = currentPlayerPositionMs(),
                    forcePlay = true,
                    useTolerantExtractorsOverride = false
                )
            }
        }
    }

    private fun showStatusBanner(message: String, durationMs: Long = 1600L) {
        statusClearJob?.cancel()
        _uiState.update { it.copy(statusBannerText = message) }
        statusClearJob = viewModelScope.launch {
            delay(durationMs)
            _uiState.update { it.copy(statusBannerText = null) }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive &&
                (_exoPlayer?.isPlaying == true) &&
                (isForegroundVisible || _uiState.value.backgroundAudioOnly || _uiState.value.isMiniPlayerActive)
            ) {
                val player = _exoPlayer ?: break
                val pos = player.currentPosition.coerceAtLeast(0L)
                lastKnownPositionMs = pos
                val dur = player.duration.takeIf { it > 0 } ?: _uiState.value.durationMs
                val now = System.currentTimeMillis()

                val proactiveTarget = if (!isPositionUpdatesPaused && activeDamagedRanges.isNotEmpty()) {
                    findNextSafePosition(pos, activeDamagedRanges, dur)
                } else null

                if (proactiveTarget != null &&
                    (now - lastProactiveSkipAtMs > 1_200L) &&
                    proactiveTarget != lastProactiveSkipTargetMs
                ) {
                    lastProactiveSkipAtMs = now
                    lastProactiveSkipTargetMs = proactiveTarget
                    player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                    player.seekTo(proactiveTarget)
                    lastKnownPositionMs = proactiveTarget
                    _positionMs.value = proactiveTarget
                    if (dur != _uiState.value.durationMs) {
                        _uiState.update { it.copy(durationMs = dur) }
                    }
                    updateActiveSubtitle(proactiveTarget)
                    showDamagedSkipNotification()
                    CrashLogManager.logEvent(
                        appContext,
                        "VideoRecovery",
                        "Proactive ExoPlayer skip past damaged range: ${formatSeekTimestamp(pos)} -> ${formatSeekTimestamp(proactiveTarget)} uri=${_uiState.value.mediaItem?.uri}"
                    )
                } else {
                    val abA = _uiState.value.abRepeatAMs
                    val abB = _uiState.value.abRepeatBMs
                    if (abA != null && abB != null && abB > abA + 300L && pos >= abB && !isPositionUpdatesPaused) {
                        player.seekTo(abA)
                        _positionMs.value = abA
                        if (dur != _uiState.value.durationMs) {
                            _uiState.update { it.copy(durationMs = dur) }
                        }
                        updateActiveSubtitle(abA)
                    } else if (!isPositionUpdatesPaused) {
                        _positionMs.value = pos
                        if (dur != _uiState.value.durationMs) {
                            _uiState.update { it.copy(durationMs = dur) }
                        }
                        updateActiveSubtitle(pos)
                    } else if (dur != _uiState.value.durationMs) {
                        _uiState.update { it.copy(durationMs = dur) }
                    }
                }

                if (player.isPlaying && now - lastSavedAtMs > 4000L) {
                    lastSavedAtMs = now
                    persistProgressNow()
                }
                delay(if (isForegroundVisible) POSITION_TICK_INTERVAL_MS else 1000L)
            }
        }
    }

    private fun updateActiveSubtitle(positionMs: Long) {
        val state = _uiState.value
        val text = if (state.externalSubtitlesEnabled) {
            SubtitleParser.findActiveCue(
                cues = state.externalSubtitleCues,
                positionMs = positionMs,
                delayMs = state.subtitleDelayMs
            )
        } else if (state.subtitleDelayMs > 0L) {
            val targetPos = (positionMs - state.subtitleDelayMs).coerceAtLeast(0L)
            val entry = embeddedCueHistory.lastOrNull { it.first <= targetPos }
            if (entry != null) entry.second else embeddedCueText
        } else {
            embeddedCueText
        }
        if (text != state.activeSubtitleText) {
            _uiState.update { it.copy(activeSubtitleText = text) }
        }
    }

    private fun persistCurrentVideoPreferences(
        audioOverride: TrackOption? = null,
        subtitleOverride: TrackOption? = null,
        subtitleDisabledOverride: Boolean? = null
    ) {
        val state = _uiState.value
        val item = state.mediaItem ?: return
        val selectedAudio = audioOverride ?: state.audioTracks.firstOrNull { it.isSelected }
        val selectedSub = subtitleOverride ?: state.embeddedSubtitleTracks.firstOrNull { it.isSelected }
        val subDisabled = subtitleDisabledOverride
            ?: (!state.externalSubtitlesEnabled && selectedSub == null && state.embeddedSubtitleTracks.isNotEmpty())

        viewModelScope.launch {
            val existing = mediaRepository.getVideoPreferences(item.uri)
            val effectsJson = if (state.applyEffectsGlobally) {
                existing?.videoEffectsJson.orEmpty()
            } else {
                VideoEffectsConfig.encodeToJson(state.videoEffects)
            }
            val entity = VideoPreferencesEntity(
                mediaUri = item.uri,
                playbackSpeed = state.playbackSpeed,
                aspectRatioMode = state.aspectRatioMode.name,
                preferredAudioLanguage = selectedAudio?.language ?: existing?.preferredAudioLanguage,
                preferredAudioLabel = selectedAudio?.label ?: existing?.preferredAudioLabel,
                preferredAudioGroupIndex = selectedAudio?.groupIndex ?: existing?.preferredAudioGroupIndex ?: -1,
                preferredAudioTrackIndex = selectedAudio?.trackIndex ?: existing?.preferredAudioTrackIndex ?: -1,
                preferredSubtitleLanguage = selectedSub?.language ?: existing?.preferredSubtitleLanguage,
                preferredSubtitleLabel = selectedSub?.label ?: existing?.preferredSubtitleLabel,
                preferredSubtitleGroupIndex = selectedSub?.groupIndex ?: existing?.preferredSubtitleGroupIndex ?: -1,
                preferredSubtitleTrackIndex = selectedSub?.trackIndex ?: existing?.preferredSubtitleTrackIndex ?: -1,
                subtitlesDisabled = subDisabled,
                useCompatibilityEngine = state.isUsingCompatibilityEngine || (existing?.useCompatibilityEngine == true),
                useTolerantExtractor = false,
                videoEffectsJson = effectsJson,
                updatedAt = System.currentTimeMillis()
            )
            mediaRepository.saveVideoPreferences(entity)
        }
    }

    fun persistProgressNow(forceZero: Boolean = false) {
        val state = _uiState.value
        val item = state.mediaItem ?: return
        val pos = if (forceZero) 0L else currentPlayerPositionMs()
        if (state.isPrivateItem) {
            val privId = privateItemIdsByUri[item.uri] ?: state.privateItemId ?: return
            viewModelScope.launch {
                runCatching {
                    (appContext as? com.example.PixashApplication)
                        ?.privateVaultManager
                        ?.updatePrivatePlaybackPosition(privId, pos)
                }
            }
            return
        }
        viewModelScope.launch {
            mediaRepository.savePlaybackProgress(item, pos)
        }
    }

    fun releasePlayer(clearMediaItem: Boolean = false) {
        endHoldSpeedInternal(restorePlayback = false)
        persistProgressNow()
        cancelTrackedJob(compatEffectsSyncJob, "compatEffectsSyncJob")
        compatEffectsSyncJob = null
        cancelTrackedJob(confirmDamagedRecoveryJob, "confirmDamagedRecoveryJob")
        confirmDamagedRecoveryJob = null
        cancelTrackedJob(seekVerifyJob, "seekVerifyJob")
        seekVerifyJob = null
        cancelTrackedJob(sleepTimerJob, "sleepTimerJob")
        sleepTimerJob = null
        cancelTrackedJob(tickerJob, "tickerJob")
        tickerJob = null
        cancelTrackedJob(recoveryJob, "recoveryJob")
        recoveryJob = null
        cancelTrackedJob(metadataJob, "metadataJob")
        metadataJob = null
        cancelTrackedJob(resumeBannerJob, "resumeBannerJob")
        resumeBannerJob = null
        cancelTrackedJob(upNextJob, "upNextJob")
        upNextJob = null
        PlaybackContentionGuard.setVideoPlaybackActive(false)
        releasePlaybackWakeLock("release_player")
        if (PixashVideoSessionBridge.callbacks === bridgeCallbacks) {
            PixashVideoSessionBridge.callbacks = null
        }
        VideoBackgroundService.stopImmediately(appContext)
        releaseLoudnessEnhancer()
        activePlayerListener?.let { listener ->
            _exoPlayer?.removeListener(listener)
        }
        activePlayerListener = null
        ExoPlayerSurfaceCoordinator.clearAll()
        runCatching { _exoPlayer?.clearVideoSurface() }
        _exoPlayer?.release()
        _exoPlayer = null
        exoShaderEffectAttached = false
        releaseCompatEngineOnly("release_player")
        currentPlayerBufferBytes = 0
        sessionDecoderOverride = null
        errorRetryStage = 0
        ioRetryAttempt = 0
        audioFailureStage = 0
        triedAudioTrackKeys.clear()
        _uiState.update {
            it.copy(
                mediaItem = if (clearMediaItem) null else it.mediaItem,
                backgroundAudioOnly = false,
                isMiniPlayerActive = false,
                isInPipMode = false,
                isPlaying = false,
                isBuffering = false,
                isHoldSpeedActive = false,
                isRecoveringPlayback = false,
                recoveryAttempt = 0,
                isUsingCompatibilityEngine = false,
                abRepeatAMs = null,
                abRepeatBMs = null,
                stopAfterThisVideo = false,
                sleepTimerOption = SleepTimerOption.OFF,
                sleepRemainingSeconds = 0,
                upNextVideos = if (clearMediaItem) emptyList() else it.upNextVideos,
                isPrivateItem = if (clearMediaItem) false else it.isPrivateItem,
                privateItemId = if (clearMediaItem) null else it.privateItemId
            )
        }
    }

    override fun onCleared() {
        unregisterPowerAndThermalMonitors()
        bookmarkJob?.cancel()
        releasePlayer()
        super.onCleared()
    }

    companion object {
        const val POSITION_TICK_INTERVAL_MS = 500L
    }

    class Factory(
        private val appContext: Context,
        private val mediaRepository: MediaRepository,
        private val preferencesRepository: PreferencesRepository,
        private val videoQueueManager: VideoQueueManager,
        private val localStreamProxyServer: LocalStreamProxyServer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VideoPlayerViewModel(
                appContext = appContext,
                mediaRepository = mediaRepository,
                preferencesRepository = preferencesRepository,
                videoQueueManager = videoQueueManager,
                localStreamProxyServer = localStreamProxyServer
            ) as T
        }
    }
}
