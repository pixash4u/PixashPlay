package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
data class VideoAudioPreset(
    val name: String,
    val bandLevelsMb: List<Int>
)

@Immutable
data class VideoAudioEffectsState(
    val eqEnabled: Boolean = false,
    val selectedPresetIndex: Int = 0,
    val presets: List<VideoAudioPreset> = VideoAudioDspConfig.DEFAULT_PRESETS,
    val bandCenterFreqHz: List<Int> = VideoAudioDspConfig.TEN_BAND_FREQS_HZ,
    val bandLevelsMb: List<Int> = List(10) { 0 }, // -1500..+1500 mB (-15..+15 dB)
    val bassBoostStrength: Int = 0,              // 0..1000
    val virtualizerStrength: Int = 0,            // 0..1000
    val loudnessEnhancerGainMb: Int = 0,         // 0..1500 mB
    val monoEnabled: Boolean = false,
    val audioDelayMs: Long = 0L                  // -3000..+3000 ms
)

object VideoAudioDspConfig {
    val TEN_BAND_FREQS_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    val DEFAULT_PRESETS = listOf(
        VideoAudioPreset("Normal", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
        VideoAudioPreset("Cinema", listOf(400, 350, 200, 0, -100, 100, 250, 350, 400, 300)),
        VideoAudioPreset("Dialogue", listOf(-400, -300, -100, 200, 450, 600, 550, 300, 100, -100)),
        VideoAudioPreset("Bass Boost", listOf(750, 650, 500, 250, 50, 0, 0, 100, 150, 150)),
        VideoAudioPreset("Treble", listOf(-100, -50, 0, 0, 100, 200, 400, 550, 650, 700)),
        VideoAudioPreset("Rock", listOf(500, 400, 250, 0, -200, -100, 200, 400, 500, 550)),
        VideoAudioPreset("Pop", listOf(-150, 100, 350, 450, 300, 0, -100, -50, 150, 250)),
        VideoAudioPreset("Jazz", listOf(350, 250, 100, 200, -150, -150, 100, 250, 350, 400)),
        VideoAudioPreset("Classical", listOf(450, 350, 200, 100, -100, -100, 0, 200, 350, 450)),
        VideoAudioPreset("Custom", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0))
    )

    fun formatFreqLabel(hz: Int): String {
        return if (hz >= 1000) "${hz / 1000}k" else "$hz"
    }
}

/**
 * Real-time PCM 16-bit audio DSP processor attached to video ExoPlayer's DefaultAudioSink.
 * Performs 10-band ISO biquad peaking EQ, low-shelf bass reinforcement, stereo widening,
 * and Mono downmix with zero playback interruption.
 */
@UnstableApi
class VideoAudioDspProcessor : BaseAudioProcessor() {

    private data class BiquadCoeff(
        var b0: Double = 1.0,
        var b1: Double = 0.0,
        var b2: Double = 0.0,
        var a1: Double = 0.0,
        var a2: Double = 0.0
    )

    private val lock = Any()

    @Volatile
    private var eqEnabled: Boolean = false

    @Volatile
    private var monoEnabled: Boolean = false

    @Volatile
    private var bassBoostFrac: Float = 0f

    @Volatile
    private var virtualizerFrac: Float = 0f

    private val bandLevelsMb = IntArray(10)
    private var sampleRateHz: Int = 48_000
    private var channelCount: Int = 2

    // 10 EQ bands + 1 low-shelf bass boost filter = 11 filters per channel
    private val filterCount = 11
    private val coeffs = Array(filterCount) { BiquadCoeff() }
    private var x1 = Array(8) { DoubleArray(filterCount) }
    private var x2 = Array(8) { DoubleArray(filterCount) }
    private var y1 = Array(8) { DoubleArray(filterCount) }
    private var y2 = Array(8) { DoubleArray(filterCount) }

