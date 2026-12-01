package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

enum class VisualizerMode {
    BARS,
    WAVE
}

@Immutable
data class EqualizerUiState(
    val isSupported: Boolean = true,
    val isEnabled: Boolean = false,
    val presets: List<String> = listOf("Normal", "Pop", "Rock", "Jazz", "Classical", "Dance", "Bass"),
    val selectedPresetIndex: Int = 0,
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val bandCenterFreqHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val loudnessGainMb: Int = 0 // 0..1500
)

@Immutable
data class VisualizerUiState(
    val isSupported: Boolean = true,
    val hasPermission: Boolean = false,
    val isCapturing: Boolean = false,
    val mode: VisualizerMode = VisualizerMode.BARS,
    val bars: List<Float> = List(BAR_COUNT) { 0f },
    val waveform: List<Float> = List(WAVE_SAMPLE_COUNT) { 0f }
) {
    companion object {
        const val BAR_COUNT = 32
        const val WAVE_SAMPLE_COUNT = 64
    }
}

class AudioEffectsManager {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var visualizer: Visualizer? = null
    private var currentSessionId: Int = 0
    private var visualizerRequested: Boolean = false
    private var visualizerHasPermission: Boolean = false

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    private val _visualizerState = MutableStateFlow(VisualizerUiState())
    val visualizerState: StateFlow<VisualizerUiState> = _visualizerState.asStateFlow()

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffects()
        currentSessionId = audioSessionId

        val current = _state.value
        try {
            val eq = Equalizer(0, audioSessionId).apply {
                enabled = current.isEnabled
            }
            val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val freqs = (0 until numBands).map { band -> eq.getCenterFreq(band.toShort()) / 1000 }
            val presetCount = eq.numberOfPresets.toInt()
            val presetNames = if (presetCount > 0) {
                (0 until presetCount).map { eq.getPresetName(it.toShort()) } + "Custom"
            } else {
                current.presets
            }

            if (current.selectedPresetIndex in 0 until presetCount) {
                runCatching { eq.usePreset(current.selectedPresetIndex.toShort()) }
            }
            val levels = (0 until numBands).map { band -> eq.getBandLevel(band.toShort()).toInt() }

            val bass = runCatching {
                BassBoost(0, audioSessionId).apply {
                    enabled = current.isEnabled && current.bassBoostStrength > 0
                    if (strengthSupported) {
                        setStrength(current.bassBoostStrength.toShort())
                    }
                }
            }.getOrNull()

            val virt = runCatching {
                Virtualizer(0, audioSessionId).apply {
                    enabled = current.isEnabled && current.virtualizerStrength > 0
                    if (strengthSupported) {
                        setStrength(current.virtualizerStrength.toShort())
                    }
                }
            }.getOrNull()

            val loud = runCatching {
                LoudnessEnhancer(audioSessionId).apply {
                    setTargetGain(current.loudnessGainMb.coerceIn(0, 1500))
                    enabled = current.isEnabled && current.loudnessGainMb > 0
                }
            }.getOrNull()

            equalizer = eq
            bassBoost = bass
            virtualizer = virt
            loudnessEnhancer = loud

            _state.update {
                it.copy(
                    isSupported = true,
                    presets = presetNames,
                    minBandLevelMb = minMb,
                    maxBandLevelMb = maxMb,
                    bandCenterFreqHz = freqs,
                    bandLevelsMb = levels
                )
            }
        } catch (_: Throwable) {
            // Gracefully degrade on devices without hardware AudioEffect support
            equalizer = null
            bassBoost = null
            _state.update { it.copy(isSupported = false) }
        }

