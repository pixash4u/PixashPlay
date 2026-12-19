package com.example.playback

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import com.example.data.model.TrackOption
import com.example.data.model.VideoDecoderMode
import com.example.util.CrashLogManager
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.interfaces.IVLCVout
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

class CompatVlcPlayerController(
    private val appContext: Context,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onPlayingChanged(isPlaying: Boolean)
        fun onPositionChanged(positionMs: Long, durationMs: Long)
        fun onTracksUpdated(audioTracks: List<TrackOption>, subtitleTracks: List<TrackOption>)
        fun onVideoSizeChanged(width: Int, height: Int)
        fun onEndReached()
        fun onError(message: String)
        fun onFirstFrameRendered() {}
        fun onSurfaceError(reason: String) {}
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activePfd: ParcelFileDescriptor? = null
    private var attachedTextureView: TextureView? = null
    private var attachedLayoutListener: View.OnLayoutChangeListener? = null
    private var cachedVideoTracks: List<Int> = emptyList()
    private var pendingSeekPositionMs: Long = 0L
    private var appliedInitialSeek: Boolean = false
    private var currentSpeed: Float = 1.0f
    private var currentAudioDelayMs: Long = 0L
    private var currentSpuDelayMs: Long = 0L
    private var currentVolumePercent: Int = 100
    private var lastReportedPlaying: Boolean = false
    private var hasReportedFirstFrame: Boolean = false
    private var lastVideoWidth: Int = 0
    private var lastVideoHeight: Int = 0
    private var audioOnlyDisabledVideo: Boolean = false
    @Volatile
    private var lastUserSeekTargetMs: Long = 0L
    @Volatile
    private var recentUserSeekUntilElapsedMs: Long = 0L
    private var lastPreparedUri: String? = null
    private var lastDecoderMode: VideoDecoderMode = VideoDecoderMode.HARDWARE
    private var currentVideoEffects: com.example.data.model.VideoEffectsConfig =
        com.example.data.model.VideoEffectsConfig()

    private val voutCallback = object : IVLCVout.Callback {
        override fun onSurfacesCreated(vlcVout: IVLCVout) {
            val tv = attachedTextureView
            if (tv != null && tv.width > 0 && tv.height > 0) {
                runCatching { vlcVout.setWindowSize(tv.width, tv.height) }
            }
            if (lastVideoWidth > 0 && lastVideoHeight > 0) {
                mainHandler.post { callbacks.onVideoSizeChanged(lastVideoWidth, lastVideoHeight) }
            }
        }

        override fun onSurfacesDestroyed(vlcVout: IVLCVout) = Unit
    }

    private fun ensurePlayer(decoderMode: VideoDecoderMode): MediaPlayer {
        mediaPlayer?.let { return it }
        val options = arrayListOf(
            "--aout=opensles",
            "--audio-time-stretch",
            "--network-caching=1500",
            "--file-caching=600"
        )
        if (decoderMode == VideoDecoderMode.SOFTWARE) {
            options.add("--avcodec-hw=none")
        } else {
            options.add("--avcodec-hw=any")
        }

        val vlc = LibVLC(appContext, options)
        val mp = MediaPlayer(vlc)
        mp.setEventListener { event ->
            mainHandler.post { handleVlcEvent(event) }
        }
        libVlc = vlc
        mediaPlayer = mp
        CrashLogManager.logEvent(appContext, "CompatEngine", "Created libVLC MediaPlayer decoder=${decoderMode.label}")
        return mp
    }

    private fun handleVlcEvent(event: MediaPlayer.Event) {
        val mp = mediaPlayer ?: return
        when (event.type) {
            MediaPlayer.Event.Playing -> {
                if (!appliedInitialSeek && pendingSeekPositionMs > 0L) {
                    appliedInitialSeek = true
                    val target = pendingSeekPositionMs
                    pendingSeekPositionMs = 0L
                    runCatching { mp.time = target }
                }
                if (currentSpeed != 1.0f) {
                    runCatching { mp.rate = currentSpeed }
                }
                if (currentAudioDelayMs != 0L) {
                    runCatching { mp.setAudioDelay(currentAudioDelayMs * 1000L) }
                }
                if (currentSpuDelayMs != 0L) {
                    runCatching { mp.setSpuDelay(currentSpuDelayMs * 1000L) }
                }
                if (currentVolumePercent != 100) {
                    runCatching { mp.volume = currentVolumePercent.coerceIn(0, 300) }
                }
                if (!lastReportedPlaying) {
                    lastReportedPlaying = true
                    callbacks.onPlayingChanged(true)
                }
                if (!audioOnlyDisabledVideo) {
                    attachedTextureView?.let { tv ->
                        val vout = mp.vlcVout
                        if (!vout.areViewsAttached()) {
                            attachVoutToTextureView(mp, tv)
                        }
                    }
                }
                syncTracks()
            }
            MediaPlayer.Event.Paused, MediaPlayer.Event.Stopped -> {
                if (lastReportedPlaying) {
                    lastReportedPlaying = false
                    callbacks.onPlayingChanged(false)
                }
            }
            MediaPlayer.Event.TimeChanged -> {
                val pos = event.timeChanged.coerceAtLeast(0L)
                if (!appliedInitialSeek && pendingSeekPositionMs > 0L && pos < 500L) {
                    return
                }
                if (SystemClock.elapsedRealtime() < recentUserSeekUntilElapsedMs &&
                    pos < 1_000L && lastUserSeekTargetMs > 3_000L
                ) {
                    return
                }
                val dur = mp.length.coerceAtLeast(0L)
                callbacks.onPositionChanged(pos, dur)
            }
            MediaPlayer.Event.LengthChanged -> {
                val pos = mp.time.coerceAtLeast(0L)
                val dur = event.lengthChanged.coerceAtLeast(0L)
                callbacks.onPositionChanged(pos, dur)
                syncTracks()
            }
            MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESDeleted, MediaPlayer.Event.ESSelected -> {
                syncTracks()
            }
            MediaPlayer.Event.Vout -> {
                val vTrack = mp.currentVideoTrack
                if (vTrack != null && vTrack.width > 0 && vTrack.height > 0) {
                    lastVideoWidth = vTrack.width
                    lastVideoHeight = vTrack.height
                    callbacks.onVideoSizeChanged(vTrack.width, vTrack.height)
                }
                if (event.voutCount > 0 && !audioOnlyDisabledVideo && !hasReportedFirstFrame) {
                    hasReportedFirstFrame = true
                    callbacks.onFirstFrameRendered()
                    CrashLogManager.logEvent(appContext, "CompatEngine", "First video output active (voutCount=${event.voutCount})")
                }
                syncTracks()
            }
            MediaPlayer.Event.EndReached -> {
                lastReportedPlaying = false
                callbacks.onPlayingChanged(false)
                callbacks.onEndReached()
            }
            MediaPlayer.Event.EncounteredError -> {
                lastReportedPlaying = false
                callbacks.onPlayingChanged(false)
                callbacks.onError("Compatibility engine (libVLC) encountered a playback error")
            }
        }
    }

    fun attachTextureView(textureView: TextureView) {
        val mp = mediaPlayer
        if (attachedTextureView === textureView) {
            val vout = mp?.vlcVout
            if (vout != null) {
                if (textureView.width > 0 && textureView.height > 0) {
                    runCatching { vout.setWindowSize(textureView.width, textureView.height) }
                }
                if (!vout.areViewsAttached() && !audioOnlyDisabledVideo) {
                    attachVoutToTextureView(mp, textureView)
                }
            }
            return
        }
        removeLayoutListenerFromCurrentView()
        attachedTextureView = textureView
        val layoutListener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.width > 0 && v.height > 0 && attachedTextureView === v) {
                updateWindowSize(v.width, v.height)
            }
        }
        textureView.addOnLayoutChangeListener(layoutListener)
        attachedLayoutListener = layoutListener
        if (mp != null) {
            attachVoutToTextureView(mp, textureView)
        }
    }

    private fun attachVoutToTextureView(mp: MediaPlayer, textureView: TextureView) {
        runCatching {
            val vout = mp.vlcVout
            if (vout.areViewsAttached()) {
                vout.detachViews()
            }
            vout.removeCallback(voutCallback)
            vout.addCallback(voutCallback)
            vout.setVideoView(textureView)
            if (textureView.width > 0 && textureView.height > 0) {
                vout.setWindowSize(textureView.width, textureView.height)
            }
            vout.attachViews { _, width, height, _, _, _, _ ->
                if (width > 0 && height > 0) {
                    lastVideoWidth = width
                    lastVideoHeight = height
                    mainHandler.post {
                        callbacks.onVideoSizeChanged(width, height)
                        if (!hasReportedFirstFrame && !audioOnlyDisabledVideo) {
                            hasReportedFirstFrame = true
                            callbacks.onFirstFrameRendered()
                        }
                    }
                }
            }
            if (!audioOnlyDisabledVideo && mp.videoTrack < 0) {
                val restoreId = cachedVideoTracks.firstOrNull()
                    ?: mp.videoTracks?.firstOrNull { it.id >= 0 }?.id
                if (restoreId != null) {
                    runCatching { mp.videoTrack = restoreId }
                }
            }
            if (mp.isPlaying && lastVideoWidth > 0 && lastVideoHeight > 0 && !hasReportedFirstFrame && !audioOnlyDisabledVideo) {
                hasReportedFirstFrame = true
                mainHandler.post { callbacks.onFirstFrameRendered() }
            }
            CrashLogManager.logEvent(
                appContext,
                "CompatEngine",
                "Attached TextureView ${textureView.width}x${textureView.height} avail=${textureView.isAvailable}"
            )
        }.onFailure { err ->
            val reason = "libVLC failed attaching video surface: ${err.message ?: err::class.java.simpleName}"
            CrashLogManager.logError(appContext, "CompatEngine", reason, err)
            mainHandler.post { callbacks.onSurfaceError(reason) }
        }
    }

    private fun removeLayoutListenerFromCurrentView() {
        val oldTv = attachedTextureView
        val oldListener = attachedLayoutListener
        if (oldTv != null && oldListener != null) {
            oldTv.removeOnLayoutChangeListener(oldListener)
        }
        attachedLayoutListener = null
    }

    fun updateWindowSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        runCatching {
            mediaPlayer?.vlcVout?.setWindowSize(width, height)
        }
    }

    fun detachTextureView(expectedView: TextureView? = null) {
        if (expectedView != null && attachedTextureView !== expectedView) {
            return
        }
        removeLayoutListenerFromCurrentView()
        attachedTextureView = null
        runCatching {
            val vout = mediaPlayer?.vlcVout ?: return
            vout.removeCallback(voutCallback)
            if (vout.areViewsAttached()) {
                vout.detachViews()
            }
        }
    }

    fun prepareAndPlay(
        rawUri: String,
        startPositionMs: Long,
        decoderMode: VideoDecoderMode,
        speed: Float = 1.0f,
        volumePercent: Int = 100,
        audioDelayMs: Long = 0L,
        subtitleDelayMs: Long = 0L,
        audioOnlyMode: Boolean = false,
        videoEffects: com.example.data.model.VideoEffectsConfig = currentVideoEffects
    ) {
        val mp = ensurePlayer(decoderMode)
        closeActiveDescriptor()
        lastPreparedUri = rawUri
        lastDecoderMode = decoderMode
        currentVideoEffects = videoEffects
        pendingSeekPositionMs = startPositionMs.coerceAtLeast(0L)
        appliedInitialSeek = false
        currentSpeed = speed.coerceIn(0.25f, 8.0f)
        currentAudioDelayMs = audioDelayMs
        currentSpuDelayMs = subtitleDelayMs
        currentVolumePercent = volumePercent.coerceIn(0, 300)
        audioOnlyDisabledVideo = audioOnlyMode
        hasReportedFirstFrame = false
        lastVideoWidth = 0
        lastVideoHeight = 0

        attachedTextureView?.let { tv -> attachVoutToTextureView(mp, tv) }

        val parsedUri = Uri.parse(rawUri.trim())
        val scheme = parsedUri.scheme?.lowercase(Locale.US)
        val media: IMedia = when {
            scheme == "content" -> {
                val pfd = appContext.contentResolver.openFileDescriptor(parsedUri, "r")
                    ?: throw IllegalStateException("ContentResolver returned null FileDescriptor for $rawUri")
                activePfd = pfd
                Media(libVlc!!, pfd.fileDescriptor)
            }
            scheme == "file" -> Media(libVlc!!, parsedUri.path ?: rawUri)
            !rawUri.contains("://") && rawUri.startsWith("/") -> Media(libVlc!!, File(rawUri).path)
            else -> Media(libVlc!!, parsedUri)
        }

        if (decoderMode == VideoDecoderMode.SOFTWARE) {
            media.setHWDecoderEnabled(false, false)
        } else {
            media.setHWDecoderEnabled(true, true)
        }
        if (audioOnlyMode) {
            media.addOption(":no-video")
        }
        applyVlcVideoEffectsOptions(media, videoEffects)

        mp.media = media
        media.release()
        mp.play()
        CrashLogManager.logEvent(
            appContext,
            "CompatEngine",
            "Prepared libVLC uri=$rawUri startPos=${pendingSeekPositionMs}ms decoder=${decoderMode.label}"
        )
    }

    private fun applyVlcVideoEffectsOptions(
        media: IMedia,
        effects: com.example.data.model.VideoEffectsConfig
    ) {
        if (!effects.hasColorShaderEffects) return
        val filters = mutableListOf("adjust")
        if (effects.sharpness > 0.05f) filters.add("sharpen")
        media.addOption(":video-filter=${filters.joinToString(":")}")
        val vlcBrightness = (1.0f + effects.brightness + if (effects.darkSceneBoost) 0.12f else 0f).coerceIn(0f, 2f)
        val vlcContrast = effects.contrast.coerceIn(0f, 2f)
        val vlcSat = effects.saturation.coerceIn(0f, 3f)
        val vlcHue = (((effects.hueDegrees % 360f) + 360f) % 360f).roundToInt().coerceIn(0, 360)
        val vlcGamma = (1f / effects.gamma.coerceIn(0.3f, 2.5f)).coerceIn(0.1f, 10f)
        media.addOption(String.format(Locale.US, ":brightness=%.2f", vlcBrightness))
        media.addOption(String.format(Locale.US, ":contrast=%.2f", vlcContrast))
        media.addOption(String.format(Locale.US, ":saturation=%.2f", vlcSat))
        media.addOption(":hue=$vlcHue")
        media.addOption(String.format(Locale.US, ":gamma=%.2f", vlcGamma))
        if (effects.sharpness > 0.05f) {
            media.addOption(String.format(Locale.US, ":sharpen-sigma=%.2f", effects.sharpness.coerceIn(0f, 1f)))
        }
    }

    fun updateVideoEffects(effects: com.example.data.model.VideoEffectsConfig) {
        val hadShader = currentVideoEffects.hasColorShaderEffects
        val hasShader = effects.hasColorShaderEffects
        val changed = currentVideoEffects != effects
        currentVideoEffects = effects
        if (!changed || (!hadShader && !hasShader)) return
        val uri = lastPreparedUri ?: return
        val mp = mediaPlayer ?: return
        val pos = currentPositionMs().coerceAtLeast(0L)
        val wasPlaying = mp.isPlaying
        prepareAndPlay(
            rawUri = uri,
            startPositionMs = pos,
            decoderMode = lastDecoderMode,
            speed = currentSpeed,
            volumePercent = currentVolumePercent,
            audioDelayMs = currentAudioDelayMs,
            subtitleDelayMs = currentSpuDelayMs,
            audioOnlyMode = audioOnlyDisabledVideo,
            videoEffects = effects
        )
        if (!wasPlaying) {
            mainHandler.postDelayed({ runCatching { mediaPlayer?.pause() } }, 250L)
        }
    }

    fun play() {
        val mp = mediaPlayer ?: return
        if (!mp.isPlaying) {
            mp.play()
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        if (mp.isPlaying) {
            mp.pause()
        }
    }

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    fun currentPositionMs(): Long {
        val raw = mediaPlayer?.time?.coerceAtLeast(0L) ?: 0L
        if (!appliedInitialSeek && pendingSeekPositionMs > 0L && raw < 500L) {
            return pendingSeekPositionMs
        }
        if (SystemClock.elapsedRealtime() < recentUserSeekUntilElapsedMs &&
            raw < 1_000L && lastUserSeekTargetMs > 3_000L
        ) {
            return lastUserSeekTargetMs
        }
        return raw
    }

    fun durationMs(): Long = mediaPlayer?.length?.coerceAtLeast(0L) ?: 0L

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val dur = mp.length
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        lastUserSeekTargetMs = clamped
        recentUserSeekUntilElapsedMs = SystemClock.elapsedRealtime() + 1_800L
        if (!appliedInitialSeek && dur <= 0L && !mp.isPlaying) {
            pendingSeekPositionMs = clamped
            CrashLogManager.logEvent(appContext, "Seek", "CompatSeek queued target=${clamped}ms (dur=$dur)")
            return
        }
        appliedInitialSeek = true
        pendingSeekPositionMs = 0L
        runCatching { mp.time = clamped }
        val resultingTime = runCatching { mp.time }.getOrDefault(-1L)
        if (dur > 0L && mp.isSeekable && kotlin.math.abs(resultingTime - clamped) > 3_000L) {
            val posFrac = (clamped.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            runCatching { mp.position = posFrac }
        }
        CrashLogManager.logEvent(
            appContext,
            "Seek",
            "CompatSeek target=${clamped}ms resulting=${mp.time}ms dur=${dur}ms seekable=${mp.isSeekable}"
        )
    }

    fun setRate(speed: Float) {
        currentSpeed = speed.coerceIn(0.25f, 8.0f)
        runCatching { mediaPlayer?.rate = currentSpeed }
    }

    fun setAudioDelayMs(delayMs: Long) {
        currentAudioDelayMs = delayMs
        runCatching { mediaPlayer?.setAudioDelay(delayMs * 1000L) }
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        currentSpuDelayMs = delayMs
        runCatching { mediaPlayer?.setSpuDelay(delayMs * 1000L) }
    }

    fun setVolumePercent(percent: Int) {
        currentVolumePercent = percent.coerceIn(0, 300)
        runCatching { mediaPlayer?.volume = currentVolumePercent }
    }

    fun setVideoOutputDisabled(disabled: Boolean) {
        audioOnlyDisabledVideo = disabled
        val mp = mediaPlayer ?: return
        runCatching {
            if (disabled) {
                cachedVideoTracks = mp.videoTracks?.map { it.id }?.filter { it >= 0 } ?: cachedVideoTracks
                mp.videoTrack = -1
            } else {
                val restoreId = cachedVideoTracks.firstOrNull()
                    ?: mp.videoTracks?.firstOrNull { it.id >= 0 }?.id
                if (restoreId != null) {
                    mp.videoTrack = restoreId
                }
            }
        }
    }

    fun selectAudioTrack(trackId: Int) {
        runCatching {
            mediaPlayer?.audioTrack = trackId
            syncTracks()
        }
    }

    fun selectSubtitleTrack(trackId: Int?) {
        runCatching {
            mediaPlayer?.spuTrack = trackId ?: -1
            syncTracks()
        }
    }

    fun setAspectRatioTag(ratio: String?) {
        runCatching {
            mediaPlayer?.aspectRatio = ratio
            mediaPlayer?.scale = 0f
        }
    }

    private fun syncTracks() {
        val mp = mediaPlayer ?: return
        val selectedAudio = mp.audioTrack
        val selectedSpu = mp.spuTrack

        val audioOptions = mp.audioTracks
            ?.filter { it.id >= 0 }
            ?.mapIndexed { idx, desc ->
                TrackOption(
                    groupIndex = desc.id,
                    trackIndex = idx,
                    label = desc.name?.takeIf { it.isNotBlank() } ?: "Audio Track ${idx + 1}",
                    language = null,
                    isSelected = desc.id == selectedAudio
                )
            }
            .orEmpty()

        val spuOptions = mp.spuTracks
            ?.filter { it.id >= 0 }
            ?.mapIndexed { idx, desc ->
                TrackOption(
                    groupIndex = desc.id,
                    trackIndex = idx,
                    label = desc.name?.takeIf { it.isNotBlank() } ?: "Subtitle ${idx + 1}",
                    language = null,
                    isSelected = desc.id == selectedSpu
                )
            }
            .orEmpty()

        cachedVideoTracks = mp.videoTracks?.map { it.id }?.filter { it >= 0 } ?: cachedVideoTracks
        callbacks.onTracksUpdated(audioOptions, spuOptions)
    }

    private fun closeActiveDescriptor() {
        runCatching { activePfd?.close() }
        activePfd = null
    }

    fun release() {
        lastReportedPlaying = false
        detachTextureView()
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.setEventListener(null) }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { libVlc?.release() }
        libVlc = null
        closeActiveDescriptor()
        CrashLogManager.logEvent(appContext, "CompatEngine", "Released libVLC engine")
    }
}