    fun updateParameters(
        eqEnabled: Boolean,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
        monoEnabled: Boolean
    ) {
        synchronized(lock) {
            this.eqEnabled = eqEnabled
            this.monoEnabled = monoEnabled
            this.bassBoostFrac = (bassBoostStrength.coerceIn(0, 1000) / 1000f)
            this.virtualizerFrac = (virtualizerStrength.coerceIn(0, 1000) / 1000f)
            for (i in 0 until 10) {
                this.bandLevelsMb[i] = bandLevelsMb.getOrElse(i) { 0 }.coerceIn(-1500, 1500)
            }
            recomputeCoefficientsLocked()
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        synchronized(lock) {
            sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)
            channelCount = inputAudioFormat.channelCount.coerceIn(1, 8)
            resetFilterStatesLocked()
            recomputeCoefficientsLocked()
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        return inputAudioFormat != AudioProcessor.AudioFormat.NOT_SET
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val ch = outputAudioFormat.channelCount.coerceIn(1, 8)
        val mono: Boolean
        val eqOn: Boolean
        val bassFrac: Float
        val virtFrac: Float

        synchronized(lock) {
            mono = monoEnabled
            eqOn = eqEnabled
            bassFrac = bassBoostFrac
            virtFrac = virtualizerFrac
        }

        val needsDsp = eqOn || mono || bassFrac > 0.01f || (virtFrac > 0.01f && ch == 2)
        val out = replaceOutputBuffer(remaining)

        if (!needsDsp) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val frameBytes = ch * 2
        val frameCount = remaining / frameBytes

        synchronized(lock) {
            for (f in 0 until frameCount) {
                val frameSamples = DoubleArray(ch)
                for (c in 0 until ch) {
                    val sampleShort = inputBuffer.short
                    var x = sampleShort.toDouble()

                    if (eqOn) {
                        for (b in 0 until 10) {
                            if (abs(bandLevelsMb[b]) > 10) {
                                x = runBiquad(x, c, b)
                            }
                        }
                    }
                    if (bassFrac > 0.01f) {
                        x = runBiquad(x, c, 10)
                    }
                    frameSamples[c] = x
                }

                if (mono && ch >= 2) {
                    var sum = 0.0
                    for (c in 0 until ch) sum += frameSamples[c]
                    val avg = sum / ch.toDouble()
                    for (c in 0 until ch) frameSamples[c] = avg
                } else if (virtFrac > 0.01f && ch == 2) {
                    // Mid-Side stereo widening when Stereo mode is active
                    val mid = (frameSamples[0] + frameSamples[1]) * 0.5
                    val side = (frameSamples[0] - frameSamples[1]) * 0.5 * (1.0 + virtFrac * 0.65)
                    frameSamples[0] = mid + side
                    frameSamples[1] = mid - side
                }

                for (c in 0 until ch) {
                    val clamped = frameSamples[c].roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    out.putShort(clamped.toShort())
                }
            }
            // Copy any trailing partial bytes safely
            while (inputBuffer.hasRemaining()) {
                out.put(inputBuffer.get())
            }
        }
        out.flip()
    }

    override fun onFlush() {
        synchronized(lock) { resetFilterStatesLocked() }
    }

    override fun onReset() {
        synchronized(lock) { resetFilterStatesLocked() }
    }

    private fun runBiquad(sample: Double, ch: Int, filterIdx: Int): Double {
        val c = coeffs[filterIdx]
        val y = c.b0 * sample + c.b1 * x1[ch][filterIdx] + c.b2 * x2[ch][filterIdx] -
            c.a1 * y1[ch][filterIdx] - c.a2 * y2[ch][filterIdx]
        x2[ch][filterIdx] = x1[ch][filterIdx]
        x1[ch][filterIdx] = sample
        y2[ch][filterIdx] = y1[ch][filterIdx]
        y1[ch][filterIdx] = y
        return y
    }

    private fun resetFilterStatesLocked() {
        for (c in 0 until 8) {
            x1[c].fill(0.0)
            x2[c].fill(0.0)
            y1[c].fill(0.0)
            y2[c].fill(0.0)
        }
    }

    private fun recomputeCoefficientsLocked() {
        val fs = sampleRateHz.toDouble().coerceAtLeast(8000.0)
        for (i in 0 until 10) {
            val fc = VideoAudioDspConfig.TEN_BAND_FREQS_HZ[i].toDouble().coerceAtMost(fs * 0.45)
            val gainDb = bandLevelsMb[i] / 100.0
            computePeakingEq(coeffs[i], fc, fs, q = 1.414, gainDb = gainDb)
        }
        // Index 10: low-shelf bass boost around 85 Hz (up to +7.5 dB software reinforcement)
        val bassDb = (bassBoostFrac * 7.5f).toDouble()
        computeLowShelf(coeffs[10], fc = 85.0.coerceAtMost(fs * 0.4), fs = fs, slope = 0.85, gainDb = bassDb)
    }

    private fun computePeakingEq(out: BiquadCoeff, fc: Double, fs: Double, q: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) {
            out.b0 = 1.0; out.b1 = 0.0; out.b2 = 0.0; out.a1 = 0.0; out.a2 = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val a0 = 1.0 + alpha / a
        out.b0 = (1.0 + alpha * a) / a0
        out.b1 = (-2.0 * cosW0) / a0
        out.b2 = (1.0 - alpha * a) / a0
        out.a1 = (-2.0 * cosW0) / a0
        out.a2 = (1.0 - alpha / a) / a0
    }

    private fun computeLowShelf(out: BiquadCoeff, fc: Double, fs: Double, slope: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) {
            out.b0 = 1.0; out.b1 = 0.0; out.b2 = 0.0; out.a1 = 0.0; out.a2 = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = (sinW0 / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        out.b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        out.b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        out.b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        out.a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        out.a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }
}

/**
 * Manages hardware AudioEffects (BassBoost, Virtualizer, LoudnessEnhancer, fallback Equalizer)
 * on the video ExoPlayer audioSessionId while synchronizing with [VideoAudioDspProcessor].
 */
@UnstableApi
class VideoSessionEffectsController(
    private val dspProcessor: VideoAudioDspProcessor
) {
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null
    private var currentSessionId: Int = 0

    @Synchronized
    fun attachToSession(
        audioSessionId: Int,
        state: VideoAudioEffectsState,
        volumePercent: Int
    ) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        if (audioSessionId != currentSessionId) {
            release()
            currentSessionId = audioSessionId
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
            loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        }
        applyAll(state, volumePercent)
    }

    @Synchronized
    fun applyAll(state: VideoAudioEffectsState, volumePercent: Int) {
        dspProcessor.updateParameters(
            eqEnabled = state.eqEnabled,
            bandLevelsMb = state.bandLevelsMb,
            bassBoostStrength = state.bassBoostStrength,
            virtualizerStrength = state.virtualizerStrength,
            monoEnabled = state.monoEnabled
        )

        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = state.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(state.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = state.virtualizerStrength > 0 && !state.monoEnabled
                if (virt.strengthSupported) {
                    virt.setStrength(state.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }

        val volumeBoostMb = if (volumePercent > 100) {
            (((volumePercent - 100).coerceIn(0, 200)) / 200f * 2000f).roundToInt()
        } else 0
        val combinedGainMb = (state.loudnessEnhancerGainMb.coerceIn(0, 1500) + volumeBoostMb).coerceAtMost(2400)
        runCatching {
            loudnessEnhancer?.let { le ->
                le.setTargetGain(combinedGainMb)
                le.enabled = combinedGainMb > 0
            }
        }

        // Disable Android's 5-band Equalizer because VideoAudioDspProcessor handles full 10-band EQ accurately
        runCatching {
            equalizer?.enabled = false
        }
    }

    @Synchronized
    fun release() {
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { equalizer?.release() }
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        equalizer = null
        currentSessionId = 0
    }
}