        if (visualizerRequested && visualizerHasPermission) {
            initVisualizerLocked(audioSessionId)
        }
    }

    @Synchronized
    fun startVisualizer(hasPermission: Boolean) {
        visualizerRequested = true
        visualizerHasPermission = hasPermission
        _visualizerState.update { it.copy(hasPermission = hasPermission) }

        if (!hasPermission) {
            releaseVisualizerLocked()
            return
        }
        if (currentSessionId > 0) {
            if (visualizer == null) {
                initVisualizerLocked(currentSessionId)
            } else {
                runCatching { visualizer?.enabled = true }
                _visualizerState.update { it.copy(isCapturing = true) }
            }
        }
    }

    @Synchronized
    fun stopVisualizer() {
        visualizerRequested = false
        releaseVisualizerLocked()
        _visualizerState.update {
            it.copy(
                isCapturing = false,
                bars = List(VisualizerUiState.BAR_COUNT) { 0f },
                waveform = List(VisualizerUiState.WAVE_SAMPLE_COUNT) { 0f }
            )
        }
    }

    @Synchronized
    fun toggleVisualizerMode() {
        _visualizerState.update {
            val next = if (it.mode == VisualizerMode.BARS) VisualizerMode.WAVE else VisualizerMode.BARS
            it.copy(mode = next)
        }
    }

    private fun initVisualizerLocked(sessionId: Int) {
        releaseVisualizerLocked()
        try {
            val sizeRange = Visualizer.getCaptureSizeRange()
            val captureSize = 512.coerceIn(sizeRange[0], sizeRange[1])
            val captureRate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1000)

            val vis = Visualizer(sessionId).apply {
                enabled = false
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            val samples = computeWaveformSamples(
                                waveform = waveform,
                                sampleCount = VisualizerUiState.WAVE_SAMPLE_COUNT
                            )
                            _visualizerState.update { it.copy(waveform = samples) }
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            val prev = _visualizerState.value.bars
                            val nextBars = computeFrequencyBars(
                                fft = fft,
                                barCount = VisualizerUiState.BAR_COUNT,
                                previousBars = prev
                            )
                            _visualizerState.update { it.copy(bars = nextBars) }
                        }
                    },
                    captureRate,
                    true,
                    true
                )
                enabled = true
            }
            visualizer = vis
            _visualizerState.update {
                it.copy(isSupported = true, isCapturing = true, hasPermission = true)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to initialize Visualizer for session $sessionId", t)
            visualizer = null
            _visualizerState.update {
                it.copy(isSupported = false, isCapturing = false)
            }
        }
    }

    private fun releaseVisualizerLocked() {
        runCatching { visualizer?.enabled = false }
        runCatching { visualizer?.release() }
        visualizer = null
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        val current = _state.value
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled && current.bassBoostStrength > 0 }
        runCatching { virtualizer?.enabled = enabled && current.virtualizerStrength > 0 }
        runCatching { loudnessEnhancer?.enabled = enabled && current.loudnessGainMb > 0 }
        _state.update { it.copy(isEnabled = enabled) }
    }

    @Synchronized
    fun selectPreset(index: Int) {
        val eq = equalizer
        val presetCount = eq?.numberOfPresets?.toInt() ?: 0
        if (eq != null && index in 0 until presetCount) {
            runCatching {
                eq.usePreset(index.toShort())
                val numBands = eq.numberOfBands.toInt()
                val levels = (0 until numBands).map { eq.getBandLevel(it.toShort()).toInt() }
                _state.update {
                    it.copy(
                        selectedPresetIndex = index,
                        bandLevelsMb = levels
                    )
                }
            }
        } else {
            val fallbackLevels = presetCurveForIndex(index, _state.value.bandLevelsMb.size)
            _state.update {
                it.copy(
                    selectedPresetIndex = index,
                    bandLevelsMb = fallbackLevels
                )
            }
        }
    }

    @Synchronized
    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        val clamped = levelMb.coerceIn(current.minBandLevelMb, current.maxBandLevelMb)
        runCatching { equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort()) }
        val updated = current.bandLevelsMb.toMutableList()
        if (bandIndex in updated.indices) {
            updated[bandIndex] = clamped
        }
        val customIdx = (current.presets.size - 1).coerceAtLeast(0)
        _state.update {
            it.copy(
                bandLevelsMb = updated,
                selectedPresetIndex = customIdx
            )
        }
    }

    @Synchronized
    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = _state.value.isEnabled && clamped > 0
                if (bb.strengthSupported) {
                    bb.setStrength(clamped.toShort())
                }
            }
        }
        _state.update { it.copy(bassBoostStrength = clamped) }
    }

    @Synchronized
    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            virtualizer?.let { v ->
                v.enabled = _state.value.isEnabled && clamped > 0
                if (v.strengthSupported) {
                    v.setStrength(clamped.toShort())
                }
            }
        }
        _state.update { it.copy(virtualizerStrength = clamped) }
    }

    @Synchronized
    fun setLoudnessGain(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1500)
        runCatching {
            loudnessEnhancer?.let { le ->
                le.setTargetGain(clamped)
                le.enabled = _state.value.isEnabled && clamped > 0
            }
        }
        _state.update { it.copy(loudnessGainMb = clamped) }
    }

    private fun presetCurveForIndex(index: Int, bands: Int): List<Int> {
        val base = when (index) {
            1 -> listOf(-200, 300, 500, 300, -100) // Pop
            2 -> listOf(500, 300, -100, 300, 500)  // Rock
            3 -> listOf(300, 100, -200, 200, 400)  // Jazz
            4 -> listOf(400, 200, -100, 300, 400)  // Classical
            5 -> listOf(600, 400, 100, 300, 200)   // Dance
            6 -> listOf(800, 500, 0, -100, 0)      // Bass
            else -> List(bands) { 0 }
        }
        return if (base.size == bands) base else List(bands) { i -> base.getOrElse(i) { 0 } }
    }

    @Synchronized
    fun releaseEffects() {
        releaseVisualizerLocked()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        currentSessionId = 0
    }

    companion object {
        private const val TAG = "AudioEffectsManager"

        fun computeWaveformSamples(waveform: ByteArray, sampleCount: Int): List<Float> {
            if (waveform.isEmpty() || sampleCount <= 0) return emptyList()
            val step = (waveform.size.toFloat() / sampleCount.toFloat()).coerceAtLeast(1f)
            return List(sampleCount) { i ->
                val idx = (i * step).toInt().coerceIn(0, waveform.lastIndex)
                val unsigned = waveform[idx].toInt() and 0xFF
                ((unsigned - 128) / 128f).coerceIn(-1f, 1f)
            }
        }

        fun computeFrequencyBars(
            fft: ByteArray,
            barCount: Int,
            previousBars: List<Float> = emptyList()
        ): List<Float> {
            val binCount = fft.size / 2
            if (binCount <= 1 || barCount <= 0) return List(barCount.coerceAtLeast(0)) { 0f }

            val magnitudes = FloatArray(binCount)
            magnitudes[0] = kotlin.math.abs(fft[0].toFloat())
            for (k in 1 until binCount) {
                val re = fft[2 * k].toFloat()
                val im = fft[2 * k + 1].toFloat()
                magnitudes[k] = hypot(re, im)
            }

            val maxBin = binCount - 1
            return List(barCount) { bar ->
                // Logarithmic bin grouping so bass, mids, and highs spread naturally
                val startRatio = bar.toDouble() / barCount.toDouble()
                val endRatio = (bar + 1).toDouble() / barCount.toDouble()
                val lowBin = (1.0 * maxBin.toDouble().pow(startRatio)).toInt().coerceIn(1, maxBin)
                val highBin = (1.0 * maxBin.toDouble().pow(endRatio)).toInt().coerceIn(lowBin, maxBin)

                var peak = 0f
                for (b in lowBin..highBin) {
                    if (magnitudes[b] > peak) peak = magnitudes[b]
                }

                // Convert amplitude to normalized dB-like 0..1 curve
                val normalized = (ln(1f + peak) / ln(1f + 128f)).coerceIn(0f, 1f)
                val prev = previousBars.getOrElse(bar) { 0f }
                // Fast attack, smooth decay
                if (normalized >= prev) {
                    prev * 0.35f + normalized * 0.65f
                } else {
                    prev * 0.72f + normalized * 0.28f
                }
            }
        }
    }
}
